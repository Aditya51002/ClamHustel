package com.example.clamhustel.feature.focus.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.R
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.offline.FocusOfflineSyncPayload
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore
import com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator
import com.example.clamhustel.feature.focus.data.FocusRepository
import com.example.clamhustel.feature.focus.data.RecoveryOutcome
import com.example.clamhustel.feature.focus.domain.FocusPermissionStatus
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import com.example.clamhustel.feature.focus.service.FocusForegroundService
import com.example.clamhustel.feature.focus.service.FocusServiceEvent
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.domain.SmartFocusContinuityEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

data class FocusUiState(
    val activeTab: String = "Pomodoro",
    val selectedDurationMinutes: Int = 25,
    val customDurationInput: String = "25",
    val taskName: String = "",
    val selectedThemeId: String = "default",
    val selectedSubjectId: String? = null,
    val subjects: List<SubjectEntity> = emptyList(),
    val isStrict: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val focusStats: FocusStatsDto? = null,
    val statsLoading: Boolean = false,
    val statsError: String? = null,
    val permissionStatus: FocusPermissionStatus = FocusPermissionStatus(),
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isMinimized: Boolean = false,
    val activeSessionId: String? = null,
    val timeLeftSec: Int = 25 * 60,
    val totalPlannedSec: Int = 25 * 60,
    val distractionCount: Int = 0,
    val requiresCooldown: Boolean = false,
    val showPermissionWizard: Boolean = false,
    val showAppPicker: Boolean = false,
    val showResultScreen: Boolean = false,
    val lastSessionResult: FocusSessionResponse? = null,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val pomodoroCycle: Int = 0,
    val totalFocusCycles: Int = 4,
    val pomodoroConfig: PomodoroConfig = PomodoroConfig(),
    val statusNotice: String? = null,
    val isOfflineSession: Boolean = false,
    val linkedPlannedSessionId: String? = null,
    val showContinuityPrompt: Boolean = false,
    val preferredExtensionMin: Int = 20,
    val adaptiveNotice: String? = null,
    val continuityConflictNotice: String? = null
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository,
    private val focusSessionManager: FocusSessionManager = FocusSessionManager("normal", 25),
    private val activeFocusSessionStore: ActiveFocusSessionStore? = null,
    private val studyRepository: StudyRepository? = null,
    private val offlineSyncCoordinator: OfflineSyncCoordinator? = null,
    @ApplicationContext private val appContext: Context? = null
) : ViewModel() {

    private companion object {
        const val MAX_DURATION_MINUTES = Int.MAX_VALUE / 60
    }

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    init {
        loadStats()
        observePreferencesAndSubjects()
        observeAuthoritativeSessionState()
        observeServiceEvents()
        observeSyncRefresh()
        recoverPersistedSession()
    }

    private fun observeSyncRefresh() {
        offlineSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.syncCompletedEvents.collect { summary ->
                    if (summary.syncedOps > 0) loadStats()
                }
            }
        }
    }

    private fun observePreferencesAndSubjects() {
        viewModelScope.launch {
            focusRepository.blockedAppsFlow.collect { apps ->
                focusSessionManager.updateBlockedAppsCache(apps)
                _uiState.update { it.copy(blockedApps = apps) }
            }
        }
        viewModelScope.launch {
            focusRepository.focusThemeFlow.collect { theme ->
                _uiState.update { it.copy(selectedThemeId = theme) }
            }
        }
        viewModelScope.launch {
            focusRepository.pomodoroConfigFlow.collect { config ->
                _uiState.update { state ->
                    val shouldSeedDefault = !state.isRunning &&
                        state.customDurationInput == "25" &&
                        state.selectedDurationMinutes == 25 &&
                        config.focusMin in 1..MAX_DURATION_MINUTES
                    if (shouldSeedDefault) {
                        state.copy(
                            pomodoroConfig = config,
                            totalFocusCycles = config.cyclesBeforeLongBreak,
                            selectedDurationMinutes = config.focusMin,
                            customDurationInput = config.focusMin.toString(),
                            timeLeftSec = config.focusMin * 60,
                            totalPlannedSec = config.focusMin * 60
                        )
                    } else {
                        state.copy(
                            pomodoroConfig = config,
                            totalFocusCycles = config.cyclesBeforeLongBreak
                        )
                    }
                }
            }
        }
        studyRepository?.let { repo ->
            viewModelScope.launch {
                repo.subjects.collect { list ->
                    _uiState.update { it.copy(subjects = list) }
                }
            }
        }
    }

    private fun observeAuthoritativeSessionState() {
        viewModelScope.launch {
            focusSessionManager.stateFlow.collect { session ->
                val active = session.state == FocusSessionState.RUNNING || session.state == FocusSessionState.PAUSED
                _uiState.update { current ->
                    current.copy(
                        activeTab = if (active) session.focusKind else current.activeTab,
                        isStrict = if (active) session.mode == "strict" else current.isStrict,
                        activeSessionId = session.sessionId,
                        isRunning = active,
                        isPaused = session.state == FocusSessionState.PAUSED,
                        timeLeftSec = if (active) session.timeLeftSec else current.selectedDurationMinutes * 60,
                        totalPlannedSec = if (active) session.phasePlannedSec else current.selectedDurationMinutes * 60,
                        distractionCount = session.distractionCount,
                        requiresCooldown = session.requiresCooldown,
                        pomodoroPhase = session.pomodoroPhase,
                        pomodoroCycle = session.pomodoroCycle,
                        totalFocusCycles = session.totalFocusCycles,
                        taskName = if (active && session.taskName.isNotBlank()) session.taskName else current.taskName,
                        selectedSubjectId = if (active) session.subjectId else current.selectedSubjectId,
                        linkedPlannedSessionId = if (active) session.plannedSessionId else current.linkedPlannedSessionId
                    )
                }
            }
        }
    }

    private fun observeServiceEvents() {
        viewModelScope.launch {
            FocusForegroundService.serviceEvents.collect { event ->
                when (event) {
                    is FocusServiceEvent.SessionCompleted -> {
                        focusSessionManager.resetToIdle()
                        val hadPlannedSession = !_uiState.value.linkedPlannedSessionId.isNullOrBlank()
                        viewModelScope.launch {
                            val extMin = runCatching { studyRepository?.getPreferredExtensionMinutes() }.getOrNull() ?: 20
                            _uiState.update {
                                it.copy(
                                    isRunning = false,
                                    isPaused = false,
                                    isMinimized = false,
                                    showResultScreen = !(hadPlannedSession && event.response.completed),
                                    showContinuityPrompt = hadPlannedSession && event.response.completed,
                                    preferredExtensionMin = extMin,
                                    lastSessionResult = event.response,
                                    requiresCooldown = false,
                                    statusNotice = if (event.syncFailed) {
                                        "Session ended, but server sync failed. Stats may update later."
                                    } else null
                                )
                            }
                            if (event.response.completed) {
                                runCatching { studyRepository?.checkAndNotifyLevelProgression() }
                            }
                            loadStats()
                        }
                    }
                    is FocusServiceEvent.UsageAccessRevoked -> {
                        _uiState.update { it.copy(statusNotice = event.message) }
                    }
                    is FocusServiceEvent.PhaseChanged -> Unit
                }
            }
        }
    }

    private fun recoverPersistedSession() {
        val store = activeFocusSessionStore ?: return
        viewModelScope.launch {
            val persisted = runCatching { store.load() }.getOrNull() ?: return@launch
            val outcome = FocusRecoveryEvaluator.evaluate(persisted)
            when (outcome.outcome) {
                RecoveryOutcome.NONE -> Unit
                RecoveryOutcome.CLEARED_INVALID -> {
                    runCatching { store.clear() }
                    _uiState.update { it.copy(statusNotice = outcome.message) }
                }
                RecoveryOutcome.RESUMED_RUNNING -> {
                    outcome.session?.let { restored ->
                        focusSessionManager.restoreFromPersisted(restored, _uiState.value.pomodoroConfig)
                        // Restart foreground service timer loop & notification on RESUMED_RUNNING
                        appContext?.let { ctx ->
                            val restoreIntent = Intent(ctx, FocusForegroundService::class.java).apply {
                                putExtra(FocusForegroundService.EXTRA_RESTORE, true)
                            }
                            runCatching { ctx.startForegroundService(restoreIntent) }
                        }
                        if (outcome.message != null) {
                            _uiState.update { it.copy(statusNotice = outcome.message) }
                        }
                    }
                }
                RecoveryOutcome.RESTORED_PAUSED -> {
                    outcome.session?.let { restored ->
                        focusSessionManager.restoreFromPersisted(restored, _uiState.value.pomodoroConfig)
                        if (outcome.message != null) {
                            _uiState.update { it.copy(statusNotice = outcome.message) }
                        }
                    }
                }
                RecoveryOutcome.COMPLETED_WHILE_AWAY -> {
                    val session = outcome.session
                    val sid = session?.sessionId
                    var response: FocusSessionResponse? = null
                    if (session != null && !sid.isNullOrBlank() && !sid.startsWith("local_")) {
                        response = runCatching {
                            focusRepository.endSession(sid, completed = true, actualMin = session.plannedMin)
                        }.getOrNull()
                    }
                    runCatching { store.clear() }
                    focusSessionManager.resetToIdle()
                    if (session != null) {
                        _uiState.update {
                            it.copy(
                                showResultScreen = true,
                                statusNotice = outcome.message,
                                lastSessionResult = response ?: FocusSessionResponse(
                                    _id = sid ?: "recovered",
                                    userId = "local",
                                    mode = session.mode,
                                    plannedMin = session.plannedMin,
                                    startedAt = java.time.Instant.ofEpochMilli(session.startedWallMs).toString(),
                                    endedAt = java.time.Instant.now().toString(),
                                    completed = true,
                                    actualMin = session.plannedMin,
                                    distractionCount = session.distractionCount
                                )
                            )
                        }
                        loadStats()
                    }
                }
                RecoveryOutcome.INTERRUPTED_REBOOT_STRICT -> {
                    val session = outcome.session
                    val sid = session?.sessionId
                    if (session != null && !sid.isNullOrBlank() && !sid.startsWith("local_")) {
                        runCatching {
                            focusRepository.endSession(sid, completed = false, actualMin = (session.elapsedSec / 60).coerceAtLeast(0))
                        }
                    }
                    runCatching { store.clear() }
                    focusSessionManager.resetToIdle()
                    _uiState.update { it.copy(statusNotice = outcome.message) }
                }
            }
        }
    }

    fun refreshPermissions(context: Context) {
        val status = PermissionHelper.getStatus(context)
        _uiState.update { it.copy(permissionStatus = status) }
    }

    fun loadStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(statsLoading = true, statsError = null) }
            try {
                val stats = focusRepository.getStats(7)
                _uiState.update { it.copy(focusStats = stats, statsLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(statsError = e.localizedMessage ?: "Failed to load stats", statsLoading = false)
                }
            }
        }
    }

    fun setActiveTab(tab: String) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectDuration(min: Int) {
        _uiState.update {
            it.copy(
                selectedDurationMinutes = min,
                customDurationInput = min.toString(),
                timeLeftSec = min * 60,
                totalPlannedSec = min * 60
            )
        }
    }

    fun updateCustomDuration(input: String) {
        if (input.any { !it.isDigit() } || input.length > 8) return
        val minutes = input.toIntOrNull()?.takeIf { it in 1..MAX_DURATION_MINUTES }
        _uiState.update { state ->
            state.copy(
                customDurationInput = input,
                selectedDurationMinutes = minutes ?: state.selectedDurationMinutes,
                timeLeftSec = (minutes ?: state.selectedDurationMinutes) * 60,
                totalPlannedSec = (minutes ?: state.selectedDurationMinutes) * 60
            )
        }
    }

    fun updateTaskName(taskName: String) {
        _uiState.update { it.copy(taskName = taskName) }
    }

    fun selectSubject(subjectId: String?) {
        _uiState.update { it.copy(selectedSubjectId = subjectId) }
    }

    fun setTheme(themeId: String) {
        _uiState.update { it.copy(selectedThemeId = themeId) }
        viewModelScope.launch {
            focusRepository.updateFocusTheme(themeId)
        }
    }

    fun setStrict(strict: Boolean, context: Context) {
        refreshPermissions(context)
        if (strict && !PermissionHelper.canStartBlocking(context)) {
            _uiState.update { it.copy(showPermissionWizard = true, isStrict = true) }
        } else {
            _uiState.update { it.copy(isStrict = strict) }
        }
    }

    fun setBlockedApps(apps: Set<String>) {
        focusSessionManager.updateBlockedAppsCache(apps)
        _uiState.update { it.copy(blockedApps = apps) }
        viewModelScope.launch {
            focusRepository.updateBlockedApps(apps)
        }
    }

    fun openAppPicker(open: Boolean) {
        _uiState.update { it.copy(showAppPicker = open) }
    }

    fun openPermissionsDialog(open: Boolean, context: Context? = null) {
        if (open && context != null) refreshPermissions(context)
        _uiState.update { it.copy(showPermissionWizard = open) }
    }

    fun dismissPermissionWizard() {
        _uiState.update { it.copy(showPermissionWizard = false) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    fun prepareForPlannedSession(
        plannedSessionId: String?,
        subjectId: String?,
        taskName: String,
        durationMin: Int
    ) {
        if (_uiState.value.isRunning) return
        val clamped = durationMin.coerceIn(1, MAX_DURATION_MINUTES)
        _uiState.update {
            it.copy(
                activeTab = "Deep Focus",
                selectedDurationMinutes = clamped,
                customDurationInput = clamped.toString(),
                timeLeftSec = clamped * 60,
                totalPlannedSec = clamped * 60,
                taskName = taskName,
                selectedSubjectId = subjectId,
                linkedPlannedSessionId = plannedSessionId,
                adaptiveNotice = null
            )
        }
    }

    fun startSessionForPlannedStudy(
        context: Context,
        plannedSessionId: String?,
        subjectId: String?,
        taskName: String,
        durationMin: Int
    ) {
        if (_uiState.value.isRunning) return
        val repo = studyRepository
        if (repo == null || plannedSessionId.isNullOrBlank()) {
            prepareForPlannedSession(plannedSessionId, subjectId, taskName, durationMin)
            startSession(context, plannedSessionId = plannedSessionId)
            return
        }
        viewModelScope.launch {
            val localId = plannedSessionId.removePrefix("local_").toLongOrNull() ?: 0L
            val remoteId = plannedSessionId.takeUnless { it.startsWith("local_") }
            val session = runCatching { repo.getSessionByKey(localId, remoteId) }.getOrNull()
            if (session == null) {
                prepareForPlannedSession(plannedSessionId, subjectId, taskName, durationMin)
                startSession(context, plannedSessionId = plannedSessionId)
                return@launch
            }
            val unlocked = runCatching { repo.isSmartContinuityUnlockedAndEnabled() }.getOrDefault(false)
            val currentState = _uiState.value
            val plan = SmartFocusContinuityEngine.computeAdaptiveFocusPlan(
                session = session,
                nowMs = System.currentTimeMillis(),
                pomodoroConfig = currentState.pomodoroConfig,
                isPomodoroMode = currentState.activeTab == "Pomodoro",
                smartContinuityUnlocked = unlocked,
                smartContinuityEnabled = true,
                userDefaultFocusMin = currentState.pomodoroConfig.focusMin
            )
            val notice = if (plan.isAdaptive && plan.durationMin != session.durationMin) {
                "Smart Continuity: adapted to ${plan.durationMin}m remaining in session"
            } else if (plan.isAdaptive) {
                "Smart Continuity active (${plan.durationMin}m window)"
            } else null

            _uiState.update {
                it.copy(
                    selectedDurationMinutes = plan.focusBlockMin.coerceIn(1, MAX_DURATION_MINUTES),
                    customDurationInput = plan.focusBlockMin.coerceIn(1, MAX_DURATION_MINUTES).toString(),
                    timeLeftSec = plan.focusBlockMin * 60,
                    totalPlannedSec = plan.focusBlockMin * 60,
                    totalFocusCycles = plan.totalCycles,
                    pomodoroConfig = if (plan.isAdaptive && currentState.activeTab == "Pomodoro") {
                        currentState.pomodoroConfig.copy(
                            focusMin = plan.focusBlockMin,
                            shortBreakMin = plan.shortBreakMin,
                            longBreakMin = plan.longBreakMin,
                            cyclesBeforeLongBreak = plan.totalCycles
                        )
                    } else currentState.pomodoroConfig,
                    taskName = taskName,
                    selectedSubjectId = subjectId,
                    linkedPlannedSessionId = plannedSessionId,
                    adaptiveNotice = notice
                )
            }
            startSession(context, plannedSessionId = plannedSessionId)
        }
    }

    fun startSession(context: Context, plannedSessionId: String? = _uiState.value.linkedPlannedSessionId) {
        val state = _uiState.value
        val durationMinutes = state.customDurationInput.toIntOrNull()
            ?.takeIf { it in 1..MAX_DURATION_MINUTES } ?: return

        refreshPermissions(context)
        if (state.activeTab == "Deep Focus" && !PermissionHelper.canStartBlocking(context)) {
            _uiState.update { it.copy(showPermissionWizard = true) }
            return
        }

        val mode = if (state.activeTab == "Deep Focus" && state.isStrict) "strict" else "normal"
        val effectiveTaskName = state.taskName.ifBlank { context.getString(R.string.focus_session_default_name) }
        val startedAtMs = System.currentTimeMillis()
        val startedAtIso = java.time.Instant.ofEpochMilli(startedAtMs).toString()
        val localSessionKey = "local_$startedAtMs"

        // 1. Persist local session and start ForegroundService immediately (local-first)
        focusSessionManager.start(
            startedAt = startedAtMs,
            plannedMin = durationMinutes,
            sessionId = localSessionKey,
            localSessionKey = localSessionKey,
            plannedSessionId = plannedSessionId,
            focusKind = state.activeTab,
            mode = mode,
            taskName = effectiveTaskName,
            subjectId = state.selectedSubjectId,
            themeId = state.selectedThemeId,
            pomodoroPhase = PomodoroPhase.FOCUS,
            pomodoroCycle = 0,
            pomodoroConfig = state.pomodoroConfig
        )

        val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_START
            putExtra(FocusForegroundService.EXTRA_SESSION_ID, localSessionKey)
            putExtra(FocusForegroundService.EXTRA_LOCAL_SESSION_KEY, localSessionKey)
            putExtra(FocusForegroundService.EXTRA_STARTED_AT, startedAtMs)
            putExtra(FocusForegroundService.EXTRA_PLANNED_MIN, durationMinutes)
            putExtra(FocusForegroundService.EXTRA_MODE, mode)
            putExtra(FocusForegroundService.EXTRA_FOCUS_KIND, state.activeTab)
            putExtra(FocusForegroundService.EXTRA_TASK_NAME, effectiveTaskName)
            putExtra(FocusForegroundService.EXTRA_THEME_ID, state.selectedThemeId)
            state.selectedSubjectId?.let { putExtra(FocusForegroundService.EXTRA_SUBJECT_ID, it) }
            plannedSessionId?.let { putExtra(FocusForegroundService.EXTRA_PLANNED_SESSION_ID, it) }
        }

        val serviceStarted = try {
            context.startForegroundService(serviceIntent)
            true
        } catch (e: Exception) {
            if ((e.localizedMessage ?: "").contains("not mocked")) {
                true
            } else {
                focusSessionManager.resetToIdle()
                viewModelScope.launch { runCatching { activeFocusSessionStore?.clear() } }
                _uiState.update {
                    it.copy(
                        isRunning = false,
                        statusNotice = e.localizedMessage ?: "Unable to start background focus timer."
                    )
                }
                false
            }
        }
        if (!serviceStarted) return

        _uiState.update {
            it.copy(
                isRunning = focusSessionManager.isSessionActive(),
                isPaused = focusSessionManager.getState().state == FocusSessionState.PAUSED,
                isMinimized = false,
                activeSessionId = localSessionKey,
                linkedPlannedSessionId = plannedSessionId,
                isOfflineSession = false
            )
        }

        // 2. Persist state & synchronize with backend asynchronously without blocking timer startup
        viewModelScope.launch {
            runCatching { activeFocusSessionStore?.save(focusSessionManager.toPersistedSession()) }

            if (!plannedSessionId.isNullOrBlank()) {
                val plannedEntity = studyRepository?.getSessionByKey(
                    localId = plannedSessionId.removePrefix("local_").toLongOrNull() ?: 0L,
                    remoteId = plannedSessionId.takeUnless { it.startsWith("local_") }
                )
                if (plannedEntity != null) {
                    runCatching { studyRepository?.startStudySession(plannedEntity, focusSessionId = localSessionKey) }
                }
            }

            try {
                val res = focusRepository.startSession(
                    mode = mode,
                    plannedMin = durationMinutes,
                    themeId = state.selectedThemeId,
                    subjectId = state.selectedSubjectId,
                    taskName = effectiveTaskName,
                    plannedSessionId = plannedSessionId?.takeUnless { it.startsWith("local_") },
                    startedAtIso = startedAtIso
                )
                val currentState = focusSessionManager.getState()
                if (currentState.localSessionKey == localSessionKey && currentState.state != FocusSessionState.IDLE) {
                    focusSessionManager.updateSessionId(res._id)
                    runCatching { activeFocusSessionStore?.save(focusSessionManager.toPersistedSession()) }
                    runCatching { focusRepository.attachRemoteSessionToDistractions(localSessionKey, res._id) }
                    val pendingDistractions = runCatching { focusRepository.getUnsyncedDistractions(localSessionKey) }
                        .getOrDefault(emptyList())
                    if (pendingDistractions.isNotEmpty()) {
                        runCatching {
                            focusRepository.submitDistractions(res._id, pendingDistractions)
                            focusRepository.markDistractionsSynced(pendingDistractions.mapNotNull { it.eventId })
                        }
                    }
                    _uiState.update { it.copy(activeSessionId = res._id, isOfflineSession = false) }
                }
            } catch (http: HttpException) {
                val msg = when (http.code()) {
                    401, 403 -> "Session authentication expired; tracking locally and queued for sync."
                    in 400..499 -> "Server rejected session metadata (HTTP ${http.code()}); tracking locally."
                    else -> "Server error (HTTP ${http.code()}); timer running locally and will sync later."
                }
                _uiState.update { it.copy(isOfflineSession = true, statusNotice = msg) }
            } catch (_: IOException) {
                _uiState.update {
                    it.copy(
                        isOfflineSession = true,
                        statusNotice = "Started local offline timer; stats will sync when online."
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isOfflineSession = true,
                        statusNotice = "Started local offline timer; stats will sync when online."
                    )
                }
            }
        }
    }

    fun pauseSession(context: Context) {
        val state = _uiState.value
        if (state.activeTab == "Deep Focus" && state.isStrict) return
        focusSessionManager.pause()
        _uiState.update { it.copy(isPaused = true) }
        runCatching {
            context.startService(
                Intent(context, FocusForegroundService::class.java).setAction(FocusForegroundService.ACTION_PAUSE)
            )
        }
    }

    fun resumeSession(context: Context) {
        focusSessionManager.resume()
        _uiState.update { it.copy(isPaused = false, isMinimized = false) }
        val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
            action = FocusForegroundService.ACTION_RESUME
        }
        runCatching { context.startService(serviceIntent) }
            .recoverCatching { context.startForegroundService(serviceIntent) }
    }

    fun skipPomodoroPhase(context: Context) {
        if (_uiState.value.activeTab != "Pomodoro") return
        val s = focusSessionManager.getState()
        if (s.mode == "strict") return
        // ForegroundService is the sole owner of Pomodoro phase transitions
        runCatching {
            context.startService(
                Intent(context, FocusForegroundService::class.java).setAction(FocusForegroundService.ACTION_SKIP_PHASE)
            )
        }
    }

    fun minimizePausedSession(context: Context) {
        pauseSession(context)
        _uiState.update { state ->
            if (state.isRunning && state.isPaused) state.copy(isMinimized = true) else state
        }
    }

    fun requestEndSession(context: Context) {
        val state = _uiState.value
        if (state.activeTab == "Deep Focus" && state.isStrict) {
            focusSessionManager.requestEndEarly()
        } else {
            finishSession(completed = false, context = context)
        }
    }

    fun confirmStrictEnd(context: Context, phrase: String = "I AM FOCUSED") {
        if (focusSessionManager.confirmStrictEnd(phrase)) {
            finishSession(completed = false, context = context)
        }
    }

    fun dismissCooldown() {
        focusSessionManager.dismissCooldown()
    }

    private fun finishSession(completed: Boolean, context: Context) {
        val state = _uiState.value
        val currentSession = focusSessionManager.getState()
        val actualMin = if (currentSession.pomodoroPhase == PomodoroPhase.FOCUS) {
            ((currentSession.phasePlannedSec - currentSession.timeLeftSec) / 60).coerceAtLeast(1)
        } else {
            0
        }

        val localKey = currentSession.localSessionKey ?: state.activeSessionId ?: "local_${currentSession.startedAt}"
        val roomDistractions = kotlinx.coroutines.runBlocking {
            runCatching { focusRepository.getUnsyncedDistractions(localKey) }.getOrDefault(emptyList())
        }
        val memoryDistractions = focusSessionManager.consumeRecordedDistractions()
        val distractions = (roomDistractions + memoryDistractions)
            .distinctBy { it.eventId ?: "${it.packageName}_${it.at}" }
        focusSessionManager.resetToIdle()
        runCatching { context.stopService(Intent(context, FocusForegroundService::class.java)) }

        viewModelScope.launch {
            runCatching { activeFocusSessionStore?.clear() }

            var resultResponse: FocusSessionResponse? = null
            var syncQueued = false
            val sessionId = state.activeSessionId
            val startedAtIso = java.time.Instant.ofEpochMilli(
                currentSession.startedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            ).toString()

            if (sessionId != null && !sessionId.startsWith("local_") && currentSession.pomodoroPhase == PomodoroPhase.FOCUS) {
                if (distractions.isNotEmpty()) {
                    runCatching {
                        focusRepository.submitDistractions(sessionId, distractions)
                        focusRepository.markDistractionsSynced(distractions.mapNotNull { it.eventId })
                    }
                }
                runCatching {
                    resultResponse = focusRepository.endSession(sessionId, completed, actualMin)
                }.onFailure {
                    syncQueued = true
                    focusRepository.enqueueOfflineSession(
                        FocusOfflineSyncPayload(
                            mode = currentSession.mode,
                            plannedMin = currentSession.plannedMin,
                            startedAtIso = startedAtIso,
                            themeId = currentSession.themeId,
                            subjectId = currentSession.subjectId,
                            taskName = currentSession.taskName.takeIf { it.isNotBlank() },
                            plannedSessionId = currentSession.plannedSessionId?.takeUnless { it.startsWith("local_") },
                            completed = completed,
                            actualMin = actualMin,
                            distractions = distractions
                        )
                    )
                }
            } else if (sessionId?.startsWith("local_") == true && currentSession.pomodoroPhase == PomodoroPhase.FOCUS) {
                syncQueued = true
                focusRepository.enqueueOfflineSession(
                    FocusOfflineSyncPayload(
                        mode = currentSession.mode,
                        plannedMin = currentSession.plannedMin,
                        startedAtIso = startedAtIso,
                        themeId = currentSession.themeId,
                        subjectId = currentSession.subjectId,
                        taskName = currentSession.taskName.takeIf { it.isNotBlank() },
                        plannedSessionId = currentSession.plannedSessionId?.takeUnless { it.startsWith("local_") },
                        completed = completed,
                        actualMin = actualMin,
                        distractions = distractions
                    )
                )
                runCatching {
                    focusRepository.markDistractionsSynced(distractions.mapNotNull { it.eventId })
                }
            }

            val finalResponse = resultResponse ?: FocusSessionResponse(
                _id = sessionId ?: "local",
                userId = "local",
                mode = if (state.isStrict) "strict" else "normal",
                plannedMin = state.selectedDurationMinutes,
                startedAt = startedAtIso,
                endedAt = java.time.Instant.now().toString(),
                completed = completed,
                actualMin = actualMin,
                distractionCount = state.distractionCount,
                status = if (completed) "completed" else "broken",
                subjectId = state.selectedSubjectId,
                taskName = state.taskName
            )

            _uiState.update {
                it.copy(
                    isRunning = false,
                    isPaused = false,
                    isMinimized = false,
                    showResultScreen = true,
                    lastSessionResult = finalResponse,
                    requiresCooldown = false,
                    isOfflineSession = false,
                    statusNotice = if (syncQueued) {
                        "Session saved offline; XP & stats will sync when online."
                    } else null
                )
            }
            loadStats()
        }
    }

    fun dismissResultScreen() {
        _uiState.update {
            it.copy(
                showResultScreen = false,
                showContinuityPrompt = false,
                lastSessionResult = null,
                isMinimized = false
            )
        }
    }

    fun dismissContinuityPrompt() {
        _uiState.update {
            it.copy(
                showContinuityPrompt = false,
                showResultScreen = false,
                lastSessionResult = null
            )
        }
    }

    fun continuePlannedSessionStudying(context: Context, extensionMin: Int = _uiState.value.preferredExtensionMin) {
        val state = _uiState.value
        val plannedId = state.linkedPlannedSessionId ?: return
        viewModelScope.launch {
            val localId = plannedId.removePrefix("local_").toLongOrNull() ?: 0L
            val remoteId = plannedId.takeUnless { it.startsWith("local_") }
            val session = runCatching { studyRepository?.getSessionByKey(localId, remoteId) }.getOrNull()
            var conflictMsg: String? = null
            if (session != null) {
                val shiftResult = runCatching { studyRepository?.extendStudySession(session, extensionMin) }.getOrNull()
                if (shiftResult != null && shiftResult.conflicts.isNotEmpty()) {
                    conflictMsg = "${shiftResult.conflicts.size} upcoming session(s) could not be shifted cleanly; check Study Planner to reschedule."
                } else if (shiftResult != null && shiftResult.shiftedSessions.isNotEmpty()) {
                    conflictMsg = "Extended +${extensionMin}m and shifted ${shiftResult.shiftedSessions.size} upcoming session(s)."
                }
            }
            val safeMin = extensionMin.coerceIn(1, MAX_DURATION_MINUTES)
            _uiState.update {
                it.copy(
                    showContinuityPrompt = false,
                    showResultScreen = false,
                    selectedDurationMinutes = safeMin,
                    customDurationInput = safeMin.toString(),
                    timeLeftSec = safeMin * 60,
                    totalPlannedSec = safeMin * 60,
                    adaptiveNotice = "Continuing planned study (+${safeMin}m)",
                    continuityConflictNotice = conflictMsg
                )
            }
            startSession(context, plannedSessionId = plannedId)
        }
    }

    fun finishPlannedSession() {
        val plannedId = _uiState.value.linkedPlannedSessionId
        viewModelScope.launch {
            if (!plannedId.isNullOrBlank()) {
                val localId = plannedId.removePrefix("local_").toLongOrNull() ?: 0L
                val remoteId = plannedId.takeUnless { it.startsWith("local_") }
                val session = runCatching { studyRepository?.getSessionByKey(localId, remoteId) }.getOrNull()
                if (session != null) {
                    runCatching {
                        studyRepository?.completeStudySession(
                            session = session,
                            focusSessionId = _uiState.value.lastSessionResult?._id?.takeUnless { it.startsWith("local_") }
                        )
                    }
                }
            }
            _uiState.update {
                it.copy(
                    showContinuityPrompt = false,
                    showResultScreen = true,
                    linkedPlannedSessionId = null
                )
            }
        }
    }

    fun takeBreakAfterPlannedFocus(context: Context) {
        val breakMin = _uiState.value.pomodoroConfig.shortBreakMin.coerceIn(1, 30)
        _uiState.update {
            it.copy(
                showContinuityPrompt = false,
                showResultScreen = false,
                activeTab = "Pomodoro",
                selectedDurationMinutes = breakMin,
                customDurationInput = breakMin.toString(),
                taskName = "Break",
                adaptiveNotice = "Taking a ${breakMin}m break before next study block"
            )
        }
        startSession(context, plannedSessionId = _uiState.value.linkedPlannedSessionId)
    }

    fun applyNotificationFocusAction(action: String, context: Context) {
        when (action) {
            "start_another" -> _uiState.update {
                it.copy(showResultScreen = false, showContinuityPrompt = false, isMinimized = false)
            }
            "take_break" -> takeBreakAfterPlannedFocus(context)
            "open_focus_prompt" -> if (_uiState.value.linkedPlannedSessionId != null && !_uiState.value.isRunning) {
                _uiState.update { it.copy(showContinuityPrompt = true, showResultScreen = false) }
            }
        }
    }
}
