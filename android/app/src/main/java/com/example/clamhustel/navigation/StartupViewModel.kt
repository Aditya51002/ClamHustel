package com.example.clamhustel.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StartupViewModel @Inject constructor(
    private val tokenManager: TokenManager,
    private val userPreferencesManager: UserPreferencesManager,
    private val wellnessRepository: WellnessRepository
) : ViewModel() {

    var isCheckingSession by mutableStateOf(true)
        private set

    var startDestination by mutableStateOf("auth_graph")
        private set

    init {
        determineStartDestination()
    }

    private fun determineStartDestination() {
        viewModelScope.launch {
            val token = tokenManager.getAccessToken()
            val refreshToken = tokenManager.getRefreshToken()
            if (token.isNullOrBlank() && refreshToken.isNullOrBlank()) {
                startDestination = AppRoutes.Auth
            } else {
                val onboardingDone = userPreferencesManager.onboardingCompletedFlow.first()
                if (!onboardingDone) {
                    startDestination = AppRoutes.Onboarding
                } else {
                    when (val profileResult = wellnessRepository.getLearningProfile()) {
                        is Result.Success -> {
                            startDestination = AppRoutes.Main
                        }
                        is Result.Error -> {
                            startDestination = when {
                                tokenManager.getAccessToken().isNullOrBlank() -> AppRoutes.Auth
                                profileResult.code == "NOT_FOUND" -> AppRoutes.Onboarding
                                else -> AppRoutes.Main
                            }
                        }
                    }
                }
            }
            isCheckingSession = false
        }
    }
}
