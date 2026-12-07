package com.example.clamhustel.feature.study.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.clamhustel.MainActivity
import com.example.clamhustel.R
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudyNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val notificationManager: NotificationManager?
        get() = context.getSystemService(NotificationManager::class.java)

    fun ensureChannels() {
        val manager = notificationManager ?: return
        val reminders = NotificationChannel(
            StudyReminderConfig.CHANNEL_REMINDERS_ID,
            "Study Session Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts before, at start, and at end of scheduled study sessions"
        }
        val updates = NotificationChannel(
            StudyReminderConfig.CHANNEL_UPDATES_ID,
            "Study XP & Progress Updates",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Study session completion and XP updates"
        }
        manager.createNotificationChannel(reminders)
        manager.createNotificationChannel(updates)
    }

    fun showUpcomingNotification(
        sessionKey: String,
        subjectName: String,
        sessionTitle: String,
        timeLabel: String
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val title = context.getString(R.string.study_notif_upcoming_title, subjectName)
        val body = "$sessionTitle · $timeLabel"
        val notification = NotificationCompat.Builder(context, StudyReminderConfig.CHANNEL_REMINDERS_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
            .build()
        notificationManager?.notify(notificationId(sessionKey, 1), notification)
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
        val title = context.getString(R.string.study_notif_start_title, subjectName, durationMin)
        val startAction = actionPendingIntent(
            action = StudyReminderConfig.ACTION_START_SESSION,
            sessionKey = sessionKey,
            localId = localId,
            remoteId = remoteId,
            reqOffset = 10
        )
        val notification = NotificationCompat.Builder(context, StudyReminderConfig.CHANNEL_REMINDERS_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(sessionTitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
            .addAction(0, context.getString(R.string.study_notif_action_start), startAction)
            .build()
        notificationManager?.notify(notificationId(sessionKey, 2), notification)
    }

    fun showLateStartNotification(
        sessionKey: String,
        subjectName: String,
        lateMinutes: Int,
        potentialXp: Int
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val body = context.getString(R.string.study_notif_late_body, lateMinutes, potentialXp)
        val notification = NotificationCompat.Builder(context, StudyReminderConfig.CHANNEL_UPDATES_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(subjectName)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
            .build()
        notificationManager?.notify(notificationId(sessionKey, 3), notification)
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
        val title = context.getString(R.string.study_notif_end_title, subjectName)
        val completeAction = actionPendingIntent(
            action = StudyReminderConfig.ACTION_COMPLETE_SESSION,
            sessionKey = sessionKey,
            localId = localId,
            remoteId = remoteId,
            reqOffset = 20
        )
        val missAction = actionPendingIntent(
            action = StudyReminderConfig.ACTION_MISS_SESSION,
            sessionKey = sessionKey,
            localId = localId,
            remoteId = remoteId,
            reqOffset = 21
        )
        val rescheduleAction = openSessionPendingIntent(sessionKey, "reschedule", reqOffset = 22)

        val notification = NotificationCompat.Builder(context, StudyReminderConfig.CHANNEL_REMINDERS_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(sessionTitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
            .addAction(0, context.getString(R.string.study_notif_action_complete), completeAction)
            .addAction(0, context.getString(R.string.study_notif_action_incomplete), missAction)
            .addAction(0, context.getString(R.string.study_notif_action_reschedule), rescheduleAction)
            .build()
        notificationManager?.notify(notificationId(sessionKey, 4), notification)
    }

    fun showCompletedNotification(
        sessionKey: String,
        subjectName: String,
        xpEarned: Int
    ) {
        if (!PermissionHelper.isNotificationGranted(context)) return
        ensureChannels()
        val body = context.getString(R.string.study_notif_completed_body, xpEarned)
        val notification = NotificationCompat.Builder(context, StudyReminderConfig.CHANNEL_UPDATES_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(subjectName)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(openSessionPendingIntent(sessionKey, "open"))
            .build()
        notificationManager?.notify(notificationId(sessionKey, 5), notification)
    }

    fun cancelRemindersForSession(sessionKey: String) {
        val manager = notificationManager ?: return
        (1..4).forEach { slot -> manager.cancel(notificationId(sessionKey, slot)) }
    }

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
