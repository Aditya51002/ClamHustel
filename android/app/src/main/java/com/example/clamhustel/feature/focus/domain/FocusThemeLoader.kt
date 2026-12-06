package com.example.clamhustel.feature.focus.domain

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class FocusTheme(
    val id: String,
    val name: String,
    val primaryColor: String,
    val backgroundColor: String
)

fun loadFocusThemes(context: Context): List<FocusTheme> {
    return try {
        val inputStream = context.resources.openRawResource(com.example.clamhustel.R.raw.focus_themes)
        val jsonString = inputStream.bufferedReader().use { it.readText() }
        Json { ignoreUnknownKeys = true }.decodeFromString<List<FocusTheme>>(jsonString)
    } catch (e: Exception) {
        listOf(
            FocusTheme("default", "Serene Blue", "#3b82f6", "#eff6ff"),
            FocusTheme("forest", "Pine Forest", "#10b981", "#ecfdf5")
        )
    }
}
