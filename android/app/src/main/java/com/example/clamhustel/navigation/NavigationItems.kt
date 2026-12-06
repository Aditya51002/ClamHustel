package com.example.clamhustel.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassNavItem

data class Screen(val route: String, val labelResource: Int, val icon: ImageVector) {
    companion object {
        val Home = Screen("home", R.string.nav_home, Icons.Default.Home)
        val Study = Screen("study", R.string.nav_study, Icons.Default.Menu)
        val Focus = Screen("focus", R.string.nav_focus, Icons.Default.CheckCircle)
        val Wellness = Screen("wellness", R.string.nav_wellness, Icons.Default.Favorite)
        val Profile = Screen("profile", R.string.nav_profile, Icons.Default.Person)
    }
}

val bottomNavItems = listOf(
    Screen.Home,
    Screen.Study,
    Screen.Focus,
    Screen.Wellness,
    Screen.Profile
)

private val routesWithHiddenDock = setOf(
    "ai_preview",
    "quiz_player",
    "quiz_result",
    "stress",
    "breathing",
    "grounding",
    "profile",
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
    GlassNavItem(screen.route, stringResource(screen.labelResource), screen.icon)
}
