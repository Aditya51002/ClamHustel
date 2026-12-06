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
}
