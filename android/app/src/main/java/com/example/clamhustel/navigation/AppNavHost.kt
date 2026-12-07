package com.example.clamhustel.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.OfflineBanner
import com.example.clamhustel.core.designsystem.glass.GlassNavDock
import com.example.clamhustel.core.designsystem.glass.LocalDockVisible
import com.example.clamhustel.core.designsystem.glass.ambientGlow
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.core.designsystem.network.ConnectivityMonitor
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.launch
import com.example.clamhustel.feature.auth.ui.LoginScreen
import com.example.clamhustel.feature.auth.ui.RegisterScreen
import com.example.clamhustel.feature.onboarding.OnboardingScreen
import com.example.clamhustel.feature.home.ui.HomeScreen
import com.example.clamhustel.feature.study.ui.StudyScreen
import com.example.clamhustel.feature.focus.ui.FocusScreen
import com.example.clamhustel.feature.wellness.ui.WellnessMainScreen
import com.example.clamhustel.feature.progress.ui.ProgressScreen
import com.example.clamhustel.feature.progress.ui.ChallengesScreen
import com.example.clamhustel.feature.profile.ui.ProfileScreen
import com.example.clamhustel.feature.wellness.ui.learningprofile.LearningProfileScreen

@Composable
fun AppNavHost(
    navController: NavHostController,
    connectivityMonitor: ConnectivityMonitor,
    tokenManager: TokenManager,
    startDestination: String
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isConnected by connectivityMonitor.isConnected.collectAsState(initial = true)

    LaunchedEffect(tokenManager) {
        tokenManager.sessionExpiredEvents.collect {
            navController.navigate("auth_graph") {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    val colors = Glass.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .ambientGlow(
                color = colors.ambient,
                alpha = if (colors.isDark) 0.35f else 0.12f,
                radiusScale = 1.4f
            )
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Column {
                    OfflineBanner(isConnected = isConnected)
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
                enterTransition = { fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 24 } },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = { fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 24 } }
            ) {
            composable("auth_graph") {
                LoginScreen(
                    onNavigateToMain = {
                        navController.navigate("main_graph") {
                            popUpTo("auth_graph") { inclusive = true }
                        }
                    },
                    onNavigateToRegister = {
                        navController.navigate("register")
                    },
                    snackbarHostState = snackbarHostState
                )
            }

            composable("register") {
                RegisterScreen(
                    onNavigateToMain = {
                        navController.navigate("main_graph") {
                            popUpTo("auth_graph") { inclusive = true }
                        }
                    },
                    onNavigateToLogin = {
                        navController.popBackStack()
                    },
                    snackbarHostState = snackbarHostState
                )
            }

            composable("onboarding") {
                OnboardingScreen(
                    onNavigateToHome = {
                        navController.navigate("main_graph") {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }

            composable("main_graph") {
                val mainNavController = androidx.navigation.compose.rememberNavController()
                val mainEntry by mainNavController.currentBackStackEntryAsState()
                val mainRoute = mainEntry?.destination?.route
                var nestedRoute by remember { mutableStateOf<String?>(null) }
                var wellnessStartDestination by remember { mutableStateOf("wellness_home") }
                var studyStartDestination by remember { mutableStateOf("plan") }
                val selectedIndex = bottomNavItems.indexOfFirst { it.route == mainRoute }
                val showDock = shouldShowGlobalDock(mainRoute, nestedRoute)
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()

                LaunchedEffect(mainRoute) {
                    if (mainRoute != Screen.Study.route &&
                        mainRoute != Screen.Wellness.route &&
                        mainRoute != Screen.Focus.route
                    ) {
                        nestedRoute = null
                    }
                    if (mainRoute != Screen.Study.route) studyStartDestination = "plan"
                    if (mainRoute != Screen.Wellness.route) wellnessStartDestination = "wellness_home"
                }

                val navigateFromDrawer: (() -> Unit) -> Unit = { action ->
                    scope.launch { drawerState.close() }
                    action()
                }

                val drawerItemColors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedContainerColor = Color.Transparent,
                    selectedTextColor = Glass.colors.textPrimary,
                    unselectedTextColor = Glass.colors.textSecondary,
                    selectedIconColor = Glass.colors.accentAlt,
                    unselectedIconColor = Glass.colors.textSecondary
                )

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = showDock,
                    drawerContent = {
                        ModalDrawerSheet(
                            drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            drawerContentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = GlassSpacing.ItemGap)
                            ) {
                                Text(
                                    text = "CalmWeek",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary,
                                    modifier = Modifier.padding(
                                        horizontal = GlassSpacing.SectionGap,
                                        vertical = GlassSpacing.ItemGap
                                    )
                                )
                                HorizontalDivider(color = Glass.colors.borderSubtle)

                                DrawerSectionLabel("Learning")
                                DrawerNavEntry(
                                    label = "Study Assistant",
                                    selected = mainRoute == Screen.Wellness.route && nestedRoute == "wellness/assistant",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        wellnessStartDestination = "wellness/assistant"
                                        mainNavController.navigate(Screen.Wellness.route) { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Subjects",
                                    selected = mainRoute == Screen.Study.route && nestedRoute == "subjects",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        studyStartDestination = "subjects"
                                        mainNavController.navigate(Screen.Study.route) { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Quizzes",
                                    selected = mainRoute == Screen.Study.route && nestedRoute == "quizzes",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        studyStartDestination = "quizzes"
                                        mainNavController.navigate(Screen.Study.route) { launchSingleTop = true }
                                    }
                                }

                                DrawerSectionLabel("Wellness")
                                DrawerNavEntry(
                                    label = "Journal",
                                    selected = mainRoute == Screen.Wellness.route && nestedRoute == "journal",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        wellnessStartDestination = "journal"
                                        mainNavController.navigate(Screen.Wellness.route) { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Mood History",
                                    selected = mainRoute == Screen.Wellness.route && nestedRoute == "mood",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        wellnessStartDestination = "mood"
                                        mainNavController.navigate(Screen.Wellness.route) { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Weekly Insights",
                                    selected = mainRoute == Screen.Wellness.route && nestedRoute == "insights",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        wellnessStartDestination = "insights"
                                        mainNavController.navigate(Screen.Wellness.route) { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Wellness Tools",
                                    selected = mainRoute == Screen.Wellness.route && nestedRoute == "tools",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        wellnessStartDestination = "tools"
                                        mainNavController.navigate(Screen.Wellness.route) { launchSingleTop = true }
                                    }
                                }

                                DrawerSectionLabel("Progress")
                                DrawerNavEntry(
                                    label = "Study Statistics",
                                    selected = mainRoute == "progress",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        mainNavController.navigate("progress") { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Challenges & Achievements",
                                    selected = mainRoute == "challenges",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        mainNavController.navigate("challenges") { launchSingleTop = true }
                                    }
                                }

                                DrawerSectionLabel("Account")
                                DrawerNavEntry(
                                    label = "Profile & Settings",
                                    selected = mainRoute == "profile",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        mainNavController.navigate("profile") { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Learning Profile",
                                    selected = mainRoute == "learning_profile",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        mainNavController.navigate("learning_profile") { launchSingleTop = true }
                                    }
                                }
                                DrawerNavEntry(
                                    label = "Support & Helplines",
                                    selected = mainRoute == Screen.Wellness.route && nestedRoute == "support",
                                    colors = drawerItemColors
                                ) {
                                    navigateFromDrawer {
                                        wellnessStartDestination = "support"
                                        mainNavController.navigate(Screen.Wellness.route) { launchSingleTop = true }
                                    }
                                }
                            }
                        }
                    }
                ) {
                    val primaryTitle = when (mainRoute) {
                        Screen.Home.route -> stringResource(R.string.nav_home)
                        Screen.Study.route -> stringResource(R.string.nav_planner)
                        Screen.Focus.route -> stringResource(R.string.nav_focus)
                        Screen.Wellness.route -> stringResource(R.string.nav_wellness)
                        else -> ""
                    }

                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            if (showDock) {
                                @OptIn(ExperimentalMaterial3Api::class)
                                TopAppBar(
                                    title = { Text(primaryTitle, style = MaterialTheme.typography.titleLarge) },
                                    navigationIcon = {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                                        }
                                    },
                                    actions = {
                                        IconButton(onClick = { mainNavController.navigate("profile") { launchSingleTop = true } }) {
                                            Icon(Icons.Default.Person, contentDescription = "Profile and settings")
                                        }
                                    },
                                    colors = glassTopAppBarColors()
                                )
                            }
                        },
                        bottomBar = {
                            AnimatedVisibility(
                                visible = showDock,
                                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 },
                                exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 3 }
                            ) {
                                GlassNavDock(
                                    items = glassNavItems(),
                                    selectedIndex = selectedIndex.coerceAtLeast(0),
                                    onSelect = { index ->
                                        mainNavController.navigate(bottomNavItems[index].route) {
                                            popUpTo(mainNavController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                )
                            }
                        }
                    ) { mainPadding ->
                        CompositionLocalProvider(LocalDockVisible provides showDock) {
                            NavHost(
                                navController = mainNavController,
                                startDestination = Screen.Home.route,
                                modifier = Modifier.padding(mainPadding).fillMaxSize(),
                                enterTransition = { fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 28 } },
                                exitTransition = { fadeOut(tween(160)) },
                                popEnterTransition = { fadeIn(tween(200)) },
                                popExitTransition = { fadeOut(tween(160)) }
                            ) {
                                composable(Screen.Home.route) {
                                    HomeScreen(
                                        onNavigateToProgress = { mainNavController.navigate("progress") },
                                        onNavigateToChallenges = { mainNavController.navigate("challenges") },
                                        onStartFocus = { mainNavController.navigate(Screen.Focus.route) },
                                        onPlanWithAi = {
                                            studyStartDestination = "ai_preview"
                                            mainNavController.navigate(Screen.Study.route)
                                        },
                                        onNavigateToStudy = { mainNavController.navigate(Screen.Study.route) },
                                        onNavigateToMood = {
                                            wellnessStartDestination = "mood"
                                            mainNavController.navigate(Screen.Wellness.route)
                                        },
                                        onNavigateToInsights = {
                                            wellnessStartDestination = "insights"
                                            mainNavController.navigate(Screen.Wellness.route)
                                        },
                                        onNavigateToAssistant = {
                                            wellnessStartDestination = "wellness/assistant"
                                            mainNavController.navigate(Screen.Wellness.route)
                                        }
                                    )
                                }
                                composable(Screen.Study.route) {
                                    StudyScreen(
                                        snackbarHostState = snackbarHostState,
                                        initialRoute = studyStartDestination,
                                        onNestedRouteChanged = { nestedRoute = it }
                                    )
                                }
                                composable(Screen.Focus.route) {
                                    FocusScreen(onNestedRouteChanged = { nestedRoute = it })
                                }
                                composable(Screen.Wellness.route) {
                                    WellnessMainScreen(
                                        snackbarHostState = snackbarHostState,
                                        initialRoute = wellnessStartDestination,
                                        onNavigateToTab = { route -> mainNavController.navigate(route) },
                                        onNestedRouteChanged = { nestedRoute = it }
                                    )
                                }
                                composable("profile") {
                                    ProfileScreen(
                                        onBack = { mainNavController.popBackStack() },
                                        onNavigateToLogin = {
                                            navController.navigate("auth_graph") {
                                                popUpTo("main_graph") { inclusive = true }
                                            }
                                        },
                                        onNavigateToLearningProfile = {
                                            mainNavController.navigate("learning_profile")
                                        }
                                    )
                                }
                                composable("progress") {
                                    ProgressScreen(
                                        onBack = { mainNavController.popBackStack() }
                                    )
                                }
                                composable("challenges") {
                                    ChallengesScreen(
                                        onBack = { mainNavController.popBackStack() }
                                    )
                                }
                                composable("learning_profile") {
                                    LearningProfileScreen(snackbarHostState = snackbarHostState)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun DrawerSectionLabel(title: String) {
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Glass.colors.textTertiary,
        modifier = Modifier.padding(
            horizontal = GlassSpacing.SectionGap,
            vertical = GlassSpacing.Space4
        )
    )
}

@Composable
private fun DrawerNavEntry(
    label: String,
    selected: Boolean,
    colors: NavigationDrawerItemColors,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        label = {
            Text(
                text = label,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        selected = selected,
        onClick = onClick,
        colors = colors,
        modifier = Modifier.padding(horizontal = GlassSpacing.ItemGap)
    )
}
