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
}
