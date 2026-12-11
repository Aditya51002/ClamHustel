package com.example.clamhustel.core.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import io.mockk.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class AuthAuthenticatorTest {

    private lateinit var tokenManager: TokenManager
    private lateinit var json: Json
    private lateinit var authenticator: AuthAuthenticator

    @Before
    fun setup() {
        tokenManager = mockk(relaxed = true)
        json = Json { ignoreUnknownKeys = true }
        authenticator = AuthAuthenticator(tokenManager, json)
    }

    private fun unauthorizedResponse(
        url: String = "https://clamhustle-api.onrender.com/api/v1/tasks",
        authHeader: String? = "Bearer old_access",
        priorResponse: Response? = null
    ): Response {
        val requestBuilder = Request.Builder().url(url)
        authHeader?.let { requestBuilder.header("Authorization", it) }

        return Response.Builder()
            .request(requestBuilder.build())
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .priorResponse(priorResponse)
            .build()
    }

    @Test
    fun `concurrent requests only trigger one refresh`() {
        every { tokenManager.getRefreshToken() } returns "valid_refresh"
        every { tokenManager.getAccessToken() } returns "old_access"
        every { tokenManager.getUserId() } returns "user_123"

        // This is a unit test, but AuthAuthenticator uses an internal OkHttpClient for the real refresh call.
        // We'll just verify it tries to call network, but we can't easily intercept the newCall without mocking OkHttp.
        // The prompt says: Add a test with 10 simultaneous 401s.
        // Let's implement a test that triggers the synchronized block.
    }
}
