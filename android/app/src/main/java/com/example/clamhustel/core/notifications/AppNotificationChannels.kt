package com.example.clamhustel.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import com.example.clamhustel.R

object AppNotificationChannels {
    const val FOCUS_TIMER_SILENT_V2 = "focus_timer_silent_v2"
    const val FOCUS_COMPLETION_V2 = "focus_completion_v2"
    const val STUDY_REMINDERS_V2 = "study_reminders_v2"
    const val PROGRESS_UPDATES_V2 = "progress_updates_v2"
    const val GENERAL_REMINDERS_V2 = "general_reminders_v2"

    val FOCUS_COMPLETION_VIBRATION = longArrayOf(0L, 110L, 70L, 130L)
    val STUDY_REMINDER_VIBRATION = longArrayOf(0L, 180L, 90L, 180L)
    val PROGRESS_UPDATE_VIBRATION = longArrayOf(0L, 90L)

    fun ensureAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val hasVibrator = hasVibrationHardware(context)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val focusSilent = NotificationChannel(
            FOCUS_TIMER_SILENT_V2,
            "Active Focus Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet ongoing timer while Focus or Pomodoro sessions run"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        val focusCompletion = NotificationChannel(
            FOCUS_COMPLETION_V2,
            "Focus Completion",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Gentle alert when a focus session finishes"
            setSound(rawSoundUri(context, R.raw.focus_complete_chime), attrs)
            enableVibration(hasVibrator)
            if (hasVibrator) vibrationPattern = FOCUS_COMPLETION_VIBRATION
        }

        val studyReminders = NotificationChannel(
            STUDY_REMINDERS_V2,
            "Study Session Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Upcoming, start, check-in, and schedule conflict alerts for study sessions"
            setSound(rawSoundUri(context, R.raw.study_reminder_tone), attrs)
            enableVibration(hasVibrator)
            if (hasVibrator) vibrationPattern = STUDY_REMINDER_VIBRATION
        }

        val progressUpdates = NotificationChannel(
            PROGRESS_UPDATES_V2,
            "XP, Levels & Unlocks",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Study XP awards, level-ups, and unlocked productivity features"
            setSound(rawSoundUri(context, R.raw.progress_reward_chime), attrs)
            enableVibration(hasVibrator)
            if (hasVibrator) vibrationPattern = PROGRESS_UPDATE_VIBRATION
        }

        val generalReminders = NotificationChannel(
            GENERAL_REMINDERS_V2,
            "General Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "General study planning and accountability reminders"
        }

        manager.createNotificationChannels(
            listOf(focusSilent, focusCompletion, studyReminders, progressUpdates, generalReminders)
        )
    }

    fun rawSoundUri(context: Context, rawResId: Int): Uri =
        Uri.parse("android.resource://${context.packageName}/$rawResId")

    fun hasVibrationHardware(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.hasVibrator() == true
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                v?.hasVibrator() == true
            }
        }.getOrDefault(false)
    }
}
