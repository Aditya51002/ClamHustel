package com.example.clamhustel.feature.study

import app.cash.turbine.test
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlanPreviewViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var studyRepository: StudyRepository
    private lateinit var viewModel: PlanPreviewViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        studyRepository = mockk(relaxed = true)
        viewModel = PlanPreviewViewModel(studyRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `generatePreview populates sessions`() = runTest {
        val mockSessions = listOf(SessionRequest("sub1", null, "2026-06-01", 540, 60, "Math study", false))
        coEvery { studyRepository.generateAiPreview(any(), any(), any()) } returns mockSessions

        viewModel.uiState.test {
            assertEquals(emptyList<SessionRequest>(), awaitItem().sessions)
            viewModel.generatePreview()
            // Ignore loading state
            awaitItem()
            val successState = awaitItem()
            assertEquals(mockSessions, successState.sessions)
        }
    }

    @Test
    fun `removeSession removes item at index`() = runTest {
        val mockSessions = mutableListOf(
            SessionRequest("sub1", null, "2026-06-01", 540, 60, "Math study", false),
            SessionRequest("sub2", null, "2026-06-01", 600, 60, "Physics study", false)
        )
        coEvery { studyRepository.generateAiPreview(any(), any(), any()) } returns mockSessions

        viewModel.generatePreview()
        testScheduler.advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.sessions.size)

        viewModel.removeSession(0)
        assertEquals(1, viewModel.uiState.value.sessions.size)
        assertEquals("Physics study", viewModel.uiState.value.sessions[0].goal)
    }

    @Test
    fun `updateSessionTime updates session start and duration`() = runTest {
        val mockSessions = listOf(SessionRequest("sub1", null, "2026-06-01", 540, 60, "Math study", false))
        coEvery { studyRepository.generateAiPreview(any(), any(), any()) } returns mockSessions

        viewModel.generatePreview()
        testScheduler.advanceUntilIdle()

        viewModel.updateSessionTime(0, 600, 90)
        val updated = viewModel.uiState.value.sessions[0]
        assertEquals(600, updated.startMin)
        assertEquals(90, updated.durationMin)
    }

    @Test
    fun `acceptPreview calls repository accept`() = runTest {
        val mockSessions = listOf(SessionRequest("sub1", null, "2026-06-01", 540, 60, "Math study", false))
        coEvery { studyRepository.generateAiPreview(any(), any(), any()) } returns mockSessions
        coEvery { studyRepository.acceptAiPreview(any()) } returns Unit

        viewModel.generatePreview()
        testScheduler.advanceUntilIdle()

        var accepted = false
        viewModel.acceptPreview { accepted = true }
        testScheduler.advanceUntilIdle()

        coVerify { studyRepository.acceptAiPreview(any()) }
        assertEquals(true, accepted)
    }
}
