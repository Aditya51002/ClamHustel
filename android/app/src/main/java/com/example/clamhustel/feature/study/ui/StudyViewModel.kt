package com.example.clamhustel.feature.study.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StudyData(
    val subjects: List<SubjectEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val isAdding: Boolean = false,
    val newTitle: String = ""
)

@HiltViewModel
class StudyViewModel @Inject constructor(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val _studyState = MutableStateFlow(StudyData())

    val uiState: StateFlow<UiState<StudyData>> = combine(
        _studyState,
        studyRepository.subjects,
        studyRepository.tasks
    ) { state, subjects, tasks ->
        if (subjects.isEmpty() && tasks.isEmpty()) {
            UiState.Empty
        } else {
            UiState.Content(state.copy(subjects = subjects, tasks = tasks))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    fun onNewTitleChange(title: String) {
        _studyState.update { it.copy(newTitle = title) }
    }

    fun addTask() {
        val title = _studyState.value.newTitle
        if (title.isBlank()) return
        viewModelScope.launch {
            _studyState.update { it.copy(isAdding = true) }
            studyRepository.addTask(title)
            _studyState.update { it.copy(isAdding = false, newTitle = "") }
        }
    }

    fun refresh() {}
}
