package com.example.clamhustel.navigation

import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartupViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var tokenManager: TokenManager
    private lateinit var userPreferencesManager: UserPreferencesManager
    private lateinit var wellnessRepository: WellnessRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        tokenManager = mockk(relaxed = true)
        userPreferencesManager = mockk(relaxed = true)
        wellnessRepository = mockk()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `no tokens routes to auth_graph`() = runTest {
        every { tokenManager.getAccessToken() } returns null
        every { tokenManager.getRefreshToken() } returns null

        val vm = StartupViewModel(tokenManager, userPreferencesManager, wellnessRepository)
        advanceUntilIdle()

        assertFalse(vm.isCheckingSession)
        assertEquals(AppRoutes.Auth, vm.startDestination)
    }

    @Test
    fun `valid token and incomplete onboarding routes to onboarding`() = runTest {
        every { tokenManager.getAccessToken() } returns "access"
        every { tokenManager.getRefreshToken() } returns "refresh"
        every { userPreferencesManager.onboardingCompletedFlow } returns flowOf(false)

        val vm = StartupViewModel(tokenManager, userPreferencesManager, wellnessRepository)
        advanceUntilIdle()

        assertEquals(AppRoutes.Onboarding, vm.startDestination)
    }

    @Test
    fun `valid token and profile success routes to main_graph`() = runTest {
        every { tokenManager.getAccessToken() } returns "access"
        every { tokenManager.getRefreshToken() } returns "refresh"
        every { userPreferencesManager.onboardingCompletedFlow } returns flowOf(true)
        coEvery { wellnessRepository.getLearningProfile() } returns Result.Success(LearningProfileDto())

        val vm = StartupViewModel(tokenManager, userPreferencesManager, wellnessRepository)
        advanceUntilIdle()

        assertEquals(AppRoutes.Main, vm.startDestination)
    }

    @Test
    fun `network error during startup with valid token preserves main_graph`() = runTest {
        every { tokenManager.getAccessToken() } returns "access"
        every { tokenManager.getRefreshToken() } returns "refresh"
        every { userPreferencesManager.onboardingCompletedFlow } returns flowOf(true)
        coEvery { wellnessRepository.getLearningProfile() } returns Result.Error("NETWORK_ERROR", "Offline")

        val vm = StartupViewModel(tokenManager, userPreferencesManager, wellnessRepository)
        advanceUntilIdle()

        assertEquals(AppRoutes.Main, vm.startDestination)
    }

    @Test
    fun `NOT_FOUND profile error during startup routes to onboarding`() = runTest {
        every { tokenManager.getAccessToken() } returns "access"
        every { tokenManager.getRefreshToken() } returns "refresh"
        every { userPreferencesManager.onboardingCompletedFlow } returns flowOf(true)
        coEvery { wellnessRepository.getLearningProfile() } returns Result.Error("NOT_FOUND", "No profile")

        val vm = StartupViewModel(tokenManager, userPreferencesManager, wellnessRepository)
        advanceUntilIdle()

        assertEquals(AppRoutes.Onboarding, vm.startDestination)
    }

    @Test
    fun `cleared tokens after failed refresh routes to auth_graph`() = runTest {
        every { tokenManager.getAccessToken() } returnsMany listOf("expired", null)
        every { tokenManager.getRefreshToken() } returns "invalid"
        every { userPreferencesManager.onboardingCompletedFlow } returns flowOf(true)
        coEvery { wellnessRepository.getLearningProfile() } returns Result.Error("UNAUTHORIZED", "Auth required")

        val vm = StartupViewModel(tokenManager, userPreferencesManager, wellnessRepository)
        advanceUntilIdle()

        assertEquals(AppRoutes.Auth, vm.startDestination)
    }
}
