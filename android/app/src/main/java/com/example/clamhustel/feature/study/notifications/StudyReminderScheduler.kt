package com.example.clamhustel.feature.study.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

data class ScheduledReminderTrigger(
    val type: StudyReminderType,
    val triggerAtMs: Long,
    val scheduledStartMs: Long
)

@Singleton
class StudyReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tracker: StudyNotificationTracker,
    private val notificationHelper: StudyNotificationHelper,
    private val userPreferencesManager: UserPreferencesManager? = null
) {
    private val alarmManager: AlarmManager?
        get() = context.getSystemService(AlarmManager::class.java)

    fun scheduleForSession(session: StudySessionEntity, nowMs: Long = System.currentTimeMillis()) {
        val sessionKey = sessionKeyFor(session)
        if (session.status in setOf(StudySessionStatus.COMPLETED, StudySessionStatus.MISSED, StudySessionStatus.CANCELLED) || session.done) {
            cancelForSession(session)
            return
        }

        val leadMinutes = runCatching {
            runBlocking {
                withTimeoutOrNull(250) { userPreferencesManager?.notificationPreferencesFlow?.first()?.upcomingReminderMinutes }
            }
        }.getOrNull()?.toLong() ?: StudyReminderConfig.LEAD_REMINDER_MINUTES
        val triggers = computeReminderSchedulePlan(session, nowMs, leadReminderMinutes = leadMinutes)
        val activeTypes = triggers.map { it.type }.toSet()

        // Cancel reminder types that no longer apply (e.g. start/10-min reminders when IN_PROGRESS)
        StudyReminderType.entries
            .filter { it !in activeTypes }
            .forEach { cancelReminderTrigger(sessionKey, it) }

        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull()
        val canExact = PermissionHelper.isExactAlarmGranted(context)

        triggers.forEach { trigger ->
            val pi = reminderPendingIntent(
                sessionKey = sessionKey,
                localId = session.localId,
                remoteId = session.remoteId,
                type = trigger.type,
                scheduledStartMs = trigger.scheduledStartMs
            )
            if (canExact) {
                runCatching {
                    alarmManager?.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
                }.onFailure {
                    alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
                }
            } else {
                alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.triggerAtMs, pi)
            }

            // Enqueue WorkManager backup for end-of-session reconciliation / fallback when exact alarms are deferred
            if (trigger.type == StudyReminderType.RECONCILE_MISS || !canExact) {
                val delayMs = (trigger.triggerAtMs - nowMs).coerceAtLeast(0L)
                val workName = "study_${trigger.type.name}_$sessionKey"
                val req = OneTimeWorkRequestBuilder<StudySessionReconcileWorker>()
                    .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                    .setInputData(
                        Data.Builder()
                            .putLong(StudyReminderConfig.EXTRA_SESSION_LOCAL_ID, session.localId)
                            .putString(StudyReminderConfig.EXTRA_SESSION_REMOTE_ID, session.remoteId)
                            .putString(StudyReminderConfig.EXTRA_REMINDER_TYPE, trigger.type.name)
                            .putLong(StudyReminderConfig.EXTRA_SCHEDULED_START_MS, trigger.scheduledStartMs)
                            .build()
                    )
                    .addTag(workTag(sessionKey))
                    .build()
                workManager?.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, req)
            }
        }
    }

    fun cancelAllSessions() {
        // Just cancel all work by tag prefix
        runCatching { WorkManager.getInstance(context).cancelAllWorkByTag("study_reminder_work") }
        // The more robust approach would be to fetch all sessions from DB and cancel each, but simple WM clear is ok for logout.
    }

    fun cancelForSession(session: StudySessionEntity) {
        cancelForKey(sessionKeyFor(session))
    }

    fun cancelForKey(sessionKey: String) {
        StudyReminderType.entries.forEach { cancelReminderTrigger(sessionKey, it) }
        notificationHelper.cancelRemindersForSession(sessionKey)
        tracker.clearForSession(sessionKey)
        runCatching { WorkManager.getInstance(context).cancelAllWorkByTag(workTag(sessionKey)) }
    }

    fun rescheduleAll(sessions: List<StudySessionEntity>, nowMs: Long = System.currentTimeMillis()) {
        sessions.forEach { scheduleForSession(it, nowMs) }
        ensurePeriodicReconcileWorker()
    }

    fun ensurePeriodicReconcileWorker() {
        runCatching {
            val request = PeriodicWorkRequestBuilder<StudySessionReconcileWorker>(15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "study_session_periodic_reconcile",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    private fun cancelReminderTrigger(sessionKey: String, type: StudyReminderType) {
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = StudyReminderConfig.ACTION_FIRE_REMINDER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode(sessionKey, type),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager?.cancel(pi)
            pi.cancel()
        }
        runCatching {
            WorkManager.getInstance(context).cancelUniqueWork("study_${type.name}_$sessionKey")
        }
    }

    private fun reminderPendingIntent(
        sessionKey: String,
        localId: Long,
        remoteId: String?,
        type: StudyReminderType,
        scheduledStartMs: Long
    ): PendingIntent {
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            action = StudyReminderConfig.ACTION_FIRE_REMINDER
            putExtra(StudyReminderConfig.EXTRA_SESSION_LOCAL_ID, localId)
            putExtra(StudyReminderConfig.EXTRA_SESSION_REMOTE_ID, remoteId)
            putExtra(StudyReminderConfig.EXTRA_REMINDER_TYPE, type.name)
            putExtra(StudyReminderConfig.EXTRA_SCHEDULED_START_MS, scheduledStartMs)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(sessionKey, type),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun workTag(sessionKey: String): String = "study_reminders_$sessionKey"

    private fun requestCode(sessionKey: String, type: StudyReminderType): Int =
        ((sessionKey.hashCode() and 0x00FFFFFF) * 16) + type.offset

    companion object {
        fun sessionKeyFor(session: StudySessionEntity): String =
            session.remoteId?.takeIf { it.isNotBlank() } ?: "local_${session.localId}"

        fun resolveStartEndMillis(session: StudySessionEntity): Pair<Long, Long> {
            val startMs = session.scheduledStartAt ?: run {
                val zone = runCatching { ZoneId.of(session.timezone) }.getOrDefault(ZoneId.systemDefault())
                val date = runCatching { LocalDate.parse(session.date.take(10)) }.getOrNull()
                if (date != null) {
                    val time = LocalTime.of((session.startMin / 60).coerceIn(0, 23), (session.startMin % 60).coerceIn(0, 59))
                    ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()
                } else {
                    Instant.now().toEpochMilli()
                }
            }
            val endMs = session.scheduledEndAt ?: (startMs + session.durationMin.coerceAtLeast(1) * 60_000L)
            return startMs to endMs
        }

        /**
         * Pure planner function for all notification triggers for a StudySessionEntity.
         */
        fun computeReminderSchedulePlan(
            session: StudySessionEntity,
            nowMs: Long,
            missGraceMinutes: Long = StudyReminderConfig.MISS_GRACE_MINUTES,
            leadReminderMinutes: Long = StudyReminderConfig.LEAD_REMINDER_MINUTES
        ): List<ScheduledReminderTrigger> {
            if (session.done || session.status in setOf(
                    StudySessionStatus.COMPLETED,
                    StudySessionStatus.MISSED,
                    StudySessionStatus.CANCELLED
                )
            ) {
                return emptyList()
            }

            val (startMs, endMs) = resolveStartEndMillis(session)
            val leadMs = leadReminderMinutes.coerceAtLeast(1L) * 60_000L
            val graceMs = missGraceMinutes.coerceAtLeast(0L) * 60_000L
            val list = mutableListOf<ScheduledReminderTrigger>()

            if (session.status == StudySessionStatus.SCHEDULED) {
                val tenMinBefore = startMs - leadMs
                if (tenMinBefore > nowMs) {
                    list += ScheduledReminderTrigger(StudyReminderType.REMINDER_10_MIN, tenMinBefore, startMs)
                }
                if (startMs >= nowMs - 120_000L) {
                    list += ScheduledReminderTrigger(
                        StudyReminderType.REMINDER_START,
                        startMs.coerceAtLeast(nowMs + 1000L),
                        startMs
                    )
                }
            }

            if (endMs >= nowMs - 120_000L) {
                list += ScheduledReminderTrigger(
                    StudyReminderType.REMINDER_END,
                    endMs.coerceAtLeast(nowMs + 1000L),
                    startMs
                )
            }

            val missTriggerAt = endMs + graceMs
            list += ScheduledReminderTrigger(
                StudyReminderType.RECONCILE_MISS,
                missTriggerAt.coerceAtLeast(nowMs + 5000L),
                startMs
            )

            return list
        }
    }
}
