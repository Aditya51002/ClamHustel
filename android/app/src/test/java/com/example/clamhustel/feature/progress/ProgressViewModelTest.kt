package com.example.clamhustel.feature.progress

import com.example.clamhustel.core.network.ChallengeDto
import com.example.clamhustel.core.network.DailyStudyMinuteDto
import com.example.clamhustel.core.network.DistractingAppDto
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.core.network.SubjectDto
import com.example.clamhustel.core.network.SubjectsResponse
import com.example.clamhustel.core.network.WeeklyStudyMinuteDto
import com.example.clamhustel.feature.progress.ui.ProgressUiState
import com.example.clamhustel.feature.progress.ui.ProgressViewModel
import com.example.clamhustel.feature.progress.ui.buildDailyStudySeries
import com.example.clamhustel.feature.progress.ui.buildSubjectBreakdown
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ProgressViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var apiService: MainApiService

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        apiService = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loadProgress populates dashboard metrics, subject breakdown, focus stats, and challenges`() = runTest {
        val today = LocalDate.now().toString()
        val overview = ProgressOverviewDto(
            xp = 450,
            level = 3,
            xpIntoLevel = 150,
            xpForNext = 283,
            streaks = listOf(StreakDto("study", currentStreak = 4, longestStreak = 7)),
            activeChallenges = listOf(
                ChallengeDto("study_3_days", progress = 2, periodStart = today, title = "Study 3 Days", target = 3, xpReward = 200)
            ),
            weeklyStudyMinutes = listOf(
                WeeklyStudyMinuteDto("s1", totalMin = 120, sessionCount = 2),
                WeeklyStudyMinuteDto(null, totalMin = 30, sessionCount = 1)
            ),
            dailyStudyMinutes = listOf(DailyStudyMinuteDto(today, totalMin = 150, sessionCount = 3)),
            totalCompletedStudyMinutes = 150,
            completedStudySessions = 3,
            focusMinutes = 50,
            quizAverage = 85,
            quizAttemptCount = 2,
            moodAverage = 4.2,
            moodEntryCount = 3
        )
        coEvery { apiService.getProgressOverview(7) } returns overview
        coEvery { apiService.getSubjects() } returns SubjectsResponse(
            listOf(SubjectDto(_id = "s1", name = "Physics", difficulty = 4))
        )
        coEvery { apiService.getFocusStats(7) } returns FocusStatsDto(
            totalMinutes = 50,
            completionRate = 100,
            totalSessions = 2,
            topDistractingApps = listOf(DistractingAppDto("pkg", "SocialApp", 2))
        )

        val vm = ProgressViewModel(apiService)
        advanceUntilIdle()

        val state = vm.uiState.value as ProgressUiState.Success
        val dash = state.dashboard
        assertEquals(150, dash.studySummary.totalMinutes)
        assertEquals(3, dash.studySummary.completedSessions)
        assertEquals("Physics", dash.studySummary.topSubjectName)
        assertEquals("Physics", dash.subjectBreakdowns[0].name)
        assertEquals(80, dash.subjectBreakdowns[0].sharePercent)
        assertEquals("Unassigned", dash.subjectBreakdowns[1].name)
        assertEquals(50, dash.focusStats?.totalMinutes)
        assertTrue(dash.hasAnyActivity)
        assertTrue(dash.partialWarnings.isEmpty())
    }

    @Test
    fun `partial failure in focus stats or subjects still renders overview with warning`() = runTest {
        coEvery { apiService.getProgressOverview(7) } returns ProgressOverviewDto(
            xp = 0,
            level = 1,
            xpIntoLevel = 0,
            xpForNext = 100,
            focusMinutes = 0,
            quizAverage = 0,
            moodAverage = 0.0
        )
        coEvery { apiService.getSubjects() } throws RuntimeException("Network timeout")
        coEvery { apiService.getFocusStats(7) } throws RuntimeException("Focus down")

        val vm = ProgressViewModel(apiService)
        advanceUntilIdle()

        val state = vm.uiState.value as ProgressUiState.Success
        assertFalse(state.dashboard.hasAnyActivity)
        assertEquals(2, state.dashboard.partialWarnings.size)
    }

    @Test
    fun `setPeriodDays switches to 30 days and reloads`() = runTest {
        coEvery { apiService.getProgressOverview(any()) } returns ProgressOverviewDto(
            xp = 10, level = 1, xpIntoLevel = 10, xpForNext = 100, focusMinutes = 0, quizAverage = 0, moodAverage = 0.0
        )
        coEvery { apiService.getSubjects() } returns SubjectsResponse(emptyList())
        coEvery { apiService.getFocusStats(any()) } returns FocusStatsDto(0, 0, 0)

        val vm = ProgressViewModel(apiService)
        advanceUntilIdle()
        vm.setPeriodDays(30)
        advanceUntilIdle()

        coVerify { apiService.getProgressOverview(30) }
        coVerify { apiService.getFocusStats(30) }
        assertEquals(30, (vm.uiState.value as ProgressUiState.Success).dashboard.selectedDays)
    }

    @Test
    fun `buildDailyStudySeries maps days with zero-filled gaps`() {
        val today = LocalDate.of(2026, 12, 7)
        val bars = buildDailyStudySeries(
            dailyMinutes = listOf(DailyStudyMinuteDto("2026-12-07", totalMin = 45, sessionCount = 1)),
            days = 7,
            today = today
        )
        assertEquals(7, bars.size)
        assertEquals("2026-12-01", bars.first().date)
        assertEquals(0, bars.first().minutes)
        assertEquals("2026-12-07", bars.last().date)
        assertEquals(45, bars.last().minutes)
    }

    @Test
    fun `buildSubjectBreakdown handles unassigned and sorting cleanly`() {
        val overview = ProgressOverviewDto(
            xp = 100,
            level = 2,
            xpIntoLevel = 0,
            xpForNext = 183,
            weeklyStudyMinutes = listOf(
                WeeklyStudyMinuteDto("s1", 30, 1),
                WeeklyStudyMinuteDto(null, 60, 2)
            ),
            focusMinutes = 0,
            quizAverage = 0,
            moodAverage = 0.0
        )
        val breakdown = buildSubjectBreakdown(
            overview,
            mapOf("s1" to SubjectDto("s1", "History", difficulty = 2))
        )
        assertEquals("Unassigned", breakdown[0].name)
        assertEquals("History", breakdown[1].name)
    }
}
