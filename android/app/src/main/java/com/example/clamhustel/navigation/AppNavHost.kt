package com.example.clamhustel.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.OfflineBanner
import com.example.clamhustel.core.designsystem.glass.GlassNavDock
import com.example.clamhustel.core.designsystem.glass.GlassTopOverlayBar
import com.example.clamhustel.core.designsystem.glass.LocalDockVisible
import com.example.clamhustel.core.designsystem.glass.LocalHazeState
import com.example.clamhustel.core.designsystem.glass.LocalTopBarClearance
import com.example.clamhustel.core.designsystem.glass.ambientGlow
import com.example.clamhustel.core.designsystem.glass.backdropGlass
import com.example.clamhustel.core.designsystem.glass.rememberBackdropBlurSupported
import com.example.clamhustel.core.designsystem.glass.dockOverlayBottomClearance
import com.example.clamhustel.core.designsystem.glass.hazeSource
import com.example.clamhustel.core.designsystem.network.ConnectivityMonitor
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import com.example.clamhustel.feature.auth.ui.LoginScreen
import com.example.clamhustel.feature.auth.ui.RegisterScreen
import com.example.clamhustel.feature.onboarding.OnboardingScreen
import com.example.clamhustel.feature.home.ui.HomeScreen
import com.example.clamhustel.feature.home.ui.HomeViewModel
import com.example.clamhustel.feature.home.ui.SectionState
import com.example.clamhustel.feature.study.ui.StudyScreen
import com.example.clamhustel.feature.focus.ui.FocusScreen
import com.example.clamhustel.feature.focus.ui.PlannedFocusLaunch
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
    startDestination: String,
    initialStudyNotification: Triple<String, String, Int>? = null,
    initialFocusNotification: Pair<String, Int>? = null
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
    val tokens = Glass.tokens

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
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 24 } },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) },
            popExitTransition = { fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 24 } }
        ) {
            composable(AppRoutes.Auth) {
                Box(Modifier.fillMaxSize()) {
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
                    OfflineBanner(
                        isConnected = isConnected,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    )
                }
            }

            composable(AppRoutes.Register) {
                Box(Modifier.fillMaxSize()) {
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
                    OfflineBanner(
                        isConnected = isConnected,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    )
                }
            }

            composable(AppRoutes.Onboarding) {
                Box(Modifier.fillMaxSize()) {
                    OnboardingScreen(
                        onNavigateToHome = {
                            navController.navigate(AppRoutes.Main) {
                                popUpTo(AppRoutes.Onboarding) { inclusive = true }
                            }
                        }
                    )
                    OfflineBanner(
                        isConnected = isConnected,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                    )
                }
            }

            composable(AppRoutes.Main) {
                val mainNavController = androidx.navigation.compose.rememberNavController()
                val mainEntry by mainNavController.currentBackStackEntryAsState()
                val mainRoute = mainEntry?.destination?.route
                var nestedRoute by remember { mutableStateOf<String?>(null) }
                var routeNonce by remember { mutableIntStateOf(0) }
                var studyRouteRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
                var studySessionActionRequest by remember { mutableStateOf<Triple<String, String, Int>?>(null) }
                var focusNotificationActionRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
                var wellnessRouteRequest by remember { mutableStateOf<Pair<String, Int>?>(null) }
                var pendingFocusLaunch by remember { mutableStateOf<PlannedFocusLaunch?>(null) }
                val selectedIndex = bottomNavItems.indexOfFirst { it.route == mainRoute }
                val showDock = shouldShowGlobalDock(mainRoute, nestedRoute)
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                val homeViewModel: HomeViewModel = hiltViewModel()
                val drawerUserState by homeViewModel.userState.collectAsState()
                val drawerUser = (drawerUserState as? SectionState.Success)?.data
                var wasInProfile by remember { mutableStateOf(false) }
                val mainHazeState = remember { HazeState() }
                val density = LocalDensity.current
                val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                var measuredTopBarHeight by remember { mutableStateOf(0.dp) }
                val topClearance = if (showDock) {
                    if (measuredTopBarHeight > 0.dp) measuredTopBarHeight else statusTop + GlassSpacing.TopBarContentHeight
                } else {
                    0.dp
                }

                LaunchedEffect(mainRoute) {
                    // XP earned on other screens must show as soon as the user is back on Home.
                    if (mainRoute == Screen.Home.route) homeViewModel.loadOverview()
                    if (mainRoute == AppRoutes.Profile) {
                        wasInProfile = true
                    } else if (wasInProfile) {
                        wasInProfile = false
                        homeViewModel.loadUser()
                    }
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

                LaunchedEffect(initialStudyNotification?.third) {
                    val notificationAction = initialStudyNotification ?: return@LaunchedEffect
                    if (notificationAction.second == "open_progress") {
                        mainNavController.navigate(AppRoutes.Progress) { launchSingleTop = true }
                    } else {
                        studySessionActionRequest = notificationAction
                        openPlannerRoute("plan")
                    }
                }

                LaunchedEffect(initialFocusNotification?.second) {
                    val focusNotif = initialFocusNotification ?: return@LaunchedEffect
                    if (focusNotif.first == "open_planner") {
                        openPlannerRoute("plan")
                    } else {
                        focusNotificationActionRequest = focusNotif
                        navigateTopLevel(Screen.Focus.route)
                    }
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

                // Blurs the whole screen behind the drawer, including the top bar and dock.
                val drawerBlurSupported = rememberBackdropBlurSupported()
                val drawerBlur by animateDpAsState(
                    targetValue = if (drawerBlurSupported && drawerState.targetValue == DrawerValue.Open) 18.dp else 0.dp,
                    animationSpec = tween(220),
                    label = "drawerBlur"
                )

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = showDock,
                    scrimColor = tokens.drawerScrim,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .widthIn(max = 320.dp)
                                .shadow(
                                    // A shadow would show through the see-through panel as a grey smudge.
                                    elevation = if (drawerBlurSupported) 0.dp else tokens.drawerShadowElevation,
                                    shape = GlassShapes.DrawerSheet,
                                    clip = false
                                )
                                .backdropGlass(
                                    state = null,
                                    shape = GlassShapes.DrawerSheet,
                                    fallbackColor = if (drawerBlurSupported) Color.Transparent else tokens.drawerFallbackSurface,
                                    borderTop = tokens.chromeHighlight,
                                    borderBottom = tokens.chromeBorder,
                                    borderWidth = GlassSpacing.Space1,
                                    overlayGradient = Brush.verticalGradient(
                                        listOf(tokens.drawerTintTop, tokens.drawerTintBottom)
                                    )
                                ),
                            drawerShape = GlassShapes.DrawerSheet,
                            drawerContainerColor = Color.Transparent,
                            drawerContentColor = colors.textPrimary,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            CalmWeekDrawerContent(
                                mainRoute = mainRoute,
                                nestedRoute = nestedRoute,
                                user = drawerUser,
                                onSelectDestination = navigateFromDrawer,
                                onOpenProfile = {
                                    navigateFromDrawer(DrawerTarget.MainRoute(AppRoutes.Profile))
                                }
                            )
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

                    Box(modifier = Modifier.fillMaxSize().blur(drawerBlur)) {
                        CompositionLocalProvider(
                            LocalDockVisible provides showDock,
                            LocalHazeState provides mainHazeState,
                            LocalTopBarClearance provides topClearance
                        ) {
                            NavHost(
                                navController = mainNavController,
                                startDestination = Screen.Home.route,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .hazeSource(mainHazeState),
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
                                        onStartFocusForSession = { sessionDto ->
                                            routeNonce += 1
                                            pendingFocusLaunch = PlannedFocusLaunch(
                                                plannedSessionId = sessionDto._id,
                                                subjectId = sessionDto.subjectId,
                                                taskName = sessionDto.title?.takeIf { it.isNotBlank() }
                                                    ?: sessionDto.goal?.takeIf { it.isNotBlank() }
                                                    ?: "Study session",
                                                durationMin = sessionDto.durationMin,
                                                nonce = routeNonce
                                            )
                                            navigateTopLevel(Screen.Focus.route)
                                        },
                                        onPlanWithAi = { openPlannerRoute(AppRoutes.PlannerAiPreview) },
                                        onNavigateToStudy = { navigateTopLevel(Screen.Study.route) },
                                        onNavigateToMood = { openWellnessRoute(AppRoutes.WellnessMood) },
                                        onNavigateToInsights = { openWellnessRoute(AppRoutes.WellnessInsights) },
                                        viewModel = homeViewModel
                                    )
                                }
                                composable(Screen.Study.route) {
                                    StudyScreen(
                                        snackbarHostState = snackbarHostState,
                                        requestedRoute = studyRouteRequest,
                                        requestedSessionAction = studySessionActionRequest,
                                        onStartFocusForSession = { sessionEntity, subjectName ->
                                            routeNonce += 1
                                            pendingFocusLaunch = PlannedFocusLaunch(
                                                plannedSessionId = sessionEntity.remoteId ?: "local_${sessionEntity.localId}",
                                                subjectId = sessionEntity.subjectId,
                                                taskName = sessionEntity.title?.takeIf { it.isNotBlank() }
                                                    ?: sessionEntity.goal?.takeIf { it.isNotBlank() }
                                                    ?: subjectName
                                                    ?: "Study session",
                                                durationMin = sessionEntity.durationMin,
                                                nonce = routeNonce
                                            )
                                            navigateTopLevel(Screen.Focus.route)
                                        },
                                        onNestedRouteChanged = { nestedRoute = it }
                                    )
                                }
                                composable(Screen.Focus.route) {
                                    FocusScreen(
                                        onNestedRouteChanged = { nestedRoute = it },
                                        onNavigateToMood = { openWellnessRoute(AppRoutes.WellnessMood) },
                                        onNavigateToPlanner = { openPlannerRoute(AppRoutes.PlannerPlan) },
                                        plannedFocusLaunch = pendingFocusLaunch,
                                        focusNotificationAction = focusNotificationActionRequest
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
                                        onBack = { mainNavController.popBackStack() },
                                        onNavigateToFocus = { navigateTopLevel(Screen.Focus.route) },
                                        onNavigateToPlanner = { openPlannerRoute(AppRoutes.PlannerPlan) },
                                        onNavigateToQuizzes = { openPlannerRoute(AppRoutes.PlannerQuizzes) }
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

                        if (showDock) {
                            GlassTopOverlayBar(
                                title = primaryTitle,
                                hazeState = mainHazeState,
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
                                bottomContent = {
                                    OfflineBanner(isConnected = isConnected)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .onSizeChanged { size ->
                                        measuredTopBarHeight = with(density) { size.height.toDp() }
                                    }
                            )
                        } else if (!isConnected) {
                            OfflineBanner(
                                isConnected = false,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                            )
                        }

                        AnimatedVisibility(
                            visible = showDock,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 3 },
                            exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 3 }
                        ) {
                            GlassNavDock(
                                items = glassNavItems(),
                                selectedIndex = selectedIndex.coerceAtLeast(0),
                                onSelect = { index -> navigateTopLevel(bottomNavItems[index].route) },
                                hazeState = mainHazeState
                            )
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .then(
                                    if (showDock) {
                                        Modifier.padding(bottom = dockOverlayBottomClearance())
                                    } else {
                                        Modifier.navigationBarsPadding().imePadding()
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}
