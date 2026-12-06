package com.example.clamhustel.feature.wellness.ui.support

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.remote.NearbySupportDto
import com.example.clamhustel.feature.wellness.data.remote.SupportResourceDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SupportUiState(
    val isLoading: Boolean = false,
    val helplines: List<SupportResourceDto> = emptyList(),
    val nearbySupport: List<NearbySupportDto> = emptyList(),
    val errorMessage: String? = null
)

@HiltViewModel
class SupportViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SupportUiState())
    val uiState: StateFlow<SupportUiState> = _uiState.asStateFlow()

    init {
        loadHelplines()
    }

    private fun loadHelplines() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            // Using US as default for this prototype, usually from device locale
            when (val result = wellnessRepository.getHelplines("US")) {
                is Result.Success -> _uiState.update { it.copy(isLoading = false, helplines = result.data) }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
            }
        }
    }

    fun loadNearbySupport(lat: Double, lng: Double) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = wellnessRepository.getNearbySupport(lat, lng)) {
                is Result.Success -> _uiState.update { it.copy(isLoading = false, nearbySupport = result.data) }
                is Result.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = result.message) }
            }
        }
    }
}
