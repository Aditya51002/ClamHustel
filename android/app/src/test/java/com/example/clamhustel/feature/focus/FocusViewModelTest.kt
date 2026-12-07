package com.example.clamhustel.feature.focus

import android.content.Context
import android.content.Intent
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.feature.focus.data.FocusRepository
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.ui.FocusViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkConstructor
import io.mockk.mockkObject
import io.mockk.unmockkConstructor
import io.mockk.unmockkObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FocusViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var focusRepository: FocusRepository
    private lateinit var context: Context
    private lateinit var viewModel: FocusViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockkObject(PermissionHelper)
        every { PermissionHelper.getStatus(any()) } returns com.example.clamhustel.feature.focus.domain.FocusPermissionStatus(
            accessibilityEnabled = true,
            usageAccessGranted = true
        )
        every { PermissionHelper.canStartBlocking(any()) } returns true

        focusRepository = mockk(relaxed = true)
        every { focusRepository.blockedAppsFlow } returns flowOf(emptySet())
        every { focusRepository.focusThemeFlow } returns flowOf("default")
        every { focusRepository.pomodoroFocusMinFlow } returns flowOf(25)
        every { focusRepository.pomodoroConfigFlow } returns flowOf(com.example.clamhustel.feature.focus.domain.PomodoroConfig())
        coEvery { focusRepository.getStats(any()) } returns FocusStatsDto(0, 0, 0)
        coEvery { focusRepository.startSession(any(), any(), any(), any(), any()) } returns FocusSessionResponse(
            _id = "sess_1",
            userId = "u1",
            mode = "normal",
            plannedMin = 25,
            startedAt = "2026-12-07T00:00:00Z",
            completed = false,
            actualMin = 0,
            distractionCount = 0
        )
        coEvery { focusRepository.startSession(any(), any(), any()) } returns FocusSessionResponse(
            _id = "sess_1",
            userId = "u1",
            mode = "normal",
            plannedMin = 25,
            startedAt = "2026-12-07T00:00:00Z",
            completed = false,
            actualMin = 0,
            distractionCount = 0
        )
        coEvery { focusRepository.endSession(any(), any(), any()) } returns FocusSessionResponse(
            _id = "sess_1",
            userId = "u1",
            mode = "normal",
            plannedMin = 25,
            startedAt = "2026-12-07T00:00:00Z",
            completed = false,
            actualMin = 1,
            distractionCount = 0
        )

        mockkConstructor(Intent::class)
        every { anyConstructed<Intent>().putExtra(any<String>(), any<Int>()) } answers { self as Intent }
        every { anyConstructed<Intent>().putExtra(any<String>(), any<String>()) } answers { self as Intent }
        every { anyConstructed<Intent>().putExtra(any<String>(), any<Long>()) } answers { self as Intent }
        every { anyConstructed<Intent>().putExtra(any<String>(), any<Boolean>()) } answers { self as Intent }
        every { anyConstructed<Intent>().setAction(any()) } answers { self as Intent }

        context = mockk(relaxed = true)
        every { context.getString(any()) } returns "Focus Session"
        every { context.startForegroundService(any()) } returns null
        every { context.startService(any()) } returns null
        every { context.stopService(any()) } returns true
        val sessionManager = FocusSessionManager("normal", 25)
        viewModel = FocusViewModel(focusRepository, sessionManager)
    }

    @After
    fun tearDown() {
        unmockkConstructor(Intent::class)
        unmockkObject(PermissionHelper)
        Dispatchers.resetMain()
    }

    @Test
    fun `start, pause, minimize, resume, and end normal focus session`() = runTest {
        viewModel.startSession(context)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isRunning)
        assertFalse(viewModel.uiState.value.isPaused)

        viewModel.pauseSession(context)
        assertTrue(viewModel.uiState.value.isPaused)

        viewModel.minimizePausedSession(context)
        assertTrue(viewModel.uiState.value.isMinimized)

        viewModel.resumeSession(context)
        assertFalse(viewModel.uiState.value.isPaused)
        assertFalse(viewModel.uiState.value.isMinimized)

        viewModel.requestEndSession(context)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isRunning)
        assertTrue(viewModel.uiState.value.showResultScreen)

        viewModel.dismissResultScreen()
        assertFalse(viewModel.uiState.value.showResultScreen)
    }

    @Test
    fun `strict deep focus requires cooldown confirmation before ending`() = runTest {
        viewModel.setActiveTab("Deep Focus")
        viewModel.setStrict(true, context)
        viewModel.startSession(context)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isRunning)
        viewModel.requestEndSession(context)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.requiresCooldown)
        assertTrue(viewModel.uiState.value.isRunning)

        viewModel.dismissCooldown()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.requiresCooldown)

        viewModel.requestEndSession(context)
        viewModel.confirmStrictEnd(context)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isRunning)
        assertTrue(viewModel.uiState.value.showResultScreen)
    }

    @Test
    fun `deep focus prompts permission dialog when blocking capability is absent while pomodoro works`() = runTest {
        every { PermissionHelper.canStartBlocking(any()) } returns false
        every { PermissionHelper.getStatus(any()) } returns com.example.clamhustel.feature.focus.domain.FocusPermissionStatus()

        viewModel.setActiveTab("Deep Focus")
        viewModel.startSession(context)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isRunning)
        assertTrue(viewModel.uiState.value.showPermissionWizard)

        viewModel.dismissPermissionWizard()
        viewModel.setActiveTab("Pomodoro")
        viewModel.startSession(context)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isRunning)
        assertFalse(viewModel.uiState.value.showPermissionWizard)
    }

    @Test
    fun `service start failure rolls back session and reports honest error notice`() = runTest {
        every { context.startForegroundService(any()) } throws SecurityException("Foreground start denied")

        viewModel.startSession(context)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isRunning)
        assertEquals("Foreground start denied", viewModel.uiState.value.statusNotice)
    }

    @Test
    fun `skipPomodoroPhase advances from focus to short break and back to focus`() = runTest {
        viewModel.startSession(context)
        advanceUntilIdle()

        assertEquals(com.example.clamhustel.feature.focus.domain.PomodoroPhase.FOCUS, viewModel.uiState.value.pomodoroPhase)

        viewModel.skipPomodoroPhase(context)
        advanceUntilIdle()
        assertEquals(com.example.clamhustel.feature.focus.domain.PomodoroPhase.SHORT_BREAK, viewModel.uiState.value.pomodoroPhase)

        viewModel.skipPomodoroPhase(context)
        advanceUntilIdle()
        assertEquals(com.example.clamhustel.feature.focus.domain.PomodoroPhase.FOCUS, viewModel.uiState.value.pomodoroPhase)
    }
}
