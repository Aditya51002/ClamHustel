package com.example.clamhustel.feature.wellness.data.remote

import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.safeApiCall
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.PendingSyncEnqueuer
import com.example.clamhustel.core.offline.SubmitStressSyncPayload
import com.example.clamhustel.core.offline.SyncOpType
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WellnessRepositoryImpl @Inject constructor(
    private val api: WellnessApiService,
    private val moodDao: MoodDao,
    private val journalDao: JournalDao,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null
) : WellnessRepository {

    override fun getLocalMoods(): Flow<List<MoodEntity>> = moodDao.getAllMoods()

    override suspend fun logMood(score: Int, tags: List<String>?, note: String?): Result<Unit> {
        val localId = moodDao.insertMood(
            MoodEntity(score = score, tags = tags?.joinToString(",") ?: "", note = note, isSynced = false)
        )
        return when (val res = safeApiCall { api.createMood(MoodRequest(score, tags, note)) }) {
            is Result.Success -> {
                moodDao.markSynced(localId, res.data.loggedAt)
                Result.Success(Unit)
            }
            is Result.Error -> {
                // Saved in Room with isSynced = false; schedule sync once internet reconnects
                pendingSyncEnqueuer?.scheduleBackgroundSync()
                Result.Success(Unit)
            }
        }
    }

    override suspend fun getMoodSummary(days: Int): Result<MoodSummaryResponse> {
        val cacheKey = "mood_summary_$days"
        return safeApiCall {
            offlineCacheManager?.fetchWithCache(cacheKey) { api.getMoodSummary(days) }
                ?: api.getMoodSummary(days)
        }
    }

    override suspend fun submitStressAssessment(answers: List<Int>): Result<StressAssessmentResponse> {
        return when (val res = safeApiCall { api.submitStressAssessment(StressAssessmentRequest(answers)) }) {
            is Result.Success -> res
            is Result.Error -> {
                // Score locally using exact PSS-10 rules & queue backend sync for reconnect
                pendingSyncEnqueuer?.enqueue(
                    SyncOpType.SUBMIT_STRESS_ASSESSMENT,
                    payload = SubmitStressSyncPayload(answers)
                )
                Result.Success(scorePss10Locally(answers))
            }
        }
    }

    override fun getLocalJournals(): Flow<List<JournalEntity>> = journalDao.getAllJournals()

    override suspend fun logJournal(title: String?, body: String, mood: String?): Result<Unit> {
        val entity = JournalEntity(
            title = title,
            body = body,
            mood = mood,
            sentiment = null,
            themes = null,
            isSynced = false
        )
        val localId = journalDao.insertJournal(entity)
        return when (val res = safeApiCall { api.createJournal(JournalRequest(title, body, mood)) }) {
            is Result.Success -> {
                journalDao.updateJournal(
                    entity.copy(
                        localId = localId,
                        remoteId = res.data._id,
                        sentiment = res.data.sentiment,
                        themes = res.data.themes?.joinToString(","),
                        crisis = res.data.crisis,
                        isSynced = true
                    )
                )
                Result.Success(Unit)
            }
            is Result.Error -> {
                pendingSyncEnqueuer?.scheduleBackgroundSync()
                Result.Success(Unit)
            }
        }
    }

    override suspend fun getLearningProfile(): Result<LearningProfileDto> {
        return safeApiCall {
            offlineCacheManager?.fetchWithCache("learning_profile") { api.getLearningProfile() }
                ?: api.getLearningProfile()
        }
    }

    override suspend fun updateLearningProfile(profile: LearningProfileDto): Result<LearningProfileDto> {
        offlineCacheManager?.put("learning_profile", profile)
        return when (val res = safeApiCall { api.updateLearningProfile(profile) }) {
            is Result.Success -> {
                offlineCacheManager?.put("learning_profile", res.data)
                res
            }
            is Result.Error -> {
                pendingSyncEnqueuer?.enqueue(SyncOpType.UPDATE_LEARNING_PROFILE, payload = profile)
                Result.Success(profile)
            }
        }
    }

    override suspend fun sendChatMessage(message: String): Result<ChatResponse> {
        return safeApiCall { api.chat(ChatRequest(message)) }
    }

    override suspend fun getInsights(days: Int): Result<InsightsResponse> {
        val cacheKey = "insights_$days"
        return safeApiCall {
            offlineCacheManager?.fetchWithCache(cacheKey) { api.getInsights(days) }
                ?: api.getInsights(days)
        }
    }

    override suspend fun getHelplines(country: String): Result<List<SupportResourceDto>> {
        val cacheKey = "helplines_$country"
        return safeApiCall {
            offlineCacheManager?.fetchWithCache(cacheKey) { api.getHelplines(country) }
                ?: api.getHelplines(country)
        }
    }

    override suspend fun getNearbySupport(lat: Double, lng: Double): Result<List<NearbySupportDto>> {
        return safeApiCall { api.getNearbySupport(lat, lng) }
    }

    override suspend fun completeRelaxationExercise(
        type: String,
        pattern: String?,
        cyclesCompleted: Int,
        durationSec: Int,
        completed: Boolean,
        clientEventId: String?
    ): Result<CompleteExerciseResponse> {
        return safeApiCall {
            api.completeExercise(
                CompleteExerciseRequest(
                    type = type,
                    pattern = pattern,
                    cyclesCompleted = cyclesCompleted,
                    durationSec = durationSec,
                    completed = completed,
                    clientEventId = clientEventId
                )
            )
        }
    }

    override suspend fun syncUnsynced() {
        for (mood in moodDao.getUnsyncedMoods()) {
            val tagsList = mood.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val res = api.createMood(MoodRequest(mood.score, tagsList.ifEmpty { null }, mood.note))
            moodDao.markSynced(mood.localId, res.loggedAt)
        }
        for (journal in journalDao.getUnsyncedJournals()) {
            val res = api.createJournal(JournalRequest(journal.title, journal.body, journal.mood))
            journalDao.updateJournal(
                journal.copy(
                    remoteId = res._id,
                    sentiment = res.sentiment,
                    themes = res.themes?.joinToString(","),
                    crisis = res.crisis,
                    isSynced = true
                )
            )
        }
    }

    private fun scorePss10Locally(answers: List<Int>): StressAssessmentResponse {
        val reverseIndexes = setOf(3, 4, 6, 7)
        var score = 0
        answers.forEachIndexed { index, raw ->
            val clamped = raw.coerceIn(0, 4)
            score += if (index in reverseIndexes) (4 - clamped) else clamped
        }
        val band = when {
            score <= 13 -> "low"
            score <= 26 -> "moderate"
            else -> "high"
        }
        return StressAssessmentResponse(score = score, band = band)
    }
}
