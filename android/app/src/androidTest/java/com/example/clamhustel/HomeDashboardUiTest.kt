package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.core.network.DailyGoalDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.core.network.StudySessionDto
import com.example.clamhustel.core.network.TaskDto
import com.example.clamhustel.core.network.UserProfileDto
import com.example.clamhustel.core.network.WeeklyStudyMinuteDto
import com.example.clamhustel.feature.home.ui.HomeDashboardContent
import com.example.clamhustel.feature.home.ui.ScheduleTasksData
import com.example.clamhustel.feature.home.ui.SectionState
import com.example.clamhustel.feature.wellness.data.remote.InsightsResponse
import com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse
import com.example.clamhustel.feature.wellness.data.remote.RecommendationDto
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class HomeDashboardUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun dashboardRendersRealMetricsWithoutQuickActionsShortcutRow() {
        var viewAllClicked = false

        val overview = ProgressOverviewDto(
            xp = 320,
            level = 4,
            xpIntoLevel = 120,
            xpForNext = 200,
            streaks = listOf(StreakDto(activity = "study", currentStreak = 5, longestStreak = 8)),
            weeklyStudyMinutes = listOf(WeeklyStudyMinuteDto("bio", totalMin = 150)),
            focusMinutes = 90,
            quizAverage = 84,
            moodAverage = 4.1
        )
        val goal = DailyGoalDto("g1", "u1", "2026-12-07", targetMin = 60, achievedMin = 30)
        val scheduleData = ScheduleTasksData(
            schedules = listOf(
                StudySessionDto(_id = "s1", title = "Cell Biology", date = "2026-12-07", startMin = 600, durationMin = 45, done = true),
                StudySessionDto(_id = "s2", title = "Calculus Review", date = "2026-12-07", startMin = 900, durationMin = 60, done = false)
            ),
            tasks = listOf(
                TaskDto(_id = "t1", title = "Practice Sheet", status = "todo", priority = "high", estimatedMin = 20)
            )
        )

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                HomeDashboardContent(
                    overviewState = SectionState.Success(overview),
                    dailyGoalState = SectionState.Success(goal),
                    scheduleTasksState = SectionState.Success(scheduleData),
                    wellnessState = SectionState.Success(MoodSummaryResponse(avg = 4.2, trend = 0.2, topTags = listOf("calm", "focused"))),
                    insightsState = SectionState.Success(
                        InsightsResponse(
                            summary = "Steady week",
                            patterns = emptyList(),
                            recommendations = listOf(RecommendationDto("PLAN_STUDY", "Take short breaks between sessions."))
                        )
                    ),
                    userState = SectionState.Success(UserProfileDto("u1", "Alex Morgan", "alex@example.com", "UTC")),
                    celebratedLevel = null,
                    today = LocalDate.of(2026, 12, 7),
                    nowMinutes = 610,
                    onDismissCelebration = {},
                    onRetryGoal = {},
                    onRetrySchedule = {},
                    onRetryOverview = {},
                    onRetryWellness = {},
                    onRetryInsights = {},
                    onNavigateToProgress = {},
                    onNavigateToChallenges = {},
                    onStartFocus = {},
                    onPlanWithAi = {},
                    onNavigateToStudy = { viewAllClicked = true },
                    onNavigateToMood = {},
                    onNavigateToInsights = {}
                )
            }
        }

        // Greeting and metrics present
        composeRule.onNodeWithText("Hello, Alex Morgan").assertIsDisplayed()
        composeRule.onNodeWithText("5 day streak").assertIsDisplayed()
        composeRule.onNodeWithTag("home_primary_focus_card").assertIsDisplayed()
        composeRule.onNodeWithText("View all").performClick()
        assertTrue(viewAllClicked)

        // Quick-actions shortcut tiles removed
        composeRule.onNodeWithText("Assistant").assertDoesNotExist()
        composeRule.onNodeWithText("Planner").assertDoesNotExist()
    }
}
