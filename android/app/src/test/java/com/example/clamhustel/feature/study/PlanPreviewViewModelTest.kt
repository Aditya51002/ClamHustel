package com.example.clamhustel.feature.study

import app.cash.turbine.test
import com.example.clamhustel.core.network.AcceptPlanResponse
import com.example.clamhustel.core.network.GenerateScheduleRequest
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.core.network.StudyPlanDto
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewViewModel
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class PlanPreviewViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var studyRepository: StudyRepository
    private lateinit var wellnessRepository: WellnessRepository
    private lateinit var viewModel: PlanPreviewViewModel
    private val subjectsFlow = MutableStateFlow<List<SubjectEntity>>(emptyList())
    private val tasksFlow = MutableStateFlow<List<TaskEntity>>(emptyList())
    private val sessionsFlow = MutableStateFlow<List<StudySessionEntity>>(emptyList())

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        studyRepository = mockk(relaxed = true)
        wellnessRepository = mockk(relaxed = true)
        every { studyRepository.subjects } returns subjectsFlow
        every { studyRepository.tasks } returns tasksFlow
        every { studyRepository.sessions } returns sessionsFlow
        coEvery { wellnessRepository.getLearningProfile() } returns Result.Success(
            LearningProfileDto(peakFocusPeriod = "evening", preferredSessionMin = 45, preferredBreakMin = 10)
        )
        coEvery { studyRepository.getStudyPlans() } returns emptyList()
        viewModel = PlanPreviewViewModel(studyRepository, wellnessRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `generatePreview populates sessions`() = runTest {
        val tomorrow = LocalDate.now().plusDays(1)
        val mockSessions = listOf(SessionRequest("sub1", null, tomorrow.toString(), 1020, 60, "Math study", false))
        coEvery { studyRepository.generateAiPreview(any(), any(), any()) } returns mockSessions

        viewModel.uiState.test {
            assertEquals(emptyList<SessionRequest>(), awaitItem().sessions)
            viewModel.generatePreview()
            testScheduler.advanceUntilIdle()
            val after = expectMostRecentItem()
            assertEquals(mockSessions, after.sessions)
        }
    }

    @Test
    fun `generatePlan sends student availability, selected subjects, learning profile, and creates draft`() = runTest {
        val tomorrow = LocalDate.now().plusDays(1)
        val weekdayJs = tomorrow.dayOfWeek.value % 7
        val subj1 = SubjectEntity(localId = 1, remoteId = "sub_1", name = "Math", color = "accent", difficulty = 4, examDate = null)
        val subj2 = SubjectEntity(localId = 2, remoteId = "sub_2", name = "Bio", color = "accentAlt", difficulty = 3, examDate = null)
        val task1 = TaskEntity(localId = 1, remoteId = "task_1", subjectId = "sub_1", title = "Mock test", dueAt = null, priority = "high", estimatedMin = 40, status = "todo", completedAt = null)
        subjectsFlow.value = listOf(subj1, subj2)
        tasksFlow.value = listOf(task1)
        advanceUntilIdle()

        // Deselect sub_2, customize weekday availability, opt in mood context
        viewModel.toggleSubject("sub_2")
        viewModel.dayAvailabilityToggleOnly(weekdayJs, 1080, 1260) // 18:00 - 21:00
        viewModel.setStartDate(tomorrow)
        viewModel.setRequirements("Revise calculus integrals")
        viewModel.setIncludeMoodContext(true)

        val requestSlot = slot<GenerateScheduleRequest>()
        val draftSessions = listOf(
            SessionRequest("sub_1", "task_1", tomorrow.toString(), 1080, 60, "Calculus", title = "Calculus Prep")
        )
        coEvery { studyRepository.generateAiPlanDraft(capture(requestSlot)) } returns StudyPlanDto(
            _id = "plan_1",
            title = "Math Exam Plan",
            summary = "1 session proposed",
            status = "DRAFT",
            proposedSessions = draftSessions
        )

        viewModel.generatePlan()
        advanceUntilIdle()

        val sent = requestSlot.captured
        assertEquals(listOf("sub_1"), sent.subjectIds)
        assertEquals("evening", sent.preferredStudyPeriod)
        assertEquals(10, sent.breakMinutes)
        assertEquals(45, sent.preferredSessionMinutes)
        assertTrue(sent.includeMoodContext)
        assertEquals("Revise calculus integrals", sent.requirements)
        assertTrue(sent.availability.any { it.day == weekdayJs && it.startMin == 1080 && it.endMin == 1260 })
        assertEquals("plan_1", viewModel.uiState.value.draftPlan?._id)
        assertEquals(1, viewModel.uiState.value.sessions.size)
    }

    @Test
    fun `editSession revalidates overlap and blocks accept until resolved`() = runTest {
        val tomorrow = LocalDate.now().plusDays(1)
        val weekdayJs = tomorrow.dayOfWeek.value % 7
        val subj1 = SubjectEntity(localId = 1, remoteId = "sub_1", name = "Math", color = "accent", difficulty = 4, examDate = null)
        subjectsFlow.value = listOf(subj1)
        advanceUntilIdle()
        viewModel.dayAvailabilityToggleOnly(weekdayJs, 1020, 1260)
        viewModel.setStartDate(tomorrow)

        val initial = listOf(
            SessionRequest("sub_1", null, tomorrow.toString(), 1020, 60, "Part 1"),
            SessionRequest("sub_1", null, tomorrow.toString(), 1140, 60, "Part 2")
        )
        coEvery { studyRepository.generateAiPlanDraft(any()) } returns StudyPlanDto(
            _id = "plan_1",
            title = "Plan",
            status = "DRAFT",
            proposedSessions = initial
        )
        viewModel.generatePlan()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.validationResult.isValid)

        // Move session 1 to overlap session 0
        viewModel.editSession(1, initial[1].copy(startMin = 1050))
        assertFalse(viewModel.uiState.value.validationResult.isValid)
        viewModel.acceptPreview { }
        coVerify(exactly = 0) { studyRepository.acceptStudyPlan(any(), any()) }

        // Remove conflicting session -> valid again -> accept succeeds
        viewModel.removeSession(1)
        assertTrue(viewModel.uiState.value.validationResult.isValid)

        coEvery { studyRepository.acceptStudyPlan("plan_1", any()) } returns AcceptPlanResponse(
            plan = StudyPlanDto(_id = "plan_1", title = "Plan", status = "ACCEPTED"),
            sessions = emptyList()
        )
        var accepted = false
        viewModel.acceptPreview { accepted = true }
        advanceUntilIdle()
        assertTrue(accepted)
        coVerify(exactly = 1) { studyRepository.acceptStudyPlan("plan_1", any()) }
    }

    @Test
    fun `rejectPlan updates status and regenerate passes parentPlanId`() = runTest {
        val tomorrow = LocalDate.now().plusDays(1)
        val weekdayJs = tomorrow.dayOfWeek.value % 7
        subjectsFlow.value = listOf(
            SubjectEntity(localId = 1, remoteId = "sub_1", name = "Math", color = "accent", difficulty = 4, examDate = null)
        )
        advanceUntilIdle()
        viewModel.dayAvailabilityToggleOnly(weekdayJs, 1020, 1260)
        viewModel.setStartDate(tomorrow)

        val draft1 = StudyPlanDto(
            _id = "plan_v1",
            title = "V1",
            status = "DRAFT",
            version = 1,
            proposedSessions = listOf(SessionRequest("sub_1", null, tomorrow.toString(), 1020, 60, "Study"))
        )
        coEvery { studyRepository.generateAiPlanDraft(any()) } returns draft1
        viewModel.generatePlan()
        advanceUntilIdle()

        val regenSlot = slot<GenerateScheduleRequest>()
        coEvery { studyRepository.generateAiPlanDraft(capture(regenSlot)) } returns draft1.copy(_id = "plan_v2", version = 2)
        viewModel.regenerate()
        advanceUntilIdle()
        assertEquals("plan_v1", regenSlot.captured.parentPlanId)

        coEvery { studyRepository.rejectStudyPlan("plan_v2") } returns draft1.copy(_id = "plan_v2", status = "REJECTED")
        viewModel.rejectPlan()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isRejected)
    }

    private fun PlanPreviewViewModel.dayAvailabilityToggleOnly(enabledDay: Int, startMin: Int, endMin: Int) {
        uiState.value.dayAvailability.forEach { slot ->
            setDayEnabled(slot.day, slot.day == enabledDay)
        }
        setDayTimeWindow(enabledDay, startMin, endMin)
    }

    @Test
    fun `generatePlan with no subjects shows message and skips the request`() = runTest {
        advanceUntilIdle()

        viewModel.generatePlan()

        assertEquals("Add at least one subject in the Subjects tab first.", viewModel.uiState.value.errorMessage)
        coVerify(exactly = 0) { studyRepository.generateAiPlanDraft(any()) }
    }
}
