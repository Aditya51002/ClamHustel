package com.example.clamhustel.feature.wellness.ui.stress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.remote.StressAssessmentResponse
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

data class StressUiState(
    val isLoading: Boolean = false,
    val questions: List<String> = listOf(
        "In the last month, how often have you been upset because of something that happened unexpectedly?",
        "In the last month, how often have you felt that you were unable to control the important things in your life?",
        "In the last month, how often have you felt nervous and 'stressed'?",
        "In the last month, how often have you felt confident about your ability to handle your personal problems?",
        "In the last month, how often have you felt that things were going your way?",
        "In the last month, how often have you found that you could not cope with all the things that you had to do?",
        "In the last month, how often have you been able to control irritations in your life?",
        "In the last month, how often have you felt that you were on top of things?",
        "In the last month, how often have you been angered because of things that were outside of your control?",
        "In the last month, how often have you felt difficulties were piling up so high that you could not overcome them?"
    ),
    val currentQuestionIndex: Int = 0,
    val answers: MutableList<Int> = MutableList(10) { -1 }, // -1 means unanswered
    val result: StressAssessmentResponse? = null
)

sealed class StressEvent {
    data class ShowSnackbar(val message: String) : StressEvent()
    object AssessmentComplete : StressEvent()
}

@HiltViewModel
class StressViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(StressUiState())
    val uiState: StateFlow<StressUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<StressEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    fun answerQuestion(answerIndex: Int) {
        val state = _uiState.value
        val newAnswers = state.answers.toMutableList()
        newAnswers[state.currentQuestionIndex] = answerIndex

        if (state.currentQuestionIndex < state.questions.size - 1) {
            _uiState.update { it.copy(answers = newAnswers, currentQuestionIndex = state.currentQuestionIndex + 1) }
        } else {
            _uiState.update { it.copy(answers = newAnswers) }
            submitAssessment(newAnswers)
        }
    }

    private fun submitAssessment(answers: List<Int>) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = wellnessRepository.submitStressAssessment(answers)) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoading = false, result = result.data) }
                    _eventFlow.emit(StressEvent.AssessmentComplete)
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _eventFlow.emit(StressEvent.ShowSnackbar(result.message))
                }
            }
        }
    }

    fun reset() {
        _uiState.value = StressUiState()
    }
}
