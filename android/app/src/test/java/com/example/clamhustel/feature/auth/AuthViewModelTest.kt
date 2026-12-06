package com.example.clamhustel.feature.auth

import app.cash.turbine.test
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.auth.domain.AuthRepository
import com.example.clamhustel.feature.auth.ui.AuthEvent
import com.example.clamhustel.feature.auth.ui.AuthViewModel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var authRepository: AuthRepository
    private lateinit var viewModel: AuthViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        authRepository = mockk()
        viewModel = AuthViewModel(authRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `login with empty credentials updates error state`() = runTest {
        viewModel.onEmailChanged("")
        viewModel.onPasswordChanged("")

        viewModel.login()

        assertEquals("Email and password cannot be empty", viewModel.uiState.value.errorMessage)
    }

    @Test
    fun `login success emits NavigateToMain event`() = runTest {
        viewModel.onEmailChanged("test@test.com")
        viewModel.onPasswordChanged("password")
        coEvery { authRepository.login(any(), any()) } returns Result.Success(Unit)

        viewModel.eventFlow.test {
            viewModel.login()
            val event = awaitItem()
            assert(event is AuthEvent.NavigateToMain)
        }
    }

    @Test
    fun `login failure emits ShowSnackbar event`() = runTest {
        viewModel.onEmailChanged("test@test.com")
        viewModel.onPasswordChanged("password")
        coEvery { authRepository.login(any(), any()) } returns Result.Error("401", "Invalid credentials")

        viewModel.eventFlow.test {
            viewModel.login()
            val event = awaitItem()
            assert(event is AuthEvent.ShowSnackbar)
            assertEquals("Invalid credentials", (event as AuthEvent.ShowSnackbar).message)
        }
    }
}
