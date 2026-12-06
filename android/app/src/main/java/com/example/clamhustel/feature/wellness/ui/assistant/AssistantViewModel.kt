package com.example.clamhustel.feature.wellness.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AssistantMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val content: String
)

data class AssistantUiState(
    val isLoading: Boolean = false,
    val inputText: String = "",
    val messages: List<AssistantMessage> = emptyList(),
    val suggestedActions: List<String> = emptyList(),
    val isCrisis: Boolean = false,
    val aiTimeout: Boolean = false
)

sealed class AssistantEvent {
    data class ShowSnackbar(val message: String) : AssistantEvent()
    data class PerformAction(val actionType: String) : AssistantEvent()
}

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState(
        messages = listOf(AssistantMessage(isUser = false, content = "Hi! How can I help you focus and study today?"))
    ))
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<AssistantEvent>()
    val eventFlow = _eventFlow.asSharedFlow()
    private var lastFailedMessage: String? = null

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun dismissCrisis() {
        _uiState.update { it.copy(isCrisis = false) }
    }

    fun sendMessage() {
        val state = _uiState.value
        val message = state.inputText
        if (message.isBlank()) return

        val userMessage = AssistantMessage(isUser = true, content = message)
        _uiState.update {
            it.copy(
                inputText = "",
                isLoading = true,
                messages = it.messages + userMessage,
                suggestedActions = emptyList(),
                aiTimeout = false
            )
        }

        submitMessage(message)
    }

    fun retryLastMessage() {
        val message = lastFailedMessage ?: return
        _uiState.update { it.copy(isLoading = true, aiTimeout = false) }
        submitMessage(message)
    }

    private fun submitMessage(message: String) {
        viewModelScope.launch {
            when (val result = wellnessRepository.sendChatMessage(message)) {
                is Result.Success -> {
                    lastFailedMessage = null
                    val aiMsg = AssistantMessage(isUser = false, content = result.data.reply ?: "")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            messages = if (result.data.reply != null) it.messages + aiMsg else it.messages,
                            suggestedActions = result.data.suggestedActions ?: emptyList(),
                            isCrisis = result.data.crisis,
                            aiTimeout = false
                        )
                    }
                }
                is Result.Error -> {
                    lastFailedMessage = message
                    _uiState.update { it.copy(isLoading = false, aiTimeout = result.code == "AI_TIMEOUT") }
                    if (result.code != "AI_TIMEOUT") {
                        _eventFlow.emit(AssistantEvent.ShowSnackbar(result.message))
                    }
                }
            }
        }
    }

    fun onActionSelected(action: String) {
        viewModelScope.launch { _eventFlow.emit(AssistantEvent.PerformAction(action)) }
    }
}
