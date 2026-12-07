package com.example.clamhustel.feature.study.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.clamhustel.feature.study.data.StudyRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface StudyReconcileWorkerEntryPoint {
    fun studyRepository(): StudyRepository
    fun notificationHelper(): StudyNotificationHelper
    fun notificationTracker(): StudyNotificationTracker
    fun reminderScheduler(): StudyReminderScheduler
}

class StudySessionReconcileWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext.applicationContext,
            StudyReconcileWorkerEntryPoint::class.java
        )
        val repository = entryPoint.studyRepository()
        val tracker = entryPoint.notificationTracker()
        val helper = entryPoint.notificationHelper()

        val typeName = inputData.getString(StudyReminderConfig.EXTRA_REMINDER_TYPE)
        if (typeName != null && typeName != StudyReminderType.RECONCILE_MISS.name) {
            val localId = inputData.getLong(StudyReminderConfig.EXTRA_SESSION_LOCAL_ID, 0L)
            val remoteId = inputData.getString(StudyReminderConfig.EXTRA_SESSION_REMOTE_ID)
            val session = repository.getSessionByKey(localId, remoteId)
            val type = runCatching { StudyReminderType.valueOf(typeName) }.getOrNull()
            if (session != null && type != null && !session.done) {
                val (startMs, _) = StudyReminderScheduler.resolveStartEndMillis(session)
                val key = StudyReminderScheduler.sessionKeyFor(session)
                if (tracker.markIfNotSent(key, type, startMs)) {
                    val subjectName = repository.resolveSubjectName(session.subjectId)
                    val title = session.title?.takeIf { it.isNotBlank() } ?: session.goal ?: subjectName
                    when (type) {
                        StudyReminderType.REMINDER_10_MIN -> {
                            val leadMinutes = repository.getUpcomingLeadMinutes()
                            helper.showUpcomingNotification(
                                sessionKey = key,
                                subjectName = subjectName,
                                sessionTitle = title,
                                timeLabel = "${session.durationMin} min",
                                leadMinutes = leadMinutes,
                                durationMin = session.durationMin
                            )
                        }
                        StudyReminderType.REMINDER_START ->
                            helper.showStartTimeNotification(key, session.localId, session.remoteId, subjectName, session.durationMin, title)
                        StudyReminderType.REMINDER_END ->
                            helper.showEndCheckInNotification(key, session.localId, session.remoteId, subjectName, title)
                        StudyReminderType.RECONCILE_MISS -> Unit
                    }
                }
            }
        }

        runCatching { repository.reconcileLocalSessionsAndReschedule() }
        return Result.success()
    }
}
