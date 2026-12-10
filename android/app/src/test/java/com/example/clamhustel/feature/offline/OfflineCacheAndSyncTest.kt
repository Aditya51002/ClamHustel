package com.example.clamhustel.feature.offline

import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.core.network.EndFocusSessionRequest
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.NetworkModule
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.core.network.DailyGoalDto
import com.example.clamhustel.core.offline.AcceptPlanSyncPayload
import com.example.clamhustel.core.offline.FocusOfflineSyncPayload
import com.example.clamhustel.core.offline.OfflineCacheDao
import com.example.clamhustel.core.offline.OfflineCacheEntity
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import com.example.clamhustel.core.offline.PendingSyncOpDao
import com.example.clamhustel.core.offline.PendingSyncOpEntity
import com.example.clamhustel.core.offline.SyncOpType
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.wellness.data.remote.JournalResponse
import com.example.clamhustel.feature.wellness.data.remote.MoodResponse
import com.example.clamhustel.feature.wellness.data.remote.WellnessApiService
import com.example.clamhustel.feature.wellness.data.remote.WellnessRepositoryImpl
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.offline.PendingSyncEnqueuer
import android.content.Context
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class OfflineCacheAndSyncTest {

    private class FakeOfflineCacheDao : OfflineCacheDao {
        private val map = linkedMapOf<String, OfflineCacheEntity>()
        override suspend fun getByKey(key: String): OfflineCacheEntity? = map[key]
        override suspend fun upsert(entry: OfflineCacheEntity) { map[entry.cacheKey] = entry }
        override suspend fun deleteByKey(key: String) { map.remove(key) }
        override suspend fun clearAll() { map.clear() }
    }

    private class FakePendingSyncOpDao : PendingSyncOpDao {
        private val items = MutableStateFlow<List<PendingSyncOpEntity>>(emptyList())
        private var nextId = 1L

        override suspend fun getAll(): List<PendingSyncOpEntity> = items.value
        override suspend fun getByTypes(types: List<String>): List<PendingSyncOpEntity> =
            items.value.filter { it.opType in types }

        override fun observePendingCount(): Flow<Int> = items.map { it.size }

        override suspend fun insert(op: PendingSyncOpEntity): Long {
            val assigned = if (op.id == 0L) op.copy(id = nextId++) else op
            items.value = items.value.filterNot { it.id == assigned.id } + assigned
            return assigned.id
        }

        override suspend fun deleteById(id: Long) {
            items.value = items.value.filterNot { it.id == id }
        }

        override suspend fun deleteByTypeAndResource(opType: String, resourceId: String) {
            items.value = items.value.filterNot { it.opType == opType && it.resourceId == resourceId }
        }

        override suspend fun markAttemptFailed(id: Long, error: String?) {
            items.value = items.value.map {
                if (it.id == id) it.copy(retryCount = it.retryCount + 1, lastError = error) else it
            }
        }
    }

    private val json = NetworkModule.provideJson()

    @Test
    fun `fetchWithCache returns cached payload when offline after earlier sync`() = runTest {
        val manager = OfflineCacheManager(FakeOfflineCacheDao(), json)
        val live = FocusStatsDto(totalMinutes = 45, completionRate = 100, totalSessions = 2)

        val first = manager.fetchWithCache("focus_stats_7") { live }
        assertEquals(45, first.totalMinutes)

        val offline = manager.fetchWithCache<FocusStatsDto>("focus_stats_7") {
            throw IOException("No network")
        }
        assertEquals(45, offline.totalMinutes)
    }

    @Test
    fun `syncAll replays deletes first then focus session and keeps permanent 4xx errors as failed`() = runTest {
        val cacheDao = FakeOfflineCacheDao()
        val outboxDao = FakePendingSyncOpDao()
        val cacheManager = OfflineCacheManager(cacheDao, json)

        val tokenManager = mockk<TokenManager>()
        every { tokenManager.getAccessToken() } returns "jwt_token"

        val studyRepository = mockk<StudyRepository>(relaxed = true)
        val wellnessRepository = mockk<WellnessRepository>(relaxed = true)
        val mainApiService = mockk<MainApiService>(relaxed = true)
        val wellnessApiService = mockk<WellnessApiService>(relaxed = true)

        coEvery { mainApiService.deleteTask("task_99") } returns Response.success(Unit)
        coEvery { mainApiService.startFocusSession(any()) } returns FocusSessionResponse(
            _id = "remote_focus_1",
            userId = "u1",
            mode = "strict",
            plannedMin = 25,
            startedAt = "2026-12-07T10:00:00Z",
            completed = false,
            actualMin = 0,
            distractionCount = 0
        )
        coEvery { mainApiService.endFocusSession("remote_focus_1", any()) } returns FocusSessionResponse(
            _id = "remote_focus_1",
            userId = "u1",
            mode = "strict",
            plannedMin = 25,
            startedAt = "2026-12-07T10:00:00Z",
            endedAt = "2026-12-07T10:25:00Z",
            completed = true,
            actualMin = 25,
            distractionCount = 1
        )
        coEvery { mainApiService.submitQuizAttempt("bad_quiz", any()) } throws HttpException(
            Response.error<Any>(404, "not found".toResponseBody())
        )
        coEvery { mainApiService.getProgressOverview(7) } returns ProgressOverviewDto(
            xp = 100,
            level = 2,
            xpIntoLevel = 20,
            xpForNext = 100,
            streaks = emptyList(),
            focusMinutes = 25,
            quizAverage = 0,
            moodAverage = 0.0
        )
        coEvery { mainApiService.getFocusStats(7) } returns FocusStatsDto(25, 100, 1)
        coEvery { mainApiService.getTodayGoal() } returns DailyGoalDto("g1", "u1", "2026-12-07", 60, 25)

        outboxDao.insert(PendingSyncOpEntity(opType = SyncOpType.DELETE_TASK, resourceId = "task_99"))
        outboxDao.insert(
            PendingSyncOpEntity(
                opType = SyncOpType.FOCUS_RECORD_SESSION,
                resourceId = "2026-12-07T10:00:00Z",
                payloadJson = json.encodeToString(
                    FocusOfflineSyncPayload.serializer(),
                    FocusOfflineSyncPayload(
                        mode = "strict",
                        plannedMin = 25,
                        startedAtIso = "2026-12-07T10:00:00Z",
                        completed = true,
                        actualMin = 25,
                        distractions = listOf(DistractionItemDto("com.instagram.android", "Instagram", "2026-12-07T10:05:00Z"))
                    )
                )
            )
        )
        outboxDao.insert(
            PendingSyncOpEntity(
                opType = SyncOpType.SUBMIT_QUIZ_ATTEMPT,
                resourceId = "bad_quiz",
                payloadJson = """{"quizId":"bad_quiz","answers":[0,1],"durationSec":40}"""
            )
        )

        val coordinator = OfflineSyncCoordinator(
            tokenManager = tokenManager,
            pendingSyncOpDao = outboxDao,
            offlineCacheManager = cacheManager,
            studyRepository = studyRepository,
            wellnessRepository = wellnessRepository,
            mainApiService = mainApiService,
            wellnessApiService = wellnessApiService,
            json = json
        )

        val summary = coordinator.syncAll()

        assertEquals(2, summary.syncedOps)
        assertTrue(summary.hasPendingTransientFailures)
        assertEquals(1, outboxDao.getAll().size)

        coVerifyOrder {
            mainApiService.deleteTask("task_99")
            studyRepository.syncWithServer()
            wellnessRepository.syncUnsynced()
            mainApiService.startFocusSession(any())
            mainApiService.submitDistractions("remote_focus_1", any())
            mainApiService.endFocusSession("remote_focus_1", EndFocusSessionRequest(true, 25))
        }
    }

    @Test
    fun `syncAll keeps transient network failures in outbox for retry`() = runTest {
        val cacheDao = FakeOfflineCacheDao()
        val outboxDao = FakePendingSyncOpDao()
        val cacheManager = OfflineCacheManager(cacheDao, json)

        val tokenManager = mockk<TokenManager>()
        every { tokenManager.getAccessToken() } returns "jwt_token"

        val studyRepository = mockk<StudyRepository>(relaxed = true)
        val wellnessRepository = mockk<WellnessRepository>(relaxed = true)
        val mainApiService = mockk<MainApiService>(relaxed = true)
        val wellnessApiService = mockk<WellnessApiService>(relaxed = true)

        coEvery { mainApiService.acceptSchedule(any()) } throws IOException("Timeout")
        outboxDao.insert(
            PendingSyncOpEntity(
                opType = SyncOpType.ACCEPT_AI_SCHEDULE,
                payloadJson = json.encodeToString(
                    AcceptPlanSyncPayload.serializer(),
                    AcceptPlanSyncPayload(sessions = emptyList())
                )
            )
        )

        val coordinator = OfflineSyncCoordinator(
            tokenManager = tokenManager,
            pendingSyncOpDao = outboxDao,
            offlineCacheManager = cacheManager,
            studyRepository = studyRepository,
            wellnessRepository = wellnessRepository,
            mainApiService = mainApiService,
            wellnessApiService = wellnessApiService,
            json = json
        )

        val summary = coordinator.syncAll()

        assertTrue(summary.hasPendingTransientFailures)
        assertEquals(1, outboxDao.getAll().size)
        assertEquals(1, outboxDao.getAll().first().retryCount)
        coVerify(exactly = 1) { mainApiService.acceptSchedule(any()) }
    }

    @Test
    fun `wellness logs offline, scores PSS-10 locally, and syncs on reconnect`() = runTest {
        val moodDao = mockk<MoodDao>(relaxed = true)
        val journalDao = mockk<JournalDao>(relaxed = true)
        val wellnessApi = mockk<WellnessApiService>()
        val cacheManager = OfflineCacheManager(FakeOfflineCacheDao(), json)
        val outboxDao = FakePendingSyncOpDao()
        val mockCtx = mockk<Context>(relaxed = true)
        val enqueuer = PendingSyncEnqueuer(mockCtx, outboxDao, json)

        coEvery { moodDao.insertMood(any()) } returns 1L
        coEvery { journalDao.insertJournal(any()) } returns 2L
        coEvery { wellnessApi.createMood(any()) } throws IOException("Offline")
        coEvery { wellnessApi.createJournal(any()) } throws IOException("Offline")
        coEvery { wellnessApi.submitStressAssessment(any()) } throws IOException("Offline")

        val repo = WellnessRepositoryImpl(wellnessApi, moodDao, journalDao, cacheManager, enqueuer)

        assertTrue(repo.logMood(4, listOf("Focused"), "Good session") is Result.Success)
        assertTrue(repo.logJournal("Study notes", "Reviewed algorithms", "calm") is Result.Success)

        val stressResult = repo.submitStressAssessment(listOf(0, 0, 0, 4, 4, 0, 4, 4, 0, 0))
        assertTrue(stressResult is Result.Success)
        assertEquals(0, (stressResult as Result.Success).data.score)
        assertEquals("low", stressResult.data.band)
        assertEquals(SyncOpType.SUBMIT_STRESS_ASSESSMENT, outboxDao.getAll().single().opType)

        // Now network comes back -> syncUnsynced uploads both Room entries
        coEvery { moodDao.getUnsyncedMoods() } returns listOf(MoodEntity(localId = 1L, score = 4, tags = "Focused", note = "Good session"))
        coEvery { journalDao.getUnsyncedJournals() } returns listOf(JournalEntity(localId = 2L, title = "Study notes", body = "Reviewed algorithms", mood = "calm", sentiment = null, themes = null))
        coEvery { wellnessApi.createMood(any()) } returns MoodResponse(4, listOf("Focused"), "Good session", "2026-12-07T11:00:00Z")
        coEvery { wellnessApi.createJournal(any()) } returns JournalResponse("j1", "Study notes", "Reviewed algorithms", "calm", 0.8, listOf("focus"), false, "2026-12-07T11:00:00Z")

        repo.syncUnsynced()

        coVerify(exactly = 1) { moodDao.markSynced(1L, "2026-12-07T11:00:00Z") }
        coVerify(exactly = 1) { journalDao.updateJournal(match { it.localId == 2L && it.remoteId == "j1" && it.isSynced }) }
    }
}
