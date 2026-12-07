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
<<<<<<< HEAD
=======
import com.example.clamhustel.feature.focus.data.local.FocusDistractionDao
import com.example.clamhustel.feature.focus.data.local.FocusDistractionEventEntity
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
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
<<<<<<< HEAD
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null
=======
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null,
    private val focusDistractionDao: FocusDistractionDao? = null
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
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
        taskName: String? = null,
        plannedSessionId: String? = null,
        startedAtIso: String = java.time.Instant.now().toString()
    ): FocusSessionResponse {
        val request = StartFocusSessionRequest(
            mode = mode,
            plannedMin = plannedMin,
            startedAt = startedAtIso,
            themeId = themeId,
            subjectId = subjectId,
            taskName = taskName?.takeIf { it.isNotBlank() },
            plannedSessionId = plannedSessionId
        )
        return apiService.startFocusSession(request)
    }

    suspend fun persistDistractionLocally(
        localSessionKey: String,
        remoteSessionId: String?,
        eventId: String,
        packageName: String,
        appLabel: String,
        atIso: String,
        occurredAtMs: Long = System.currentTimeMillis()
    ) {
        focusDistractionDao?.insertIgnore(
            FocusDistractionEventEntity(
                eventId = eventId,
                localSessionKey = localSessionKey,
                remoteSessionId = remoteSessionId?.takeUnless { it.startsWith("local_") },
                packageName = packageName,
                appLabel = appLabel,
                occurredAtIso = atIso,
                occurredAtMs = occurredAtMs,
                isSynced = false
            )
        )
    }

    suspend fun attachRemoteSessionToDistractions(localSessionKey: String, remoteSessionId: String) {
        focusDistractionDao?.attachRemoteSessionId(localSessionKey, remoteSessionId)
    }

    suspend fun getUnsyncedDistractions(localSessionKey: String): List<DistractionItemDto> {
        val dao = focusDistractionDao ?: return emptyList()
        return dao.getUnsyncedForSession(localSessionKey).map {
            DistractionItemDto(
                eventId = it.eventId,
                packageName = it.packageName,
                appLabel = it.appLabel,
                at = it.occurredAtIso
            )
        }
    }

    suspend fun markDistractionsSynced(eventIds: List<String>) {
        if (eventIds.isNotEmpty()) {
            focusDistractionDao?.markSynced(eventIds)
        }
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
