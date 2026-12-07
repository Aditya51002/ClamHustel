package com.example.clamhustel

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.feature.focus.ui.FocusRunningScreen
import com.example.clamhustel.feature.focus.ui.FocusUiState
import com.example.clamhustel.feature.progress.ui.ProgressDashboardContent
import com.example.clamhustel.feature.progress.ui.ProgressDashboardData
import com.example.clamhustel.feature.progress.ui.ProgressUiState
import com.example.clamhustel.feature.progress.ui.WeeklyStudySummary
import com.example.clamhustel.feature.progress.ui.components.LevelUnlocksCard
import com.example.clamhustel.feature.wellness.ui.relaxation.BreathingScreen
import com.example.clamhustel.ui.theme.AppTheme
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
    fun levelUnlocksCardShowsUnlockedAndLockedRewards() {
        composeRule.setContent {
            AppTheme {
                LevelUnlocksCard(currentLevel = 10)
            }
        }

        composeRule.onNodeWithTag("progress_level_unlocks_card").assertIsDisplayed()
        composeRule.onNodeWithText("Smart Focus Continuity").assertIsDisplayed()
        composeRule.onNodeWithText("Lv 10 · Unlocked").assertIsDisplayed()
        composeRule.onNodeWithText("Locks until Lv 12").assertIsDisplayed()
    }

    @Test
    fun progressDashboardRendersLevelCard() {
        val overview = ProgressOverviewDto(
            xp = 11500,
            level = 10,
            xpIntoLevel = 394,
            xpForNext = 3162,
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
            hasAnyActivity = true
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
    }
}
