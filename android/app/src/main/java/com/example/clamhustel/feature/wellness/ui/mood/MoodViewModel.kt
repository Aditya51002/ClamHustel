package com.example.clamhustel.feature.wellness.ui.mood

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse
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

data class MoodUiState(
    val isLoading: Boolean = false,
    val score: Int = 3,
    val selectedTags: List<String> = emptyList(),
    val note: String = "",
    val availableTags: List<String> = listOf("Happy", "Sad", "Stressed", "Relaxed", "Focused", "Tired", "Anxious", "Excited"),
    val summary: MoodSummaryResponse? = null
)

sealed class MoodEvent {
    data class ShowSnackbar(val message: String) : MoodEvent()
    object MoodLogged : MoodEvent()
}

@HiltViewModel
class MoodViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MoodUiState())
    val uiState: StateFlow<MoodUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<MoodEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    val moodHistory: StateFlow<List<MoodEntity>> = wellnessRepository.getLocalMoods()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        loadSummary()
    }

    private fun loadSummary() {
        viewModelScope.launch {
            when (val result = wellnessRepository.getMoodSummary(7)) {
                is Result.Success -> _uiState.update { it.copy(summary = result.data) }
                is Result.Error -> _eventFlow.emit(MoodEvent.ShowSnackbar(result.message))
            }
        }
    }

    fun onScoreChange(score: Int) {
        _uiState.update { it.copy(score = score) }
    }

    fun toggleTag(tag: String) {
        _uiState.update { state ->
            val tags = state.selectedTags.toMutableList()
            if (tags.contains(tag)) tags.remove(tag) else tags.add(tag)
            state.copy(selectedTags = tags)
        }
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note) }
    }

    fun logMood() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val state = _uiState.value
            when (val result = wellnessRepository.logMood(state.score, state.selectedTags, state.note)) {
                is Result.Success -> {
                    _uiState.update { it.copy(isLoading = false, score = 3, selectedTags = emptyList(), note = "") }
                    _eventFlow.emit(MoodEvent.MoodLogged)
                    loadSummary() // Refresh summary
                }
                is Result.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _eventFlow.emit(MoodEvent.ShowSnackbar(result.message))
                }
            }
        }
    }
}
