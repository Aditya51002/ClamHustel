package com.example.clamhustel.core.network

import com.example.clamhustel.feature.auth.data.AuthApiService
import com.example.clamhustel.feature.auth.data.AuthResponse
import com.example.clamhustel.feature.auth.data.UserDto
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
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

    @Test
    fun `no refresh token returns null`() {
        every { tokenManager.getRefreshToken() } returns null

        val request = Request.Builder().url("http://test.com").build()
        val response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()

        val result = authenticator.authenticate(null, response)

        assertNull(result)
    }

    @Test
    fun `successful refresh returns new request with new token`() {
        every { tokenManager.getRefreshToken() } returns "old_refresh"
        every { tokenManager.getAccessToken() } returns "old_access"

        val authResponse = retrofit2.Response.success(
            AuthResponse("new_access", "new_refresh", UserDto("1", "Test", "t@t.com", "UTC"))
        )
        coEvery { authApiService.refreshSync(any()) } returns authResponse

        val request = Request.Builder()
            .url("http://test.com")
            .header("Authorization", "Bearer old_access")
            .build()

        val response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()

        val result = authenticator.authenticate(null, response)

        verify { tokenManager.saveTokens("new_access", "new_refresh") }
        assertEquals("Bearer new_access", result?.header("Authorization"))
    }
}
