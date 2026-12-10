package com.example.clamhustel.feature.profile.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.database.ClamHustleDatabase
import com.example.clamhustel.core.datastore.NotificationPreferencesSnapshot
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.UpdateUserRequest
import com.example.clamhustel.core.network.UserProfileDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import com.example.clamhustel.core.offline.PendingSyncEnqueuer
import com.example.clamhustel.core.offline.SyncOpType
import com.example.clamhustel.core.offline.UpdateMeSyncPayload
import com.example.clamhustel.feature.auth.domain.AuthRepository
import com.example.clamhustel.core.session.SessionCleaner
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
    val notificationPrefs: NotificationPreferencesSnapshot = NotificationPreferencesSnapshot(),
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val hasUnsyncedChanges: Boolean = false
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    application: Application,
    private val mainApiService: MainApiService,
    private val userPreferencesManager: UserPreferencesManager,
    private val tokenManager: TokenManager,
    private val authRepository: AuthRepository,
    private val sessionCleaner: SessionCleaner,
    private val clamHustleDatabase: ClamHustleDatabase,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val pendingSyncEnqueuer: PendingSyncEnqueuer? = null,
    private val offlineSyncCoordinator: OfflineSyncCoordinator? = null
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    init {
        loadProfileData()
        checkUnsyncedChanges()
        observePreferences()
        offlineSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.syncCompletedEvents.collect { summary ->
                    if (summary.syncedOps > 0) loadProfileData()
                }
            }
        }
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
        viewModelScope.launch {
            userPreferencesManager.notificationPreferencesFlow.collect { prefs ->
                _state.update { it.copy(notificationPrefs = prefs) }
            }
        }
    }

    fun loadProfileData() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = it.user == null, errorMessage = null) }
            try {
                val user = offlineCacheManager?.fetchWithCache("user_profile") {
                    mainApiService.getMe().user
                } ?: mainApiService.getMe().user
                val overview = offlineCacheManager?.fetchWithCache("progress_overview_7") {
                    mainApiService.getProgressOverview()
                } ?: mainApiService.getProgressOverview()
                _state.update { it.copy(isLoading = false, user = user, overview = overview) }
            } catch (e: Exception) {
                val cachedUser = offlineCacheManager?.get<UserProfileDto>("user_profile")
                val cachedOverview = offlineCacheManager?.get<ProgressOverviewDto>("progress_overview_7")
                if (cachedUser != null) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            user = cachedUser,
                            overview = cachedOverview ?: it.overview
                        )
                    }
                } else {
                    _state.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to load profile") }
                }
            }
        }
    }

    fun updateAccount(name: String, timezone: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            try {
                val resp = mainApiService.updateMe(UpdateUserRequest(name = name, timezone = timezone))
                offlineCacheManager?.put("user_profile", resp.user)
                _state.update { it.copy(isLoading = false, user = resp.user, successMessage = "Profile updated successfully") }
            } catch (e: Exception) {
                val existing = _state.value.user ?: offlineCacheManager?.get<UserProfileDto>("user_profile")
                if (pendingSyncEnqueuer != null && existing != null) {
                    val optimistic = existing.copy(name = name, timezone = timezone)
                    offlineCacheManager?.put("user_profile", optimistic)
                    pendingSyncEnqueuer.enqueue(
                        SyncOpType.UPDATE_ME,
                        payload = UpdateMeSyncPayload(name = name, timezone = timezone)
                    )
                    _state.update {
                        it.copy(
                            isLoading = false,
                            user = optimistic,
                            successMessage = "Saved offline — will sync when internet is connected"
                        )
                    }
                } else {
                    _state.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to update account") }
                }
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

    fun updateNotificationPreferences(snapshot: NotificationPreferencesSnapshot) {
        viewModelScope.launch {
            userPreferencesManager.updateNotificationPreferences(snapshot)
            _state.update { it.copy(successMessage = "Notification & continuity preferences saved") }
        }
    }

    fun logOut(onLoggedOut: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepository.logout()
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
                sessionCleaner.clearSession()
                tokenManager.clearTokens()
                _state.update { it.copy(isLoading = false) }
                onDeleted()
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, errorMessage = e.localizedMessage ?: "Failed to delete account") }
            }
        }
    }

    private fun checkUnsyncedChanges() {
        viewModelScope.launch {
            val unsynced = sessionCleaner.hasUnsyncedChanges()
            _state.update { it.copy(hasUnsyncedChanges = unsynced) }
        }
    }

}
