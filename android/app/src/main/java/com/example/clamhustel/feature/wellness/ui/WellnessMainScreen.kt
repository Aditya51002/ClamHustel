package com.example.clamhustel.feature.wellness.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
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
    snackbarHostState: SnackbarHostState
) {
    val wellnessNavController = rememberNavController()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Assistant", "Mood", "Journal", "Insights", "Tools")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = {
                        selectedTab = index
                        val route = when (index) {
                            0 -> "assistant"
                            1 -> "mood"
                            2 -> "journal"
                            3 -> "insights"
                            else -> "tools"
                        }
                        wellnessNavController.navigate(route) {
                            popUpTo(wellnessNavController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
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
                            "START_FOCUS" -> {}
                            "OPEN_BREATHING" -> wellnessNavController.navigate("breathing")
                            "LOG_MOOD" -> {
                                selectedTab = 1
                                wellnessNavController.navigate("mood") { launchSingleTop = true }
                            }
                            "PLAN_STUDY" -> {}
                        }
                    },
                    snackbarHostState = snackbarHostState
                )
            }
            composable("mood") { MoodScreen(snackbarHostState = snackbarHostState) }
            composable("journal") { JournalScreen(snackbarHostState = snackbarHostState) }
            composable("insights") { InsightsScreen(onNavigateToAction = {}) }
            composable("tools") {
                Column(modifier = Modifier.padding(16.dp)) {
                    Button(onClick = { wellnessNavController.navigate("stress") }, modifier = Modifier.fillMaxWidth()) { Text("Stress Assessment (PSS-10)") }
                    Spacer(modifier = Modifier.padding(4.dp))
                    Button(onClick = { wellnessNavController.navigate("breathing") }, modifier = Modifier.fillMaxWidth()) { Text("Breathing Exercises") }
                    Spacer(modifier = Modifier.padding(4.dp))
                    Button(onClick = { wellnessNavController.navigate("grounding") }, modifier = Modifier.fillMaxWidth()) { Text("5-4-3-2-1 Grounding") }
                    Spacer(modifier = Modifier.padding(4.dp))
                    Button(onClick = { wellnessNavController.navigate("profile") }, modifier = Modifier.fillMaxWidth()) { Text("Learning Profile") }
                    Spacer(modifier = Modifier.padding(4.dp))
                    Button(onClick = { wellnessNavController.navigate("support") }, modifier = Modifier.fillMaxWidth()) { Text("Support & Helplines") }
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
