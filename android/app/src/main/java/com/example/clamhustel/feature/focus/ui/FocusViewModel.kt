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
    val selectedThemeId: String = "default",
    val selectedTaskId: String? = null,
    val selectedSubjectId: String? = null,
    val isStrict: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    val focusStats: FocusStatsDto? = null,
    val statsLoading: Boolean = false,
    val statsError: String? = null,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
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
        val min = input.toIntOrNull() ?: 25
        _uiState.update { it.copy(customDurationInput = input, selectedDurationMinutes = min, timeLeftSec = min * 60, totalPlannedSec = min * 60) }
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
        if (state.activeTab == "Deep Focus" && !PermissionHelper.canStartBlocking(context)) {
            _uiState.update { it.copy(showPermissionWizard = true, permissionStep = 0) }
            return
        }

        viewModelScope.launch {
            try {
                val mode = if (state.activeTab == "Deep Focus" && state.isStrict) "strict" else "normal"
                val res = focusRepository.startSession(mode, state.selectedDurationMinutes, state.selectedThemeId)

                val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                    putExtra("TIME_LEFT", state.selectedDurationMinutes * 60)
                    putExtra("TASK_NAME", state.selectedTaskId ?: "Focus Session")
                }
                context.startForegroundService(serviceIntent)

                _uiState.update {
                    it.copy(
                        activeSessionId = res._id,
                        isRunning = true,
                        isPaused = false,
                        timeLeftSec = state.selectedDurationMinutes * 60,
                        totalPlannedSec = state.selectedDurationMinutes * 60,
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
                        timeLeftSec = state.selectedDurationMinutes * 60,
                        totalPlannedSec = state.selectedDurationMinutes * 60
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

    fun pauseSession() {
        if (_uiState.value.activeTab == "Deep Focus" && _uiState.value.isStrict) return
        _uiState.update { it.copy(isPaused = true) }
    }

    fun resumeSession() {
        _uiState.update { it.copy(isPaused = false) }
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
                    showResultScreen = true,
                    lastSessionResult = resultResponse,
                    requiresCooldown = false
                )
            }
            loadStats()
        }
    }

    fun dismissResultScreen() {
        _uiState.update { it.copy(showResultScreen = false, lastSessionResult = null) }
    }
}
