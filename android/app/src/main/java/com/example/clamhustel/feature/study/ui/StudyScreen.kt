package com.example.clamhustel.feature.study.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.clamhustel.core.designsystem.glass.LocalTopBarClearance
import com.example.clamhustel.ui.theme.GlassSpacing
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.clamhustel.R
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.ui.quizzes.QuizPlayerScreen
import com.example.clamhustel.feature.study.ui.quizzes.QuizResultScreen
import com.example.clamhustel.feature.study.ui.quizzes.QuizzesScreen
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewScreen
import com.example.clamhustel.feature.study.ui.schedule.PlanScreen
import com.example.clamhustel.feature.study.ui.subjects.SubjectsScreen
import com.example.clamhustel.feature.study.ui.tasks.TasksScreen
import com.example.clamhustel.ui.theme.Glass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(
    snackbarHostState: SnackbarHostState,
    requestedRoute: Pair<String, Int>? = null,
    requestedSessionAction: Triple<String, String, Int>? = null,
    onStartFocusForSession: (StudySessionEntity, String?) -> Unit = { _, _ -> },
    onNestedRouteChanged: (String?) -> Unit = {}
) {
    val studyNavController = rememberNavController()
    val currentEntry by studyNavController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val tabs = listOf(
        "plan" to stringResource(R.string.study_tab_plan),
        "tasks" to stringResource(R.string.study_tab_tasks),
        "subjects" to stringResource(R.string.study_tab_subjects),
        "quizzes" to stringResource(R.string.study_tab_quizzes)
    )
    val selectedTab = tabs.indexOfFirst { it.first == currentRoute }.coerceAtLeast(0)

    LaunchedEffect(currentRoute) {
        onNestedRouteChanged(currentRoute)
    }

    LaunchedEffect(requestedRoute?.second) {
        val target = requestedRoute?.first ?: return@LaunchedEffect
        if (currentRoute != target) {
            studyNavController.navigate(target) {
                popUpTo(studyNavController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val tabRoutes = remember { tabs.map { it.first } }
    val useScrollableTabs = LocalDensity.current.fontScale >= 1.2f ||
        LocalConfiguration.current.screenWidthDp < 360

    Column(modifier = Modifier.fillMaxSize()) {
        if (currentRoute == null || currentRoute in tabRoutes) {
            val tabItems: @Composable () -> Unit = {
                tabs.forEachIndexed { index, (route, title) ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            studyNavController.navigate(route) {
                                popUpTo(studyNavController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        text = {
                            Text(
                                text = title,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selectedContentColor = Glass.colors.accent,
                        unselectedContentColor = Glass.colors.textSecondary
                    )
                }
            }
            if (useScrollableTabs) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    modifier = Modifier.padding(top = LocalTopBarClearance.current),
                    containerColor = Color.Transparent,
                    contentColor = Glass.colors.textPrimary,
                    edgePadding = GlassSpacing.ScreenHorizontal,
                    divider = { HorizontalDivider(color = Glass.colors.borderSubtle) },
                    tabs = tabItems
                )
            } else {
                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    modifier = Modifier.padding(top = LocalTopBarClearance.current),
                    containerColor = Color.Transparent,
                    contentColor = Glass.colors.textPrimary,
                    divider = { HorizontalDivider(color = Glass.colors.borderSubtle) },
                    tabs = tabItems
                )
            }
        }

        NavHost(
            navController = studyNavController,
            startDestination = requestedRoute?.first ?: "plan",
            modifier = Modifier.weight(1f)
        ) {
            composable("plan") {
                PlanScreen(
                    onNavigateToAvailability = { studyNavController.navigate("ai_preview") },
                    snackbarHostState = snackbarHostState,
                    requestedSessionAction = requestedSessionAction,
                    onStartFocusForSession = onStartFocusForSession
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
