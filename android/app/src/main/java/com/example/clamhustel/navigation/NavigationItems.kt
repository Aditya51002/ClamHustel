package com.example.clamhustel.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassNavItem

object AppRoutes {
    const val Auth = "auth_graph"
    const val Register = "register"
    const val Onboarding = "onboarding"
    const val Main = "main_graph"

    const val Home = "home"
    const val Planner = "study"
    const val Focus = "focus"
    const val Wellness = "wellness"

    const val Progress = "progress"
    const val Challenges = "challenges"
    const val Profile = "profile"
    const val LearningProfile = "learning_profile"

    // Nested Planner destinations
    const val PlannerPlan = "plan"
    const val PlannerTasks = "tasks"
    const val PlannerSubjects = "subjects"
    const val PlannerQuizzes = "quizzes"
    const val PlannerAiPreview = "ai_preview"

    // Nested Wellness destinations
    const val WellnessHome = "wellness_home"
    const val WellnessAssistant = "wellness/assistant"
    const val WellnessMood = "mood"
    const val WellnessJournal = "journal"
    const val WellnessInsights = "insights"
    const val WellnessTools = "tools"
    const val WellnessSupport = "support"
}

data class Screen(
    val route: String,
    val labelResource: Int,
    val icon: ImageVector,
    val unselectedIcon: ImageVector = icon
) {
    companion object {
        val Home = Screen(
            AppRoutes.Home,
            R.string.nav_home,
            Icons.Default.Home,
            Icons.Outlined.Home
        )
        val Study = Screen(
            AppRoutes.Planner,
            R.string.nav_planner,
            Icons.Default.DateRange,
            Icons.Outlined.DateRange
        )
        val Focus = Screen(
            AppRoutes.Focus,
            R.string.nav_focus,
            Icons.Default.CheckCircle,
            Icons.Outlined.CheckCircle
        )
        val Wellness = Screen(
            AppRoutes.Wellness,
            R.string.nav_wellness,
            Icons.Default.Favorite,
            Icons.Outlined.FavoriteBorder
        )
    }
}

val bottomNavItems = listOf(
    Screen.Home,
    Screen.Study,
    Screen.Focus,
    Screen.Wellness
)

enum class DrawerCategory(val title: String) {
    LEARNING("Learning"),
    WELLNESS("Wellness"),
    PROGRESS("Progress"),
    ACCOUNT("Account")
}

sealed interface DrawerTarget {
    data class MainRoute(val route: String) : DrawerTarget
    data class PlannerRoute(val route: String) : DrawerTarget
    data class WellnessRoute(val route: String) : DrawerTarget
}

data class DrawerDestination(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val category: DrawerCategory,
    val target: DrawerTarget
)

val drawerDestinations: List<DrawerDestination> = listOf(
    // Learning
    DrawerDestination("assistant", "Study Assistant", Icons.Default.Star, DrawerCategory.LEARNING, DrawerTarget.WellnessRoute(AppRoutes.WellnessAssistant)),
    DrawerDestination("subjects", "Subjects", Icons.AutoMirrored.Filled.List, DrawerCategory.LEARNING, DrawerTarget.PlannerRoute(AppRoutes.PlannerSubjects)),
    DrawerDestination("quizzes", "Quizzes", Icons.Default.CheckCircle, DrawerCategory.LEARNING, DrawerTarget.PlannerRoute(AppRoutes.PlannerQuizzes)),
    // Wellness
    DrawerDestination("journal", "Journal", Icons.Default.Edit, DrawerCategory.WELLNESS, DrawerTarget.WellnessRoute(AppRoutes.WellnessJournal)),
    DrawerDestination("mood", "Mood History", Icons.Default.Face, DrawerCategory.WELLNESS, DrawerTarget.WellnessRoute(AppRoutes.WellnessMood)),
    DrawerDestination("insights", "Weekly Insights", Icons.Default.Info, DrawerCategory.WELLNESS, DrawerTarget.WellnessRoute(AppRoutes.WellnessInsights)),
    DrawerDestination("tools", "Wellness Tools", Icons.Default.Build, DrawerCategory.WELLNESS, DrawerTarget.WellnessRoute(AppRoutes.WellnessTools)),
    DrawerDestination("support", "Support & Helplines", Icons.Default.Phone, DrawerCategory.WELLNESS, DrawerTarget.WellnessRoute(AppRoutes.WellnessSupport)),
    // Progress
    DrawerDestination("progress", "Study Statistics", Icons.Default.DateRange, DrawerCategory.PROGRESS, DrawerTarget.MainRoute(AppRoutes.Progress)),
    DrawerDestination("challenges", "Challenges & Achievements", Icons.Default.Favorite, DrawerCategory.PROGRESS, DrawerTarget.MainRoute(AppRoutes.Challenges)),
    // Account
    DrawerDestination("profile", "Profile & Settings", Icons.Default.Person, DrawerCategory.ACCOUNT, DrawerTarget.MainRoute(AppRoutes.Profile)),
    DrawerDestination("learning_profile", "Learning Profile", Icons.Default.Settings, DrawerCategory.ACCOUNT, DrawerTarget.MainRoute(AppRoutes.LearningProfile))
)

fun isDrawerDestinationSelected(
    destination: DrawerDestination,
    mainRoute: String?,
    nestedRoute: String?
): Boolean = when (val target = destination.target) {
    is DrawerTarget.MainRoute -> mainRoute == target.route
    is DrawerTarget.PlannerRoute -> mainRoute == AppRoutes.Planner && nestedRoute == target.route
    is DrawerTarget.WellnessRoute -> mainRoute == AppRoutes.Wellness && nestedRoute == target.route
}

private val routesWithHiddenDock = setOf(
    "ai_preview",
    "quiz_player",
    "quiz_result",
    "stress",
    "breathing",
    "grounding",
    "support",
    "focus_running",
    "focus_result",
    "wellness/assistant",
    "journal/editor"
)

fun shouldShowGlobalDock(mainRoute: String?, nestedRoute: String?): Boolean =
    bottomNavItems.any { it.route == mainRoute } && nestedRoute !in routesWithHiddenDock

@Composable
fun glassNavItems(): List<GlassNavItem> = bottomNavItems.map { screen ->
    GlassNavItem(
        route = screen.route,
        label = stringResource(screen.labelResource),
        selectedIcon = screen.icon,
        unselectedIcon = screen.unselectedIcon
    )
}
