package com.example.clamhustel.core.network

import com.example.clamhustel.feature.auth.data.AuthApiService
import com.example.clamhustel.feature.auth.data.AuthResponse
import com.example.clamhustel.feature.auth.data.UserDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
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
import javax.inject.Provider

class AuthAuthenticatorTest {

    private lateinit var tokenManager: TokenManager
    private lateinit var authApiProvider: Provider<AuthApiService>
    private lateinit var authApiService: AuthApiService
    private lateinit var authenticator: AuthAuthenticator

    @Before
    fun setup() {
        tokenManager = mockk(relaxed = true)
        authApiService = mockk()
        authApiProvider = mockk {
            every { get() } returns authApiService
        }
        authenticator = AuthAuthenticator(tokenManager, authApiProvider)
    }

    private fun unauthorizedResponse(
        url: String = "https://clamhustle-api.onrender.com/api/v1/tasks",
        authHeader: String? = "Bearer old_access",
        priorResponse: Response? = null
    ): Response {
        val requestBuilder = Request.Builder().url(url)
        if (authHeader != null) {
            requestBuilder.header("Authorization", authHeader)
        }
        return Response.Builder()
            .request(requestBuilder.build())
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .priorResponse(priorResponse)
            .build()
    }

    @Test
    fun `no refresh token returns null and notifies session expired`() {
        every { tokenManager.getRefreshToken() } returns null

        val result = authenticator.authenticate(null, unauthorizedResponse(authHeader = null))

        assertNull(result)
        verify { tokenManager.notifySessionExpired() }
    }

    @Test
    fun `successful refresh returns new request with new token`() {
        every { tokenManager.getRefreshToken() } returns "old_refresh"
        every { tokenManager.getAccessToken() } returns "old_access"

        val authResponse = retrofit2.Response.success(
            AuthResponse("new_access", "new_refresh", UserDto("1", "Test", "t@t.com", "UTC"))
        )
        coEvery { authApiService.refreshSync(any()) } returns authResponse

        val result = authenticator.authenticate(null, unauthorizedResponse())

        verify { tokenManager.saveTokens("new_access", "new_refresh") }
        assertEquals("Bearer new_access", result?.header("Authorization"))
    }

    @Test
    fun `invalid refresh 401 clears tokens and notifies session expired`() {
        every { tokenManager.getRefreshToken() } returns "bad_refresh"
        every { tokenManager.getAccessToken() } returns "old_access"
        coEvery { authApiService.refreshSync(any()) } returns retrofit2.Response.error(
            401,
            "{}".toResponseBody("application/json".toMediaType())
        )

        val result = authenticator.authenticate(null, unauthorizedResponse())

        assertNull(result)
        verify { tokenManager.notifySessionExpired() }
    }

    @Test
    fun `server 503 during refresh preserves stored tokens`() {
        every { tokenManager.getRefreshToken() } returns "valid_refresh"
        every { tokenManager.getAccessToken() } returns "old_access"
        coEvery { authApiService.refreshSync(any()) } returns retrofit2.Response.error(
            503,
            "{}".toResponseBody("application/json".toMediaType())
        )

        val result = authenticator.authenticate(null, unauthorizedResponse())

        assertNull(result)
        verify(exactly = 0) { tokenManager.notifySessionExpired() }
        verify(exactly = 0) { tokenManager.clearTokens() }
    }

    @Test
    fun `network IOException during refresh preserves stored tokens`() {
        every { tokenManager.getRefreshToken() } returns "valid_refresh"
        every { tokenManager.getAccessToken() } returns "old_access"
        coEvery { authApiService.refreshSync(any()) } throws IOException("No internet")

        val result = authenticator.authenticate(null, unauthorizedResponse())

        assertNull(result)
        verify(exactly = 0) { tokenManager.notifySessionExpired() }
        verify(exactly = 0) { tokenManager.clearTokens() }
    }

    @Test
    fun `concurrent request with already refreshed token retries without refresh call`() {
        every { tokenManager.getRefreshToken() } returns "refresh"
        every { tokenManager.getAccessToken() } returns "new_access"

        val result = authenticator.authenticate(null, unauthorizedResponse(authHeader = "Bearer old_access"))

        assertEquals("Bearer new_access", result?.header("Authorization"))
        coVerify(exactly = 0) { authApiService.refreshSync(any()) }
    }

    @Test
    fun `auth endpoint 401 does not trigger refresh`() {
        val result = authenticator.authenticate(
            null,
            unauthorizedResponse(url = "https://clamhustle-api.onrender.com/api/v1/auth/refresh")
        )

        assertNull(result)
        coVerify(exactly = 0) { authApiService.refreshSync(any()) }
        verify(exactly = 0) { tokenManager.notifySessionExpired() }
    }
}
