package com.example.clamhustel.feature.study.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.AvailabilityDto
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.feature.study.data.StudyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlanPreviewUiState(
    val sessions: List<SessionRequest> = emptyList(),
    val isLoading: Boolean = false,
    val isAccepted: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class PlanPreviewViewModel @Inject constructor(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlanPreviewUiState())
    val uiState: StateFlow<PlanPreviewUiState> = _uiState.asStateFlow()

    fun generatePreview() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                // Default availability: Mon-Fri 9am to 5pm
                val availability = (1..5).map { day ->
                    AvailabilityDto(day = day, startMin = 540, endMin = 1020)
                }
                val preview = studyRepository.generateAiPreview(horizonDays = 7, availability = availability)
                _uiState.update { it.copy(sessions = preview, isLoading = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to generate schedule") }
            }
        }
    }

    fun removeSession(index: Int) {
        _uiState.update { state ->
            val updated = state.sessions.toMutableList().apply { removeAt(index) }
            state.copy(sessions = updated)
        }
    }

    fun updateSessionTime(index: Int, startMin: Int, durationMin: Int) {
        _uiState.update { state ->
            val updated = state.sessions.toMutableList()
            if (index in updated.indices) {
                val current = updated[index]
                updated[index] = current.copy(startMin = startMin, durationMin = durationMin)
            }
            state.copy(sessions = updated)
        }
    }

    fun regenerate() {
        generatePreview()
    }

    fun acceptPreview(onAccepted: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                studyRepository.acceptAiPreview(_uiState.value.sessions)
                _uiState.update { it.copy(isLoading = false, isAccepted = true) }
                onAccepted()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to accept schedule") }
            }
        }
    }
}
