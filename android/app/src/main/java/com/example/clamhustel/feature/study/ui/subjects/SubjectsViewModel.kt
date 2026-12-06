package com.example.clamhustel.feature.study.ui.subjects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubjectsUiState(
    val subjects: List<SubjectEntity> = emptyList(),
    val isSheetOpen: Boolean = false,
    val editingSubject: SubjectEntity? = null,
    val name: String = "",
    val color: String = "#4F46E5",
    val difficulty: Int = 3,
    val examDate: Long? = null
)

@HiltViewModel
class SubjectsViewModel @Inject constructor(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SubjectsUiState())
    val uiState: StateFlow<SubjectsUiState> = combine(
        _uiState,
        studyRepository.subjects
    ) { state, subjects ->
        state.copy(subjects = subjects)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SubjectsUiState())

    fun openAddSheet() {
        _uiState.update {
            it.copy(
                isSheetOpen = true,
                editingSubject = null,
                name = "",
                color = "#4F46E5",
                difficulty = 3,
                examDate = null
            )
        }
    }

    fun openEditSheet(subject: SubjectEntity) {
        _uiState.update {
            it.copy(
                isSheetOpen = true,
                editingSubject = subject,
                name = subject.name,
                color = subject.color,
                difficulty = subject.difficulty,
                examDate = subject.examDate
            )
        }
    }

    fun closeSheet() {
        _uiState.update { it.copy(isSheetOpen = false, editingSubject = null) }
    }

    fun onNameChange(name: String) {
        _uiState.update { it.copy(name = name) }
    }

    fun onColorChange(color: String) {
        _uiState.update { it.copy(color = color) }
    }

    fun onDifficultyChange(difficulty: Int) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun onExamDateChange(examDate: Long?) {
        _uiState.update { it.copy(examDate = examDate) }
    }

    fun saveSubject() {
        val state = _uiState.value
        if (state.name.isBlank()) return
        viewModelScope.launch {
            if (state.editingSubject != null) {
                studyRepository.updateSubject(
                    state.editingSubject.copy(
                        name = state.name,
                        color = state.color,
                        difficulty = state.difficulty,
                        examDate = state.examDate
                    )
                )
            } else {
                studyRepository.addSubject(
                    name = state.name,
                    color = state.color,
                    difficulty = state.difficulty,
                    examDate = state.examDate
                )
            }
            closeSheet()
        }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            studyRepository.deleteSubject(subject)
        }
    }
}
