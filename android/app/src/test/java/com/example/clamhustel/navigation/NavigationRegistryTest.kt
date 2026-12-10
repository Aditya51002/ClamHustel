package com.example.clamhustel.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRegistryTest {

    @Test
    fun `bottom dock contains the four primary destinations`() {
        assertEquals(
            listOf(AppRoutes.Home, AppRoutes.Planner, AppRoutes.Focus, AppRoutes.Wellness),
            bottomNavItems.map { it.route }
        )
    }

    @Test
    fun `drawer destinations cover required categories without duplicate ids`() {
        val ids = drawerDestinations.map { it.id }
        assertEquals(ids.size, ids.distinct().size)

        val byCategory = drawerDestinations.groupBy { it.category }
        assertEquals(listOf("Study Assistant", "Subjects", "Quizzes"), byCategory[DrawerCategory.LEARNING]?.map { it.label })
        assertEquals(listOf("Journal", "Mood History", "Weekly Insights", "Wellness Tools", "Support & Helplines"), byCategory[DrawerCategory.WELLNESS]?.map { it.label })
        assertEquals(listOf("Study Statistics", "Challenges & Achievements"), byCategory[DrawerCategory.PROGRESS]?.map { it.label })
        assertEquals(listOf("Profile & Settings", "Learning Profile"), byCategory[DrawerCategory.ACCOUNT]?.map { it.label })
    }

    @Test
    fun `dock visibility hides on immersive and secondary routes`() {
        assertTrue(shouldShowGlobalDock(AppRoutes.Home, null))
        assertTrue(shouldShowGlobalDock(AppRoutes.Planner, AppRoutes.PlannerPlan))
        assertTrue(shouldShowGlobalDock(AppRoutes.Focus, null))
        assertTrue(shouldShowGlobalDock(AppRoutes.Wellness, AppRoutes.WellnessHome))

        assertFalse(shouldShowGlobalDock(AppRoutes.Focus, "focus_running"))
        assertFalse(shouldShowGlobalDock(AppRoutes.Focus, "focus_result"))
        assertFalse(shouldShowGlobalDock(AppRoutes.Wellness, AppRoutes.WellnessAssistant))
        assertFalse(shouldShowGlobalDock(AppRoutes.Planner, AppRoutes.PlannerAiPreview))
        assertFalse(shouldShowGlobalDock(AppRoutes.Profile, null))
        assertFalse(shouldShowGlobalDock(AppRoutes.Progress, null))
    }

    @Test
    fun `drawer selection matches main, planner, and wellness routes`() {
        val subjects = drawerDestinations.first { it.id == "subjects" }
        val assistant = drawerDestinations.first { it.id == "assistant" }
        val profile = drawerDestinations.first { it.id == "profile" }

        assertTrue(isDrawerDestinationSelected(subjects, AppRoutes.Planner, AppRoutes.PlannerSubjects))
        assertFalse(isDrawerDestinationSelected(subjects, AppRoutes.Planner, AppRoutes.PlannerPlan))
        assertTrue(isDrawerDestinationSelected(assistant, AppRoutes.Wellness, AppRoutes.WellnessAssistant))
        assertTrue(isDrawerDestinationSelected(profile, AppRoutes.Profile, null))
    }

    @Test
    fun `drawer search filters by label or category case-insensitively`() {
        assertEquals(drawerDestinations, filterDrawerDestinations(""))
        assertEquals(drawerDestinations, filterDrawerDestinations("   "))

        val quizMatches = filterDrawerDestinations("quiz")
        assertEquals(listOf("quizzes"), quizMatches.map { it.id })

        val wellnessCategoryMatches = filterDrawerDestinations("WELLNESS")
        assertEquals(
            drawerDestinations.filter { it.category == DrawerCategory.WELLNESS }.map { it.id },
            wellnessCategoryMatches.map { it.id }
        )

        assertTrue(filterDrawerDestinations("nonexistent_section_xyz").isEmpty())
    }

    @Test
    fun `computeUserInitials handles full, single, multi-space, and blank names`() {
        assertEquals("AM", computeUserInitials("Alex Morgan"))
        assertEquals("S", computeUserInitials("Sam"))
        assertEquals("JD", computeUserInitials("  Jane   Marie   Doe  "))
        assertEquals("", computeUserInitials(null))
        assertEquals("", computeUserInitials("   "))
    }
}
