package com.example.clamhustel.feature.wellness.ui

import com.example.clamhustel.ui.theme.GlassSpacing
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantScreen
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantViewModel
import com.example.clamhustel.feature.wellness.ui.insights.InsightsScreen
import com.example.clamhustel.feature.wellness.ui.journal.JournalScreen
import com.example.clamhustel.feature.wellness.ui.journal.JournalViewModel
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
    initialRoute: String = "wellness_home",
    onNavigateToTab: (String) -> Unit = {},
    onNestedRouteChanged: (String?) -> Unit = {}
) {
    val wellnessNavController = rememberNavController()
    val assistantViewModel: AssistantViewModel = hiltViewModel()
    val journalViewModel: JournalViewModel = hiltViewModel()
    val currentEntry by wellnessNavController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    var selectedTab by remember(initialRoute) {
        mutableIntStateOf(
            listOf("wellness_home", "mood", "journal", "insights", "tools")
                .indexOf(initialRoute.takeUnless { it == "assistant" } ?: "wellness_home")
                .coerceAtLeast(0)
        )
    }
    val startRoute = initialRoute.takeUnless { it == "assistant" } ?: "wellness_home"
    val tabRoutes = listOf("wellness_home", "mood", "journal", "insights", "tools")

    val tabs = listOf(
        Triple("wellness_home", stringResource(R.string.wellness_tab_home), Icons.Default.Favorite),
        Triple("mood", stringResource(R.string.wellness_tab_mood), Icons.Default.Face),
        Triple("journal", stringResource(R.string.wellness_tab_journal), Icons.Default.Edit),
        Triple("insights", stringResource(R.string.wellness_tab_insights), Icons.Default.Info),
        Triple("tools", stringResource(R.string.wellness_tab_tools), Icons.Default.Build)
    )

    LaunchedEffect(currentRoute) {
        onNestedRouteChanged(currentRoute)
        val routeTab = tabRoutes.indexOf(currentRoute)
        if (routeTab >= 0) selectedTab = routeTab
    }

    LaunchedEffect(initialRoute) {
        if (currentRoute != null && currentRoute != startRoute) {
            selectedTab = tabRoutes.indexOf(startRoute).coerceAtLeast(0)
            wellnessNavController.navigate(startRoute) {
                launchSingleTop = true
            }
        }
    }

    val dispatchAction: (String) -> Unit = { action ->
        when (action) {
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
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (currentRoute in tabRoutes) {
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
        }

        NavHost(
            navController = wellnessNavController,
            startDestination = startRoute,
            modifier = Modifier.weight(1f)
        ) {
            composable("wellness_home") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(GlassSpacing.ScreenHorizontal)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        stringResource(R.string.wellness_landing_title),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    FeatureRow(
                        title = stringResource(R.string.wellness_talk_to_assistant),
                        subtitle = stringResource(R.string.wellness_talk_to_assistant_subtitle),
                        icon = Icons.Default.Star,
                        onClick = { wellnessNavController.navigate("wellness/assistant") }
                    )
                    FeatureRow(
                        title = stringResource(R.string.wellness_tab_mood),
                        subtitle = stringResource(R.string.wellness_mood_subtitle),
                        icon = Icons.Default.Face,
                        onClick = {
                            selectedTab = 1
                            wellnessNavController.navigate("mood")
                        }
                    )
                    FeatureRow(
                        title = stringResource(R.string.wellness_tab_journal),
                        subtitle = stringResource(R.string.wellness_journal_subtitle),
                        icon = Icons.Default.Edit,
                        onClick = {
                            selectedTab = 2
                            wellnessNavController.navigate("journal")
                        }
                    )
                    FeatureRow(
                        title = stringResource(R.string.wellness_tab_insights),
                        subtitle = stringResource(R.string.wellness_insights_subtitle),
                        icon = Icons.Default.Info,
                        onClick = {
                            selectedTab = 3
                            wellnessNavController.navigate("insights")
                        }
                    )
                    FeatureRow(
                        title = stringResource(R.string.wellness_tab_tools),
                        subtitle = stringResource(R.string.wellness_tools_subtitle),
                        icon = Icons.Default.Build,
                        onClick = {
                            selectedTab = 4
                            wellnessNavController.navigate("tools")
                        }
                    )
                }
            }
            composable("wellness/assistant") {
                AssistantScreen(
                    viewModel = assistantViewModel,
                    onBack = { wellnessNavController.popBackStack() },
                    onNavigateToSupport = { wellnessNavController.navigate("support") },
                    onPerformAction = dispatchAction
                )
            }
            composable("mood") { MoodScreen(snackbarHostState = snackbarHostState) }
            composable("journal") {
                JournalScreen(
                    viewModel = journalViewModel,
                    snackbarHostState = snackbarHostState,
                    onOpenEditor = {
                        journalViewModel.setIsEditing(true)
                        wellnessNavController.navigate("journal/editor")
                    }
                )
            }
            composable("journal/editor") {
                JournalScreen(
                    viewModel = journalViewModel,
                    snackbarHostState = snackbarHostState,
                    onBack = { wellnessNavController.popBackStack() }
                )
            }
            composable("insights") { InsightsScreen(onNavigateToAction = dispatchAction) }
            composable("tools") {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(GlassSpacing.ScreenHorizontal)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(stringResource(R.string.wellness_tools_title), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    FeatureRow(
                        stringResource(R.string.wellness_tool_stress),
                        stringResource(R.string.wellness_tool_stress_subtitle),
                        Icons.Default.CheckCircle
                    ) { wellnessNavController.navigate("stress") }
                    FeatureRow(
                        stringResource(R.string.wellness_tool_breathing),
                        stringResource(R.string.wellness_tool_breathing_subtitle),
                        Icons.Default.Favorite
                    ) { wellnessNavController.navigate("breathing") }
                    FeatureRow(
                        stringResource(R.string.wellness_tool_grounding),
                        stringResource(R.string.wellness_tool_grounding_subtitle),
                        Icons.Default.Place
                    ) { wellnessNavController.navigate("grounding") }
                    FeatureRow(
                        stringResource(R.string.wellness_tool_profile),
                        stringResource(R.string.wellness_tool_profile_subtitle),
                        Icons.Default.Person
                    ) { wellnessNavController.navigate("profile") }
                    FeatureRow(
                        stringResource(R.string.wellness_tool_support),
                        stringResource(R.string.wellness_tool_support_subtitle),
                        Icons.Default.Phone
                    ) { wellnessNavController.navigate("support") }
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
