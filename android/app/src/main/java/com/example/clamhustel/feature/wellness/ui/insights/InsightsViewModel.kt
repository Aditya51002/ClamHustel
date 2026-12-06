package com.example.clamhustel.feature.wellness.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.remote.InsightsResponse
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<InsightsResponse>>(UiState.Loading)
    val uiState: StateFlow<UiState<InsightsResponse>> = _uiState.asStateFlow()

    init {
        loadInsights()
    }

    fun loadInsights(days: Int = 7) {
        viewModelScope.launch {
            _uiState.update { UiState.Loading }
            when (val result = wellnessRepository.getInsights(days)) {
                is Result.Success -> {
                    val data = result.data
                    if (data.summary.isBlank() && data.patterns.isEmpty()) {
                        _uiState.update { UiState.Empty }
                    } else {
                        _uiState.update { UiState.Content(data) }
                    }
                }
                is Result.Error -> {
                    _uiState.update { UiState.Error(result.message, result.code) { loadInsights(days) } }
                }
            }
        }
    }
}
