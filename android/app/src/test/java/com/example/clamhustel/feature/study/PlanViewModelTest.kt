package com.example.clamhustel.feature.study

import app.cash.turbine.test
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.ui.schedule.PlanViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PlanViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var studyRepository: StudyRepository
    private lateinit var viewModel: PlanViewModel
    private val sessionsFlow = MutableStateFlow<List<StudySessionEntity>>(emptyList())
    private val subjectsFlow = MutableStateFlow<List<SubjectEntity>>(emptyList())

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        studyRepository = mockk(relaxed = true)
        every { studyRepository.sessions } returns sessionsFlow
        every { studyRepository.subjects } returns subjectsFlow
        viewModel = PlanViewModel(studyRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `date switching filters sessions by selected date`() = runTest {
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        sessionsFlow.value = listOf(
            StudySessionEntity(localId = 1, subjectId = "s1", taskId = null, date = today.toString(), startMin = 540, durationMin = 60, goal = "Today", source = "manual", done = false),
            StudySessionEntity(localId = 2, subjectId = "s1", taskId = null, date = tomorrow.toString(), startMin = 600, durationMin = 45, goal = "Tomorrow", source = "manual", done = false)
        )

        viewModel.uiState.test {
            awaitItem()
            val todayState = awaitItem()
            assertEquals(1, todayState.sessions.size)
            assertEquals("Today", todayState.sessions[0].goal)

            viewModel.setSelectedDate(tomorrow)
            val tomorrowState = awaitItem()
            assertEquals(1, tomorrowState.sessions.size)
            assertEquals("Tomorrow", tomorrowState.sessions[0].goal)
        }
    }

    @Test
    fun `saveManualSession adds session and rejects overlap`() = runTest {
        viewModel.uiState.test {
            awaitItem()

            viewModel.onSubjectChange("s1")
            viewModel.onStartMinChange(540)
            viewModel.onDurationChange(60)
            viewModel.onGoalChange("Algebra")
            awaitItem()
            viewModel.saveManualSession()
            advanceUntilIdle()

            coVerify { studyRepository.addSession(match { it.goal == "Algebra" && it.startMin == 540 }) }

            sessionsFlow.value = listOf(
                StudySessionEntity(localId = 1, subjectId = "s1", taskId = null, date = LocalDate.now().toString(), startMin = 540, durationMin = 60, goal = "Algebra", source = "manual", done = false)
            )
            awaitItem()

            viewModel.openAddSheet()
            viewModel.onSubjectChange("s1")
            viewModel.onStartMinChange(570)
            viewModel.onDurationChange(30)
            awaitItem()
            viewModel.saveManualSession()
            val errorState = awaitItem()
            assertNotNull(errorState.overlapError)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggleSessionDone and deleteSession delegate to repository`() = runTest {
        val session = StudySessionEntity(localId = 5, subjectId = "s1", taskId = null, date = LocalDate.now().toString(), startMin = 540, durationMin = 60, goal = "Bio", source = "manual", done = false)

        viewModel.toggleSessionDone(session)
        viewModel.deleteSession(session)
        advanceUntilIdle()

        coVerify { studyRepository.completeStudySession(match { it.localId == 5L }, any(), any()) }
        coVerify { studyRepository.deleteSession(session) }
    }
}
