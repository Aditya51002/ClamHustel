package com.example.clamhustel.feature.wellness.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class JournalUiState(
    val isLoading: Boolean = false,
    val isEditing: Boolean = false,
    val title: String = "",
    val body: String = "",
    val mood: String = ""
)

sealed class JournalEvent {
    data class ShowSnackbar(val message: String) : JournalEvent()
    object EntrySaved : JournalEvent()
}

@HiltViewModel
class JournalViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(JournalUiState())
    val uiState: StateFlow<JournalUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<JournalEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    val journals: StateFlow<List<JournalEntity>> = wellnessRepository.getLocalJournals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onTitleChange(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun onBodyChange(body: String) {
        _uiState.update { it.copy(body = body) }
    }

    fun onMoodChange(mood: String) {
        _uiState.update { it.copy(mood = mood) }
    }

    fun setIsEditing(editing: Boolean) {
        _uiState.update { it.copy(isEditing = editing) }
    }

    fun saveJournal() {
        val state = _uiState.value
        if (state.body.isBlank()) {
            viewModelScope.launch { _eventFlow.emit(JournalEvent.ShowSnackbar("Body cannot be empty")) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = wellnessRepository.logJournal(
                title = state.title.takeIf { it.isNotBlank() },
                body = state.body,
                mood = state.mood.takeIf { it.isNotBlank() }
            )) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoading = false, isEditing = false, title = "", body = "", mood = "") }
                    _eventFlow.emit(JournalEvent.EntrySaved)
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _eventFlow.emit(JournalEvent.ShowSnackbar(result.message))
                }
            }
        }
    }
}
