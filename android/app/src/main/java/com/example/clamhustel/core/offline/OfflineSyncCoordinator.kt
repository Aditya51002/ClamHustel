package com.example.clamhustel.core.offline

import android.util.Log
import com.example.clamhustel.core.network.AcceptScheduleRequest
import com.example.clamhustel.core.network.BatchDistractionsRequest
import com.example.clamhustel.core.network.CompleteStudySessionRequest
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.core.network.EndFocusSessionRequest
import com.example.clamhustel.core.network.ExtendStudySessionRequest
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.RescheduleStudySessionRequest
import com.example.clamhustel.core.network.StartFocusSessionRequest
import com.example.clamhustel.core.network.StartStudySessionRequest
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.core.network.UpdateDailyGoalRequest
import com.example.clamhustel.core.network.UpdateUserRequest
import com.example.clamhustel.feature.focus.data.local.FocusDistractionDao
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionDao
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.data.remote.StressAssessmentRequest
import com.example.clamhustel.feature.wellness.data.remote.WellnessApiService
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

data class SyncSummary(
    val syncedOps: Int = 0,
    val hasPendingTransientFailures: Boolean = false
)

@Singleton
class OfflineSyncCoordinator @Inject constructor(
    private val tokenManager: TokenManager,
    private val pendingSyncOpDao: PendingSyncOpDao,
    private val offlineCacheManager: OfflineCacheManager,
    private val studyRepository: StudyRepository,
    private val wellnessRepository: WellnessRepository,
    private val mainApiService: MainApiService,
    private val wellnessApiService: WellnessApiService,
    private val json: Json,
    private val studySessionDao: StudySessionDao? = null,
    private val focusDistractionDao: FocusDistractionDao? = null
) {
    private val syncMutex = Mutex()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncCompletedEvents = MutableSharedFlow<SyncSummary>(extraBufferCapacity = 8)
    val syncCompletedEvents: SharedFlow<SyncSummary> = _syncCompletedEvents.asSharedFlow()

    private companion object {
        const val TAG = "OfflineSyncCoordinator"
    }

    suspend fun syncAll(): SyncSummary = syncMutex.withLock {
        if (tokenManager.getAccessToken().isNullOrBlank()) {
            return SyncSummary()
        }

        _isSyncing.value = true
        var syncedOps = 0
        var transientFailures = false

        try {
            // 1. Replay queued Study deletes before pulling remote Study data so deleted items stay deleted
            val deleteTypes = listOf(
                SyncOpType.DELETE_SUBJECT,
                SyncOpType.DELETE_TASK,
                SyncOpType.DELETE_STUDY_SESSION
            )
            for (op in pendingSyncOpDao.getByTypes(deleteTypes)) {
                if (op.retryCount >= 10) {
                    logWarn("Outbox op ${op.opType} exceeded retry cap, marked as failed permanent.")
                    continue
                }
                if (op.retryCount >= 10) {
                    logWarn("Outbox op ${op.opType} exceeded retry cap, marked as failed permanent.")
                    continue
                }
                val res = executeOutboxOp(op)
                if (res.completed) {
                    pendingSyncOpDao.deleteById(op.id)
                    syncedOps++
                } else {
                    transientFailures = true
                    pendingSyncOpDao.markAttemptFailed(op.id, res.error)
                }
            }

            // 2. Sync Study entities (subjects, tasks, sessions) & pull remote updates
            runCatching { studyRepository.syncWithServer() }
                .onFailure {
                    transientFailures = true
                    logWarn("Study sync failed", it)
                }

            // 3. Sync Wellness offline entries (moods, journals)
            runCatching { wellnessRepository.syncUnsynced() }
                .onFailure {
                    transientFailures = true
                    logWarn("Wellness sync failed", it)
                }

            // 4. Replay remaining outbox mutations in FIFO order
            val remainingOps = pendingSyncOpDao.getAll().filterNot { it.opType in deleteTypes }
            for (op in remainingOps) {
                val res = executeOutboxOp(op)
                if (res.completed) {
                    pendingSyncOpDao.deleteById(op.id)
                    syncedOps++
                } else {
                    transientFailures = true
                    pendingSyncOpDao.markAttemptFailed(op.id, res.error)
                }
            }

            // 4b. Flush durable focus distraction events with attached remote session IDs
            val distractionDao = focusDistractionDao
            if (distractionDao != null) {
                val pendingDistractions = distractionDao.getAllUnsyncedWithRemote()
                pendingDistractions.groupBy { it.remoteSessionId }.forEach { (remoteId, rows) ->
                    if (!remoteId.isNullOrBlank()) {
                        runCatching {
                            mainApiService.submitDistractions(
                                remoteId,
                                BatchDistractionsRequest(
                                    rows.map { r ->
                                        DistractionItemDto(
                                            eventId = r.eventId,
                                            packageName = r.packageName,
                                            appLabel = r.appLabel,
                                            at = r.occurredAtIso
                                        )
                                    }
                                )
                            )
                            distractionDao.markSynced(rows.map { it.eventId })
                            syncedOps++
                        }.onFailure {
                            transientFailures = true
                            logWarn("Focus distraction batch sync failed", it)
                        }
                    }
                }
            }

            // 5. Refresh shared dashboard caches best-effort if mutations synced
            if (syncedOps > 0) {
                runCatching {
                    val overview = mainApiService.getProgressOverview(7)
                    offlineCacheManager.put("progress_overview_7", overview)
                }
                runCatching {
                    val focusStats = mainApiService.getFocusStats(7)
                    offlineCacheManager.put("focus_stats_7", focusStats)
                }
                runCatching {
                    val goal = mainApiService.getTodayGoal()
                    offlineCacheManager.put("daily_goal_today", goal)
                }
            }

            val summary = SyncSummary(
                syncedOps = syncedOps,
                hasPendingTransientFailures = transientFailures
            )
            _syncCompletedEvents.tryEmit(summary)
            return summary
        } finally {
            _isSyncing.value = false
        }
    }

    private data class OpOutcome(val completed: Boolean, val error: String? = null)

    private suspend fun executeOutboxOp(op: PendingSyncOpEntity): OpOutcome {
        return try {
            when (op.opType) {
                SyncOpType.DELETE_SUBJECT -> {
                    op.resourceId?.let { runIgnoreNotFound { mainApiService.deleteSubject(it) } }
                }
                SyncOpType.DELETE_TASK -> {
                    op.resourceId?.let { runIgnoreNotFound { mainApiService.deleteTask(it) } }
                }
                SyncOpType.DELETE_STUDY_SESSION -> {
                    op.resourceId?.let { runIgnoreNotFound { mainApiService.deleteSession(it) } }
                }
                SyncOpType.ACCEPT_AI_SCHEDULE -> {
                    val payload = json.decodeFromString<AcceptPlanSyncPayload>(op.payloadJson)
                    mainApiService.acceptSchedule(AcceptScheduleRequest(payload.sessions))
                }
                SyncOpType.ACCEPT_STUDY_PLAN -> {
                    val payload = json.decodeFromString<AcceptPlanSyncPayload>(op.payloadJson)
                    val planId = payload.planId
                    if (!planId.isNullOrBlank()) {
                        mainApiService.acceptStudyPlan(planId, AcceptScheduleRequest(payload.sessions))
                    } else {
                        mainApiService.acceptSchedule(AcceptScheduleRequest(payload.sessions))
                    }
                }
                SyncOpType.UPDATE_ME -> {
                    val payload = json.decodeFromString<UpdateMeSyncPayload>(op.payloadJson)
                    val resp = mainApiService.updateMe(UpdateUserRequest(payload.name, payload.timezone))
                    offlineCacheManager.put("user_profile", resp.user)
                }
                SyncOpType.UPDATE_DAILY_GOAL -> {
                    val payload = json.decodeFromString<UpdateDailyGoalSyncPayload>(op.payloadJson)
                    val goal = mainApiService.updateDailyGoal(UpdateDailyGoalRequest(payload.targetMin))
                    offlineCacheManager.put("daily_goal_today", goal)
                }
                SyncOpType.UPDATE_LEARNING_PROFILE -> {
                    val profile = json.decodeFromString<LearningProfileDto>(op.payloadJson)
                    val saved = wellnessApiService.updateLearningProfile(profile)
                    offlineCacheManager.put("learning_profile", saved)
                }
                SyncOpType.SUBMIT_STRESS_ASSESSMENT -> {
                    val payload = json.decodeFromString<SubmitStressSyncPayload>(op.payloadJson)
                    wellnessApiService.submitStressAssessment(StressAssessmentRequest(payload.answers))
                }
                SyncOpType.SUBMIT_QUIZ_ATTEMPT -> {
                    val payload = json.decodeFromString<SubmitQuizAttemptSyncPayload>(op.payloadJson)
                    mainApiService.submitQuizAttempt(
                        payload.quizId,
                        com.example.clamhustel.core.network.SubmitAttemptRequest(payload.answers, payload.durationSec)
                    )
                }
                SyncOpType.FOCUS_RECORD_SESSION -> {
                    val payload = json.decodeFromString<FocusOfflineSyncPayload>(op.payloadJson)
                    val started = mainApiService.startFocusSession(
                        StartFocusSessionRequest(
                            mode = payload.mode,
                            plannedMin = payload.plannedMin,
                            startedAt = payload.startedAtIso,
                            themeId = payload.themeId,
                            subjectId = payload.subjectId,
                            taskName = payload.taskName,
                            plannedSessionId = payload.plannedSessionId
                        )
                    )
                    if (payload.distractions.isNotEmpty()) {
                        runCatching {
                            mainApiService.submitDistractions(
                                started._id,
                                BatchDistractionsRequest(payload.distractions)
                            )
                        }
                    }
                    mainApiService.endFocusSession(
                        started._id,
                        EndFocusSessionRequest(completed = payload.completed, actualMin = payload.actualMin)
                    )
                }
                SyncOpType.START_STUDY_SESSION -> {
                    val payload = json.decodeFromString<StudySessionActionSyncPayload>(op.payloadJson)
                    val remoteId = resolveSessionRemoteId(payload.remoteId, payload.localId)
                    if (!remoteId.isNullOrBlank()) {
                        mainApiService.startStudySession(remoteId, StartStudySessionRequest(payload.focusSessionId))
                    } else {
                        return OpOutcome(completed = false, error = "Session remoteId not yet synced")
                    }
                }
                SyncOpType.COMPLETE_STUDY_SESSION -> {
                    val payload = json.decodeFromString<StudySessionActionSyncPayload>(op.payloadJson)
                    val remoteId = resolveSessionRemoteId(payload.remoteId, payload.localId)
                    if (!remoteId.isNullOrBlank()) {
                        val res = mainApiService.completeStudySession(
                            remoteId,
                            CompleteStudySessionRequest(payload.focusSessionId)
                        )
                        if (res.xpAwarded && !res.duplicate) {
                            studyRepository.notifyAuthoritativeCompletion(res.session, res.xpEarned)
                        }
                    } else {
                        return OpOutcome(completed = false, error = "Session remoteId not yet synced")
                    }
                }
                SyncOpType.MISS_STUDY_SESSION -> {
                    val payload = json.decodeFromString<StudySessionActionSyncPayload>(op.payloadJson)
                    val remoteId = resolveSessionRemoteId(payload.remoteId, payload.localId)
                    if (!remoteId.isNullOrBlank()) {
                        mainApiService.missStudySession(remoteId)
                    } else {
                        return OpOutcome(completed = false, error = "Session remoteId not yet synced")
                    }
                }
                SyncOpType.CANCEL_STUDY_SESSION -> {
                    val payload = json.decodeFromString<StudySessionActionSyncPayload>(op.payloadJson)
                    val remoteId = resolveSessionRemoteId(payload.remoteId, payload.localId)
                    if (!remoteId.isNullOrBlank()) {
                        mainApiService.cancelStudySession(remoteId)
                    } else {
                        return OpOutcome(completed = false, error = "Session remoteId not yet synced")
                    }
                }
                SyncOpType.RESCHEDULE_STUDY_SESSION -> {
                    val payload = json.decodeFromString<RescheduleStudySessionSyncPayload>(op.payloadJson)
                    val remoteId = resolveSessionRemoteId(payload.remoteId, payload.localId)
                    if (!remoteId.isNullOrBlank()) {
                        mainApiService.rescheduleStudySession(
                            remoteId,
                            RescheduleStudySessionRequest(payload.date, payload.startMin, payload.durationMin)
                        )
                    } else {
                        return OpOutcome(completed = false, error = "Session remoteId not yet synced")
                    }
                }
                SyncOpType.EXTEND_STUDY_SESSION -> {
                    val payload = json.decodeFromString<ExtendStudySessionSyncPayload>(op.payloadJson)
                    val remoteId = resolveSessionRemoteId(payload.remoteId, payload.localId)
                    if (!remoteId.isNullOrBlank()) {
                        mainApiService.extendStudySession(
                            remoteId,
                            ExtendStudySessionRequest(
                                extensionMin = payload.extensionMin,
                                autoAdjustUpcoming = payload.autoAdjustUpcoming,
                                clientEventId = payload.clientEventId
                            )
                        )
                    } else {
                        return OpOutcome(completed = false, error = "Session remoteId not yet synced")
                    }
                }
            }
            OpOutcome(completed = true)
        } catch (http: HttpException) {
            val code = http.code()
            if (code == 401) {
                throw http // Bubble up 401 to stop the sync and trigger token refresh
            }
            if (code in listOf(400, 404, 409)) {
                // If it's a conflict or not found, we don't automatically drop it anymore, 
                // unless we can prove it's "already done". For now we keep it as FAILED.
                // 409 MISSED or 400 OVERLAP_ERROR could mean already done, but the UI should handle Retry/Discard.
                return OpOutcome(completed = false, error = "HTTP $code")
            }
            if (code in 400..499 && code != 408 && code != 429) {
                return OpOutcome(completed = false, error = "HTTP $code") // Keep as FAILED
            }
            // 408, 429, 5xx, network -> retry
            return OpOutcome(completed = false, error = "HTTP $code")
        } catch (err: Exception) {
            return OpOutcome(completed = false, error = err.localizedMessage)
        }
    }

    private suspend fun resolveSessionRemoteId(remoteId: String?, localId: Long): String? {
        if (!remoteId.isNullOrBlank()) return remoteId
        if (localId <= 0L) return null
        return studySessionDao?.getSessionByLocalId(localId)?.remoteId
    }

    private suspend inline fun runIgnoreNotFound(crossinline block: suspend () -> Any?) {
        try {
            block()
        } catch (http: HttpException) {
            if (http.code() != 404) throw http
        }
    }

    private fun logWarn(message: String, throwable: Throwable? = null) {
        runCatching {
            if (throwable != null) Log.w(TAG, message, throwable) else Log.w(TAG, message)
        }
    }
}
