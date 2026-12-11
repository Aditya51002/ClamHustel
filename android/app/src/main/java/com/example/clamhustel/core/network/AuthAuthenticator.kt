package com.example.clamhustel.core.network

import com.example.clamhustel.BuildConfig
import com.example.clamhustel.feature.auth.data.AuthResponse
import com.example.clamhustel.feature.auth.data.RefreshTokenRequest
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Route
import okhttp3.Response
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@kotlinx.serialization.Serializable
data class RefreshResponseDto(
    val accessToken: String,
    val refreshToken: String
)


@Singleton
class AuthAuthenticator @Inject constructor(
    private val tokenManager: TokenManager,
    private val json: Json
) : Authenticator {

    private val refreshClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.contains("/auth/")) {
            return null
        }
        if (responseCount(response) >= 2) {
            return null
        }

        synchronized(this) {
            // Re-read inside the lock
            val refreshToken = tokenManager.getRefreshToken()
            if (refreshToken.isNullOrEmpty()) {
                tokenManager.notifySessionExpired()
                return null
            }

            val currentToken = tokenManager.getAccessToken()

            // If another concurrent request already refreshed the token, retry immediately with the new token.
            val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")
            if (!currentToken.isNullOrEmpty() && requestToken != currentToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $currentToken")
                    .build()
            }

            // Perform synchronous refresh call using a separate client without authenticator
            return try {
                val refreshReqBody = json.encodeToString(RefreshTokenRequest(refreshToken))
                val baseUrl = BuildConfig.API_BASE_URL.let { if (it.endsWith("/")) it else "$it/" }
                val refreshRequest = Request.Builder()
                    .url("${baseUrl}api/v1/auth/refresh")
                    .post(refreshReqBody.toRequestBody("application/json".toMediaType()))
                    .build()

                val refreshResponse = refreshClient.newCall(refreshRequest).execute()

                when {
                    refreshResponse.isSuccessful -> {
                        refreshResponse.body?.string()?.let { bodyStr ->
                            val body = json.decodeFromString<RefreshResponseDto>(bodyStr)
                            tokenManager.saveTokens(body.accessToken, body.refreshToken, tokenManager.getUserId())
                            response.request.newBuilder()
                                .header("Authorization", "Bearer ${body.accessToken}")
                                .build()
                        }
                    }
                    refreshResponse.code in setOf(400, 401, 403) -> {
                        tokenManager.notifySessionExpired()
                        null
                    }
                    else -> null
                }
            } catch (_: Exception) {
                null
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
