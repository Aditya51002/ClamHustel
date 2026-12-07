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

        val refreshToken = tokenManager.getRefreshToken()
        if (refreshToken.isNullOrEmpty()) {
            tokenManager.notifySessionExpired()
            return null
        }

        synchronized(this) {
            val currentToken = tokenManager.getAccessToken()

            // If the request token is different from the stored token, it might have been refreshed already
            val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")
            if (requestToken != null && requestToken != currentToken && !currentToken.isNullOrEmpty()) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $currentToken")
                    .build()
            }

            // Perform synchronous refresh call
            return runBlocking {
                try {
                    val authApi = authApiProvider.get()
                    val refreshResponse = authApi.refreshSync(RefreshTokenRequest(refreshToken))

                    if (refreshResponse.isSuccessful && refreshResponse.body() != null) {
                        val body = refreshResponse.body()!!
                        tokenManager.saveTokens(body.accessToken, body.refreshToken)

                        response.request.newBuilder()
                            .header("Authorization", "Bearer ${body.accessToken}")
                            .build()
                    } else {
                        tokenManager.notifySessionExpired()
                        null
                    }
                } catch (e: Exception) {
                    tokenManager.notifySessionExpired()
                    null
                }
            }
        }
    }
}
