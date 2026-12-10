package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.core.network.UserProfileDto
import com.example.clamhustel.navigation.AppRoutes
import com.example.clamhustel.navigation.CalmWeekDrawerContent
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DrawerContentUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun drawerShowsFixedHeaderSearchFilterAndAccountFooter() {
        var profileClicked = false

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(
                    modifier = Modifier
                        .width(320.dp)
                        .fillMaxHeight()
                ) {
                    CalmWeekDrawerContent(
                        mainRoute = AppRoutes.Planner,
                        nestedRoute = AppRoutes.PlannerSubjects,
                        user = UserProfileDto("u1", "Alex Morgan", "alex@example.com", "UTC"),
                        onSelectDestination = {},
                        onOpenProfile = { profileClicked = true }
                    )
                }
            }
        }

        // Fixed header & footer visible
        composeRule.onNodeWithTag("drawer_header").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_account_footer").assertIsDisplayed()
        composeRule.onNodeWithText("AM").assertIsDisplayed()
        composeRule.onNodeWithText("Alex Morgan").assertIsDisplayed()

        // Minimum 48dp touch target on drawer items
        composeRule.onNodeWithTag("drawer_item_subjects").assertHeightIsAtLeast(48.dp)

        // Toggle search, filter down, and test empty state
        composeRule.onNodeWithTag("drawer_search_toggle").performClick()
        composeRule.onNodeWithTag("drawer_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_search_input").performTextInput("Quiz")
        composeRule.onNodeWithTag("drawer_item_quizzes").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_item_journal").assertDoesNotExist()

        composeRule.onNodeWithTag("drawer_search_input").performTextInput("zzz_none")
        composeRule.onNodeWithTag("drawer_search_empty").assertIsDisplayed()

        // Footer click works even while search is active
        composeRule.onNodeWithTag("drawer_account_footer").performClick()
        assertTrue(profileClicked)
    }
}
