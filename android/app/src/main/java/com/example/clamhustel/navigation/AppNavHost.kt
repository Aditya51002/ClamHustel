package com.example.clamhustel.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.clamhustel.feature.auth.ui.LoginScreen
import com.example.clamhustel.feature.auth.ui.RegisterScreen
import com.example.clamhustel.feature.auth.domain.AuthRepository
import com.example.clamhustel.feature.home.ui.HomeScreen
import com.example.clamhustel.feature.study.ui.StudyScreen
import com.example.clamhustel.feature.focus.ui.FocusScreen
import com.example.clamhustel.feature.wellness.ui.WellnessMainScreen
import androidx.compose.material3.Text
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment

@Composable
fun AppNavHost(
    navController: NavHostController,
    authRepository: AuthRepository,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val startDestination = if (authRepository.isLoggedIn()) {
        "main_graph"
    } else {
        "auth_graph"
    }

    NavHost(navController = navController, startDestination = startDestination) {

        // Auth Graph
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

        // Main Graph
        composable("main_graph") {
            val mainNavController = androidx.navigation.compose.rememberNavController()
            Scaffold(
                bottomBar = { BottomNavBar(navController = mainNavController) }
            ) { innerPadding ->
                NavHost(
                    navController = mainNavController,
                    startDestination = Screen.Home.route,
                    modifier = Modifier.padding(innerPadding).fillMaxSize()
                ) {
                    composable(Screen.Home.route) { HomeScreen() }
                    composable(Screen.Study.route) { StudyScreen() }
                    composable(Screen.Focus.route) { FocusScreen() }
                    composable(Screen.Wellness.route) { WellnessMainScreen(snackbarHostState) }
                    composable(Screen.Profile.route) { 
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Profile Screen (Placeholder)")
                        }
                    }
                }
            }
        }
    }
}
