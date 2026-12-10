package com.example.clamhustel.feature.study.ui.quizzes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.QuizAttemptResultDto
import com.example.clamhustel.core.network.QuizDto
import com.example.clamhustel.core.network.QuizResultResponse
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizzesUiState(
    val subjects: List<SubjectEntity> = emptyList(),
    val quizzes: List<QuizDto> = emptyList(),
    val quizResults: QuizResultResponse? = null,
    val selectedSubjectId: String = "",
    val topic: String = "",
    val difficulty: Int = 3,
    val questionCount: Int = 5,
    val isGenerating: Boolean = false,
    val generationFailed: Boolean = false,
    val currentQuiz: QuizDto? = null,
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: MutableMap<Int, Int> = mutableMapOf(),
    val lastAttemptResult: QuizAttemptResultDto? = null,
    val startTime: Long = 0L
)

@HiltViewModel
class QuizzesViewModel @Inject constructor(
    private val studyRepository: StudyRepository,
    private val offlineSyncCoordinator: OfflineSyncCoordinator? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizzesUiState())
    val uiState: StateFlow<QuizzesUiState> = _uiState.asStateFlow()

    init {
        loadData()
        offlineSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.syncCompletedEvents.collect { summary ->
                    if (summary.syncedOps > 0) loadData()
                }
            }
        }
    }

    fun loadData() {
        viewModelScope.launch {
            studyRepository.subjects.collect { subjects ->
                _uiState.update {
                    it.copy(
                        subjects = subjects,
                        selectedSubjectId = if (it.selectedSubjectId.isBlank() && subjects.isNotEmpty()) {
                            subjects.first().remoteId ?: subjects.first().localId.toString()
                        } else {
                            it.selectedSubjectId
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            try {
                val results = studyRepository.getQuizResults()
                val quizzes = studyRepository.getQuizzes()
                _uiState.update { it.copy(quizResults = results, quizzes = quizzes) }
            } catch (_: Exception) {}
        }
    }

    fun onSubjectSelected(subjectId: String) {
        _uiState.update { it.copy(selectedSubjectId = subjectId, generationFailed = false) }
    }

    fun onTopicChange(topic: String) {
        _uiState.update { it.copy(topic = topic, generationFailed = false) }
    }

    fun onDifficultyChange(difficulty: Int) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun onQuestionCountChange(count: Int) {
        _uiState.update { it.copy(questionCount = count) }
    }

    fun generateQuiz(onReady: () -> Unit) {
        val state = _uiState.value
        if (state.selectedSubjectId.isBlank() || state.topic.isBlank()) return
        val subject = state.subjects.find { (it.remoteId ?: it.localId.toString()) == state.selectedSubjectId } ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, generationFailed = false) }
            try {
                val quiz = studyRepository.generateQuiz(
                    subjectId = state.selectedSubjectId,
                    subjectName = subject.name,
                    topic = state.topic,
                    difficulty = state.difficulty,
                    count = state.questionCount
                )
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        currentQuiz = quiz,
                        currentQuestionIndex = 0,
                        selectedAnswers = mutableMapOf(),
                        lastAttemptResult = null,
                        startTime = System.currentTimeMillis()
                    )
                }
                onReady()
            } catch (_: Exception) {
                _uiState.update { it.copy(isGenerating = false, generationFailed = true) }
            }
        }
    }

    fun selectAnswer(questionIndex: Int, optionIndex: Int) {
        // A new map is required: mutating the old one makes an "equal" state that StateFlow never emits.
        _uiState.update {
            it.copy(selectedAnswers = (it.selectedAnswers + (questionIndex to optionIndex)).toMutableMap())
        }
    }

    fun nextQuestion() {
        _uiState.update {
            val maxIndex = (it.currentQuiz?.questions?.size ?: 1) - 1
            if (it.currentQuestionIndex < maxIndex) {
                it.copy(currentQuestionIndex = it.currentQuestionIndex + 1)
            } else {
                it
            }
        }
    }

    fun previousQuestion() {
        _uiState.update {
            if (it.currentQuestionIndex > 0) {
                it.copy(currentQuestionIndex = it.currentQuestionIndex - 1)
            } else {
                it
            }
        }
    }

    fun submitQuiz(onSubmitted: () -> Unit) {
        val state = _uiState.value
        val quiz = state.currentQuiz ?: return
        val durationSec = ((System.currentTimeMillis() - state.startTime) / 1000).toInt().coerceAtLeast(1)
        val answers = (0 until quiz.questions.size).map { state.selectedAnswers[it] ?: 0 }

        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true) }
            try {
                val result = studyRepository.submitQuizAttempt(quiz._id, answers, durationSec)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        lastAttemptResult = result
                    )
                }
                onSubmitted()
            } catch (_: Exception) {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }
}
