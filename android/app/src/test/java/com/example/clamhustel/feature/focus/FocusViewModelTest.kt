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
        coEvery { focusRepository.startSession(any(), any(), any(), any(), any(), any(), any()) } returns FocusSessionResponse(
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
    fun `skipPomodoroPhase delegates phase transition solely to foreground service without double advancing`() = runTest {
        viewModel.startSession(context)
        advanceUntilIdle()

        assertEquals(com.example.clamhustel.feature.focus.domain.PomodoroPhase.FOCUS, viewModel.uiState.value.pomodoroPhase)

        viewModel.skipPomodoroPhase(context)
        advanceUntilIdle()

        // Service owns advancePomodoroPhase(), so ViewModel leaves phase unchanged until service transitions it once
        assertEquals(com.example.clamhustel.feature.focus.domain.PomodoroPhase.FOCUS, viewModel.uiState.value.pomodoroPhase)
        io.mockk.verify(exactly = 1) { context.startService(any()) }
        io.mockk.verify(exactly = 1) { anyConstructed<Intent>().setAction(com.example.clamhustel.feature.focus.service.FocusForegroundService.ACTION_SKIP_PHASE) }
    }

    @Test
    fun `local-first startup starts timer and foreground service even when network sync fails`() = runTest {
        coEvery {
            focusRepository.startSession(any(), any(), any(), any(), any(), any(), any())
        } throws java.io.IOException("No connection")

        viewModel.startSessionForPlannedStudy(
            context = context,
            plannedSessionId = "plan_sess_1",
            subjectId = "sub_1",
            taskName = "Calculus Review",
            durationMin = 60
        )
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isRunning)
        assertTrue(viewModel.uiState.value.isOfflineSession)
        assertEquals("plan_sess_1", viewModel.uiState.value.linkedPlannedSessionId)
        io.mockk.verify(exactly = 1) { context.startForegroundService(any()) }
    }

    @Test
    fun `recoverPersistedSession restarts foreground service for RESUMED_RUNNING but stays paused for RESTORED_PAUSED`() = runTest {
        val store = mockk<com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore>(relaxed = true)
        val persistedRunning = com.example.clamhustel.feature.focus.data.PersistedFocusSession(
            sessionId = "sess_run",
            state = com.example.clamhustel.feature.focus.domain.FocusSessionState.RUNNING,
            focusKind = "Deep Focus",
            plannedMin = 25,
            phasePlannedSec = 1500,
            timeLeftSec = 1200,
            startedElapsedMs = 10_000L,
            startedWallMs = 1_700_000_000_000L
        )
        coEvery { store.load() } returns persistedRunning

        mockkObject(com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator)
        every {
            com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator.evaluate(any(), any(), any(), any())
        } returns com.example.clamhustel.feature.focus.data.RecoveredSessionResult(
            outcome = com.example.clamhustel.feature.focus.data.RecoveryOutcome.RESUMED_RUNNING,
            session = persistedRunning
        )

        val recoveryVm = FocusViewModel(
            focusRepository = focusRepository,
            focusSessionManager = FocusSessionManager("normal", 25),
            activeFocusSessionStore = store,
            appContext = context
        )
        advanceUntilIdle()

        assertTrue(recoveryVm.uiState.value.isRunning)
        assertFalse(recoveryVm.uiState.value.isPaused)
        io.mockk.verify(atLeast = 1) { context.startForegroundService(any()) }

        // Now verify RESTORED_PAUSED does NOT start foreground service
        val contextPaused = mockk<Context>(relaxed = true)
        val pausedSession = persistedRunning.copy(
            state = com.example.clamhustel.feature.focus.domain.FocusSessionState.PAUSED,
            pausedAtElapsedMs = 50_000L
        )
        every {
            com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator.evaluate(any(), any(), any(), any())
        } returns com.example.clamhustel.feature.focus.data.RecoveredSessionResult(
            outcome = com.example.clamhustel.feature.focus.data.RecoveryOutcome.RESTORED_PAUSED,
            session = pausedSession
        )
        val pausedVm = FocusViewModel(
            focusRepository = focusRepository,
            focusSessionManager = FocusSessionManager("normal", 25),
            activeFocusSessionStore = store,
            appContext = contextPaused
        )
        advanceUntilIdle()

        assertTrue(pausedVm.uiState.value.isPaused)
        io.mockk.verify(exactly = 0) { contextPaused.startForegroundService(any()) }
        unmockkObject(com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator)
    }
}
