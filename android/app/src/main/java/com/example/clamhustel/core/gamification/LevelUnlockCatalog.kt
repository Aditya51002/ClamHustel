package com.example.clamhustel.core.gamification

data class LevelFeatureUnlock(
    val id: String,
    val level: Int,
    val title: String,
    val description: String
)

object LevelUnlockCatalog {
    const val FEATURE_FOCUS_IDENTITY = "focus_identity"
    const val FEATURE_STUDY_INSIGHTS = "study_insights"
    const val FEATURE_CUSTOM_FOCUS_PRESETS = "custom_focus_presets"
    const val FEATURE_SMART_FOCUS_CONTINUITY = "smart_focus_continuity"
    const val FEATURE_ADVANCED_PLANNER = "advanced_planner"
    const val FEATURE_FOCUS_ENVIRONMENT = "focus_environment"
    const val FEATURE_AI_STUDY_INSIGHTS = "ai_study_insights"
    const val FEATURE_CHALLENGE_CREATOR = "challenge_creator"
    const val FEATURE_MASTERY_DASHBOARD = "mastery_dashboard"

    val all: List<LevelFeatureUnlock> = listOf(
        LevelFeatureUnlock(
            id = FEATURE_FOCUS_IDENTITY,
            level = 3,
            title = "Focus Identity",
            description = "Unlock a personalized focus profile and additional focus themes"
        ),
        LevelFeatureUnlock(
            id = FEATURE_STUDY_INSIGHTS,
            level = 5,
            title = "Study Insights",
            description = "Unlock deeper weekly productivity and consistency analytics"
        ),
        LevelFeatureUnlock(
            id = FEATURE_CUSTOM_FOCUS_PRESETS,
            level = 7,
            title = "Custom Focus Presets",
            description = "Save custom focus and break configurations"
        ),
        LevelFeatureUnlock(
            id = FEATURE_SMART_FOCUS_CONTINUITY,
            level = 10,
            title = "Smart Focus Continuity",
            description = "Adaptive focus durations, session extension, and upcoming schedule adjustment"
        ),
        LevelFeatureUnlock(
            id = FEATURE_ADVANCED_PLANNER,
            level = 12,
            title = "Advanced Planner",
            description = "Unlock additional planning templates and recurring study routines"
        ),
        LevelFeatureUnlock(
            id = FEATURE_FOCUS_ENVIRONMENT,
            level = 15,
            title = "Focus Environment",
            description = "Unlock more focus environments, themes, and customization"
        ),
        LevelFeatureUnlock(
            id = FEATURE_AI_STUDY_INSIGHTS,
            level = 20,
            title = "AI Study Insights",
            description = "Unlock detailed AI-generated study recommendations"
        ),
        LevelFeatureUnlock(
            id = FEATURE_CHALLENGE_CREATOR,
            level = 25,
            title = "Challenge Creator",
            description = "Create personal study challenges and milestones"
        ),
        LevelFeatureUnlock(
            id = FEATURE_MASTERY_DASHBOARD,
            level = 30,
            title = "Mastery Dashboard",
            description = "Unlock advanced long-term consistency and progress visualizations"
        )
    )

    fun unlockedForLevel(level: Int, permanentUnlockedIds: Set<String> = emptySet()): Set<String> {
        val byLevel = all.filter { it.level <= level }.map { it.id }.toSet()
        return byLevel + permanentUnlockedIds
    }

    fun isUnlocked(featureId: String, level: Int, permanentUnlockedIds: Set<String> = emptySet()): Boolean {
        if (featureId in permanentUnlockedIds) return true
        val def = all.find { it.id == featureId } ?: return false
        return level >= def.level
    }

    fun newlyUnlockedBetween(previousLevel: Int, newLevel: Int, permanentUnlockedIds: Set<String> = emptySet()): List<LevelFeatureUnlock> {
        if (newLevel <= previousLevel) return emptyList()
        return all.filter { it.level in (previousLevel + 1)..newLevel && it.id !in permanentUnlockedIds }
    }
}
