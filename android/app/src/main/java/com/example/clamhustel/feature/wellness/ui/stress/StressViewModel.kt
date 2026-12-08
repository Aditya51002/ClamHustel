package com.example.clamhustel.feature.wellness.ui.stress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.remote.StressAssessmentResponse
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StressUiContent(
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
    val answers: MutableList<Int> = MutableList(10) { -1 },
    val result: StressAssessmentResponse? = null,
    val isSubmitting: Boolean = false
)

sealed class StressEvent {
    data class ShowSnackbar(val message: String) : StressEvent()
    object AssessmentComplete : StressEvent()
}

@HiltViewModel
class StressViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _contentState = MutableStateFlow(StressUiContent())
    val uiState: StateFlow<UiState<StressUiContent>> = _contentState
        .map { UiState.Content(it) as UiState<StressUiContent> }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Content(StressUiContent()))

    private val _eventFlow = MutableSharedFlow<StressEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    fun answerQuestion(answerIndex: Int) {
        val state = _contentState.value
        val newAnswers = state.answers.toMutableList()
        newAnswers[state.currentQuestionIndex] = answerIndex

        if (state.currentQuestionIndex < state.questions.size - 1) {
            _contentState.update { it.copy(answers = newAnswers, currentQuestionIndex = state.currentQuestionIndex + 1) }
        } else {
            _contentState.update { it.copy(answers = newAnswers) }
            submitAssessment(newAnswers)
        }
    }

    fun previousQuestion() {
        _contentState.update { it.copy(currentQuestionIndex = (it.currentQuestionIndex - 1).coerceAtLeast(0)) }
    }

    private fun submitAssessment(answers: List<Int>) {
        viewModelScope.launch {
            _contentState.update { it.copy(isSubmitting = true) }
            when (val result = wellnessRepository.submitStressAssessment(answers)) {
                is Result.Success -> {
                    _contentState.update { it.copy(isSubmitting = false, result = result.data) }
                    _eventFlow.emit(StressEvent.AssessmentComplete)
                }
                is Result.Error -> {
                    _contentState.update { it.copy(isSubmitting = false) }
                    _eventFlow.emit(StressEvent.ShowSnackbar(result.message))
                }
            }
        }
    }

    fun reset() {
        _contentState.value = StressUiContent()
    }
}
