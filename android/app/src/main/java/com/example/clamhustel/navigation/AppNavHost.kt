package com.example.clamhustel.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.vector.ImageVector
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
            navController.navigate(AppRoutes.Auth) {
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
        Column(modifier = Modifier.fillMaxSize()) {
            OfflineBanner(
                isConnected = isConnected,
                modifier = Modifier.statusBarsPadding()
            )
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                enterTransition = { fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 24 } },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(220)) },
                popExitTransition = { fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 24 } }
            ) {
            composable(AppRoutes.Auth) {
                LoginScreen(
                    onNavigateToMain = {
                        navController.navigate(AppRoutes.Main) {
                            popUpTo(AppRoutes.Auth) { inclusive = true }
                        }
                    },
                    onNavigateToRegister = {
                        navController.navigate(AppRoutes.Register)
                    },
                    snackbarHostState = snackbarHostState
                )
            }

            composable(AppRoutes.Register) {
                RegisterScreen(
                    onNavigateToMain = {
                        navController.navigate(AppRoutes.Main) {
                            popUpTo(AppRoutes.Auth) { inclusive = true }
                        }
                    },
                    onNavigateToLogin = {
                        navController.popBackStack()
                    },
                    snackbarHostState = snackbarHostState
                )
            }

            composable(AppRoutes.Onboarding) {
                OnboardingScreen(
                    onNavigateToHome = {
                        navController.navigate(AppRoutes.Main) {
                            popUpTo(AppRoutes.Onboarding) { inclusive = true }
                        }
                    }
                )
            }

            composable(AppRoutes.Main) {
                val mainNavController = androidx.navigation.compose.rememberNavController()
                val mainEntry by mainNavController.currentBackStackEntryAsState()
                val mainRoute = mainEntry?.destination?.route
                var nestedRoute by remember { mutableStateOf<String?>(null) }
                var routeNonce by remember { mutableIntStateOf(0) }
                var studyRouteRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
                var wellnessRouteRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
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
                }

                fun navigateTopLevel(route: String) {
                    mainNavController.navigate(route) {
                        popUpTo(mainNavController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                fun openPlannerRoute(route: String) {
                    routeNonce += 1
                    studyRouteRequest = route to routeNonce
                    navigateTopLevel(Screen.Study.route)
                }

                fun openWellnessRoute(route: String) {
                    routeNonce += 1
                    wellnessRouteRequest = route to routeNonce
                    navigateTopLevel(Screen.Wellness.route)
                }

                val navigateFromDrawer: (DrawerTarget) -> Unit = { target ->
                    scope.launch { drawerState.close() }
                    when (target) {
                        is DrawerTarget.MainRoute -> mainNavController.navigate(target.route) {
                            launchSingleTop = true
                        }
                        is DrawerTarget.PlannerRoute -> openPlannerRoute(target.route)
                        is DrawerTarget.WellnessRoute -> openWellnessRoute(target.route)
                    }
                }

                val drawerItemColors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    unselectedContainerColor = Color.Transparent,
                    selectedTextColor = Glass.colors.textPrimary,
                    unselectedTextColor = Glass.colors.textSecondary,
                    selectedIconColor = Glass.colors.accentAlt,
                    unselectedIconColor = Glass.colors.textSecondary
                )

                val groupedDrawer = remember { drawerDestinations.groupBy { it.category } }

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
                                    .navigationBarsPadding()
                                    .padding(top = GlassSpacing.Space8, bottom = GlassSpacing.SectionGap)
                            ) {
                                Column(
                                    modifier = Modifier.padding(
                                        horizontal = GlassSpacing.SectionGap,
                                        vertical = GlassSpacing.Space8
                                    )
                                ) {
                                    Text(
                                        text = "CalmWeek",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Glass.colors.textPrimary
                                    )
                                    Text(
                                        text = "Study & Wellness",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Glass.colors.textSecondary
                                    )
                                }
                                HorizontalDivider(color = Glass.colors.borderSubtle)

                                DrawerCategory.entries.forEach { category ->
                                    val entries = groupedDrawer[category].orEmpty()
                                    if (entries.isNotEmpty()) {
                                        DrawerSectionLabel(category.title)
                                        entries.forEach { entry ->
                                            DrawerNavEntry(
                                                label = entry.label,
                                                icon = entry.icon,
                                                selected = isDrawerDestinationSelected(entry, mainRoute, nestedRoute),
                                                colors = drawerItemColors,
                                                onClick = { navigateFromDrawer(entry.target) }
                                            )
                                        }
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
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = if (showDock) {
                                    Modifier
                                } else {
                                    Modifier.navigationBarsPadding().imePadding()
                                }
                            )
                        },
                        topBar = {
                            if (showDock) {
                                @OptIn(ExperimentalMaterial3Api::class)
                                TopAppBar(
                                    title = { Text(primaryTitle, style = MaterialTheme.typography.titleLarge) },
                                    windowInsets = if (isConnected) TopAppBarDefaults.windowInsets else WindowInsets(0, 0, 0, 0),
                                    navigationIcon = {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                                        }
                                    },
                                    actions = {
                                        IconButton(onClick = {
                                            mainNavController.navigate(AppRoutes.Profile) { launchSingleTop = true }
                                        }) {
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
                                    onSelect = { index -> navigateTopLevel(bottomNavItems[index].route) }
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
                                        onNavigateToProgress = { mainNavController.navigate(AppRoutes.Progress) { launchSingleTop = true } },
                                        onNavigateToChallenges = { mainNavController.navigate(AppRoutes.Challenges) { launchSingleTop = true } },
                                        onStartFocus = { navigateTopLevel(Screen.Focus.route) },
                                        onPlanWithAi = { openPlannerRoute(AppRoutes.PlannerAiPreview) },
                                        onNavigateToStudy = { navigateTopLevel(Screen.Study.route) },
                                        onNavigateToMood = { openWellnessRoute(AppRoutes.WellnessMood) },
                                        onNavigateToInsights = { openWellnessRoute(AppRoutes.WellnessInsights) },
                                        onNavigateToAssistant = { openWellnessRoute(AppRoutes.WellnessAssistant) }
                                    )
                                }
                                composable(Screen.Study.route) {
                                    StudyScreen(
                                        snackbarHostState = snackbarHostState,
                                        requestedRoute = studyRouteRequest,
                                        onNestedRouteChanged = { nestedRoute = it }
                                    )
                                }
                                composable(Screen.Focus.route) {
                                    FocusScreen(
                                        onNestedRouteChanged = { nestedRoute = it },
                                        onNavigateToMood = { openWellnessRoute(AppRoutes.WellnessMood) }
                                    )
                                }
                                composable(Screen.Wellness.route) {
                                    WellnessMainScreen(
                                        snackbarHostState = snackbarHostState,
                                        requestedRoute = wellnessRouteRequest,
                                        onNavigateToTab = { route -> navigateTopLevel(route) },
                                        onNavigateToLearningProfile = {
                                            mainNavController.navigate(AppRoutes.LearningProfile) { launchSingleTop = true }
                                        },
                                        onNestedRouteChanged = { nestedRoute = it }
                                    )
                                }
                                composable(AppRoutes.Profile) {
                                    ProfileScreen(
                                        onBack = { mainNavController.popBackStack() },
                                        onNavigateToLogin = {
                                            navController.navigate(AppRoutes.Auth) {
                                                popUpTo(AppRoutes.Main) { inclusive = true }
                                            }
                                        },
                                        onNavigateToLearningProfile = {
                                            mainNavController.navigate(AppRoutes.LearningProfile) { launchSingleTop = true }
                                        }
                                    )
                                }
                                composable(AppRoutes.Progress) {
                                    ProgressScreen(
                                        onBack = { mainNavController.popBackStack() }
                                    )
                                }
                                composable(AppRoutes.Challenges) {
                                    ChallengesScreen(
                                        onBack = { mainNavController.popBackStack() }
                                    )
                                }
                                composable(AppRoutes.LearningProfile) {
                                    LearningProfileScreen(
                                        snackbarHostState = snackbarHostState,
                                        onBack = { mainNavController.popBackStack() }
                                    )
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
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Glass.colors.textTertiary,
        modifier = Modifier.padding(
            start = GlassSpacing.SectionGap,
            end = GlassSpacing.SectionGap,
            top = GlassSpacing.ItemGap,
            bottom = GlassSpacing.Space4
        )
    )
}

@Composable
private fun DrawerNavEntry(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    colors: NavigationDrawerItemColors,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(GlassSpacing.IconSize)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        },
        selected = selected,
        onClick = onClick,
        colors = colors,
        shape = com.example.clamhustel.ui.theme.GlassShapes.Button,
        modifier = Modifier
            .padding(horizontal = GlassSpacing.ItemGap)
            .heightIn(min = GlassSpacing.ControlTarget)
    )
}
