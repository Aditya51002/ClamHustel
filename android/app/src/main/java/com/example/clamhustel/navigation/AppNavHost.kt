package com.example.clamhustel.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.NavGraph.Companion.findStartDestination
import com.example.clamhustel.core.designsystem.component.OfflineBanner
import com.example.clamhustel.core.designsystem.glass.GlassNavDock
import com.example.clamhustel.core.designsystem.glass.LocalDockVisible
import com.example.clamhustel.core.designsystem.network.ConnectivityMonitor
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
    startDestination: String
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isConnected by connectivityMonitor.isConnected.collectAsState(initial = true)

    Scaffold(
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
            modifier = Modifier.padding(innerPadding).fillMaxSize()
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

                LaunchedEffect(mainRoute) {
                    if (mainRoute != Screen.Study.route &&
                        mainRoute != Screen.Wellness.route &&
                        mainRoute != Screen.Focus.route
                    ) {
                        nestedRoute = null
                    }
                    if (mainRoute != Screen.Study.route) studyStartDestination = "plan"
                }

                Scaffold(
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
                            modifier = Modifier.padding(mainPadding).fillMaxSize()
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
                        composable(Screen.Profile.route) {
                            ProfileScreen(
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
