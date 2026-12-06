package com.example.clamhustel.feature.progress.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.ProgressOverviewDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProgressUiState {
    object Loading : ProgressUiState
    data class Success(val data: ProgressOverviewDto) : ProgressUiState
    data class Error(val message: String) : ProgressUiState
}

@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val mainApiService: MainApiService
) : ViewModel() {

    private val _uiState = MutableStateFlow<ProgressUiState>(ProgressUiState.Loading)
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    init {
        loadProgress()
    }

    fun loadProgress() {
        viewModelScope.launch {
            _uiState.value = ProgressUiState.Loading
            try {
                val overview = mainApiService.getProgressOverview()
                _uiState.value = ProgressUiState.Success(overview)
            } catch (e: Exception) {
                _uiState.value = ProgressUiState.Error(e.localizedMessage ?: "Failed to load progress overview")
            }
        }
    }
}
