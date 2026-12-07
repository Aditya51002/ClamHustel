package com.example.clamhustel.feature.study.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class StudyReminderReceiver : BroadcastReceiver() {

    @Inject
    lateinit var studyRepository: StudyRepository

    @Inject
    lateinit var notificationHelper: StudyNotificationHelper

    @Inject
    lateinit var notificationTracker: StudyNotificationTracker

    @Inject
    lateinit var reminderScheduler: StudyReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val localId = intent.getLongExtra(StudyReminderConfig.EXTRA_SESSION_LOCAL_ID, 0L)
                val remoteId = intent.getStringExtra(StudyReminderConfig.EXTRA_SESSION_REMOTE_ID)
                when (intent.action) {
                    StudyReminderConfig.ACTION_FIRE_REMINDER -> handleFireReminder(intent, localId, remoteId)
                    StudyReminderConfig.ACTION_START_SESSION -> {
                        val session = studyRepository.getSessionByKey(localId, remoteId) ?: return@launch
                        studyRepository.startStudySession(session)
                        notificationHelper.cancelRemindersForSession(StudyReminderScheduler.sessionKeyFor(session))
                    }
                    StudyReminderConfig.ACTION_CONTINUE_STUDYING -> {
                        val session = studyRepository.getSessionByKey(localId, remoteId) ?: return@launch
                        val extMin = studyRepository.getPreferredExtensionMinutes()
                        studyRepository.extendStudySession(session, extMin, autoAdjustUpcoming = true)
                        notificationHelper.cancelRemindersForSession(StudyReminderScheduler.sessionKeyFor(session))
                    }
                    StudyReminderConfig.ACTION_COMPLETE_SESSION -> {
                        val session = studyRepository.getSessionByKey(localId, remoteId) ?: return@launch
                        studyRepository.completeStudySession(session)
                    }
                    StudyReminderConfig.ACTION_MISS_SESSION -> {
                        val session = studyRepository.getSessionByKey(localId, remoteId) ?: return@launch
                        studyRepository.missStudySession(session)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleFireReminder(intent: Intent, localId: Long, remoteId: String?) {
        val typeName = intent.getStringExtra(StudyReminderConfig.EXTRA_REMINDER_TYPE) ?: return
        val type = runCatching { StudyReminderType.valueOf(typeName) }.getOrNull() ?: return
        val scheduledStartMs = intent.getLongExtra(StudyReminderConfig.EXTRA_SCHEDULED_START_MS, 0L)

        val session = studyRepository.getSessionByKey(localId, remoteId) ?: return
        if (session.done || session.status in setOf(
                StudySessionStatus.COMPLETED,
                StudySessionStatus.MISSED,
                StudySessionStatus.CANCELLED
            )
        ) {
            reminderScheduler.cancelForSession(session)
            return
        }

        val sessionKey = StudyReminderScheduler.sessionKeyFor(session)
        val (currentStartMs, _) = StudyReminderScheduler.resolveStartEndMillis(session)
        if (scheduledStartMs > 0L && kotlin.math.abs(currentStartMs - scheduledStartMs) > 60_000L) {
            return // Session was rescheduled; ignore stale alarm
        }

        if (type == StudyReminderType.RECONCILE_MISS) {
            studyRepository.reconcileLocalSessionsAndReschedule()
            return
        }

        if (!notificationTracker.markIfNotSent(sessionKey, type, currentStartMs)) {
            return
        }

        val subjectName = studyRepository.resolveSubjectName(session.subjectId)
        val sessionTitle = session.title?.takeIf { it.isNotBlank() }
            ?: session.goal?.takeIf { it.isNotBlank() }
            ?: subjectName

        when (type) {
            StudyReminderType.REMINDER_10_MIN -> {
                if (session.status != StudySessionStatus.SCHEDULED) return
                val leadMinutes = studyRepository.getUpcomingLeadMinutes()
                notificationHelper.showUpcomingNotification(
                    sessionKey = sessionKey,
                    subjectName = subjectName,
                    sessionTitle = sessionTitle,
                    timeLabel = formatRange(session.startMin, session.durationMin),
                    leadMinutes = leadMinutes,
                    durationMin = session.durationMin
                )
            }
            StudyReminderType.REMINDER_START -> {
                if (session.status != StudySessionStatus.SCHEDULED) return
                notificationHelper.showStartTimeNotification(
                    sessionKey = sessionKey,
                    localId = session.localId,
                    remoteId = session.remoteId,
                    subjectName = subjectName,
                    durationMin = session.durationMin,
                    sessionTitle = sessionTitle
                )
            }
            StudyReminderType.REMINDER_END -> {
                notificationHelper.showEndCheckInNotification(
                    sessionKey = sessionKey,
                    localId = session.localId,
                    remoteId = session.remoteId,
                    subjectName = subjectName,
                    sessionTitle = sessionTitle
                )
            }
            StudyReminderType.RECONCILE_MISS -> Unit
        }
    }

    private fun formatRange(startMin: Int, durationMin: Int): String {
        val end = (startMin + durationMin).coerceAtMost(1440)
        return String.format(
            Locale.getDefault(),
            "%02d:%02d–%02d:%02d",
            startMin / 60, startMin % 60,
            end / 60, end % 60
        )
    }
}
