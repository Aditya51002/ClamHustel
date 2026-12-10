package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.core.network.ChallengeDto
import com.example.clamhustel.core.network.DailyStudyMinuteDto
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.feature.progress.ui.DailyChartBar
import com.example.clamhustel.feature.progress.ui.ProgressDashboardContent
import com.example.clamhustel.feature.progress.ui.ProgressDashboardData
import com.example.clamhustel.feature.progress.ui.ProgressUiState
import com.example.clamhustel.feature.progress.ui.SubjectProgressBreakdown
import com.example.clamhustel.feature.progress.ui.WeeklyStudySummary
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProgressDashboardUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun dashboardRendersAllAnalyticsSectionsAndPeriodSwitch() {
        var selectedDays = 7
        val overview = ProgressOverviewDto(
            xp = 380,
            level = 3,
            xpIntoLevel = 120,
            xpForNext = 280,
            streaks = listOf(StreakDto("study", currentStreak = 5, longestStreak = 9)),
            activeChallenges = listOf(
                ChallengeDto("study_3_days", progress = 2, periodStart = "2026-12-07", title = "Study 3 Days", target = 3, xpReward = 200)
            ),
            dailyStudyMinutes = listOf(DailyStudyMinuteDto("2026-12-07", totalMin = 60, sessionCount = 2)),
            totalCompletedStudyMinutes = 60,
            completedStudySessions = 2,
            focusMinutes = 40,
            quizAverage = 88,
            quizAttemptCount = 3,
            moodAverage = 4.3,
            moodEntryCount = 4,
            moodTrend = 0.4
        )
        val dashboard = ProgressDashboardData(
            selectedDays = 7,
            overview = overview,
            subjectNames = mapOf("s1" to "Biology"),
            subjectsById = emptyMap(),
            focusStats = FocusStatsDto(totalMinutes = 40, completionRate = 100, totalSessions = 2),
            dailyBars = listOf(
                DailyChartBar("2026-12-06", "Sun", 0, 0),
                DailyChartBar("2026-12-07", "Mon", 60, 2)
            ),
            studySummary = WeeklyStudySummary(60, 2, 1, 60, "Biology"),
            subjectBreakdowns = listOf(SubjectProgressBreakdown("s1", "Biology", 60, 100, 2, 4, "2026-12-15")),
            hasAnyActivity = true
        )

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ProgressDashboardContent(
                    uiState = ProgressUiState.Success(dashboard),
                    isRefreshing = false,
                    onRefresh = {},
                    onSelectDays = { selectedDays = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("progress_level_card").assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_study_chart_card").assertIsDisplayed()
        composeRule.onNodeWithTag("weekly_study_bar_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("subject_progress_card").assertIsDisplayed()
        composeRule.onNodeWithText("Top subject: Biology").assertIsDisplayed()
        composeRule.onNodeWithTag("progress_period_30d").performClick()
        assertEquals(30, selectedDays)
    }

    @Test
    fun zeroActivityShowsFriendlyFirstWeekEmptyStateWhileKeepingLevelCard() {
        val overview = ProgressOverviewDto(
            xp = 0, level = 1, xpIntoLevel = 0, xpForNext = 100, focusMinutes = 0, quizAverage = 0, moodAverage = 0.0
        )
        val dashboard = ProgressDashboardData(
            selectedDays = 7,
            overview = overview,
            subjectNames = emptyMap(),
            subjectsById = emptyMap(),
            focusStats = null,
            dailyBars = emptyList(),
            studySummary = WeeklyStudySummary(0, 0, 0, 0, null),
            subjectBreakdowns = emptyList(),
            hasAnyActivity = false
        )

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ProgressDashboardContent(
                    uiState = ProgressUiState.Success(dashboard),
                    isRefreshing = false,
                    onRefresh = {},
                    onSelectDays = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("progress_level_card").assertIsDisplayed()
        composeRule.onNodeWithTag("progress_empty_state").assertIsDisplayed()
    }
}
