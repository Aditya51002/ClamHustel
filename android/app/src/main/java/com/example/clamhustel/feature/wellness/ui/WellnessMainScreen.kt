package com.example.clamhustel.feature.wellness.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.clamhustel.R
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantScreen
import com.example.clamhustel.feature.wellness.ui.insights.InsightsScreen
import com.example.clamhustel.feature.wellness.ui.journal.JournalScreen
import com.example.clamhustel.feature.wellness.ui.learningprofile.LearningProfileScreen
import com.example.clamhustel.feature.wellness.ui.mood.MoodScreen
import com.example.clamhustel.feature.wellness.ui.relaxation.BreathingScreen
import com.example.clamhustel.feature.wellness.ui.relaxation.GroundingScreen
import com.example.clamhustel.feature.wellness.ui.stress.StressScreen
import com.example.clamhustel.feature.wellness.ui.support.SupportScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellnessMainScreen(
    snackbarHostState: SnackbarHostState,
    onNavigateToTab: (String) -> Unit = {}
) {
    val wellnessNavController = rememberNavController()
    var selectedTab by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        Triple("assistant", stringResource(R.string.wellness_tab_assistant), Icons.Default.Star),
        Triple("mood", stringResource(R.string.wellness_tab_mood), Icons.Default.Face),
        Triple("journal", stringResource(R.string.wellness_tab_journal), Icons.Default.Edit),
        Triple("insights", stringResource(R.string.wellness_tab_insights), Icons.Default.Info),
        Triple("tools", stringResource(R.string.wellness_tab_tools), Icons.Default.Build)
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, (route, title, icon) ->
                Tab(
                    selected = selectedTab == index,
                    onClick = {
                        selectedTab = index
                        wellnessNavController.navigate(route) {
                            popUpTo(wellnessNavController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(icon, contentDescription = title) },
                    text = { Text(title) }
                )
            }
        }

        NavHost(
            navController = wellnessNavController,
            startDestination = "assistant",
            modifier = Modifier.weight(1f)
        ) {
            composable("assistant") {
                AssistantScreen(
                    onNavigateToSupport = { wellnessNavController.navigate("support") },
                    onPerformAction = { action ->
                        when(action) {
                            "START_FOCUS" -> onNavigateToTab("focus")
                            "OPEN_BREATHING" -> {
                                selectedTab = 4
                                wellnessNavController.navigate("breathing")
                            }
                            "LOG_MOOD" -> {
                                selectedTab = 1
                                wellnessNavController.navigate("mood") { launchSingleTop = true }
                            }
                            "PLAN_STUDY" -> onNavigateToTab("study")
                        }
                    },
                    snackbarHostState = snackbarHostState
                )
            }
            composable("mood") { MoodScreen(snackbarHostState = snackbarHostState) }
            composable("journal") { JournalScreen(snackbarHostState = snackbarHostState) }
            composable("insights") { InsightsScreen(onNavigateToAction = {}) }
            composable("tools") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(stringResource(R.string.wellness_tools_title), style = MaterialTheme.typography.titleLarge)

                    val tools = listOf(
                        Triple(stringResource(R.string.wellness_tool_stress), Icons.Default.CheckCircle) { wellnessNavController.navigate("stress") },
                        Triple(stringResource(R.string.wellness_tool_breathing), Icons.Default.Favorite) { wellnessNavController.navigate("breathing") },
                        Triple(stringResource(R.string.wellness_tool_grounding), Icons.Default.Place) { wellnessNavController.navigate("grounding") },
                        Triple(stringResource(R.string.wellness_tool_profile), Icons.Default.Person) { wellnessNavController.navigate("profile") },
                        Triple(stringResource(R.string.wellness_tool_support), Icons.Default.Phone) { wellnessNavController.navigate("support") }
                    )

                    tools.chunked(2).forEach { rowTools ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowTools.forEach { (title, icon, onClick) ->
                                Card(
                                    onClick = onClick,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(110.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                            if (rowTools.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
            composable("stress") { StressScreen(snackbarHostState = snackbarHostState) }
            composable("breathing") { BreathingScreen(onFinish = { wellnessNavController.popBackStack() }) }
            composable("grounding") { GroundingScreen(onComplete = { wellnessNavController.popBackStack() }) }
            composable("profile") { LearningProfileScreen(snackbarHostState = snackbarHostState) }
            composable("support") { SupportScreen() }
        }
    }
}
