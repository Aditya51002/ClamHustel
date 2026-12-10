package com.example.clamhustel.feature.study.notifications

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe deduplication store so concurrent WorkManager, AlarmManager,
 * and boot/timezone recovery runs never post duplicate notifications.
 */
@Singleton
class StudyNotificationTracker @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("study_notification_tracker", Context.MODE_PRIVATE)

    @Synchronized
    fun markIfNotSent(sessionKey: String, type: StudyReminderType, scheduledStartMs: Long): Boolean {
        val key = keyFor(sessionKey, type.name, scheduledStartMs)
        if (prefs.getBoolean(key, false)) return false
        prefs.edit().putBoolean(key, true).commit()
        return true
    }

    @Synchronized
    fun markEventIfNotSent(sessionKey: String, eventName: String, token: Long = 0L): Boolean {
        val key = keyFor(sessionKey, eventName, token)
        if (prefs.getBoolean(key, false)) return false
        prefs.edit().putBoolean(key, true).commit()
        return true
    }

    @Synchronized
    fun clearForSession(sessionKey: String) {
        val prefix = "${sessionKey}_"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.commit()
    }

    private fun keyFor(sessionKey: String, typeName: String, scheduledStartMs: Long): String =
        "${sessionKey}_${typeName}_$scheduledStartMs"
}
