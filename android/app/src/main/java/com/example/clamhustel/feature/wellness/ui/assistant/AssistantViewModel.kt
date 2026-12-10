package com.example.clamhustel.feature.wellness.ui.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Serializable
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
    val aiTimeout: Boolean = false,
    val errorMessage: String? = null
)

sealed class AssistantEvent {
    data class PerformAction(val actionType: String) : AssistantEvent()
}

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val wellnessRepository: WellnessRepository,
    private val offlineCacheManager: OfflineCacheManager? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private val _eventFlow = MutableSharedFlow<AssistantEvent>()
    val eventFlow = _eventFlow.asSharedFlow()
    private var lastFailedMessage: String? = null
    private var savedScrollPosition: Pair<Int, Int> = 0 to 0
    private var hasSavedScrollPosition = false

    init {
        viewModelScope.launch {
            val cached = offlineCacheManager?.get<List<AssistantMessage>>("assistant_chat_history")
            if (!cached.isNullOrEmpty() && _uiState.value.messages.isEmpty()) {
                _uiState.update { it.copy(messages = cached) }
            }
        }
    }

    fun chatScrollPosition(lastMessageIndex: Int): Pair<Int, Int> =
        if (hasSavedScrollPosition) {
            savedScrollPosition.first.coerceIn(0, lastMessageIndex) to savedScrollPosition.second
        } else {
            lastMessageIndex.coerceAtLeast(0) to 0
        }

    fun saveChatScrollPosition(index: Int, offset: Int) {
        savedScrollPosition = index to offset
        hasSavedScrollPosition = true
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun dismissCrisis() {
        _uiState.update { it.copy(isCrisis = false) }
    }

    fun sendMessage() {
        val state = _uiState.value
        val message = state.inputText.trim()
        if (message.isBlank() || state.isLoading) return

        val userMessage = AssistantMessage(isUser = true, content = message)
        _uiState.update {
            it.copy(
                inputText = "",
                isLoading = true,
                messages = it.messages + userMessage,
                suggestedActions = emptyList(),
                aiTimeout = false,
                errorMessage = null
            )
        }

        submitMessage(message)
    }

    fun sendQuickPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank() || _uiState.value.isLoading) return
        val userMessage = AssistantMessage(isUser = true, content = trimmed)
        _uiState.update {
            it.copy(
                isLoading = true,
                messages = it.messages + userMessage,
                suggestedActions = emptyList(),
                aiTimeout = false,
                errorMessage = null
            )
        }
        submitMessage(trimmed)
    }

    fun retryLastMessage() {
        val message = lastFailedMessage ?: return
        _uiState.update { it.copy(isLoading = true, aiTimeout = false, errorMessage = null) }
        submitMessage(message)
    }

    private fun submitMessage(message: String) {
        viewModelScope.launch {
            when (val result = wellnessRepository.sendChatMessage(message)) {
                is Result.Success -> {
                    lastFailedMessage = null
                    val aiMsg = AssistantMessage(isUser = false, content = result.data.reply ?: "")
                    _uiState.update { state ->
                        val updatedMessages = if (result.data.reply != null) state.messages + aiMsg else state.messages
                        state.copy(
                            isLoading = false,
                            messages = updatedMessages,
                            suggestedActions = result.data.suggestedActions ?: emptyList(),
                            isCrisis = result.data.crisis,
                            aiTimeout = false,
                            errorMessage = null
                        )
                    }
                    offlineCacheManager?.put("assistant_chat_history", _uiState.value.messages)
                }
                is Result.Error -> {
                    lastFailedMessage = message
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            aiTimeout = result.code == "AI_TIMEOUT",
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun onActionSelected(action: String) {
        viewModelScope.launch { _eventFlow.emit(AssistantEvent.PerformAction(action)) }
    }
}
