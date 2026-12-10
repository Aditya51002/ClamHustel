package com.example.clamhustel.feature.study.notifications

import com.example.clamhustel.core.notifications.AppNotificationChannels

object StudyReminderConfig {
    const val CHANNEL_REMINDERS_ID = AppNotificationChannels.STUDY_REMINDERS_V2
    const val CHANNEL_UPDATES_ID = AppNotificationChannels.PROGRESS_UPDATES_V2

    const val LEAD_REMINDER_MINUTES = 10L
    const val MISS_GRACE_MINUTES = 60L

    const val ACTION_FIRE_REMINDER = "com.example.clamhustel.study.ACTION_FIRE_REMINDER"
    const val ACTION_START_SESSION = "com.example.clamhustel.study.ACTION_START_SESSION"
    const val ACTION_COMPLETE_SESSION = "com.example.clamhustel.study.ACTION_COMPLETE_SESSION"
    const val ACTION_CONTINUE_STUDYING = "com.example.clamhustel.study.ACTION_CONTINUE_STUDYING"
    const val ACTION_MISS_SESSION = "com.example.clamhustel.study.ACTION_MISS_SESSION"

    const val EXTRA_SESSION_LOCAL_ID = "extra_session_local_id"
    const val EXTRA_SESSION_REMOTE_ID = "extra_session_remote_id"
    const val EXTRA_REMINDER_TYPE = "extra_reminder_type"
    const val EXTRA_SCHEDULED_START_MS = "extra_scheduled_start_ms"

    const val MAIN_EXTRA_SESSION_KEY = "study_session_key"
    const val MAIN_EXTRA_STUDY_ACTION = "study_session_action"
    const val MAIN_EXTRA_FOCUS_ACTION = "focus_notification_action"
}

enum class StudyReminderType(val offset: Int) {
    REMINDER_10_MIN(1),
    REMINDER_START(2),
    REMINDER_END(3),
    RECONCILE_MISS(4)
}
