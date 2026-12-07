package com.example.clamhustel.core.network

import com.example.clamhustel.feature.auth.data.AuthApiService
import com.example.clamhustel.feature.auth.data.RefreshTokenRequest
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Route
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton

@Singleton
class AuthAuthenticator @Inject constructor(
    private val tokenManager: TokenManager,
    private val authApiProvider: Provider<AuthApiService>
) : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.contains("/auth/")) {
            return null
        }
        if (responseCount(response) >= 2) {
            return null
        }

        val refreshToken = tokenManager.getRefreshToken()
        if (refreshToken.isNullOrEmpty()) {
            tokenManager.notifySessionExpired()
            return null
        }

        synchronized(this) {
            val currentToken = tokenManager.getAccessToken()

            // If another concurrent request already refreshed the token, retry immediately with the new token.
            val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")
            if (!currentToken.isNullOrEmpty() && requestToken != currentToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $currentToken")
                    .build()
            }

            // Perform synchronous refresh call
            return runBlocking {
                try {
                    val authApi = authApiProvider.get()
                    val refreshResponse = authApi.refreshSync(RefreshTokenRequest(refreshToken))

                    when {
                        refreshResponse.isSuccessful && refreshResponse.body() != null -> {
                            val body = refreshResponse.body()!!
                            tokenManager.saveTokens(body.accessToken, body.refreshToken)

                            response.request.newBuilder()
                                .header("Authorization", "Bearer ${body.accessToken}")
                                .build()
                        }
                        refreshResponse.code() in setOf(400, 401, 403) -> {
                            // Only clear stored credentials when the refresh token is explicitly rejected.
                            tokenManager.notifySessionExpired()
                            null
                        }
                        else -> {
                            // Preserve credentials on transient 5xx / 429 server failures.
                            null
                        }
                    }
                } catch (_: Exception) {
                    // Preserve credentials on transient network errors (IOException / timeout).
                    null
                }
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
