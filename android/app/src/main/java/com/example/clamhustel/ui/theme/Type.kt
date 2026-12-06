package com.example.clamhustel.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val family = FontFamily.Default

private fun style(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    tracking: Float = 0f
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = tracking.sp
)

val Typography = Typography(
    displayLarge = style(24, 30, FontWeight.Bold, -0.5f),
    displayMedium = style(24, 30, FontWeight.Bold, -0.5f),
    displaySmall = style(24, 30, FontWeight.Bold, -0.5f),
    headlineLarge = style(24, 30, FontWeight.Bold, -0.5f),
    headlineMedium = style(24, 30, FontWeight.Bold, -0.5f),
    headlineSmall = style(18, 24, FontWeight.SemiBold, -0.2f),
    titleLarge = style(18, 24, FontWeight.SemiBold, -0.2f),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    titleSmall = style(15, 20, FontWeight.Medium, 0.1f),
    bodyLarge = style(15, 22),
    bodyMedium = style(15, 22),
    bodySmall = style(13, 18),
    labelLarge = style(15, 20, FontWeight.Medium, 0.1f),
    labelMedium = style(13, 18),
    labelSmall = style(11, 14, FontWeight.SemiBold, 1.2f)
)