package com.example.clamhustel.feature.focus.data

import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.*
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusRepository @Inject constructor(
    private val apiService: MainApiService,
    private val userPreferencesManager: UserPreferencesManager
) {
    val blockedAppsFlow: Flow<Set<String>> = userPreferencesManager.blockedAppsFlow
    val focusThemeFlow: Flow<String> = userPreferencesManager.focusThemeFlow
    val pomodoroFocusMinFlow: Flow<Int> = userPreferencesManager.pomodoroFocusMinFlow

    suspend fun updateBlockedApps(apps: Set<String>) {
        userPreferencesManager.updateBlockedApps(apps)
    }

    suspend fun updateFocusTheme(themeId: String) {
        userPreferencesManager.updateFocusTheme(themeId)
    }

    suspend fun startSession(mode: String, plannedMin: Int, themeId: String?): FocusSessionResponse {
        val request = StartFocusSessionRequest(
            mode = mode,
            plannedMin = plannedMin,
            startedAt = java.time.Instant.now().toString(),
            themeId = themeId
        )
        return apiService.startFocusSession(request)
    }

    suspend fun endSession(sessionId: String, completed: Boolean, actualMin: Int): FocusSessionResponse {
        val request = EndFocusSessionRequest(completed = completed, actualMin = actualMin)
        return apiService.endFocusSession(sessionId, request)
    }

    suspend fun submitDistractions(sessionId: String, attempts: List<DistractionItemDto>): BatchDistractionsResponse {
        return apiService.submitDistractions(sessionId, BatchDistractionsRequest(attempts))
    }

    suspend fun getStats(days: Int = 7): FocusStatsDto {
        return apiService.getFocusStats(days)
    }
}
