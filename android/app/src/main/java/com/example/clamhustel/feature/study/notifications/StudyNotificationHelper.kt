package com.example.clamhustel.feature.study.notifications

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.clamhustel.MainActivity
import com.example.clamhustel.R
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.notifications.AppNotificationChannels
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userPreferencesManager: UserPreferencesManager? = null
) {
    private val notificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        AppNotificationChannels.ensureAll(context)
    }

    fun showUpcomingNotification(
        sessionKey: String,
        subjectName: String,
        sessionTitle: String,
        timeLabel: String,
        leadMinutes: Int = 10,
        durationMin: Int = 0
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val prefs = currentPrefs()
        val title = if (leadMinutes == 10) {
            context.getString(R.string.study_notif_upcoming_title, subjectName)
        } else {
            context.getString(R.string.study_notif_upcoming_title_dynamic, subjectName, leadMinutes)
        }
        val durationPart = if (durationMin > 0) " (${durationMin} min)" else ""
        val body = "$sessionTitle · $timeLabel$durationPart"
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.STUDY_REMINDERS_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
        if (!prefs.studyReminderSoundEnabled && !prefs.studyReminderVibrationEnabled) {
            builder.setSilent(true)
        }
        notificationManager?.notify(notificationId(sessionKey, 1), builder.build())
    }

    fun showStartTimeNotification(
        sessionKey: String,
        localId: Long,
        remoteId: String?,
        subjectName: String,
        durationMin: Int,
        sessionTitle: String
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val prefs = currentPrefs()
        val title = context.getString(R.string.study_notif_start_title, subjectName, durationMin)
        val startFocusIntent = openSessionPendingIntent(sessionKey, "start_focus", reqOffset = 10)
        val body = "$sessionTitle · Tap Start to begin focused study"
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.STUDY_REMINDERS_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(startFocusIntent)
            .addAction(0, context.getString(R.string.study_notif_action_start), startFocusIntent)
        if (!prefs.studyReminderSoundEnabled && !prefs.studyReminderVibrationEnabled) {
            builder.setSilent(true)
        }
        notificationManager?.notify(notificationId(sessionKey, 2), builder.build())
    }

    fun showLateStartNotification(
        sessionKey: String,
        subjectName: String,
        lateMinutes: Int,
        potentialXp: Int
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val prefs = currentPrefs()
        val body = context.getString(R.string.study_notif_late_body, lateMinutes, potentialXp)
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.PROGRESS_UPDATES_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(subjectName)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
        if (!prefs.xpNotificationSoundEnabled) builder.setSilent(true)
        notificationManager?.notify(notificationId(sessionKey, 3), builder.build())
    }

    fun showEndCheckInNotification(
        sessionKey: String,
        localId: Long,
        remoteId: String?,
        subjectName: String,
        sessionTitle: String
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val prefs = currentPrefs()
        val title = context.getString(R.string.study_notif_end_title, subjectName)
        val completeAction = actionPendingIntent(
            action = StudyReminderConfig.ACTION_COMPLETE_SESSION,
            sessionKey = sessionKey,
            localId = localId,
            remoteId = remoteId,
            reqOffset = 20
        )
        val continueAction = openSessionPendingIntent(sessionKey, "continue_studying", reqOffset = 23)
        val missAction = actionPendingIntent(
            action = StudyReminderConfig.ACTION_MISS_SESSION,
            sessionKey = sessionKey,
            localId = localId,
            remoteId = remoteId,
            reqOffset = 21
        )
        val rescheduleAction = openSessionPendingIntent(sessionKey, "reschedule", reqOffset = 22)

        val body = "$sessionTitle · Choose Complete, Continue, Not Completed, or Reschedule."
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.STUDY_REMINDERS_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(sessionTitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "end_checkin"))
            .addAction(0, context.getString(R.string.study_notif_action_complete), completeAction)
            .addAction(0, context.getString(R.string.study_notif_action_continue), continueAction)
            .addAction(0, context.getString(R.string.study_notif_action_reschedule), rescheduleAction)
            .addAction(0, context.getString(R.string.study_notif_action_incomplete), missAction)
        if (!prefs.studyReminderSoundEnabled && !prefs.studyReminderVibrationEnabled) {
            builder.setSilent(true)
        }
        notificationManager?.notify(notificationId(sessionKey, 4), builder.build())
    }

    fun showCompletedNotification(
        sessionKey: String,
        subjectName: String,
        xpEarned: Int
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val prefs = currentPrefs()
        val body = context.getString(R.string.study_notif_completed_body, xpEarned)
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.PROGRESS_UPDATES_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(subjectName)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
        if (!prefs.xpNotificationSoundEnabled) builder.setSilent(true)
        notificationManager?.notify(notificationId(sessionKey, 5), builder.build())
    }

    fun showScheduleConflictNotification(
        sessionKey: String,
        subjectName: String,
        summary: String
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.STUDY_REMINDERS_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(context.getString(R.string.schedule_conflict_notif_title, subjectName))
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "reschedule", reqOffset = 24))
            .addAction(
                0,
                context.getString(R.string.study_notif_action_reschedule),
                openSessionPendingIntent(sessionKey, "reschedule", reqOffset = 25)
            )
        notificationManager?.notify(notificationId(sessionKey, 6), builder.build())
    }

    fun showLevelUpNotification(
        newLevel: Int,
        totalXp: Int,
        unlockedFeatureTitle: String?,
        unlockedFeatureDescription: String?
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val prefs = currentPrefs()
        val title = context.getString(R.string.level_up_notif_title, newLevel)
        val body = if (!unlockedFeatureTitle.isNullOrBlank()) {
            context.getString(
                R.string.level_up_notif_body_with_unlock,
                totalXp,
                unlockedFeatureTitle,
                unlockedFeatureDescription.orEmpty()
            )
        } else {
            context.getString(R.string.level_up_notif_body_plain, newLevel, totalXp)
        }
        val openProgressIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(StudyReminderConfig.MAIN_EXTRA_STUDY_ACTION, "open_progress")
            putExtra(StudyReminderConfig.MAIN_EXTRA_SESSION_KEY, "level_$newLevel")
        }
        val contentPi = PendingIntent.getActivity(
            context,
            8000 + newLevel,
            openProgressIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, AppNotificationChannels.PROGRESS_UPDATES_V2)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(contentPi)
        if (!prefs.xpNotificationSoundEnabled) builder.setSilent(true)
        notificationManager?.notify(9000 + newLevel, builder.build())
    }

    fun cancelRemindersForSession(sessionKey: String) {
        val manager = notificationManager ?: return
        (1..4).forEach { slot -> manager.cancel(notificationId(sessionKey, slot)) }
    }

    private fun currentPrefs() = runCatching {
        runBlocking { userPreferencesManager?.notificationPreferencesFlow?.first() }
    }.getOrNull() ?: com.example.clamhustel.core.datastore.NotificationPreferencesSnapshot()

    private fun actionPendingIntent(
        action: String,
        sessionKey: String,
        localId: Long,
        remoteId: String?,
        reqOffset: Int
    ): PendingIntent {
        val intent = Intent(context, StudyReminderReceiver::class.java).apply {
            this.action = action
            putExtra(StudyReminderConfig.EXTRA_SESSION_LOCAL_ID, localId)
            putExtra(StudyReminderConfig.EXTRA_SESSION_REMOTE_ID, remoteId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(sessionKey, reqOffset),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openSessionPendingIntent(
        sessionKey: String,
        action: String,
        reqOffset: Int = 30
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(StudyReminderConfig.MAIN_EXTRA_SESSION_KEY, sessionKey)
            putExtra(StudyReminderConfig.MAIN_EXTRA_STUDY_ACTION, action)
        }
        return PendingIntent.getActivity(
            context,
            requestCode(sessionKey, reqOffset),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCode(sessionKey: String, offset: Int): Int =
        ((sessionKey.hashCode() and 0x00FFFFFF) * 31) + offset

    private fun notificationId(sessionKey: String, slot: Int): Int =
        2000 + ((sessionKey.hashCode() and 0x000FFFFF) * 10) + slot
}
