package com.example.clamhustel.feature.study.notifications

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deduplicates dispatched study notifications per (sessionKey, type, scheduledStartMs)
 * so WorkManager, AlarmManager, and reboot recovery cannot post duplicate alerts.
 */
@Singleton
class StudyNotificationTracker @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("study_notification_tracker", Context.MODE_PRIVATE)

    fun markIfNotSent(sessionKey: String, type: StudyReminderType, scheduledStartMs: Long): Boolean {
        val key = keyFor(sessionKey, type, scheduledStartMs)
        if (prefs.getBoolean(key, false)) return false
        prefs.edit().putBoolean(key, true).apply()
        return true
    }

    fun clearForSession(sessionKey: String) {
        val prefix = "${sessionKey}_"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    private fun keyFor(sessionKey: String, type: StudyReminderType, scheduledStartMs: Long): String =
        "${sessionKey}_${type.name}_$scheduledStartMs"
}
