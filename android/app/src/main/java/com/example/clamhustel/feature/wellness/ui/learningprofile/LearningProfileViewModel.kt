package com.example.clamhustel.feature.wellness.ui.learningprofile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LearningProfileContent(
    val peakFocusPeriod: String = "morning",
    val preferredSessionMin: Int = 25,
    val preferredBreakMin: Int = 5,
    val weeklyStudyHoursTarget: Int = 10,
    val isSaving: Boolean = false
)

sealed class LearningProfileEvent {
    data class ShowSnackbar(val message: String) : LearningProfileEvent()
    object ProfileSaved : LearningProfileEvent()
}

@HiltViewModel
class LearningProfileViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _contentState = MutableStateFlow(LearningProfileContent())
    private val _uiState = MutableStateFlow<UiState<LearningProfileContent>>(UiState.Loading)
    val uiState: StateFlow<UiState<LearningProfileContent>> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<LearningProfileEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            when (val result = wellnessRepository.getLearningProfile()) {
                is Result.Success -> {
                    val content = LearningProfileContent(
                        peakFocusPeriod = result.data.peakFocusPeriod ?: "morning",
                        preferredSessionMin = result.data.preferredSessionMin ?: 25,
                        preferredBreakMin = result.data.preferredBreakMin ?: 5,
                        weeklyStudyHoursTarget = result.data.weeklyStudyHoursTarget ?: 10
                    )
                    _contentState.value = content
                    _uiState.value = UiState.Content(content)
                }
                is Result.Error -> {
                    _uiState.value = UiState.Error(result.message) { loadProfile() }
                    _eventFlow.emit(LearningProfileEvent.ShowSnackbar(result.message))
                }
            }
        }
    }

    fun onPeakFocusChanged(period: String) {
        _contentState.update { it.copy(peakFocusPeriod = period) }
        _uiState.value = UiState.Content(_contentState.value)
    }

    fun onSessionMinChanged(minutes: Int) {
        _contentState.update { it.copy(preferredSessionMin = minutes) }
        _uiState.value = UiState.Content(_contentState.value)
    }

    fun onBreakMinChanged(minutes: Int) {
        _contentState.update { it.copy(preferredBreakMin = minutes) }
        _uiState.value = UiState.Content(_contentState.value)
    }

    fun onWeeklyHoursChanged(hours: Int) {
        _contentState.update { it.copy(weeklyStudyHoursTarget = hours) }
        _uiState.value = UiState.Content(_contentState.value)
    }

    fun saveProfile() {
        viewModelScope.launch {
            _contentState.update { it.copy(isSaving = true) }
            _uiState.value = UiState.Content(_contentState.value)
            val state = _contentState.value
            val dto = LearningProfileDto(
                peakFocusPeriod = state.peakFocusPeriod,
                preferredSessionMin = state.preferredSessionMin,
                preferredBreakMin = state.preferredBreakMin,
                weeklyStudyHoursTarget = state.weeklyStudyHoursTarget
            )

            when (val result = wellnessRepository.updateLearningProfile(dto)) {
                is Result.Success -> {
                    _contentState.update { it.copy(isSaving = false) }
                    _uiState.value = UiState.Content(_contentState.value)
                    _eventFlow.emit(LearningProfileEvent.ProfileSaved)
                }
                is Result.Error -> {
                    _contentState.update { it.copy(isSaving = false) }
                    _uiState.value = UiState.Content(_contentState.value)
                    _eventFlow.emit(LearningProfileEvent.ShowSnackbar(result.message))
                }
            }
        }
    }
}
