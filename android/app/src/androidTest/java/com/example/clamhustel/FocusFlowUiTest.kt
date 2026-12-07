package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.feature.focus.domain.FocusPermissionStatus
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import com.example.clamhustel.feature.focus.ui.AccessibilityDisclosureDialog
import com.example.clamhustel.feature.focus.ui.FocusPermissionsDialog
import com.example.clamhustel.feature.focus.ui.FocusResultScreen
import com.example.clamhustel.feature.focus.ui.FocusRunningScreen
import com.example.clamhustel.feature.focus.ui.FocusUiState
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FocusFlowUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun permissionsDialogShowsCapabilitiesAndDisclosure() {
        var disclosureAccepted = false
        composeRule.setContent {
            AppTheme {
                FocusPermissionsDialog(
                    status = FocusPermissionStatus(
                        accessibilityEnabled = false,
                        usageAccessGranted = false,
                        notificationGranted = true,
                        batteryOptimizationIgnored = false
                    ),
                    onRefreshPermissions = {},
                    onDismiss = {},
                    context = composeRule.activity
                )
            }
        }

        composeRule.onNodeWithTag("focus_permissions_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Accessibility Service (Preferred)").assertIsDisplayed()
        composeRule.onNodeWithText("Usage Access (Alternative)").assertIsDisplayed()
        composeRule.onNodeWithText("Review & Enable").performClick()

        composeRule.onNodeWithTag("accessibility_disclosure_dialog").assertIsDisplayed()

        // Verify disclosure accept triggers callback
        composeRule.setContent {
            AppTheme {
                AccessibilityDisclosureDialog(
                    onAcceptAndContinue = { disclosureAccepted = true },
                    onCancel = {}
                )
            }
        }
        composeRule.onNodeWithTag("accessibility_disclosure_accept").performClick()
        assertTrue(disclosureAccepted)
    }

    @Test
    fun runningScreenShowsSkipBreakAndStrictCooldown() {
        var skipClicked = false
        var strictEndConfirmed = false

        composeRule.setContent {
            AppTheme {
                FocusRunningScreen(
                    uiState = FocusUiState(
                        activeTab = "Pomodoro",
                        isRunning = true,
                        pomodoroPhase = PomodoroPhase.SHORT_BREAK,
                        timeLeftSec = 240,
                        totalPlannedSec = 300
                    ),
                    subjectName = "Algorithms",
                    primaryColor = Color(0xFF4CAF50),
                    onPause = {},
                    onResume = {},
                    onSkipPhase = { skipClicked = true },
                    onEnd = {},
                    onConfirmStrictEnd = {},
                    onDismissCooldown = {}
                )
            }
        }

        composeRule.onNodeWithText("Short Break").assertIsDisplayed()
        composeRule.onNodeWithText("Skip Break").performClick()
        assertTrue(skipClicked)

        composeRule.setContent {
            AppTheme {
                FocusRunningScreen(
                    uiState = FocusUiState(
                        activeTab = "Deep Focus",
                        isStrict = true,
                        isRunning = true,
                        requiresCooldown = true,
                        timeLeftSec = 900,
                        totalPlannedSec = 1500
                    ),
                    subjectName = null,
                    primaryColor = Color(0xFF4CAF50),
                    onPause = {},
                    onResume = {},
                    onSkipPhase = {},
                    onEnd = {},
                    onConfirmStrictEnd = { strictEndConfirmed = true },
                    onDismissCooldown = {}
                )
            }
        }

        composeRule.onNodeWithText("Deep Focus · Strict Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Type I AM FOCUSED").performTextInput("I AM FOCUSED")
        composeRule.onNodeWithText("Confirm End").performClick()
        assertTrue(strictEndConfirmed)
    }

    @Test
    fun resultScreenDisplaysPlannedActualAndBrokenFallback() {
        composeRule.setContent {
            AppTheme {
                FocusResultScreen(
                    result = FocusSessionResponse(
                        _id = "s1",
                        userId = "u1",
                        mode = "normal",
                        plannedMin = 25,
                        startedAt = "2026-12-07T08:00:00Z",
                        endedAt = "2026-12-07T08:25:00Z",
                        completed = true,
                        actualMin = 25,
                        distractionCount = 1,
                        xpEarned = 50
                    ),
                    primaryColor = Color(0xFF4CAF50),
                    backgroundColor = Color.Black,
                    onLogMood = {},
                    onDone = {}
                )
            }
        }

        composeRule.onNodeWithText("Planned: 25 min · Actual: 25 min").assertIsDisplayed()
        composeRule.onNodeWithText("XP earned: +50").assertIsDisplayed()

        composeRule.setContent {
            AppTheme {
                FocusResultScreen(
                    result = FocusSessionResponse(
                        _id = "s2",
                        userId = "u1",
                        mode = "strict",
                        plannedMin = 25,
                        startedAt = "2026-12-07T08:00:00Z",
                        endedAt = "2026-12-07T08:10:00Z",
                        completed = false,
                        actualMin = 10,
                        distractionCount = 2
                    ),
                    primaryColor = Color(0xFF4CAF50),
                    backgroundColor = Color.Black,
                    onLogMood = {},
                    onDone = {}
                )
            }
        }

        composeRule.onNodeWithText("Session ended early — no completion XP awarded.").assertIsDisplayed()
    }
}
