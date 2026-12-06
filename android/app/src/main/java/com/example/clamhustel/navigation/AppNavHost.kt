package com.example.clamhustel.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.clamhustel.core.designsystem.component.OfflineBanner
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
                Scaffold(
                    bottomBar = { BottomNavBar(navController = mainNavController) }
                ) { mainPadding ->
                    NavHost(
                        navController = mainNavController,
                        startDestination = Screen.Home.route,
                        modifier = Modifier.padding(mainPadding).fillMaxSize()
                    ) {
                        composable(Screen.Home.route) {
                            HomeScreen(
                                onNavigateToProgress = { mainNavController.navigate("progress") },
                                onNavigateToChallenges = { mainNavController.navigate("challenges") }
                            )
                        }
                        composable(Screen.Study.route) { StudyScreen(snackbarHostState) }
                        composable(Screen.Focus.route) { FocusScreen() }
                        composable(Screen.Wellness.route) {
                            WellnessMainScreen(
                                snackbarHostState = snackbarHostState,
                                onNavigateToTab = { route -> mainNavController.navigate(route) }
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
                                onNavigateToChallenges = { mainNavController.navigate("challenges") }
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
