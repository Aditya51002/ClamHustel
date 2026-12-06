package com.example.clamhustel.feature.wellness.ui.learningprofile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LearningProfileUiState(
    val isLoading: Boolean = true,
    val peakFocusPeriod: String = "",
    val preferredSessionMin: Int = 25,
    val preferredBreakMin: Int = 5,
    val weeklyStudyHoursTarget: Int = 10
)

sealed class LearningProfileEvent {
    data class ShowSnackbar(val message: String) : LearningProfileEvent()
    object ProfileSaved : LearningProfileEvent()
}

@HiltViewModel
class LearningProfileViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LearningProfileUiState())
    val uiState: StateFlow<LearningProfileUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<LearningProfileEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    init {
        loadProfile()
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = wellnessRepository.getLearningProfile()) {
                is Result.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            peakFocusPeriod = result.data.peakFocusPeriod ?: "morning",
                            preferredSessionMin = result.data.preferredSessionMin ?: 25,
                            preferredBreakMin = result.data.preferredBreakMin ?: 5,
                            weeklyStudyHoursTarget = result.data.weeklyStudyHoursTarget ?: 10
                        )
                    }
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _eventFlow.emit(LearningProfileEvent.ShowSnackbar(result.message))
                }
            }
        }
    }

    fun onPeakFocusChanged(period: String) {
        _uiState.update { it.copy(peakFocusPeriod = period) }
    }

    fun onSessionMinChanged(minutes: Int) {
        _uiState.update { it.copy(preferredSessionMin = minutes) }
    }

    fun onBreakMinChanged(minutes: Int) {
        _uiState.update { it.copy(preferredBreakMin = minutes) }
    }

    fun onWeeklyHoursChanged(hours: Int) {
        _uiState.update { it.copy(weeklyStudyHoursTarget = hours) }
    }

    fun saveProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val state = _uiState.value
            val dto = LearningProfileDto(
                peakFocusPeriod = state.peakFocusPeriod,
                preferredSessionMin = state.preferredSessionMin,
                preferredBreakMin = state.preferredBreakMin,
                weeklyStudyHoursTarget = state.weeklyStudyHoursTarget
            )

            when (val result = wellnessRepository.updateLearningProfile(dto)) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _eventFlow.emit(LearningProfileEvent.ProfileSaved)
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _eventFlow.emit(LearningProfileEvent.ShowSnackbar(result.message))
                }
            }
        }
    }
}
