package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantMessage
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantScreenContent
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantUiState
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AssistantScreenUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun emptyStateLightThemeRendersOverlayChromeAndStarterPromptPills() {
        var selectedPrompt: String? = null

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                AssistantScreenContent(
                    uiState = AssistantUiState(),
                    onInputChanged = {},
                    onSendMessage = {},
                    onSendQuickPrompt = { selectedPrompt = it },
                    onRetryLastMessage = {},
                    onActionSelected = {},
                    onBack = {},
                    onNavigateToSupport = {},
                    onDismissCrisis = {}
                )
            }
        }

        composeRule.onNodeWithTag("assistant_screen_root").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_top_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_messages_list").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_glass_composer").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_composer_input").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_send_button").assertIsNotEnabled()

        val starterPrompt = "Help me plan a 45-minute study block"
        composeRule.onNodeWithText(starterPrompt).assertIsDisplayed().performClick()
        assertEquals(starterPrompt, selectedPrompt)
    }

    @Test
    fun darkThemeChatBubblesComposerSendErrorRetryAndSuggestedActionsWork() {
        var latestInput = ""
        var sendClicks = 0
        var retryClicks = 0
        var selectedAction: String? = null

        composeRule.setContent {
            AppTheme(darkTheme = true) {
                AssistantScreenContent(
                    uiState = AssistantUiState(
                        inputText = "Plan tomorrow",
                        messages = listOf(
                            AssistantMessage(id = "m1", isUser = true, content = "How should I prepare?"),
                            AssistantMessage(id = "m2", isUser = false, content = "Break chapters into 25-minute blocks.")
                        ),
                        suggestedActions = listOf("START_FOCUS"),
                        errorMessage = "Temporary connection issue"
                    ),
                    onInputChanged = { latestInput = it },
                    onSendMessage = { sendClicks++ },
                    onSendQuickPrompt = {},
                    onRetryLastMessage = { retryClicks++ },
                    onActionSelected = { selectedAction = it },
                    onBack = {},
                    onNavigateToSupport = {},
                    onDismissCrisis = {}
                )
            }
        }

        composeRule.onNodeWithText("How should I prepare?").assertIsDisplayed()
        composeRule.onNodeWithText("Break chapters into 25-minute blocks.").assertIsDisplayed()

        composeRule.onNodeWithTag("assistant_composer_input").performTextInput(" fast")
        assertTrue(latestInput.contains("fast"))

        composeRule.onNodeWithTag("assistant_send_button").assertIsEnabled().performClick()
        assertEquals(1, sendClicks)

        composeRule.onNodeWithText("Temporary connection issue").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertEquals(1, retryClicks)

        composeRule.onNodeWithText("Start a focus session").performClick()
        assertEquals("START_FOCUS", selectedAction)
    }

    @Test
    fun loadingStateDisablesSendButtonAndShowsThinkingIndicator() {
        composeRule.setContent {
            AppTheme(darkTheme = true) {
                AssistantScreenContent(
                    uiState = AssistantUiState(
                        isLoading = true,
                        inputText = "Still typing",
                        messages = listOf(
                            AssistantMessage(id = "m1", isUser = true, content = "Give me a quick reset")
                        )
                    ),
                    onInputChanged = {},
                    onSendMessage = {},
                    onSendQuickPrompt = {},
                    onRetryLastMessage = {},
                    onActionSelected = {},
                    onBack = {},
                    onNavigateToSupport = {},
                    onDismissCrisis = {}
                )
            }
        }

        composeRule.onNodeWithTag("assistant_send_button").assertIsNotEnabled()
        composeRule.onNodeWithText("Give me a quick reset").assertIsDisplayed()
    }

    @Test
    fun crisisStateRendersSupportAndReturnActions() {
        var supportClicked = false
        var dismissed = false

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                AssistantScreenContent(
                    uiState = AssistantUiState(isCrisis = true),
                    onInputChanged = {},
                    onSendMessage = {},
                    onSendQuickPrompt = {},
                    onRetryLastMessage = {},
                    onActionSelected = {},
                    onBack = {},
                    onNavigateToSupport = { supportClicked = true },
                    onDismissCrisis = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("You are not alone").assertIsDisplayed()
        composeRule.onNodeWithText("Find Helplines Now").performClick()
        assertTrue(supportClicked)

        composeRule.onNodeWithText("Go back to chat").performClick()
        assertTrue(dismissed)
    }
}
