package com.example.clamhustel.feature.wellness.ui

import com.example.clamhustel.ui.theme.GlassSpacing
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.pressable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.IconTab
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.LocalTopBarClearance
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantScreen
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantViewModel
import com.example.clamhustel.feature.wellness.ui.insights.InsightsScreen
import com.example.clamhustel.feature.wellness.ui.journal.JournalScreen
import com.example.clamhustel.feature.wellness.ui.journal.JournalViewModel
import com.example.clamhustel.feature.wellness.ui.learningprofile.LearningProfileScreen
import com.example.clamhustel.feature.wellness.ui.mood.MoodScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.example.clamhustel.feature.wellness.ui.relaxation.BreathingScreen
import com.example.clamhustel.feature.wellness.ui.relaxation.GroundingScreen
import com.example.clamhustel.feature.wellness.ui.relaxation.RelaxationViewModel
import com.example.clamhustel.feature.wellness.ui.stress.StressScreen
import com.example.clamhustel.feature.wellness.ui.support.SupportScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WellnessMainScreen(
    snackbarHostState: SnackbarHostState,
    requestedRoute: Pair<String, Int>? = null,
    onNavigateToTab: (String) -> Unit = {},
    onNavigateToLearningProfile: () -> Unit = {},
    onNestedRouteChanged: (String?) -> Unit = {}
) {
    val wellnessNavController = rememberNavController()
    val assistantViewModel: AssistantViewModel = hiltViewModel()
    val journalViewModel: JournalViewModel = hiltViewModel()
    val currentEntry by wellnessNavController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val tabRoutes = listOf("wellness_home", "mood", "journal", "insights")
    val startRoute = requestedRoute?.first ?: "wellness_home"
    var selectedTab by remember {
        mutableIntStateOf(tabRoutes.indexOf(startRoute).coerceAtLeast(0))
    }

    val tabs = listOf(
        Triple("wellness_home", stringResource(R.string.wellness_tab_home), Icons.Default.Favorite),
        Triple("mood", stringResource(R.string.wellness_tab_mood), Icons.Default.Face),
        Triple("journal", stringResource(R.string.wellness_tab_journal), Icons.Default.Edit),
        Triple("insights", stringResource(R.string.wellness_tab_insights), Icons.Default.Info)
    )

    LaunchedEffect(currentRoute) {
        onNestedRouteChanged(currentRoute)
        val routeTab = tabRoutes.indexOf(currentRoute)
        if (routeTab >= 0) selectedTab = routeTab
    }

    LaunchedEffect(requestedRoute?.second) {
        val target = requestedRoute?.first ?: return@LaunchedEffect
        val tabIndex = tabRoutes.indexOf(target)
        if (tabIndex >= 0) selectedTab = tabIndex
        if (currentRoute != target) {
            wellnessNavController.navigate(target) {
                popUpTo(wellnessNavController.graph.startDestinationId) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val dispatchAction: (String) -> Unit = { action ->
        when (action) {
            "START_FOCUS" -> onNavigateToTab("focus")
            "OPEN_BREATHING" -> {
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
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                modifier = Modifier.padding(top = LocalTopBarClearance.current),
                containerColor = Color.Transparent,
                contentColor = Glass.colors.textPrimary,
                indicator = {},
                divider = { HorizontalDivider(color = Glass.colors.borderSubtle) }
            ) {
                tabs.forEachIndexed { index, (route, title, icon) ->
                    IconTab(
                        selected = selectedTab == index,
                        title = title,
                        icon = icon,
                        onClick = {
                            selectedTab = index
                            wellnessNavController.navigate(route) {
                                popUpTo(wellnessNavController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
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
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val density = LocalDensity.current
                    var headerHeight by remember { mutableStateOf(0.dp) }
                    val dockPadding = dockContentPadding(includeTopBar = false)
                    // Two rows of tiles share whatever height is left below the header.
                    val usedHeight = headerHeight + dockPadding.calculateTopPadding() +
                        dockPadding.calculateBottomPadding() + GlassSpacing.ItemGap * 3 + GlassSpacing.Space4
                    val tileHeight = ((maxHeight - usedHeight) / 2).coerceAtLeast(132.dp)
                    val tools = listOf(
                        Tool(R.string.wellness_tool_breathing, R.string.wellness_tool_breathing_subtitle, Icons.Default.Favorite, "breathing"),
                        Tool(R.string.wellness_tool_grounding, R.string.wellness_tool_grounding_subtitle, Icons.Default.Place, "grounding"),
                        Tool(R.string.wellness_tool_stress, R.string.wellness_tool_stress_subtitle, Icons.Default.CheckCircle, "stress"),
                        Tool(R.string.wellness_tool_support, R.string.wellness_tool_support_subtitle, Icons.Default.Phone, "support")
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(dockPadding)
                            .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.ItemGap),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                    ) {
                        Column(
                            modifier = Modifier.onSizeChanged { headerHeight = with(density) { it.height.toDp() } },
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.SectionGap)
                        ) {
                            FocalCard {
                                Text(
                                    text = stringResource(R.string.wellness_talk_to_assistant),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    text = stringResource(R.string.wellness_talk_to_assistant_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(
                                    text = "Open Study Assistant",
                                    onClick = { wellnessNavController.navigate("wellness/assistant") }
                                )
                            }

                            SectionHeader(title = "Quick calm tools")
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)) {
                            tools.chunked(2).forEach { row ->
                                Row(
                                    modifier = Modifier.height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                                ) {
                                    row.forEach { tool ->
                                        ToolTile(
                                            tool = tool,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .heightIn(min = tileHeight)
                                        ) { wellnessNavController.navigate(tool.route) }
                                    }
                                }
                            }
                        }
                    }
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
                        .verticalScroll(rememberScrollState())
                        .padding(dockContentPadding())
                        .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.ItemGap)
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
                    ) { onNavigateToLearningProfile() }
                    FeatureRow(
                        stringResource(R.string.wellness_tool_support),
                        stringResource(R.string.wellness_tool_support_subtitle),
                        Icons.Default.Phone
                    ) { wellnessNavController.navigate("support") }
                }
            }
            composable("stress") { StressScreen(snackbarHostState = snackbarHostState) }
            composable("breathing") {
                val relaxationViewModel: RelaxationViewModel = hiltViewModel()
                val awardedXp by relaxationViewModel.lastAwardedXp.collectAsState()
                LaunchedEffect(Unit) { relaxationViewModel.clearAwardedXp() }
                BreathingScreen(
                    awardedXp = awardedXp,
                    onCompleted = { cycles, durationSec ->
                        relaxationViewModel.recordCompletion(
                            type = "breathing",
                            pattern = "box_4_4_4_4",
                            cyclesCompleted = cycles,
                            durationSec = durationSec,
                            completed = true
                        )
                    },
                    onFinish = { wellnessNavController.popBackStack() }
                )
            }
            composable("grounding") {
                val relaxationViewModel: RelaxationViewModel = hiltViewModel()
                val scope = rememberCoroutineScope()
                GroundingScreen(onComplete = {
                    relaxationViewModel.recordCompletion(
                        type = "grounding",
                        pattern = "5_4_3_2_1",
                        cyclesCompleted = 1,
                        durationSec = 60,
                        completed = true
                    ) { xp ->
                        if (xp > 0) {
                            scope.launch { snackbarHostState.showSnackbar("Grounding complete! +$xp XP") }
                        }
                    }
                    wellnessNavController.popBackStack()
                })
            }
            composable("support") { SupportScreen() }
        }
    }
}

private data class Tool(val title: Int, val subtitle: Int, val icon: ImageVector, val route: String)

@Composable
private fun ToolTile(tool: Tool, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .pressable(onClick = onClick)
            .glassSurface()
            .padding(GlassSpacing.ItemGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = tool.icon,
            contentDescription = null,
            tint = Glass.colors.accent,
            modifier = Modifier
                .background(Glass.colors.accent.copy(alpha = 0.18f), CircleShape)
                .padding(14.dp)
                .size(32.dp)
        )
        Text(
            text = stringResource(tool.title),
            style = MaterialTheme.typography.titleMedium,
            color = Glass.colors.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(tool.subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = Glass.colors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}
