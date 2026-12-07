package com.example.clamhustel.feature.focus

import android.content.Context
import android.content.Intent
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.feature.focus.data.FocusRepository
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
        focusRepository = mockk(relaxed = true)
        every { focusRepository.blockedAppsFlow } returns flowOf(emptySet())
        every { focusRepository.focusThemeFlow } returns flowOf("default")
        every { focusRepository.pomodoroFocusMinFlow } returns flowOf(25)
        coEvery { focusRepository.getStats(any()) } returns FocusStatsDto(0, 0, 0)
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
        every { anyConstructed<Intent>().setAction(any()) } answers { self as Intent }

        context = mockk(relaxed = true)
        every { context.getString(any()) } returns "Focus Session"
        viewModel = FocusViewModel(focusRepository)
    }

    @After
    fun tearDown() {
        unmockkConstructor(Intent::class)
        Dispatchers.resetMain()
    }

    @Test
    fun `start, pause, minimize, resume, and end normal focus session`() = runTest {
        viewModel.startSession(context)
        runCurrent()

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
        advanceTimeBy(100)
        runCurrent()

        assertFalse(viewModel.uiState.value.isRunning)
        assertTrue(viewModel.uiState.value.showResultScreen)

        viewModel.dismissResultScreen()
        assertFalse(viewModel.uiState.value.showResultScreen)
    }

    @Test
    fun `strict deep focus requires cooldown confirmation before ending`() = runTest {
        mockkObject(PermissionHelper)
        try {
            every { PermissionHelper.canStartBlocking(any()) } returns true
            viewModel.setActiveTab("Deep Focus")
            viewModel.setStrict(true, context)
            viewModel.startSession(context)
            runCurrent()

            assertTrue(viewModel.uiState.value.isRunning)
            viewModel.requestEndSession(context)
            assertTrue(viewModel.uiState.value.requiresCooldown)
            assertTrue(viewModel.uiState.value.isRunning)

            viewModel.dismissCooldown()
            assertFalse(viewModel.uiState.value.requiresCooldown)

            viewModel.requestEndSession(context)
            viewModel.confirmStrictEnd(context)
            runCurrent()
            assertFalse(viewModel.uiState.value.isRunning)
            assertTrue(viewModel.uiState.value.showResultScreen)
        } finally {
            unmockkObject(PermissionHelper)
        }
    }
}
