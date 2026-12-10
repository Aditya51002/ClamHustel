package com.example.clamhustel.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

data class NotificationPreferencesSnapshot(
    val focusCompletionSoundEnabled: Boolean = true,
    val focusCompletionVibrationEnabled: Boolean = true,
    val studyReminderSoundEnabled: Boolean = true,
    val studyReminderVibrationEnabled: Boolean = true,
    val xpNotificationSoundEnabled: Boolean = true,
    val upcomingReminderMinutes: Int = 10,
    val smartFocusContinuityEnabled: Boolean = true,
    val autoAdjustScheduleEnabled: Boolean = true,
    val defaultExtensionMinutes: Int = 20
)

@Singleton
class UserPreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

    companion object {
        val THEME_KEY = stringPreferencesKey("theme")
        val FOCUS_THEME_KEY = stringPreferencesKey("focus_theme")
        val DAILY_GOAL_MINUTES_KEY = intPreferencesKey("daily_goal_minutes")
        val ONBOARDING_COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")
        val LAST_STORED_LEVEL_KEY = intPreferencesKey("last_stored_level")
        val POMODORO_FOCUS_MIN_KEY = intPreferencesKey("pomodoro_focus_min")
        val POMODORO_SHORT_BREAK_MIN_KEY = intPreferencesKey("pomodoro_short_break_min")
        val POMODORO_LONG_BREAK_MIN_KEY = intPreferencesKey("pomodoro_long_break_min")
        val POMODORO_CYCLES_KEY = intPreferencesKey("pomodoro_cycles")
        val BLOCKED_APPS_KEY = stringSetPreferencesKey("blocked_apps")
        val FOCUS_COMPLETION_SOUND_KEY = booleanPreferencesKey("focus_completion_sound")
        val FOCUS_COMPLETION_VIBRATION_KEY = booleanPreferencesKey("focus_completion_vibration")
        val STUDY_REMINDER_SOUND_KEY = booleanPreferencesKey("study_reminder_sound")
        val STUDY_REMINDER_VIBRATION_KEY = booleanPreferencesKey("study_reminder_vibration")
        val XP_NOTIFICATION_SOUND_KEY = booleanPreferencesKey("xp_notification_sound")
        val UPCOMING_REMINDER_MINUTES_KEY = intPreferencesKey("upcoming_reminder_minutes")
        val SMART_FOCUS_CONTINUITY_ENABLED_KEY = booleanPreferencesKey("smart_focus_continuity_enabled")
        val AUTO_ADJUST_SCHEDULE_ENABLED_KEY = booleanPreferencesKey("auto_adjust_schedule_enabled")
        val DEFAULT_EXTENSION_MINUTES_KEY = intPreferencesKey("default_extension_minutes")
        val UNLOCKED_FEATURES_KEY = stringSetPreferencesKey("unlocked_features")
    }

    val themeFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[THEME_KEY] ?: "system"
    }

    val focusThemeFlow: Flow<String> = dataStore.data.map { preferences ->
        preferences[FOCUS_THEME_KEY] ?: "default"
    }

    val dailyGoalMinutesFlow: Flow<Int> = dataStore.data.map { preferences ->
        preferences[DAILY_GOAL_MINUTES_KEY] ?: 120
    }

    val onboardingCompletedFlow: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[ONBOARDING_COMPLETED_KEY] ?: false
    }

    val lastStoredLevelFlow: Flow<Int> = dataStore.data.map { preferences ->
        preferences[LAST_STORED_LEVEL_KEY] ?: 1
    }

    val pomodoroFocusMinFlow: Flow<Int> = dataStore.data.map { preferences ->
        preferences[POMODORO_FOCUS_MIN_KEY] ?: 25
    }

    val pomodoroShortBreakMinFlow: Flow<Int> = dataStore.data.map { preferences ->
        preferences[POMODORO_SHORT_BREAK_MIN_KEY] ?: 5
    }

    val pomodoroLongBreakMinFlow: Flow<Int> = dataStore.data.map { preferences ->
        preferences[POMODORO_LONG_BREAK_MIN_KEY] ?: 15
    }

    val pomodoroCyclesFlow: Flow<Int> = dataStore.data.map { preferences ->
        preferences[POMODORO_CYCLES_KEY] ?: 4
    }

    val blockedAppsFlow: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[BLOCKED_APPS_KEY] ?: setOf(
            "com.instagram.android",
            "com.facebook.katana",
            "com.twitter.android",
            "com.zhiliaoapp.musically"
        )
    }

    val notificationPreferencesFlow: Flow<NotificationPreferencesSnapshot> = dataStore.data.map { preferences ->
        NotificationPreferencesSnapshot(
            focusCompletionSoundEnabled = preferences[FOCUS_COMPLETION_SOUND_KEY] ?: true,
            focusCompletionVibrationEnabled = preferences[FOCUS_COMPLETION_VIBRATION_KEY] ?: true,
            studyReminderSoundEnabled = preferences[STUDY_REMINDER_SOUND_KEY] ?: true,
            studyReminderVibrationEnabled = preferences[STUDY_REMINDER_VIBRATION_KEY] ?: true,
            xpNotificationSoundEnabled = preferences[XP_NOTIFICATION_SOUND_KEY] ?: true,
            upcomingReminderMinutes = (preferences[UPCOMING_REMINDER_MINUTES_KEY] ?: 10).coerceIn(5, 60),
            smartFocusContinuityEnabled = preferences[SMART_FOCUS_CONTINUITY_ENABLED_KEY] ?: true,
            autoAdjustScheduleEnabled = preferences[AUTO_ADJUST_SCHEDULE_ENABLED_KEY] ?: true,
            defaultExtensionMinutes = (preferences[DEFAULT_EXTENSION_MINUTES_KEY] ?: 20).coerceIn(5, 90)
        )
    }

    val unlockedFeaturesFlow: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[UNLOCKED_FEATURES_KEY] ?: emptySet()
    }

    suspend fun updateTheme(theme: String) {
        dataStore.edit { preferences ->
            preferences[THEME_KEY] = theme
        }
    }

    suspend fun updateFocusTheme(focusTheme: String) {
        dataStore.edit { preferences ->
            preferences[FOCUS_THEME_KEY] = focusTheme
        }
    }

    suspend fun updateDailyGoalMinutes(minutes: Int) {
        dataStore.edit { preferences ->
            preferences[DAILY_GOAL_MINUTES_KEY] = minutes
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED_KEY] = completed
        }
    }

    suspend fun updateLastStoredLevel(level: Int) {
        dataStore.edit { preferences ->
            preferences[LAST_STORED_LEVEL_KEY] = level
        }
    }

    suspend fun updatePomodoroDefaults(focusMin: Int, shortBreakMin: Int, longBreakMin: Int, cycles: Int) {
        dataStore.edit { preferences ->
            preferences[POMODORO_FOCUS_MIN_KEY] = focusMin
            preferences[POMODORO_SHORT_BREAK_MIN_KEY] = shortBreakMin
            preferences[POMODORO_LONG_BREAK_MIN_KEY] = longBreakMin
            preferences[POMODORO_CYCLES_KEY] = cycles
        }
    }

    suspend fun updateBlockedApps(apps: Set<String>) {
        dataStore.edit { preferences ->
            preferences[BLOCKED_APPS_KEY] = apps
        }
    }

    suspend fun updateNotificationPreferences(snapshot: NotificationPreferencesSnapshot) {
        dataStore.edit { preferences ->
            preferences[FOCUS_COMPLETION_SOUND_KEY] = snapshot.focusCompletionSoundEnabled
            preferences[FOCUS_COMPLETION_VIBRATION_KEY] = snapshot.focusCompletionVibrationEnabled
            preferences[STUDY_REMINDER_SOUND_KEY] = snapshot.studyReminderSoundEnabled
            preferences[STUDY_REMINDER_VIBRATION_KEY] = snapshot.studyReminderVibrationEnabled
            preferences[XP_NOTIFICATION_SOUND_KEY] = snapshot.xpNotificationSoundEnabled
            preferences[UPCOMING_REMINDER_MINUTES_KEY] = snapshot.upcomingReminderMinutes.coerceIn(5, 60)
            preferences[SMART_FOCUS_CONTINUITY_ENABLED_KEY] = snapshot.smartFocusContinuityEnabled
            preferences[AUTO_ADJUST_SCHEDULE_ENABLED_KEY] = snapshot.autoAdjustScheduleEnabled
            preferences[DEFAULT_EXTENSION_MINUTES_KEY] = snapshot.defaultExtensionMinutes.coerceIn(5, 90)
        }
    }

    suspend fun addUnlockedFeatures(featureIds: Collection<String>) {
        if (featureIds.isEmpty()) return
        dataStore.edit { preferences ->
            val current = preferences[UNLOCKED_FEATURES_KEY] ?: emptySet()
            preferences[UNLOCKED_FEATURES_KEY] = current + featureIds
        }
    }
    suspend fun clearFocusState() {
        dataStore.edit { preferences ->
        }
    }
}

