package com.example.clamhustel.feature.wellness.ui.mood

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MoodContentData(
    val score: Int = 3,
    val selectedTags: List<String> = emptyList(),
    val note: String = "",
    val availableTags: List<String> = listOf("Happy", "Sad", "Stressed", "Relaxed", "Focused", "Tired", "Anxious", "Excited"),
    val summary: MoodSummaryResponse? = null,
    val history: List<MoodEntity> = emptyList(),
    val isLogging: Boolean = false
)

sealed class MoodEvent {
    data class ShowSnackbar(val message: String) : MoodEvent()
    object MoodLogged : MoodEvent()
}

@HiltViewModel
class MoodViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _contentState = MutableStateFlow(MoodContentData())

    val uiState: StateFlow<UiState<MoodContentData>> = combine(
        _contentState,
        wellnessRepository.getLocalMoods()
    ) { state, history ->
        UiState.Content(state.copy(history = history))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState.Loading)

    private val _eventFlow = MutableSharedFlow<MoodEvent>()
    val eventFlow = _eventFlow.asSharedFlow()

    init {
        loadSummary()
    }

    fun loadData() {
        loadSummary()
    }

    private fun loadSummary() {
        viewModelScope.launch {
            when (val result = wellnessRepository.getMoodSummary(7)) {
                is Result.Success -> _contentState.update { it.copy(summary = result.data) }
                is Result.Error -> _eventFlow.emit(MoodEvent.ShowSnackbar(result.message))
            }
        }
    }

    fun onScoreChange(score: Int) {
        _contentState.update { it.copy(score = score) }
    }

    fun toggleTag(tag: String) {
        _contentState.update { state ->
            val tags = state.selectedTags.toMutableList()
            if (tags.contains(tag)) tags.remove(tag) else tags.add(tag)
            state.copy(selectedTags = tags)
        }
    }

    fun onNoteChange(note: String) {
        _contentState.update { it.copy(note = note) }
    }

    fun logMood() {
        viewModelScope.launch {
            _contentState.update { it.copy(isLogging = true) }
            val state = _contentState.value
            when (val result = wellnessRepository.logMood(state.score, state.selectedTags, state.note)) {
                is Result.Success -> {
                    _contentState.update { it.copy(isLogging = false, score = 3, selectedTags = emptyList(), note = "") }
                    _eventFlow.emit(MoodEvent.MoodLogged)
                    loadSummary()
                }
                is Result.Error -> {
                    _contentState.update { it.copy(isLogging = false) }
                    _eventFlow.emit(MoodEvent.ShowSnackbar(result.message))
                }
            }
        }
    }
}
