package com.example.clamhustel.feature.study

import com.example.clamhustel.core.network.AvailabilityDto
import com.example.clamhustel.core.network.GenerateScheduleRequest
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.core.network.StudyPlanDto
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.domain.SchedulePreviewValidator
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import com.example.clamhustel.feature.study.notifications.StudyReminderType
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewViewModel
import com.example.clamhustel.feature.study.ui.schedule.PlanViewModel
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import io.mockk.coEvery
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
class StudyAccountabilityAndNotificationsTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `xp reward curve reduces 25 percent per completed quarter of scheduled duration`() {
        assertEquals(20, StudyRepository.computePotentialXp(120, 0))
        assertEquals(20, StudyRepository.computePotentialXp(120, 20))
        assertEquals(15, StudyRepository.computePotentialXp(120, 30))
        assertEquals(15, StudyRepository.computePotentialXp(120, 40))
        assertEquals(10, StudyRepository.computePotentialXp(120, 60))
        assertEquals(5, StudyRepository.computePotentialXp(120, 90))
        assertEquals(0, StudyRepository.computePotentialXp(120, 120))
    }

    @Test
    fun `reminder scheduler builds 10min before, start, end, and miss triggers and cancels for finished sessions`() {
        val baseStartMs = 1_800_000_000_000L
        val session = StudySessionEntity(
            localId = 1L,
            remoteId = "rem_1",
            subjectId = "sub_1",
            taskId = null,
            date = "2026-12-08",
            startMin = 600,
            durationMin = 120,
            goal = "Calculus",
            source = "ai",
            done = false,
            status = StudySessionStatus.SCHEDULED,
            scheduledStartAt = baseStartMs,
            scheduledEndAt = baseStartMs + 120 * 60_000L
        )
        val nowBefore = baseStartMs - 30 * 60_000L
        val triggers = StudyReminderScheduler.computeReminderSchedulePlan(session, nowBefore)
        assertEquals(
            listOf(
                StudyReminderType.REMINDER_10_MIN,
                StudyReminderType.REMINDER_START,
                StudyReminderType.REMINDER_END,
                StudyReminderType.RECONCILE_MISS
            ),
            triggers.map { it.type }
        )

        // IN_PROGRESS suppresses 10-min and start reminders
        val inProgress = session.copy(status = StudySessionStatus.IN_PROGRESS)
        val inProgressTriggers = StudyReminderScheduler.computeReminderSchedulePlan(inProgress, baseStartMs + 60_000L)
        assertEquals(
            listOf(StudyReminderType.REMINDER_END, StudyReminderType.RECONCILE_MISS),
            inProgressTriggers.map { it.type }
        )

        // COMPLETED, MISSED, CANCELLED emit zero triggers
        listOf(
            session.copy(status = StudySessionStatus.COMPLETED, done = true),
            session.copy(status = StudySessionStatus.MISSED),
            session.copy(status = StudySessionStatus.CANCELLED)
        ).forEach { settled ->
            assertTrue(StudyReminderScheduler.computeReminderSchedulePlan(settled, nowBefore).isEmpty())
        }
    }

    @Test
    fun `draft validator counts existing active sessions toward daily limit and checks breakMinutes`() {
        val tomorrow = LocalDate.now().plusDays(1).toString()
        val existing = listOf(
            StudySessionEntity(
                localId = 1,
                subjectId = "s1",
                taskId = null,
                date = tomorrow,
                startMin = 540,
                durationMin = 90,
                goal = "Existing",
                source = "manual",
                done = false,
                status = StudySessionStatus.SCHEDULED
            ),
            StudySessionEntity(
                localId = 2,
                subjectId = "s1",
                taskId = null,
                date = tomorrow,
                startMin = 700,
                durationMin = 60,
                goal = "Cancelled should not block limit",
                source = "manual",
                done = false,
                status = StudySessionStatus.CANCELLED
            )
        )

        // 90m existing + 45m proposed = 135m > 120m daily cap, and 5m break < 15m
        val result = SchedulePreviewValidator.validateDraftPlan(
            sessions = listOf(SessionRequest("s1", null, tomorrow, 635, 45, "Too close & over cap")),
            today = LocalDate.now(),
            maxDailyMinutes = 120,
            breakMinutes = 15,
            existingSessions = existing
        )

        assertFalse(result.isValid)
        assertTrue(result.errors.any { it.contains("15 min break") })
        assertTrue(result.errors.any { it.contains("max daily limit (120 min)") })
    }

    @Test
    fun `plan preview handles empty task deselection, over 10 tasks, and learning profile separation`() = runTest {
        val tomorrow = LocalDate.now().plusDays(1)
        val weekdayJs = tomorrow.dayOfWeek.value % 7
        val studyRepository = mockk<StudyRepository>(relaxed = true)
        val wellnessRepository = mockk<WellnessRepository>(relaxed = true)
        val subjectsFlow = MutableStateFlow(
            listOf(SubjectEntity(localId = 1, remoteId = "s1", name = "Math", color = "accent", difficulty = 4, examDate = null))
        )
        val tasksList = (1..14).map { idx ->
            TaskEntity(
                localId = idx.toLong(),
                remoteId = "t_$idx",
                subjectId = "s1",
                title = "Task $idx",
                dueAt = null,
                priority = "med",
                estimatedMin = 30,
                status = "todo",
                completedAt = null,
                isSynced = true
            )
        }
        val tasksFlow = MutableStateFlow(tasksList)
        val sessionsFlow = MutableStateFlow<List<StudySessionEntity>>(emptyList())

        every { studyRepository.subjects } returns subjectsFlow
        every { studyRepository.tasks } returns tasksFlow
        every { studyRepository.sessions } returns sessionsFlow
        coEvery { wellnessRepository.getLearningProfile() } returns Result.Success(
            LearningProfileDto(peakFocusPeriod = "morning", preferredSessionMin = 60, preferredBreakMin = 15)
        )

        val vm = PlanPreviewViewModel(studyRepository, wellnessRepository)
        advanceUntilIdle()

        // All 14 tasks retained without take(10) truncation
        assertEquals(14, vm.uiState.value.openTasks.size)

        // Manual preferences remain intact even after profile loads/refreshes
        vm.setPreferredStudyPeriod("evening")
        vm.setBreakMinutes(5)
        vm.refreshLearningProfile()
        advanceUntilIdle()
        assertEquals("evening", vm.uiState.value.preferredStudyPeriod)
        assertEquals(5, vm.uiState.value.breakMinutes)

        // Turning off learning profile uses manual preferences
        vm.setUseLearningProfile(false)
        assertEquals("evening", vm.effectiveStudyPeriod())
        assertEquals(5, vm.effectiveBreakMinutes())

        // Turning on learning profile derives profile preferences at request time
        vm.setUseLearningProfile(true)
        assertEquals("morning", vm.effectiveStudyPeriod())
        assertEquals(15, vm.effectiveBreakMinutes())

        // Deselect all -> explicitly NONE (empty list), NOT ALL
        vm.deselectAllTasks()
        assertTrue(vm.uiState.value.selectedTaskIds.isEmpty())

        vm.uiState.value.dayAvailability.forEach { vm.setDayEnabled(it.day, it.day == weekdayJs) }
        vm.setDayTimeWindow(weekdayJs, 1000, 1240)
        vm.setStartDate(tomorrow)

        val reqSlot = slot<GenerateScheduleRequest>()
        coEvery { studyRepository.generateAiPlanDraft(capture(reqSlot)) } returns StudyPlanDto(
            _id = "p1",
            title = "Plan",
            status = "DRAFT",
            proposedSessions = listOf(SessionRequest("s1", null, tomorrow.toString(), 1000, 60, "Study"))
        )

        vm.generatePlan()
        advanceUntilIdle()
        assertEquals("NONE", reqSlot.captured.taskSelectionMode)
        assertEquals(emptyList<String>(), reqSlot.captured.taskIds)
    }

    @Test
    fun `today accountability summary computes counts, xp earned, remaining minutes, and next countdown`() {
        val nowMs = 1_800_000_000_000L
        val today = "2026-12-08"
        val sessions = listOf(
            StudySessionEntity(
                localId = 1, subjectId = "s1", taskId = null, date = today, startMin = 540, durationMin = 60,
                goal = "Done", source = "ai", done = true, status = StudySessionStatus.COMPLETED, xpEarned = 15,
                scheduledStartAt = nowMs - 120 * 60_000L, scheduledEndAt = nowMs - 60 * 60_000L
            ),
            StudySessionEntity(
                localId = 2, subjectId = "s1", taskId = null, date = today, startMin = 600, durationMin = 60,
                goal = "Missed", source = "ai", done = false, status = StudySessionStatus.MISSED,
                scheduledStartAt = nowMs - 90 * 60_000L, scheduledEndAt = nowMs - 30 * 60_000L
            ),
            StudySessionEntity(
                localId = 3, subjectId = "s1", taskId = null, date = today, startMin = 720, durationMin = 90,
                goal = "Upcoming", source = "ai", done = false, status = StudySessionStatus.SCHEDULED,
                scheduledStartAt = nowMs + 25 * 60_000L, scheduledEndAt = nowMs + 115 * 60_000L
            )
        )

        val summary = PlanViewModel.computeTodayAccountability(sessions, today, nowMs)
        assertEquals(1, summary.completedCount)
        assertEquals(1, summary.missedCount)
        assertEquals(1, summary.upcomingCount)
        assertEquals(15, summary.xpEarnedToday)
        assertEquals(90, summary.remainingPlannedMinutes)
        assertEquals(25, summary.nextSessionCountdownMinutes)
    }
}
