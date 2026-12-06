package com.example.clamhustel.feature.study.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.ui.quizzes.QuizPlayerScreen
import com.example.clamhustel.feature.study.ui.quizzes.QuizResultScreen
import com.example.clamhustel.feature.study.ui.quizzes.QuizzesScreen
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewScreen
import com.example.clamhustel.feature.study.ui.schedule.PlanScreen
import com.example.clamhustel.feature.study.ui.subjects.SubjectsScreen
import com.example.clamhustel.feature.study.ui.tasks.TasksScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    snackbarHostState: SnackbarHostState
) {
    val studyNavController = rememberNavController()
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Plan", "Tasks", "Subjects", "Quizzes")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = {
                        selectedTab = index
                        val route = when (index) {
                            0 -> "plan"
                            1 -> "tasks"
                            2 -> "subjects"
                            else -> "quizzes"
                        }
                        studyNavController.navigate(route) {
                            popUpTo(studyNavController.graph.startDestinationId) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    text = { Text(title) }
                )
            }
        }

        NavHost(
            navController = studyNavController,
            startDestination = "plan",
            modifier = Modifier.weight(1f)
        ) {
            composable("plan") {
                PlanScreen(
                    onNavigateToAvailability = { studyNavController.navigate("ai_preview") },
                    onNavigateToPreview = { studyNavController.navigate("ai_preview") },
                    onStartSession = { session: StudySessionEntity ->
                        // start session or focus
                    },
                    snackbarHostState = snackbarHostState
                )
            }
            composable("tasks") { TasksScreen(snackbarHostState = snackbarHostState) }
            composable("subjects") { SubjectsScreen(snackbarHostState = snackbarHostState) }
            composable("quizzes") {
                QuizzesScreen(
                    onStartQuiz = { studyNavController.navigate("quiz_player") }
                )
            }
            composable("ai_preview") {
                PlanPreviewScreen(
                    onAccepted = { studyNavController.popBackStack() }
                )
            }
            composable("quiz_player") {
                QuizPlayerScreen(
                    onFinished = { studyNavController.navigate("quiz_result") }
                )
            }
            composable("quiz_result") {
                QuizResultScreen(
                    onDone = { studyNavController.popBackStack() }
                )
            }
        }
    }
}
