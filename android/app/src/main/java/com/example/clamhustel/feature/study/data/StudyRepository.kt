package com.example.clamhustel.feature.study.data

import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.gamification.LevelUnlockCatalog
import com.example.clamhustel.core.network.*
import com.example.clamhustel.core.offline.AcceptPlanSyncPayload
import com.example.clamhustel.core.offline.ExtendStudySessionSyncPayload
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.PendingSyncEnqueuer
import com.example.clamhustel.core.offline.PendingSyncOpDao
import com.example.clamhustel.core.offline.RescheduleStudySessionSyncPayload
import com.example.clamhustel.core.offline.StudySessionActionSyncPayload
import com.example.clamhustel.core.offline.SubmitQuizAttemptSyncPayload
import com.example.clamhustel.core.offline.SyncOpType
import com.example.clamhustel.feature.study.data.local.*
import com.example.clamhustel.feature.study.domain.SchedulePreviewValidator
import com.example.clamhustel.feature.study.domain.ScheduleShiftResult
import com.example.clamhustel.feature.study.domain.SmartFocusContinuityEngine
import com.example.clamhustel.feature.study.notifications.StudyNotificationHelper
import com.example.clamhustel.feature.study.notifications.StudyNotificationTracker
import com.example.clamhustel.feature.study.notifications.StudyReminderConfig
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.floor
import kotlin.math.roundToInt

@Singleton
class StudyRepository @Inject constructor(
    private val subjectDao: SubjectDao,
    private val taskDao: TaskDao,
    private val studySessionDao: StudySessionDao,
    private val apiService: MainApiService,
    private val userPreferencesManager: UserPreferencesManager,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null,
    private val pendingSyncOpDao: PendingSyncOpDao? = null,
    private val studyReminderScheduler: StudyReminderScheduler? = null,
    private val studyNotificationHelper: StudyNotificationHelper? = null,
    private val studyNotificationTracker: StudyNotificationTracker? = null
) {
    val subjects: Flow<List<SubjectEntity>> = subjectDao.getAllSubjects()
    val tasks: Flow<List<TaskEntity>> = taskDao.getAllTasks()
    val sessions: Flow<List<StudySessionEntity>> = studySessionDao.getAllSessions()

    fun getSessionsForDate(date: String): Flow<List<StudySessionEntity>> =
        studySessionDao.getSessionsForDate(date)

    suspend fun addSubject(name: String, color: String = "accent", difficulty: Int = 3, examDate: Long? = null) {
        val examDateStr = examDate?.let { java.time.Instant.ofEpochMilli(it).toString() }
        val localId = subjectDao.insert(
            SubjectEntity(
                name = name,
                color = color,
                difficulty = difficulty,
                examDate = examDate,
                isSynced = false
            )
        )
        try {
            val res = apiService.createSubject(SubjectRequest(name, color, difficulty, examDateStr))
            val updated = SubjectEntity(
                localId = localId,
                remoteId = res._id,
                name = res.name,
                color = res.color ?: color,
                difficulty = res.difficulty ?: difficulty,
                examDate = res.examDate?.let { try { java.time.Instant.parse(it).toEpochMilli() } catch (_: Exception) { examDate } } ?: examDate,
                isSynced = true
            )
            subjectDao.insert(updated)
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun updateSubject(subject: SubjectEntity) {
        subjectDao.update(subject.copy(isSynced = false))
        try {
            val examDateStr = subject.examDate?.let { java.time.Instant.ofEpochMilli(it).toString() }
            if (subject.remoteId != null) {
                apiService.updateSubject(subject.remoteId, SubjectRequest(subject.name, subject.color, subject.difficulty, examDateStr))
                subjectDao.update(subject.copy(isSynced = true))
            } else {
                val res = apiService.createSubject(SubjectRequest(subject.name, subject.color, subject.difficulty, examDateStr))
                subjectDao.update(subject.copy(remoteId = res._id, isSynced = true))
            }
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun deleteSubject(subject: SubjectEntity) {
        subjectDao.delete(subject)
        val remoteId = subject.remoteId ?: return
        try {
            apiService.deleteSubject(remoteId)
        } catch (_: Exception) {
            pendingSyncEnqueuer?.enqueueRaw(SyncOpType.DELETE_SUBJECT, resourceId = remoteId)
        }
    }

    suspend fun addTask(
        title: String,
        subjectId: String? = null,
        priority: String = "med",
        estimatedMin: Int = 30,
        dueAt: Long? = null
    ) {
        val dueAtStr = dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
        val localId = taskDao.insert(
            TaskEntity(
                subjectId = subjectId,
                title = title,
                dueAt = dueAt,
                priority = priority,
                estimatedMin = estimatedMin,
                status = "todo",
                completedAt = null,
                isSynced = false
            )
        )
        try {
            val res = apiService.createTask(TaskRequest(subjectId = subjectId, title = title, dueAt = dueAtStr, priority = priority, estimatedMin = estimatedMin, status = "todo"))
            val updated = TaskEntity(
                localId = localId,
                remoteId = res._id,
                subjectId = subjectId,
                title = res.title,
                dueAt = res.dueAt ?: dueAt,
                priority = res.priority,
                estimatedMin = res.estimatedMin,
                status = res.status,
                completedAt = null,
                isSynced = true
            )
            taskDao.insert(updated)
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun updateTask(task: TaskEntity) {
        taskDao.update(task.copy(isSynced = false))
        try {
            val dueAtStr = task.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
            if (task.remoteId != null) {
                apiService.updateTask(task.remoteId, TaskRequest(subjectId = task.subjectId, title = task.title, dueAt = dueAtStr, priority = task.priority, estimatedMin = task.estimatedMin, status = task.status))
                taskDao.update(task.copy(isSynced = true))
            } else {
                val res = apiService.createTask(TaskRequest(subjectId = task.subjectId, title = task.title, dueAt = dueAtStr, priority = task.priority, estimatedMin = task.estimatedMin, status = task.status))
                taskDao.insert(task.copy(localId = task.localId, remoteId = res._id, isSynced = true))
            }
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun deleteTask(task: TaskEntity): Boolean {
        taskDao.delete(task)
        val remoteId = task.remoteId ?: return false
        try {
            val res = apiService.deleteTask(remoteId)
            if (!res.isSuccessful && res.code() != 404) {
                pendingSyncEnqueuer?.enqueueRaw(SyncOpType.DELETE_TASK, resourceId = remoteId)
                return false
            }
            return true
        } catch (_: Exception) {
            pendingSyncEnqueuer?.enqueueRaw(SyncOpType.DELETE_TASK, resourceId = remoteId)
            return false
        }
    }

    suspend fun restoreTask(task: TaskEntity, remoteWasDeleted: Boolean) {
        task.remoteId?.let { pendingSyncOpDao?.deleteByTypeAndResource(SyncOpType.DELETE_TASK, it) }
        val restored = if (remoteWasDeleted) {
            task.copy(remoteId = null, isSynced = false)
        } else {
            task
        }
        taskDao.insert(restored)
        if (!remoteWasDeleted) {
            if (!restored.isSynced) pendingSyncEnqueuer?.scheduleBackgroundSync()
            return
        }

        try {
            val dueAtStr = task.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
            val res = apiService.createTask(
                TaskRequest(
                    subjectId = task.subjectId,
                    title = task.title,
                    dueAt = dueAtStr,
                    priority = task.priority,
                    estimatedMin = task.estimatedMin,
                    status = task.status
                )
            )
            taskDao.update(restored.copy(remoteId = res._id, isSynced = true))
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun addSession(session: StudySessionEntity): StudySessionEntity {
        val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
        val prepared = session.copy(
            status = if (session.done) StudySessionStatus.COMPLETED else StudySessionStatus.SCHEDULED,
            timezone = session.timezone.ifBlank { ZoneId.systemDefault().id },
            scheduledStartAt = startMs,
            scheduledEndAt = endMs,
            potentialXp = computePotentialXp(session.durationMin, 0),
            isSynced = false
        )
        val localId = studySessionDao.insert(prepared)
        val savedLocal = prepared.copy(localId = localId)
        studyReminderScheduler?.scheduleForSession(savedLocal)

        return try {
            val res = apiService.createSession(
                SessionRequest(
                    subjectId = savedLocal.subjectId,
                    taskId = savedLocal.taskId,
                    date = savedLocal.date,
                    startMin = savedLocal.startMin,
                    durationMin = savedLocal.durationMin,
                    goal = savedLocal.goal,
                    done = savedLocal.done,
                    title = savedLocal.title,
                    priority = savedLocal.priority
                )
            )
            val synced = dtoToEntity(res, localId = localId, fallbackSource = savedLocal.source)
            studySessionDao.insert(synced)
            studyReminderScheduler?.scheduleForSession(synced)
            synced
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
            savedLocal
        }
    }

    suspend fun updateSession(session: StudySessionEntity) {
        if (session.status == StudySessionStatus.COMPLETED && !session.done) return
        val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
        val localUpdated = session.copy(
            scheduledStartAt = startMs,
            scheduledEndAt = endMs,
            isSynced = false
        )
        studySessionDao.update(localUpdated)
        studyReminderScheduler?.scheduleForSession(localUpdated)
        try {
            if (localUpdated.remoteId != null) {
                val res = apiService.updateSession(
                    localUpdated.remoteId,
                    SessionRequest(
                        subjectId = localUpdated.subjectId,
                        taskId = localUpdated.taskId,
                        date = localUpdated.date,
                        startMin = localUpdated.startMin,
                        durationMin = localUpdated.durationMin,
                        goal = localUpdated.goal,
                        done = localUpdated.done,
                        title = localUpdated.title,
                        priority = localUpdated.priority
                    )
                )
                val synced = dtoToEntity(res, localId = localUpdated.localId, fallbackSource = localUpdated.source)
                studySessionDao.update(synced)
                studyReminderScheduler?.scheduleForSession(synced)
            } else {
                val res = apiService.createSession(
                    SessionRequest(
                        subjectId = localUpdated.subjectId,
                        taskId = localUpdated.taskId,
                        date = localUpdated.date,
                        startMin = localUpdated.startMin,
                        durationMin = localUpdated.durationMin,
                        goal = localUpdated.goal,
                        done = localUpdated.done,
                        title = localUpdated.title,
                        priority = localUpdated.priority
                    )
                )
                val synced = dtoToEntity(res, localId = localUpdated.localId, fallbackSource = localUpdated.source)
                studySessionDao.update(synced)
                studyReminderScheduler?.scheduleForSession(synced)
            }
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun deleteSession(session: StudySessionEntity) {
        studyReminderScheduler?.cancelForSession(session)
        studySessionDao.delete(session)
        val remoteId = session.remoteId ?: return
        try {
            apiService.deleteSession(remoteId)
        } catch (_: Exception) {
            pendingSyncEnqueuer?.enqueueRaw(SyncOpType.DELETE_STUDY_SESSION, resourceId = remoteId)
        }
    }

    suspend fun startStudySession(
        session: StudySessionEntity,
        focusSessionId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): StudySessionEntity {
        if (session.status in setOf(StudySessionStatus.COMPLETED, StudySessionStatus.MISSED, StudySessionStatus.CANCELLED)) {
            return session
        }
        if (session.status == StudySessionStatus.IN_PROGRESS) {
            val linked = if (!focusSessionId.isNullOrBlank() && session.focusSessionId != focusSessionId) {
                session.copy(focusSessionId = focusSessionId, isSynced = false).also { studySessionDao.update(it) }
            } else {
                session
            }
            return linked
        }

        val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
        val lateMin = ((nowMs - startMs) / 60_000L).toInt().coerceAtLeast(0)
        val potential = computePotentialXp(session.durationMin, lateMin)
        val inProgress = session.copy(
            status = StudySessionStatus.IN_PROGRESS,
            done = false,
            scheduledStartAt = startMs,
            scheduledEndAt = endMs,
            actualStartedAt = nowMs,
            lateStartMinutes = lateMin,
            potentialXp = potential,
            focusSessionId = focusSessionId ?: session.focusSessionId,
            isSynced = false
        )
        studySessionDao.update(inProgress)
        studyReminderScheduler?.scheduleForSession(inProgress, nowMs)

        if (lateMin > 0) {
            val subjectName = resolveSubjectName(inProgress.subjectId)
            studyNotificationHelper?.showLateStartNotification(
                sessionKey = StudyReminderScheduler.sessionKeyFor(inProgress),
                subjectName = subjectName,
                lateMinutes = lateMin,
                potentialXp = potential
            )
        }

        val remoteId = inProgress.remoteId
        if (!remoteId.isNullOrBlank()) {
            return try {
                val res = apiService.startStudySession(remoteId, StartStudySessionRequest(focusSessionId))
                val synced = dtoToEntity(res.session, localId = inProgress.localId, fallbackSource = inProgress.source)
                studySessionDao.update(synced)
                studyReminderScheduler?.scheduleForSession(synced)
                synced
            } catch (_: Exception) {
                pendingSyncEnqueuer?.enqueue(
                    SyncOpType.START_STUDY_SESSION,
                    resourceId = remoteId,
                    payload = StudySessionActionSyncPayload(remoteId = remoteId, localId = inProgress.localId, focusSessionId = focusSessionId)
                )
                inProgress
            }
        } else {
            pendingSyncEnqueuer?.enqueue(
                SyncOpType.START_STUDY_SESSION,
                resourceId = inProgress.localId.toString(),
                payload = StudySessionActionSyncPayload(localId = inProgress.localId, focusSessionId = focusSessionId)
            )
            return inProgress
        }
    }

    suspend fun completeStudySession(
        session: StudySessionEntity,
        focusSessionId: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): StudySessionEntity {
        if (session.status == StudySessionStatus.COMPLETED || session.done) {
            studyReminderScheduler?.cancelForSession(session)
            return session
        }
        if (session.status in setOf(StudySessionStatus.MISSED, StudySessionStatus.CANCELLED)) {
            return session
        }

        val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
        val lateMin = if (session.actualStartedAt != null) session.lateStartMinutes else 0
        val xpEarned = computePotentialXp(session.durationMin, lateMin)

        val completed = session.copy(
            status = StudySessionStatus.COMPLETED,
            done = true,
            scheduledStartAt = startMs,
            scheduledEndAt = endMs,
            actualStartedAt = session.actualStartedAt ?: startMs.coerceAtMost(nowMs),
            completedAt = nowMs,
            lateStartMinutes = lateMin,
            xpEarned = xpEarned,
            xpAwarded = true,
            potentialXp = xpEarned,
            requiresAttention = false,
            focusSessionId = focusSessionId ?: session.focusSessionId,
            isSynced = false
        )
        studySessionDao.update(completed)
        studyReminderScheduler?.cancelForSession(completed)

        // Update linked task status locally when no other incomplete sessions remain for it
        completed.taskId?.let { linkedTaskId ->
            val allSessions = studySessionDao.getAllSessionsOnce()
            val hasRemaining = allSessions.any {
                it.localId != completed.localId &&
                    it.taskId == linkedTaskId &&
                    it.status in setOf(StudySessionStatus.SCHEDULED, StudySessionStatus.IN_PROGRESS)
            }
            if (!hasRemaining) {
                taskDao.getTaskByRemoteId(linkedTaskId)?.let { linkedTask ->
                    if (linkedTask.status != "done") {
                        taskDao.update(linkedTask.copy(status = "done", completedAt = nowMs))
                    }
                }
            }
        }

        val remoteId = completed.remoteId
        if (!remoteId.isNullOrBlank()) {
            return try {
                val res = apiService.completeStudySession(remoteId, CompleteStudySessionRequest(focusSessionId))
                val synced = dtoToEntity(res.session, localId = completed.localId, fallbackSource = completed.source)
                studySessionDao.update(synced)
                if (res.xpAwarded && !res.duplicate) {
                    notifyAuthoritativeCompletion(res.session, res.xpEarned, nowMs)
                }
                synced
            } catch (_: Exception) {
                pendingSyncEnqueuer?.enqueue(
                    SyncOpType.COMPLETE_STUDY_SESSION,
                    resourceId = remoteId,
                    payload = StudySessionActionSyncPayload(remoteId = remoteId, localId = completed.localId, focusSessionId = focusSessionId)
                )
                completed
            }
        } else {
            pendingSyncEnqueuer?.enqueue(
                SyncOpType.COMPLETE_STUDY_SESSION,
                resourceId = completed.localId.toString(),
                payload = StudySessionActionSyncPayload(localId = completed.localId, focusSessionId = focusSessionId)
            )
            return completed
        }
    }

    suspend fun notifyAuthoritativeCompletion(
        dto: StudySessionDto,
        xpEarned: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val subjectName = resolveSubjectName(dto.subjectId ?: "")
        val key = dto._id.takeIf { it.isNotBlank() } ?: "session_${dto.date}_${dto.startMin ?: 0}"
        if (studyNotificationTracker?.markEventIfNotSent(key, "COMPLETED", nowMs / 60_000L) != false) {
            studyNotificationHelper?.showCompletedNotification(
                sessionKey = key,
                subjectName = subjectName,
                xpEarned = xpEarned
            )
        }
        checkAndNotifyLevelProgression()
    }

    suspend fun checkAndNotifyLevelProgression() {
        runCatching {
            val profile = apiService.getGamificationProfile()
            offlineCacheManager?.put("gamification_profile", profile)
            val previousLevel = userPreferencesManager.lastStoredLevelFlow.first()
            val permanentlyUnlocked = userPreferencesManager.unlockedFeaturesFlow.first()
            val earnedIds = LevelUnlockCatalog.unlockedForLevel(profile.level, permanentlyUnlocked)
            if (earnedIds != permanentlyUnlocked) {
                userPreferencesManager.addUnlockedFeatures(earnedIds)
            }
            if (profile.level > previousLevel) {
                val newUnlocks = LevelUnlockCatalog.newlyUnlockedBetween(previousLevel, profile.level, permanentlyUnlocked)
                val highlight = newUnlocks.firstOrNull()
                if (studyNotificationTracker?.markEventIfNotSent("level", "LEVEL_UP_${profile.level}", profile.level.toLong()) != false) {
                    studyNotificationHelper?.showLevelUpNotification(
                        newLevel = profile.level,
                        totalXp = profile.totalXp,
                        unlockedFeatureTitle = highlight?.title,
                        unlockedFeatureDescription = highlight?.description
                    )
                }
                userPreferencesManager.updateLastStoredLevel(profile.level)
            }
        }
    }

    suspend fun getUpcomingLeadMinutes(): Int =
        withTimeoutOrNull(250) { userPreferencesManager.notificationPreferencesFlow.first().upcomingReminderMinutes } ?: 10

    suspend fun getPreferredExtensionMinutes(): Int =
        withTimeoutOrNull(250) { userPreferencesManager.notificationPreferencesFlow.first().defaultExtensionMinutes } ?: 20

    suspend fun isSmartContinuityUnlockedAndEnabled(): Boolean {
        val prefs = withTimeoutOrNull(250) { userPreferencesManager.notificationPreferencesFlow.first() }
        if (prefs?.smartFocusContinuityEnabled == false) return false
        val level = withTimeoutOrNull(250) { userPreferencesManager.lastStoredLevelFlow.first() } ?: 1
        val permanent = withTimeoutOrNull(250) { userPreferencesManager.unlockedFeaturesFlow.first() } ?: emptySet()
        return LevelUnlockCatalog.isUnlocked(LevelUnlockCatalog.FEATURE_SMART_FOCUS_CONTINUITY, level, permanent)
    }

    suspend fun extendStudySession(
        session: StudySessionEntity,
        extensionMin: Int,
        autoAdjustUpcoming: Boolean? = null,
        clientEventId: String = java.util.UUID.randomUUID().toString()
    ): ScheduleShiftResult {
        val prefs = withTimeoutOrNull(250) { userPreferencesManager.notificationPreferencesFlow.first() }
        val shouldShift = autoAdjustUpcoming ?: (prefs?.autoAdjustScheduleEnabled ?: true)
        val sameDay = studySessionDao.getSessionsForDate(session.date).first()
        val shiftPlan = SmartFocusContinuityEngine.computeScheduleShiftPlan(
            extendedSession = session,
            extensionMin = extensionMin,
            sameDaySessions = sameDay
        )

        val effectiveShifted = if (shouldShift) shiftPlan.shiftedSessions else emptyList()
        studySessionDao.update(shiftPlan.extendedSession)
        studyReminderScheduler?.scheduleForSession(shiftPlan.extendedSession)

        for (shifted in effectiveShifted) {
            val key = StudyReminderScheduler.sessionKeyFor(shifted)
            studyReminderScheduler?.cancelForKey(key)
            studyNotificationTracker?.clearForSession(key)
            studySessionDao.update(shifted)
            studyReminderScheduler?.scheduleForSession(shifted)
        }

        if (shouldShift && shiftPlan.conflicts.isNotEmpty()) {
            shiftPlan.conflicts.forEach { conflict ->
                val cKey = StudyReminderScheduler.sessionKeyFor(conflict.session)
                val cSubj = resolveSubjectName(conflict.session.subjectId)
                studyNotificationHelper?.showScheduleConflictNotification(
                    sessionKey = cKey,
                    subjectName = cSubj,
                    summary = "${conflict.session.title ?: cSubj}: ${conflict.reason}"
                )
            }
        }

        val remoteId = session.remoteId
        if (!remoteId.isNullOrBlank()) {
            try {
                val res = apiService.extendStudySession(
                    remoteId,
                    ExtendStudySessionRequest(
                        extensionMin = extensionMin,
                        autoAdjustUpcoming = shouldShift,
                        clientEventId = clientEventId
                    )
                )
                val syncedExtended = dtoToEntity(res.session, localId = shiftPlan.extendedSession.localId, fallbackSource = session.source)
                studySessionDao.update(syncedExtended)
                studyReminderScheduler?.scheduleForSession(syncedExtended)
                for (shiftedDto in res.shiftedSessions) {
                    val localMatch = studySessionDao.getSessionByRemoteId(shiftedDto._id)
                    val syncedShift = dtoToEntity(shiftedDto, localId = localMatch?.localId ?: 0L, fallbackSource = localMatch?.source ?: "manual")
                    studySessionDao.update(syncedShift)
                    studyReminderScheduler?.scheduleForSession(syncedShift)
                }
            } catch (_: Exception) {
                pendingSyncEnqueuer?.enqueue(
                    SyncOpType.EXTEND_STUDY_SESSION,
                    resourceId = remoteId,
                    payload = ExtendStudySessionSyncPayload(
                        remoteId = remoteId,
                        localId = shiftPlan.extendedSession.localId,
                        extensionMin = extensionMin,
                        autoAdjustUpcoming = shouldShift,
                        clientEventId = clientEventId
                    )
                )
            }
        } else {
            pendingSyncEnqueuer?.enqueue(
                SyncOpType.EXTEND_STUDY_SESSION,
                resourceId = shiftPlan.extendedSession.localId.toString(),
                payload = ExtendStudySessionSyncPayload(
                    localId = shiftPlan.extendedSession.localId,
                    extensionMin = extensionMin,
                    autoAdjustUpcoming = shouldShift,
                    clientEventId = clientEventId
                )
            )
        }

        return shiftPlan.copy(shiftedSessions = effectiveShifted)
    }

    suspend fun missStudySession(
        session: StudySessionEntity,
        nowMs: Long = System.currentTimeMillis()
    ): StudySessionEntity {
        if (session.status in setOf(StudySessionStatus.COMPLETED, StudySessionStatus.CANCELLED) || session.done) {
            return session
        }
        val missed = session.copy(
            status = StudySessionStatus.MISSED,
            done = false,
            missedAt = nowMs,
            xpEarned = 0,
            xpAwarded = false,
            potentialXp = 0,
            requiresAttention = false,
            isSynced = false
        )
        studySessionDao.update(missed)
        studyReminderScheduler?.cancelForSession(missed)

        val remoteId = missed.remoteId
        if (!remoteId.isNullOrBlank()) {
            return try {
                val res = apiService.missStudySession(remoteId)
                val synced = dtoToEntity(res.session, localId = missed.localId, fallbackSource = missed.source)
                studySessionDao.update(synced)
                synced
            } catch (_: Exception) {
                pendingSyncEnqueuer?.enqueue(
                    SyncOpType.MISS_STUDY_SESSION,
                    resourceId = remoteId,
                    payload = StudySessionActionSyncPayload(remoteId = remoteId, localId = missed.localId)
                )
                missed
            }
        } else {
            pendingSyncEnqueuer?.enqueue(
                SyncOpType.MISS_STUDY_SESSION,
                resourceId = missed.localId.toString(),
                payload = StudySessionActionSyncPayload(localId = missed.localId)
            )
            return missed
        }
    }

    suspend fun rescheduleStudySession(
        session: StudySessionEntity,
        newDate: String,
        newStartMin: Int,
        newDurationMin: Int? = null
    ): StudySessionEntity {
        if (session.status in setOf(StudySessionStatus.COMPLETED, StudySessionStatus.CANCELLED) || session.done) {
            return session
        }
        val key = StudyReminderScheduler.sessionKeyFor(session)
        studyReminderScheduler?.cancelForKey(key)
        studyNotificationTracker?.clearForSession(key)

        val nextDuration = newDurationMin ?: session.durationMin
        val tz = session.timezone.ifBlank { ZoneId.systemDefault().id }
        val zone = runCatching { ZoneId.of(tz) }.getOrDefault(ZoneId.systemDefault())
        val parsedDate = LocalDate.parse(newDate.take(10))
        val newStartMs = ZonedDateTime.of(
            parsedDate,
            LocalTime.of((newStartMin / 60).coerceIn(0, 23), (newStartMin % 60).coerceIn(0, 59)),
            zone
        ).toInstant().toEpochMilli()
        val newEndMs = newStartMs + nextDuration * 60_000L

        val updated = session.copy(
            originalDate = session.originalDate ?: session.date,
            originalStartMin = session.originalStartMin ?: session.startMin,
            originalDurationMin = session.originalDurationMin ?: session.durationMin,
            date = newDate.take(10),
            startMin = newStartMin,
            durationMin = nextDuration,
            status = StudySessionStatus.SCHEDULED,
            done = false,
            timezone = tz,
            scheduledStartAt = newStartMs,
            scheduledEndAt = newEndMs,
            actualStartedAt = null,
            missedAt = null,
            lateStartMinutes = 0,
            xpEarned = 0,
            xpAwarded = false,
            potentialXp = computePotentialXp(nextDuration, 0),
            requiresAttention = false,
            adjustmentReason = "MANUAL_RESCHEDULE",
            rescheduledCount = session.rescheduledCount + 1,
            isSynced = false
        )
        studySessionDao.update(updated)
        studyReminderScheduler?.scheduleForSession(updated)

        val remoteId = updated.remoteId
        if (!remoteId.isNullOrBlank()) {
            return try {
                val res = apiService.rescheduleStudySession(
                    remoteId,
                    RescheduleStudySessionRequest(newDate.take(10), newStartMin, nextDuration)
                )
                val synced = dtoToEntity(res.session, localId = updated.localId, fallbackSource = updated.source)
                studySessionDao.update(synced)
                studyReminderScheduler?.scheduleForSession(synced)
                synced
            } catch (_: Exception) {
                pendingSyncEnqueuer?.enqueue(
                    SyncOpType.RESCHEDULE_STUDY_SESSION,
                    resourceId = remoteId,
                    payload = RescheduleStudySessionSyncPayload(
                        remoteId = remoteId,
                        localId = updated.localId,
                        date = newDate.take(10),
                        startMin = newStartMin,
                        durationMin = nextDuration
                    )
                )
                updated
            }
        } else {
            pendingSyncEnqueuer?.enqueue(
                SyncOpType.RESCHEDULE_STUDY_SESSION,
                resourceId = updated.localId.toString(),
                payload = RescheduleStudySessionSyncPayload(
                    localId = updated.localId,
                    date = newDate.take(10),
                    startMin = newStartMin,
                    durationMin = nextDuration
                )
            )
            return updated
        }
    }

    suspend fun reconcileLocalSessionsAndReschedule(nowMs: Long = System.currentTimeMillis()) {
        val all = studySessionDao.getAllSessionsOnce()
        val graceMs = StudyReminderConfig.MISS_GRACE_MINUTES * 60_000L
        val updatedList = all.map { session ->
            if (session.done || session.status in setOf(
                    StudySessionStatus.COMPLETED,
                    StudySessionStatus.MISSED,
                    StudySessionStatus.CANCELLED
                )
            ) {
                session
            } else {
                val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
                when {
                    nowMs >= endMs + graceMs -> {
                        val missed = session.copy(
                            status = StudySessionStatus.MISSED,
                            missedAt = nowMs,
                            requiresAttention = false,
                            xpEarned = 0,
                            xpAwarded = false,
                            potentialXp = 0
                        )
                        studySessionDao.update(missed)
                        missed
                    }
                    nowMs >= endMs && !session.requiresAttention -> {
                        val attn = session.copy(
                            scheduledStartAt = startMs,
                            scheduledEndAt = endMs,
                            requiresAttention = true
                        )
                        studySessionDao.update(attn)
                        attn
                    }
                    else -> session
                }
            }
        }
        studyReminderScheduler?.rescheduleAll(updatedList, nowMs)
    }

    suspend fun getAccountabilitySummary(date: String? = null): AccountabilitySummaryDto {
        val targetDate = date ?: LocalDate.now().toString()
        val cacheKey = "accountability_summary_$targetDate"
        return offlineCacheManager?.fetchWithCache(cacheKey) {
            apiService.getAccountabilitySummary(targetDate)
        } ?: apiService.getAccountabilitySummary(targetDate)
    }

    suspend fun getSessionByKey(localId: Long, remoteId: String?): StudySessionEntity? {
        if (!remoteId.isNullOrBlank()) {
            studySessionDao.getSessionByRemoteId(remoteId)?.let { return it }
        }
        if (localId > 0L) {
            return studySessionDao.getSessionByLocalId(localId)
        }
        return null
    }

    suspend fun resolveSubjectName(subjectId: String): String {
        val byRemote = subjectDao.getSubjectByRemoteId(subjectId)
        if (byRemote != null) return byRemote.name
        return "Study"
    }

    /**
     * Pushes unsynced subjects and tasks so local-only entries can participate in AI planning.
     */
    suspend fun syncUnsyncedPlannerInputs() {
        val unsyncedSubjects = subjectDao.getUnsyncedSubjects()
        for (sub in unsyncedSubjects) {
            val examDateStr = sub.examDate?.let { Instant.ofEpochMilli(it).toString() }
            if (sub.remoteId != null) {
                apiService.updateSubject(sub.remoteId, SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                subjectDao.update(sub.copy(isSynced = true))
            } else {
                val res = apiService.createSubject(SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                subjectDao.insert(sub.copy(localId = sub.localId, remoteId = res._id, isSynced = true))
            }
        }
        val unsyncedTasks = taskDao.getUnsyncedTasks()
        for (t in unsyncedTasks) {
            val dueAtStr = t.dueAt?.let { Instant.ofEpochMilli(it).toString() }
            val resolvedSubjectId = t.subjectId?.let { raw ->
                subjectDao.getSubjectByRemoteId(raw)?.remoteId ?: raw.toLongOrNull()?.let { lid ->
                    subjectDao.getUnsyncedSubjects().find { it.localId == lid }?.remoteId
                } ?: raw
            }
            if (t.remoteId != null) {
                apiService.updateTask(t.remoteId, TaskRequest(subjectId = resolvedSubjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                taskDao.update(t.copy(subjectId = resolvedSubjectId, isSynced = true))
            } else {
                val res = apiService.createTask(TaskRequest(subjectId = resolvedSubjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                taskDao.insert(t.copy(localId = t.localId, remoteId = res._id, subjectId = resolvedSubjectId, isSynced = true))
            }
        }
    }

    suspend fun generateAiPreview(
        horizonDays: Int,
        availability: List<AvailabilityDto>,
        startDate: LocalDate = LocalDate.now()
    ): List<SessionRequest> {
        val draft = generateAiPlanDraft(
            GenerateScheduleRequest(
                horizonDays = horizonDays,
                availability = availability,
                startDate = startDate.toString()
            )
        )
        return draft.proposedSessions
    }

    suspend fun generateAiPlanDraft(request: GenerateScheduleRequest): StudyPlanDto {
        val res = apiService.generateSchedule(request)
        val startDate = request.startDate?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: LocalDate.now()
        val rawSessions = res.plan?.proposedSessions ?: res.preview
        val normalized = SchedulePreviewValidator.normalizeAndValidate(
            sessions = rawSessions,
            startDate = startDate,
            horizonDays = request.horizonDays,
            availability = request.availability
        )
        return res.plan?.copy(proposedSessions = normalized) ?: StudyPlanDto(
            _id = "",
            title = "AI Study Plan",
            summary = "${normalized.size} sessions proposed",
            status = "DRAFT",
            proposedSessions = normalized
        )
    }

    suspend fun getStudyPlans(): List<StudyPlanDto> =
        offlineCacheManager?.fetchWithCache("study_plans") { apiService.getStudyPlans().plans }
            ?: apiService.getStudyPlans().plans

    suspend fun updateDraftPlan(
        planId: String,
        title: String? = null,
        summary: String? = null,
        sessions: List<SessionRequest>
    ): StudyPlanDto {
        return apiService.updateDraftPlan(
            planId,
            UpdateDraftPlanRequest(title = title, summary = summary, proposedSessions = sessions)
        ).plan
    }

    suspend fun acceptStudyPlan(planId: String, sessions: List<SessionRequest>): AcceptPlanResponse {
        return try {
            val res = apiService.acceptStudyPlan(planId, AcceptScheduleRequest(sessions))
            insertAcceptedSessionsLocally(res.sessions)
            res
        } catch (err: Exception) {
            if (pendingSyncEnqueuer != null) {
                insertPendingRequestsLocally(sessions)
                pendingSyncEnqueuer.enqueue(
                    SyncOpType.ACCEPT_STUDY_PLAN,
                    resourceId = planId,
                    payload = AcceptPlanSyncPayload(planId = planId, sessions = sessions)
                )
                AcceptPlanResponse(
                    plan = StudyPlanDto(_id = planId, title = "AI Study Plan", status = "ACCEPTED", proposedSessions = sessions),
                    sessions = emptyList()
                )
            } else {
                throw err
            }
        }
    }

    suspend fun rejectStudyPlan(planId: String): StudyPlanDto {
        return apiService.rejectStudyPlan(planId).plan
    }

    suspend fun acceptAiPreview(sessions: List<SessionRequest>) {
        try {
            val res = apiService.acceptSchedule(AcceptScheduleRequest(sessions))
            insertAcceptedSessionsLocally(res.sessions)
        } catch (err: Exception) {
            if (pendingSyncEnqueuer != null) {
                insertPendingRequestsLocally(sessions)
                pendingSyncEnqueuer.enqueue(
                    SyncOpType.ACCEPT_AI_SCHEDULE,
                    payload = AcceptPlanSyncPayload(sessions = sessions)
                )
            } else {
                throw err
            }
        }
    }

    private suspend fun insertPendingRequestsLocally(sessions: List<SessionRequest>) {
        sessions.forEach { req ->
            studySessionDao.insert(
                StudySessionEntity(
                    remoteId = null,
                    subjectId = req.subjectId,
                    taskId = req.taskId,
                    date = req.date,
                    startMin = req.startMin,
                    durationMin = req.durationMin,
                    goal = req.goal,
                    source = "ai",
                    done = req.done ?: false,
                    isSynced = false
                )
            )
        }
    }

    private suspend fun insertAcceptedSessionsLocally(sessions: List<StudySessionDto>) {
        sessions.forEach { dto ->
            val existing = studySessionDao.getSessionByRemoteId(dto._id)
            val entity = dtoToEntity(dto, localId = existing?.localId ?: 0L, fallbackSource = "ai")
            val rowId = studySessionDao.insert(entity)
            studyReminderScheduler?.scheduleForSession(entity.copy(localId = if (entity.localId > 0) entity.localId else rowId))
        }
    }

    suspend fun generateQuiz(subjectId: String, subjectName: String, topic: String, difficulty: Int, count: Int): QuizDto {
        val quiz = apiService.generateQuiz(GenerateQuizRequest(subjectId, subjectName, topic, difficulty, count))
        offlineCacheManager?.put("quiz_${quiz._id}", quiz)
        return quiz
    }

    suspend fun getQuizzes(subjectId: String? = null): List<QuizDto> {
        val key = "quizzes_${subjectId ?: "all"}"
        val quizzes = offlineCacheManager?.fetchWithCache(key) { apiService.getQuizzes(subjectId) }
            ?: apiService.getQuizzes(subjectId)
        quizzes.forEach { offlineCacheManager?.put("quiz_${it._id}", it) }
        return quizzes
    }

    suspend fun getQuiz(id: String): QuizDto {
        return offlineCacheManager?.fetchWithCache("quiz_$id") { apiService.getQuiz(id) }
            ?: apiService.getQuiz(id)
    }

    suspend fun submitQuizAttempt(quizId: String, answers: List<Int>, durationSec: Int): QuizAttemptResultDto {
        return try {
            apiService.submitQuizAttempt(quizId, SubmitAttemptRequest(answers, durationSec))
        } catch (err: Exception) {
            if (pendingSyncEnqueuer != null) {
                pendingSyncEnqueuer.enqueue(
                    SyncOpType.SUBMIT_QUIZ_ATTEMPT,
                    resourceId = quizId,
                    payload = SubmitQuizAttemptSyncPayload(quizId, answers, durationSec)
                )
                QuizAttemptResultDto(
                    score = 0,
                    correctCount = 0,
                    total = answers.size,
                    attemptId = "offline_pending"
                )
            } else {
                throw err
            }
        }
    }

    suspend fun getQuizResults(subjectId: String? = null): QuizResultResponse {
        val key = "quiz_results_${subjectId ?: "all"}"
        return offlineCacheManager?.fetchWithCache(key) { apiService.getQuizResults(subjectId) }
            ?: apiService.getQuizResults(subjectId)
    }

    suspend fun syncWithServer() {
        suspend fun <T> runItemSync(label: String, block: suspend () -> T): T? {
            return try {
                block()
            } catch (e: retrofit2.HttpException) {
                val code = e.code()
                if (code == 401) throw e // Stop on 401
                if (code == 400 || code == 409) {
                    android.util.Log.e("StudyRepository", "Sync failed for $label: HTTP $code")
                } else {
                    android.util.Log.e("StudyRepository", "Sync failed for $label: HTTP $code", e)
                }
                null
            } catch (e: Exception) {
                android.util.Log.e("StudyRepository", "Sync failed for $label", e)
                null
            }
        }

        var anyPullFailed = false

        val unsyncedSubjects = subjectDao.getUnsyncedSubjects()
        for (sub in unsyncedSubjects) {
            runItemSync("subject_${sub.localId}") {
                val examDateStr = sub.examDate?.let { java.time.Instant.ofEpochMilli(it).toString() }
                if (sub.remoteId != null) {
                    apiService.updateSubject(sub.remoteId, SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                    subjectDao.update(sub.copy(isSynced = true))
                } else {
                    val res = apiService.createSubject(SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                    subjectDao.insert(sub.copy(localId = sub.localId, remoteId = res._id, isSynced = true))
                }
            }
        }

        val pulledSubjects = runItemSync("pull_subjects") {
            val remoteSubjects = apiService.getSubjects().subjects
            for (r in remoteSubjects) {
                val existing = subjectDao.getSubjectByRemoteId(r._id)
                val examMillis = r.examDate?.let { try { java.time.Instant.parse(it).toEpochMilli() } catch (_: Exception) { null } }
                if (existing == null || existing.isSynced) {
                    subjectDao.insert(
                        SubjectEntity(
                            localId = existing?.localId ?: 0L,
                            remoteId = r._id,
                            name = r.name,
                            color = r.color ?: "accent",
                            difficulty = r.difficulty ?: 3,
                            examDate = examMillis,
                            isSynced = true
                        )
                    )
                }
            }
            true
        }
        if (pulledSubjects == null) anyPullFailed = true

        val unsyncedTasks = taskDao.getUnsyncedTasks()
        for (t in unsyncedTasks) {
            runItemSync("task_${t.localId}") {
                val dueAtStr = t.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
                if (t.remoteId != null) {
                    apiService.updateTask(t.remoteId, TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                    taskDao.update(t.copy(isSynced = true))
                } else {
                    val res = apiService.createTask(TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                    taskDao.insert(t.copy(localId = t.localId, remoteId = res._id, isSynced = true))
                }
            }
        }

        val pulledTasks = runItemSync("pull_tasks") {
            val remoteTasks = apiService.getTasks().tasks
            for (rt in remoteTasks) {
                val existing = taskDao.getTaskByRemoteId(rt._id)
                if (existing == null || existing.isSynced) {
                    taskDao.insert(
                        TaskEntity(
                            localId = existing?.localId ?: 0L,
                            remoteId = rt._id,
                            subjectId = rt.subjectId,
                            title = rt.title,
                            dueAt = rt.dueAt,
                            priority = rt.priority,
                            estimatedMin = rt.estimatedMin,
                            status = rt.status,
                            completedAt = existing?.completedAt,
                            isSynced = true
                        )
                    )
                }
            }
            true
        }
        if (pulledTasks == null) anyPullFailed = true

        val unsyncedSessions = studySessionDao.getUnsyncedSessions()
        for (s in unsyncedSessions) {
            runItemSync("session_${s.localId}") {
                val req = SessionRequest(
                    subjectId = s.subjectId,
                    taskId = s.taskId,
                    date = s.date,
                    startMin = s.startMin,
                    durationMin = s.durationMin,
                    goal = s.goal,
                    done = s.done
                )
                if (s.remoteId != null) {
                    apiService.updateSession(s.remoteId, req)
                    studySessionDao.update(s.copy(isSynced = true))
                } else {
                    val res = apiService.createSession(req)
                    studySessionDao.insert(s.copy(localId = s.localId, remoteId = res._id, isSynced = true))
                }
            }
        }

        val pulledSessions = runItemSync("pull_sessions") {
            val remoteSessions = apiService.getSchedules().sessions
            val syncedSessions = mutableListOf<StudySessionEntity>()
            for (rs in remoteSessions) {
                val existing = studySessionDao.getSessionByRemoteId(rs._id)
                if (existing == null || existing.isSynced) {
                    val entity = dtoToEntity(
                        rs,
                        localId = existing?.localId ?: 0L,
                        fallbackSource = if (rs.planId != null) "ai" else (existing?.source ?: "manual")
                    )
                    val insertedId = studySessionDao.insert(entity)
                    syncedSessions += entity.copy(localId = if (entity.localId > 0) entity.localId else insertedId)
                }
            }
            studyReminderScheduler?.rescheduleAll(studySessionDao.getAllSessionsOnce())
            true
        }
        if (pulledSessions == null) anyPullFailed = true

        if (anyPullFailed) {
            throw RuntimeException("One or more pull operations failed")
        }
    }

    private fun dtoToEntity(
        dto: StudySessionDto,
        localId: Long = 0L,
        fallbackSource: String = "manual"
    ): StudySessionEntity {
        val status = dto.status ?: if (dto.done == true || dto.completed == true) StudySessionStatus.COMPLETED else StudySessionStatus.SCHEDULED
        val isDone = status == StudySessionStatus.COMPLETED || dto.done == true
        return StudySessionEntity(
            localId = localId,
            remoteId = dto._id,
            subjectId = dto.subjectId ?: "",
            taskId = dto.taskId,
            title = dto.title,
            date = dto.date,
            startMin = dto.startMin ?: 0,
            durationMin = dto.durationMin,
            goal = dto.goal,
            priority = dto.priority ?: "med",
            source = dto.source ?: if (dto.planId != null) "ai" else fallbackSource,
            done = isDone,
            status = status,
            timezone = dto.timezone ?: ZoneId.systemDefault().id,
            scheduledStartAt = parseIsoMillis(dto.scheduledStartAt),
            scheduledEndAt = parseIsoMillis(dto.scheduledEndAt),
            actualStartedAt = parseIsoMillis(dto.actualStartedAt),
            completedAt = parseIsoMillis(dto.completedAt),
            missedAt = parseIsoMillis(dto.missedAt),
            lateStartMinutes = dto.lateStartMinutes,
            xpEarned = dto.xpEarned,
            xpAwarded = dto.xpAwarded,
            potentialXp = dto.potentialXp,
            requiresAttention = dto.requiresAttention,
            rescheduledCount = dto.rescheduledCount,
            focusSessionId = dto.focusSessionId,
            originalDate = dto.originalDate,
            originalStartMin = dto.originalStartMin,
            originalDurationMin = dto.originalDurationMin,
            extensionMinutes = dto.extensionMinutes,
            extensionCount = dto.extensionCount,
            adjustmentReason = dto.adjustmentReason,
            isSynced = true
        )
    }

    private fun parseIsoMillis(raw: String?): Long? =
        raw?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

    companion object {
        fun computePotentialXp(
            durationMin: Int,
            lateStartMinutes: Int,
            baseXp: Int = 20,
            intervals: Int = 4
        ): Int {
            val safeDuration = durationMin.coerceAtLeast(1)
            val safeIntervals = intervals.coerceAtLeast(1)
            val quarter = safeDuration.toDouble() / safeIntervals.toDouble()
            val lateIntervals = floor(lateStartMinutes.coerceAtLeast(0).toDouble() / quarter)
                .toInt()
                .coerceIn(0, safeIntervals)
            return ((baseXp.toDouble() * (safeIntervals - lateIntervals)) / safeIntervals.toDouble()).roundToInt()
        }
    }
}
