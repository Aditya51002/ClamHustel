package com.example.clamhustel.feature.wellness.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JournalEditorState(
    val isEditing: Boolean = false,
    val title: String = "",
    val body: String = "",
    val mood: String = "",
    val isSaving: Boolean = false
)

sealed class JournalEvent {
    data class ShowSnackbar(val message: String) : JournalEvent()
    object EntrySaved : JournalEvent()
}

@HiltViewModel
class JournalViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _editorState = MutableStateFlow(JournalEditorState())
    val editorState: StateFlow<JournalEditorState> = _editorState.asStateFlow()

    val uiState: StateFlow<UiState<List<JournalEntity>>> = wellnessRepository.getLocalJournals()
        .map { list ->
            if (list.isEmpty()) UiState.Empty else UiState.Content(list)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _eventFlow = MutableSharedFlow<JournalEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    fun onTitleChange(title: String) {
        _editorState.update { it.copy(title = title) }
    }

    fun onBodyChange(body: String) {
        _editorState.update { it.copy(body = body) }
    }

    fun onMoodChange(mood: String) {
        _editorState.update { it.copy(mood = mood) }
    }

    fun setIsEditing(editing: Boolean) {
        _editorState.update { it.copy(isEditing = editing) }
    }

    fun saveJournal() {
        val state = _editorState.value
        if (state.body.isBlank()) {
            viewModelScope.launch { _eventFlow.emit(JournalEvent.ShowSnackbar("Body cannot be empty")) }
            return
        }

        viewModelScope.launch {
            _editorState.update { it.copy(isSaving = true) }
            when (val result = wellnessRepository.logJournal(
                title = state.title.takeIf { it.isNotBlank() },
                body = state.body,
                mood = state.mood.takeIf { it.isNotBlank() }
            )) {
                is Result.Success -> {
                    _editorState.update { it.copy(isSaving = false, isEditing = false, title = "", body = "", mood = "") }
                    _eventFlow.emit(JournalEvent.EntrySaved)
                }
                is Result.Error -> {
                    _editorState.update { it.copy(isSaving = false) }
                    _eventFlow.emit(JournalEvent.ShowSnackbar(result.message))
                }
            }
        }
    }

    fun refresh() {}
}
