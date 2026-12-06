package com.example.clamhustel.core.designsystem.state

sealed interface UiState<out T> {
    object Loading : UiState<Nothing>
    data class Content<T>(val data: T) : UiState<T>
    object Empty : UiState<Nothing>
    data class Error(val message: String, val code: String? = null, val retry: () -> Unit = {}) : UiState<Nothing>
}
