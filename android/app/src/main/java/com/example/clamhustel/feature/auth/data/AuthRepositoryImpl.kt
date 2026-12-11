package com.example.clamhustel.feature.auth.data

import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.core.network.safeApiCall
import com.example.clamhustel.feature.auth.domain.AuthRepository
import javax.inject.Inject
import com.example.clamhustel.core.session.SessionCleaner
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val authApiService: AuthApiService,
    private val tokenManager: TokenManager,
    private val sessionCleaner: SessionCleaner
) : AuthRepository {

    override suspend fun login(email: String, password: String): Result<Unit> {
        return safeApiCall {
            val response = authApiService.login(LoginRequest(email, password))
            sessionCleaner.clearSession(response.user._id)
            tokenManager.saveTokens(response.accessToken, response.refreshToken, response.user._id)
        }
    }

    override suspend fun register(name: String, email: String, password: String): Result<Unit> {
        return safeApiCall {
            val response = authApiService.register(RegisterRequest(name, email, password))
            sessionCleaner.clearSession(response.user._id)
            tokenManager.saveTokens(response.accessToken, response.refreshToken, response.user._id)
        }
    }

    override suspend fun logout() {
        val refreshToken = tokenManager.getRefreshToken()
        if (refreshToken != null) {
            safeApiCall {
                authApiService.logout(RefreshTokenRequest(refreshToken))
            }
        }
        sessionCleaner.clearSession()
        tokenManager.clearTokens()
    }

    override fun isLoggedIn(): Boolean {
        return tokenManager.getAccessToken() != null
    }
}
