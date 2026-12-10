const fs = require('fs');
const file = 'android/app/src/main/java/com/example/clamhustel/feature/profile/ui/ProfileViewModel.kt';
let code = fs.readFileSync(file, 'utf8');

code = code.replace(
  'import com.example.clamhustel.core.offline.UpdateMeSyncPayload',
  'import com.example.clamhustel.core.offline.UpdateMeSyncPayload\nimport com.example.clamhustel.feature.auth.domain.AuthRepository\nimport com.example.clamhustel.core.session.SessionCleaner'
);

code = code.replace(
  'val successMessage: String? = null',
  'val successMessage: String? = null,\n    val hasUnsyncedChanges: Boolean = false'
);

code = code.replace(
  'private val tokenManager: TokenManager,',
  'private val tokenManager: TokenManager,\n    private val authRepository: AuthRepository,\n    private val sessionCleaner: SessionCleaner,'
);

code = code.replace(
  'loadProfileData()',
  'loadProfileData()\n        checkUnsyncedChanges()'
);

code = code.replace(
  `    fun logOut(onLoggedOut: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            tokenManager.clearTokens()
            try {
                clamHustleDatabase.clearAllTables()
            } catch (_: Exception) {}
            viewModelScope.launch(Dispatchers.Main) {
                onLoggedOut()
            }
        }
    }`,
  `    fun logOut(onLoggedOut: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            authRepository.logout()
            viewModelScope.launch(Dispatchers.Main) {
                onLoggedOut()
            }
        }
    }`
);

code = code.replace(
  `    fun deleteAccount(onDeleted: () -> Unit) {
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
    }`,
  `    fun deleteAccount(onDeleted: () -> Unit) {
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
    }`
);

fs.writeFileSync(file, code);
