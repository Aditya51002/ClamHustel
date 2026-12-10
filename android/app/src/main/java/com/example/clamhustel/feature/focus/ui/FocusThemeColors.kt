package com.example.clamhustel.feature.focus.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.clamhustel.ui.theme.Glass

@Composable
fun focusThemeColor(token: String): Color = when (token) {
    "accentAlt" -> Glass.colors.accentAlt
    "accentMuted" -> Glass.colors.accentMuted
    "textTertiary" -> Glass.colors.textTertiary
    "surfaceSolid" -> Glass.colors.surfaceSolid
    "surfaceRaised" -> Glass.colors.surfaceRaised
    "surfaceQuiet" -> Glass.colors.surfaceQuiet
    "accent" -> Glass.colors.accent
    else -> Glass.colors.canvas
}
