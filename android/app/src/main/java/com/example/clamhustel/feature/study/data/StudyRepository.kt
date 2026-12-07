package com.example.clamhustel.feature.study.data

import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.*
import com.example.clamhustel.core.offline.AcceptPlanSyncPayload
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.PendingSyncEnqueuer
import com.example.clamhustel.core.offline.PendingSyncOpDao
import com.example.clamhustel.core.offline.SubmitQuizAttemptSyncPayload
import com.example.clamhustel.core.offline.SyncOpType
import com.example.clamhustel.feature.study.data.local.*
import com.example.clamhustel.feature.study.domain.SchedulePreviewValidator
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyRepository @Inject constructor(
    private val subjectDao: SubjectDao,
    private val taskDao: TaskDao,
    private val studySessionDao: StudySessionDao,
    private val apiService: MainApiService,
    private val userPreferencesManager: UserPreferencesManager,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null,
    private val pendingSyncOpDao: PendingSyncOpDao? = null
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

    suspend fun addSession(session: StudySessionEntity) {
        val localId = studySessionDao.insert(session.copy(isSynced = false))
        try {
            val res = apiService.createSession(
                SessionRequest(
                    subjectId = session.subjectId,
                    taskId = session.taskId,
                    date = session.date,
                    startMin = session.startMin,
                    durationMin = session.durationMin,
                    goal = session.goal,
                    done = session.done
                )
            )
            studySessionDao.insert(session.copy(localId = localId, remoteId = res._id, isSynced = true))
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun updateSession(session: StudySessionEntity) {
        studySessionDao.update(session.copy(isSynced = false))
        try {
            if (session.remoteId != null) {
                apiService.updateSession(
                    session.remoteId,
                    SessionRequest(
                        subjectId = session.subjectId,
                        taskId = session.taskId,
                        date = session.date,
                        startMin = session.startMin,
                        durationMin = session.durationMin,
                        goal = session.goal,
                        done = session.done
                    )
                )
                studySessionDao.update(session.copy(isSynced = true))
            } else {
                val res = apiService.createSession(
                    SessionRequest(
                        subjectId = session.subjectId,
                        taskId = session.taskId,
                        date = session.date,
                        startMin = session.startMin,
                        durationMin = session.durationMin,
                        goal = session.goal,
                        done = session.done
                    )
                )
                studySessionDao.update(session.copy(remoteId = res._id, isSynced = true))
            }
        } catch (_: Exception) {
            pendingSyncEnqueuer?.scheduleBackgroundSync()
        }
    }

    suspend fun deleteSession(session: StudySessionEntity) {
        studySessionDao.delete(session)
        val remoteId = session.remoteId ?: return
        try {
            apiService.deleteSession(remoteId)
        } catch (_: Exception) {
            pendingSyncEnqueuer?.enqueueRaw(SyncOpType.DELETE_STUDY_SESSION, resourceId = remoteId)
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
            studySessionDao.insert(
                StudySessionEntity(
                    localId = existing?.localId ?: 0L,
                    remoteId = dto._id,
                    subjectId = dto.subjectId ?: "",
                    taskId = dto.taskId,
                    date = dto.date,
                    startMin = dto.startMin ?: 0,
                    durationMin = dto.durationMin,
                    goal = dto.goal,
                    source = "ai",
                    done = dto.done ?: dto.completed ?: false,
                    isSynced = true
                )
            )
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
        val unsyncedSubjects = subjectDao.getUnsyncedSubjects()
        for (sub in unsyncedSubjects) {
            val examDateStr = sub.examDate?.let { java.time.Instant.ofEpochMilli(it).toString() }
            if (sub.remoteId != null) {
                apiService.updateSubject(sub.remoteId, SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                subjectDao.update(sub.copy(isSynced = true))
            } else {
                val res = apiService.createSubject(SubjectRequest(sub.name, sub.color, sub.difficulty, examDateStr))
                subjectDao.insert(sub.copy(localId = sub.localId, remoteId = res._id, isSynced = true))
            }
        }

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

        val unsyncedTasks = taskDao.getUnsyncedTasks()
        for (t in unsyncedTasks) {
            val dueAtStr = t.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString() }
            if (t.remoteId != null) {
                apiService.updateTask(t.remoteId, TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                taskDao.update(t.copy(isSynced = true))
            } else {
                val res = apiService.createTask(TaskRequest(subjectId = t.subjectId, title = t.title, dueAt = dueAtStr, priority = t.priority, estimatedMin = t.estimatedMin, status = t.status))
                taskDao.insert(t.copy(localId = t.localId, remoteId = res._id, isSynced = true))
            }
        }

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

        val unsyncedSessions = studySessionDao.getUnsyncedSessions()
        for (s in unsyncedSessions) {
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

        val remoteSessions = apiService.getSchedules().sessions
        for (rs in remoteSessions) {
            val existing = studySessionDao.getSessionByRemoteId(rs._id)
            if (existing == null || existing.isSynced) {
                studySessionDao.insert(
                    StudySessionEntity(
                        localId = existing?.localId ?: 0L,
                        remoteId = rs._id,
                        subjectId = rs.subjectId ?: "",
                        taskId = rs.taskId,
                        date = rs.date,
                        startMin = rs.startMin ?: 0,
                        durationMin = rs.durationMin,
                        goal = rs.goal,
                        source = if (rs.planId != null) "ai" else (existing?.source ?: "manual"),
                        done = rs.done ?: rs.completed ?: false,
                        isSynced = true
                    )
                )
            }
        }
    }
}
