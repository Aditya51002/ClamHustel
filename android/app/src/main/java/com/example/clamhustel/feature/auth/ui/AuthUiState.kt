package com.example.clamhustel.feature.auth.ui

data class AuthUiState(
    val isLoading: Boolean = false,
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val errorMessage: String? = null
)

sealed class AuthEvent {
    object NavigateToMain : AuthEvent()
    data class ShowSnackbar(val message: String) : AuthEvent()
}
