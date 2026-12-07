package com.example.clamhustel.feature.focus.data

import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.BatchDistractionsRequest
import com.example.clamhustel.core.network.BatchDistractionsResponse
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.core.network.EndFocusSessionRequest
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.StartFocusSessionRequest
import com.example.clamhustel.core.offline.FocusOfflineSyncPayload
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.PendingSyncEnqueuer
import com.example.clamhustel.core.offline.SyncOpType
import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FocusRepository @Inject constructor(
    private val apiService: MainApiService,
    private val userPreferencesManager: UserPreferencesManager,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null
) {
    val blockedAppsFlow: Flow<Set<String>> = userPreferencesManager.blockedAppsFlow
    val focusThemeFlow: Flow<String> = userPreferencesManager.focusThemeFlow
    val pomodoroFocusMinFlow: Flow<Int> = userPreferencesManager.pomodoroFocusMinFlow
    val pomodoroConfigFlow: Flow<PomodoroConfig> = combine(
        userPreferencesManager.pomodoroFocusMinFlow,
        userPreferencesManager.pomodoroShortBreakMinFlow,
        userPreferencesManager.pomodoroLongBreakMinFlow,
        userPreferencesManager.pomodoroCyclesFlow
    ) { focus, shortBreak, longBreak, cycles ->
        PomodoroConfig(
            focusMin = focus,
            shortBreakMin = shortBreak,
            longBreakMin = longBreak,
            cyclesBeforeLongBreak = cycles
        )
    }

    suspend fun updateBlockedApps(apps: Set<String>) {
        userPreferencesManager.updateBlockedApps(apps)
    }

    suspend fun updateFocusTheme(themeId: String) {
        userPreferencesManager.updateFocusTheme(themeId)
    }

    suspend fun updatePomodoroConfig(focusMin: Int, shortBreakMin: Int, longBreakMin: Int, cycles: Int) {
        userPreferencesManager.updatePomodoroDefaults(focusMin, shortBreakMin, longBreakMin, cycles)
    }

    suspend fun startSession(
        mode: String,
        plannedMin: Int,
        themeId: String?,
        subjectId: String? = null,
        taskName: String? = null
    ): FocusSessionResponse {
        val request = StartFocusSessionRequest(
            mode = mode,
            plannedMin = plannedMin,
            startedAt = java.time.Instant.now().toString(),
            themeId = themeId,
            subjectId = subjectId,
            taskName = taskName?.takeIf { it.isNotBlank() }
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

    suspend fun enqueueOfflineSession(payload: FocusOfflineSyncPayload) {
        pendingSyncEnqueuer?.enqueue(
            opType = SyncOpType.FOCUS_RECORD_SESSION,
            resourceId = payload.startedAtIso,
            payload = payload
        )
    }

    suspend fun getStats(days: Int = 7): FocusStatsDto {
        val key = "focus_stats_$days"
        return offlineCacheManager?.fetchWithCache(key) { apiService.getFocusStats(days) }
            ?: apiService.getFocusStats(days)
    }
}
