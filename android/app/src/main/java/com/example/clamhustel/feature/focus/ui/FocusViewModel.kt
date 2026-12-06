package com.example.clamhustel.feature.focus.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.feature.focus.data.FocusRepository
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.domain.PomodoroEngine
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import com.example.clamhustel.feature.focus.service.FocusForegroundService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FocusUiState(
    val activeTab: String = "Pomodoro",
    val selectedDurationMinutes: Int = 25,
    val customDurationInput: String = "25",
    val taskName: String = "",
    val selectedThemeId: String = "default",
    val selectedSubjectId: String? = null,
    val isStrict: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val focusStats: FocusStatsDto? = null,
    val statsLoading: Boolean = false,
    val statsError: String? = null,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isMinimized: Boolean = false,
    val activeSessionId: String? = null,
    val timeLeftSec: Int = 25 * 60,
    val totalPlannedSec: Int = 25 * 60,
    val distractionCount: Int = 0,
    val requiresCooldown: Boolean = false,
    val showPermissionWizard: Boolean = false,
    val permissionStep: Int = 0,
    val showAppPicker: Boolean = false,
    val showResultScreen: Boolean = false,
    val lastSessionResult: FocusSessionResponse? = null,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val focusRepository: FocusRepository
) : ViewModel() {
    private companion object {
        const val MAX_DURATION_MINUTES = Int.MAX_VALUE / 60
    }

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private val pomodoroEngine = PomodoroEngine()

    init {
        loadStats()
        viewModelScope.launch {
            focusRepository.blockedAppsFlow.collect { apps ->
                _uiState.update { it.copy(blockedApps = apps) }
            }
        }
        viewModelScope.launch {
            focusRepository.focusThemeFlow.collect { theme ->
                _uiState.update { it.copy(selectedThemeId = theme) }
            }
        }
        viewModelScope.launch {
            focusRepository.pomodoroFocusMinFlow.collect { focusMinutes ->
                if (focusMinutes in 1..MAX_DURATION_MINUTES) {
                    _uiState.update { state ->
                        if (state.customDurationInput == "25" && state.selectedDurationMinutes == 25) {
                            state.copy(
                                selectedDurationMinutes = focusMinutes,
                                customDurationInput = focusMinutes.toString(),
                                timeLeftSec = focusMinutes * 60,
                                totalPlannedSec = focusMinutes * 60
                            )
                        } else state
                    }
                }
            }
        }
    }

    fun loadStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(statsLoading = true, statsError = null) }
            try {
                val stats = focusRepository.getStats(7)
                _uiState.update { it.copy(focusStats = stats, statsLoading = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(statsError = e.localizedMessage ?: "Failed to load stats", statsLoading = false) }
            }
        }
    }

    fun setActiveTab(tab: String) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun selectDuration(min: Int) {
        _uiState.update { it.copy(selectedDurationMinutes = min, customDurationInput = min.toString(), timeLeftSec = min * 60, totalPlannedSec = min * 60) }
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

    fun setTheme(themeId: String) {
        _uiState.update { it.copy(selectedThemeId = themeId) }
        viewModelScope.launch {
            focusRepository.updateFocusTheme(themeId)
        }
    }

    fun setStrict(strict: Boolean, context: Context) {
        if (strict && !PermissionHelper.canStartBlocking(context)) {
            _uiState.update { it.copy(showPermissionWizard = true, permissionStep = 0, isStrict = true) }
        } else {
            _uiState.update { it.copy(isStrict = strict) }
        }
    }

    fun setBlockedApps(apps: Set<String>) {
        _uiState.update { it.copy(blockedApps = apps) }
        viewModelScope.launch {
            focusRepository.updateBlockedApps(apps)
        }
    }

    fun openAppPicker(open: Boolean) {
        _uiState.update { it.copy(showAppPicker = open) }
    }

    fun dismissPermissionWizard() {
        _uiState.update { it.copy(showPermissionWizard = false) }
    }

    fun nextPermissionStep() {
        if (_uiState.value.permissionStep < 3) {
            _uiState.update { it.copy(permissionStep = _uiState.value.permissionStep + 1) }
        } else {
            _uiState.update { it.copy(showPermissionWizard = false) }
        }
    }

    fun startSession(context: Context) {
        val state = _uiState.value
        val durationMinutes = state.customDurationInput.toIntOrNull()
            ?.takeIf { it in 1..MAX_DURATION_MINUTES } ?: return
        if (state.activeTab == "Deep Focus" && !PermissionHelper.canStartBlocking(context)) {
            _uiState.update { it.copy(showPermissionWizard = true, permissionStep = 0) }
            return
        }

        viewModelScope.launch {
            try {
                val mode = if (state.activeTab == "Deep Focus" && state.isStrict) "strict" else "normal"
                val res = focusRepository.startSession(mode, durationMinutes, state.selectedThemeId)

                val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                    putExtra("TIME_LEFT", durationMinutes * 60)
                    putExtra("TASK_NAME", state.taskName.ifBlank { context.getString(com.example.clamhustel.R.string.focus_session_default_name) })
                }
                context.startForegroundService(serviceIntent)

                _uiState.update {
                    it.copy(
                        activeSessionId = res._id,
                        isRunning = true,
                        isPaused = false,
                        isMinimized = false,
                        timeLeftSec = durationMinutes * 60,
                        totalPlannedSec = durationMinutes * 60,
                        distractionCount = 0
                    )
                }
                startTimer(context)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        activeSessionId = "local_${System.currentTimeMillis()}",
                        isRunning = true,
                        isPaused = false,
                        isMinimized = false,
                        timeLeftSec = durationMinutes * 60,
                        totalPlannedSec = durationMinutes * 60
                    )
                }
                startTimer(context)
            }
        }
    }

    private fun startTimer(context: Context) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _uiState.value
                if (current.isRunning && !current.isPaused) {
                    if (current.timeLeftSec > 1) {
                        _uiState.update { it.copy(timeLeftSec = it.timeLeftSec - 1) }
                    } else {
                        finishSession(completed = true, context = context)
                        break
                    }
                }
            }
        }
    }

    fun pauseSession(context: Context) {
        if (_uiState.value.activeTab == "Deep Focus" && _uiState.value.isStrict) return
        _uiState.update { it.copy(isPaused = true) }
        context.startService(
            Intent(context, FocusForegroundService::class.java).setAction(FocusForegroundService.ACTION_PAUSE)
        )
    }

    fun resumeSession(context: Context) {
        _uiState.update { it.copy(isPaused = false, isMinimized = false) }
        context.startService(
            Intent(context, FocusForegroundService::class.java).setAction(FocusForegroundService.ACTION_RESUME)
        )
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
            _uiState.update { it.copy(requiresCooldown = true) }
        } else {
            finishSession(completed = false, context = context)
        }
    }

    fun confirmStrictEnd(context: Context) {
        finishSession(completed = false, context = context)
    }

    fun dismissCooldown() {
        _uiState.update { it.copy(requiresCooldown = false) }
    }

    private fun finishSession(completed: Boolean, context: Context) {
        timerJob?.cancel()
        val state = _uiState.value
        val actualMin = (state.totalPlannedSec - state.timeLeftSec) / 60

        val serviceIntent = Intent(context, FocusForegroundService::class.java)
        context.stopService(serviceIntent)

        viewModelScope.launch {
            var resultResponse: FocusSessionResponse? = null
            if (state.activeSessionId != null && !state.activeSessionId.startsWith("local_")) {
                try {
                    resultResponse = focusRepository.endSession(state.activeSessionId, completed, maxOf(1, actualMin))
                } catch (_: Exception) {}
            }

            if (resultResponse == null) {
                resultResponse = FocusSessionResponse(
                    _id = state.activeSessionId ?: "local",
                    userId = "user",
                    mode = if (state.isStrict) "strict" else "normal",
                    plannedMin = state.selectedDurationMinutes,
                    startedAt = java.time.Instant.now().toString(),
                    endedAt = java.time.Instant.now().toString(),
                    completed = completed,
                    actualMin = maxOf(1, actualMin),
                    distractionCount = state.distractionCount
                )
            }

            _uiState.update {
                it.copy(
                    isRunning = false,
                    isPaused = false,
                    isMinimized = false,
                    showResultScreen = true,
                    lastSessionResult = resultResponse,
                    requiresCooldown = false
                )
            }
            loadStats()
        }
    }

    fun dismissResultScreen() {
        _uiState.update {
            it.copy(showResultScreen = false, lastSessionResult = null, isMinimized = false)
        }
    }
}
