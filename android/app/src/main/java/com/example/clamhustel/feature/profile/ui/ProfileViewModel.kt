package com.example.clamhustel.feature.profile.ui

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.database.ClamHustleDatabase
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.UpdateUserRequest
import com.example.clamhustel.core.network.UserProfileDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.TokenManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val isLoading: Boolean = false,
    val user: UserProfileDto? = null,
    val overview: ProgressOverviewDto? = null,
    val theme: String = "system",
    val pomodoroFocusMin: Int = 25,
    val pomodoroShortBreakMin: Int = 5,
    val pomodoroLongBreakMin: Int = 15,
    val pomodoroCycles: Int = 4,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    application: Application,
    private val mainApiService: MainApiService,
    private val userPreferencesManager: UserPreferencesManager,
    private val tokenManager: TokenManager,
    private val clamHustleDatabase: ClamHustleDatabase
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        loadProfileData()
        observePreferences()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            combine(
                userPreferencesManager.themeFlow,
                userPreferencesManager.pomodoroFocusMinFlow,
                userPreferencesManager.pomodoroShortBreakMinFlow,
                userPreferencesManager.pomodoroLongBreakMinFlow,
                userPreferencesManager.pomodoroCyclesFlow
            ) { theme, focus, short, long, cycles ->
                _state.update {
                    it.copy(
                        theme = theme,
                        pomodoroFocusMin = focus,
                        pomodoroShortBreakMin = short,
                        pomodoroLongBreakMin = long,
                        pomodoroCycles = cycles
                    )
                }
            }.collect()
        }
    }

    fun loadProfileData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val userResp = mainApiService.getMe()
                val overview = mainApiService.getProgressOverview()
                _state.update { it.copy(isLoading = false, user = userResp.user, overview = overview) }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to load profile") }
            }
        }
    }

    fun updateAccount(name: String, timezone: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            try {
                val resp = mainApiService.updateMe(UpdateUserRequest(name = name, timezone = timezone))
                _state.update { it.copy(isLoading = false, user = resp.user, successMessage = "Profile updated successfully") }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to update account") }
            }
        }
    }

    fun updateTheme(theme: String) {
        viewModelScope.launch {
            userPreferencesManager.updateTheme(theme)
        }
    }

    fun updateFocusDefaults(focus: Int, short: Int, long: Int, cycles: Int) {
        viewModelScope.launch {
            userPreferencesManager.updatePomodoroDefaults(focus, short, long, cycles)
            _state.update { it.copy(successMessage = "Focus defaults updated") }
        }
    }

    fun logOut(onLoggedOut: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            tokenManager.clearTokens()
            try {
                clamHustleDatabase.clearAllTables()
            } catch (_: Exception) {}
            viewModelScope.launch(Dispatchers.Main) {
                onLoggedOut()
            }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                mainApiService.deleteMe()
                tokenManager.clearTokens()
                viewModelScope.launch(Dispatchers.IO) {
                    try { clamHustleDatabase.clearAllTables() } catch (_: Exception) {}
                }
                _state.update { it.copy(isLoading = false) }
                onDeleted()
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to delete account") }
            }
        }
    }

    fun clearMessages() {
        _state.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun checkNotificationsEnabled(): Boolean {
        return NotificationManagerCompat.from(getApplication()).areNotificationsEnabled()
    }
}
