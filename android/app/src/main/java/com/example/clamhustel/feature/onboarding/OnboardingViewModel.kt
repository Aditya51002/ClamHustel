package com.example.clamhustel.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val peakFocusPeriod: String = "morning",
    val preferredSessionMin: Int = 25,
    val preferredBreakMin: Int = 5,
    val weeklyStudyHoursTarget: Int = 10,
    val isLoading: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val userPreferencesManager: UserPreferencesManager,
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onPeakFocusChanged(period: String) {
        _uiState.update { it.copy(peakFocusPeriod = period) }
    }

    fun onSessionMinChanged(min: Int) {
        _uiState.update { it.copy(preferredSessionMin = min) }
    }

    fun onBreakMinChanged(min: Int) {
        _uiState.update { it.copy(preferredBreakMin = min) }
    }

    fun onWeeklyHoursChanged(hours: Int) {
        _uiState.update { it.copy(weeklyStudyHoursTarget = hours) }
    }

    fun finishOnboarding(onFinished: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val state = _uiState.value
            val dto = LearningProfileDto(
                peakFocusPeriod = state.peakFocusPeriod,
                preferredSessionMin = state.preferredSessionMin,
                preferredBreakMin = state.preferredBreakMin,
                weeklyStudyHoursTarget = state.weeklyStudyHoursTarget
            )
            wellnessRepository.updateLearningProfile(dto)
            userPreferencesManager.setOnboardingCompleted(true)
            _uiState.update { it.copy(isLoading = false) }
            onFinished()
        }
    }
}
