package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.clamhustel.core.designsystem.glass.GlassNavDock
import com.example.clamhustel.navigation.bottomNavItems
import com.example.clamhustel.navigation.glassNavItems
import com.example.clamhustel.navigation.shouldShowGlobalDock
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlobalDockNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun dockTracksTopLevelRoutesAndReturnsAfterNestedBack() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                var mainRoute by remember { mutableStateOf("home") }
                var nestedRoute by remember { mutableStateOf<String?>(null) }
                BackHandler(enabled = nestedRoute != null) { nestedRoute = null }
                val selectedIndex = bottomNavItems.indexOfFirst { it.route == mainRoute }

                Scaffold(
                    bottomBar = {
                        if (shouldShowGlobalDock(mainRoute, nestedRoute)) {
                            GlassNavDock(
                                items = glassNavItems(),
                                selectedIndex = selectedIndex,
                                onSelect = { index ->
                                    mainRoute = bottomNavItems[index].route
                                    nestedRoute = null
                                }
                            )
                        }
                    }
                ) { padding ->
                    Column(Modifier.padding(padding)) {
                        Button(
                            onClick = { nestedRoute = "wellness/assistant" },
                            modifier = Modifier.testTag("open_assistant_route")
                        ) {
                            Text("Open assistant")
                        }
                        Button(
                            onClick = { nestedRoute = "focus_running" },
                            modifier = Modifier.testTag("open_focus_running_route")
                        ) {
                            Text("Start focus")
                        }
                    }
                }
            }
        }

        bottomNavItems.forEach { item ->
            composeRule.onNodeWithTag("global_navigation_item_${item.route}").performClick()
            composeRule.onNodeWithTag("global_navigation_dock").assertExists()
            composeRule.onNodeWithTag("global_navigation_item_${item.route}").assertIsSelected()
        }

        composeRule.onNodeWithTag("open_assistant_route").performClick()
        composeRule.onNodeWithTag("global_navigation_dock").assertDoesNotExist()
        pressSystemBack()
        composeRule.onNodeWithTag("global_navigation_dock").assertExists()
        composeRule.onNodeWithTag("global_navigation_item_wellness").assertIsSelected()

        composeRule.onNodeWithTag("global_navigation_item_focus").performClick()
        composeRule.onNodeWithTag("open_focus_running_route").performClick()
        composeRule.onNodeWithTag("global_navigation_dock").assertDoesNotExist()
        pressSystemBack()
        composeRule.onNodeWithTag("global_navigation_dock").assertExists()
        composeRule.onNodeWithTag("global_navigation_item_focus").assertIsSelected()
    }

    private fun pressSystemBack() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
    }
}
