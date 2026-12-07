package com.example.clamhustel.feature.study.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class PlanUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val sessions: List<StudySessionEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val isAddSheetOpen: Boolean = false,
    val subjectId: String = "",
    val startMin: Int = 540, // 09:00
    val durationMin: Int = 60,
    val goal: String = "",
    val overlapError: String? = null
)

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlanUiState())
    val uiState: StateFlow<PlanUiState> = combine(
        _uiState,
        studyRepository.sessions,
        studyRepository.subjects
    ) { state, sessions, subjects ->
        val dateStr = state.selectedDate.format(DateTimeFormatter.ISO_DATE)
        val daySessions = sessions.filter { it.date == dateStr }
        state.copy(sessions = daySessions, subjects = subjects)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlanUiState())

    fun setSelectedDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun openAddSheet() {
        val defaultSubjectId = uiState.value.subjects.firstOrNull()?.let { it.remoteId ?: it.localId.toString() } ?: ""
        _uiState.update {
            it.copy(
                isAddSheetOpen = true,
                subjectId = defaultSubjectId,
                startMin = 540,
                durationMin = 60,
                goal = "",
                overlapError = null
            )
        }
    }

    fun closeAddSheet() {
        _uiState.update { it.copy(isAddSheetOpen = false, overlapError = null) }
    }

    fun onSubjectChange(subjectId: String) {
        _uiState.update { it.copy(subjectId = subjectId) }
    }

    fun onStartMinChange(startMin: Int) {
        _uiState.update { it.copy(startMin = startMin, overlapError = null) }
    }

    fun onDurationChange(durationMin: Int) {
        _uiState.update { it.copy(durationMin = durationMin, overlapError = null) }
    }

    fun onGoalChange(goal: String) {
        _uiState.update { it.copy(goal = goal) }
    }

    fun saveManualSession() {
        val state = _uiState.value
        if (state.subjectId.isBlank()) return

        val newStart = state.startMin
        val newEnd = state.startMin + state.durationMin

        // Check overlap against the active day's combined sessions
        val hasOverlap = uiState.value.sessions.any { s ->
            val sStart = s.startMin
            val sEnd = s.startMin + s.durationMin
            !(newEnd <= sStart || newStart >= sEnd)
        }

        if (hasOverlap) {
            _uiState.update { it.copy(overlapError = "Time slot overlaps with an existing study session.") }
            return
        }

        viewModelScope.launch {
            studyRepository.addSession(
                StudySessionEntity(
                    subjectId = state.subjectId,
                    taskId = null,
                    date = state.selectedDate.format(DateTimeFormatter.ISO_DATE),
                    startMin = state.startMin,
                    durationMin = state.durationMin,
                    goal = state.goal,
                    source = "manual",
                    done = false
                )
            )
            closeAddSheet()
        }
    }

    fun toggleSessionDone(session: StudySessionEntity) {
        viewModelScope.launch {
            studyRepository.updateSession(session.copy(done = !session.done))
        }
    }

    fun deleteSession(session: StudySessionEntity) {
        viewModelScope.launch {
            studyRepository.deleteSession(session)
        }
    }
}
