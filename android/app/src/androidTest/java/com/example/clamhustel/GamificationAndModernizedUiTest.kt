package com.example.clamhustel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.clamhustel.core.network.AchievementDto
import com.example.clamhustel.core.network.GamificationProfileDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.core.network.XpHistoryItemDto
import com.example.clamhustel.feature.focus.ui.FocusRunningScreen
import com.example.clamhustel.feature.focus.ui.FocusUiState
import com.example.clamhustel.feature.progress.ui.ProgressDashboardContent
import com.example.clamhustel.feature.progress.ui.ProgressDashboardData
import com.example.clamhustel.feature.progress.ui.ProgressUiState
import com.example.clamhustel.feature.progress.ui.WeeklyStudySummary
import com.example.clamhustel.feature.wellness.ui.relaxation.BreathingScreen
import com.example.clamhustel.feature.wellness.ui.stress.StressAssessmentContent
import com.example.clamhustel.feature.wellness.ui.stress.StressUiContent
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GamificationAndModernizedUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun boxBreathingScreenStartsAndShowsCountdownAndControls() {
        composeRule.setContent {
            AppTheme {
                BreathingScreen(onFinish = {})
            }
        }

        composeRule.onNodeWithTag("breathing_phase_label").assertIsDisplayed()
        composeRule.onNodeWithText("Ready").assertIsDisplayed()
        composeRule.onNodeWithTag("breathing_primary_action").performClick()
        composeRule.onNodeWithText("Inhale").assertIsDisplayed()
        composeRule.onNodeWithTag("breathing_phase_countdown").assertIsDisplayed()
        composeRule.onNodeWithTag("breathing_end_early").assertIsDisplayed()
    }

    @Test
    fun stressAssessmentRendersOptionRowsAndNavigation() {
        var selected = -1
        var nextClicked = false
        composeRule.setContent {
            AppTheme {
                StressAssessmentContent(
                    content = StressUiContent(
                        currentQuestionIndex = 0,
                        answers = listOf(2, -1, -1, -1, -1, -1, -1, -1, -1, -1)
                    ),
                    onSelectOption = { selected = it },
                    onPrevious = {},
                    onNextOrReview = { nextClicked = true },
                    onConfirmSubmit = {},
                    onDismissConfirm = {},
                    onReset = {}
                )
            }
        }

        composeRule.onNodeWithText("Question 1 of 10").assertIsDisplayed()
        composeRule.onNodeWithTag("assessment_option_3").performClick()
        assertEquals(3, selected)
        composeRule.onNodeWithTag("assessment_next_button").performClick()
        assertEquals(true, nextClicked)
    }

    @Test
    fun deepFocusStrictModeRendersCountdownBadgeAndDistractions() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                FocusRunningScreen(
                    uiState = FocusUiState(
                        activeTab = "Deep Focus",
                        isStrict = true,
                        isRunning = true,
                        timeLeftSec = 1200,
                        totalPlannedSec = 1500,
                        distractionCount = 2
                    ),
                    subjectName = "Physics",
                    primaryColor = Color(0xFF5947D8),
                    onPause = {},
                    onResume = {},
                    onSkipPhase = {},
                    onEnd = {},
                    onConfirmStrictEnd = {},
                    onDismissCooldown = {}
                )
            }
        }

        composeRule.onNodeWithText("Deep Focus · Strict Mode").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_running_timer").assertIsDisplayed()
        composeRule.onNodeWithText("Distractions blocked: 2").assertIsDisplayed()
    }

    @Test
    fun progressDashboardRendersAcademicWellbeingXpAchievementsAndHistory() {
        val overview = ProgressOverviewDto(
            xp = 420,
            academicXp = 350,
            wellbeingXp = 70,
            level = 3,
            xpIntoLevel = 37,
            xpForNext = 520,
            streaks = listOf(StreakDto(activity = "study", currentStreak = 4, longestStreak = 7)),
            focusMinutes = 60,
            quizAverage = 85,
            moodAverage = 4.0
        )
        val dashboard = ProgressDashboardData(
            selectedDays = 7,
            overview = overview,
            subjectNames = emptyMap(),
            subjectsById = emptyMap(),
            focusStats = null,
            dailyBars = emptyList(),
            studySummary = WeeklyStudySummary(60, 2, 2, 30, "Algorithms"),
            subjectBreakdowns = emptyList(),
            hasAnyActivity = true,
            gamificationProfile = GamificationProfileDto(level = 3, totalXp = 420, academicXp = 350, wellbeingXp = 70, xpIntoLevel = 37, xpForNext = 520),
            achievements = listOf(
                AchievementDto(
                    id = "first_task",
                    title = "First Step",
                    description = "Complete your first study task.",
                    badgeName = "Starter",
                    category = "academic",
                    tier = "bronze",
                    metric = "TASK_COMPLETED",
                    target = 1,
                    progress = 1,
                    unlocked = true
                )
            ),
            xpHistory = listOf(
                XpHistoryItemDto(
                    id = "xp-1",
                    eventType = "JOURNAL_WRITTEN",
                    amount = 15,
                    category = "wellbeing",
                    description = "Saved journal reflection",
                    createdAt = "2026-12-07T10:00:00Z"
                )
            )
        )

        composeRule.setContent {
            AppTheme {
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
        composeRule.onNodeWithText("Academic XP").assertIsDisplayed()
        composeRule.onNodeWithText("Wellbeing XP").assertIsDisplayed()
    }
}
