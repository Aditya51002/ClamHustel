package com.example.clamhustel.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Immutable

@Immutable
data class GlassColors(
    val isDark: Boolean,
    val canvas: Color,
    val ambient: Color,
    val surfaceQuiet: Color,
    val surfaceRaised: Color,
    val surfaceFocal: Color,
    val surfaceSolid: Color,
    val borderSubtle: Color,
    val borderFocal: Color,
    val borderTop: Color,
    val accent: Color,
    val onAccent: Color,
    val accentAlt: Color,
    val accentMuted: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color
)

val DarkGlassColors = GlassColors(
    isDark = true,
    canvas = Color(0xFF090A0F),
    ambient = Color(0xFF2E2A5E),
    surfaceQuiet = Color(0x0AFFFFFF),
    surfaceRaised = Color(0x12FFFFFF),
    surfaceFocal = Color(0x1AFFFFFF),
    surfaceSolid = Color(0xFF151622),
    borderSubtle = Color(0x18FFFFFF),
    borderFocal = Color(0x2BFFFFFF),
    borderTop = Color(0x38FFFFFF),
    accent = Color(0xFF5B5CE6),
    onAccent = Color(0xFFFFFFFF),
    accentAlt = Color(0xFFA78BFA),
    accentMuted = Color(0xFF8B82C8),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFADB2C2),
    textTertiary = Color(0xFF7C8498)
)

val LightGlassColors = GlassColors(
    isDark = false,
    canvas = Color(0xFFF7F5FF),
    ambient = Color(0xFFEAE4FF),
    surfaceQuiet = Color(0xFFF1EEFA),
    surfaceRaised = Color(0xFFFFFFFF),
    surfaceFocal = Color(0xFFFFFFFF),
    surfaceSolid = Color(0xFFEEEBF7),
    borderSubtle = Color(0xFFDCD7EA),
    borderFocal = Color(0xFFC7B9EF),
    borderTop = Color(0xFFC7B9EF),
    accent = Color(0xFF5947D8),
    onAccent = Color(0xFFFFFFFF),
    accentAlt = Color(0xFF7255D6),
    accentMuted = Color(0xFF6F64A8),
    textPrimary = Color(0xFF17172B),
    textSecondary = Color(0xFF5F6075),
    textTertiary = Color(0xFF6B6C80)
)

val LocalGlassColors = staticCompositionLocalOf { DarkGlassColors }

object Glass {
    val colors: GlassColors
        @Composable @ReadOnlyComposable get() = LocalGlassColors.current
}

fun GlassColors.forToken(token: String): Color = when (token) {
    "accentAlt" -> accentAlt
    "accentMuted" -> accentMuted
    "textTertiary" -> textTertiary
    else -> accent
}

private fun GlassColors.toMaterial() = (if (isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = accent,
    onPrimary = onAccent,
    secondary = accentAlt,
    secondaryContainer = if (isDark) Color(0xFF28254A) else Color(0xFFE7E0FA),
    onSecondaryContainer = textPrimary,
    background = canvas,
    onBackground = textPrimary,
    surface = canvas,
    onSurface = textPrimary,
    onSurfaceVariant = textSecondary,
    surfaceContainerLowest = canvas,
    surfaceContainerLow = surfaceSolid,
    surfaceContainer = surfaceSolid,
    surfaceContainerHigh = surfaceSolid,
    surfaceContainerHighest = surfaceSolid,
    outline = textTertiary,
    outlineVariant = borderFocal,
    error = if (isDark) Color(0xFFF28B82) else Color(0xFFB3261E),
    onError = if (isDark) Color(0xFF410E0B) else Color(0xFFFFFFFF),
    errorContainer = if (isDark) Color(0xFF5C1D1B) else Color(0xFFF9DEDC),
    onErrorContainer = if (isDark) Color(0xFFFCE8E6) else Color(0xFF410E0B)
)

@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val glass = if (darkTheme) DarkGlassColors else LightGlassColors
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassColors provides glass) {
        MaterialTheme(
            colorScheme = glass.toMaterial(),
            typography = Typography,
            content = content
        )
    }
}

object GlassSpacing {
    val Space0 = 0.dp
    val Space1 = 1.dp
    val Space2 = 2.dp
    val Space3 = 3.dp
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space10 = 10.dp
    val Space18 = 18.dp
    val Space20 = 20.dp
    val Space32 = 32.dp
    val Space36 = 36.dp
    val Space64 = 64.dp
    val Space110 = 110.dp
    val Space140 = 140.dp
    val Space150 = 150.dp
    val Space180 = 180.dp
    val Space200 = 200.dp
    val Space220 = 220.dp
    val Space280 = 280.dp
    val Space400 = 400.dp
    val ScreenHorizontal = 16.dp
    val SectionGap = 24.dp
    val ItemGap = 12.dp
    val CardPadding = 16.dp
    val FabClearance = 80.dp
    val DockClearance = 96.dp
    val ControlTarget = 48.dp
    val RowMinHeight = 56.dp
    val DockHeight = 60.dp
    val IconSize = 22.dp
    val RowIconGap = 14.dp
    val DockHorizontal = 24.dp
    val DockVertical = 8.dp
    val ProgressTrackHeight = 6.dp
}

object GlassShapes {
    val Card = RoundedCornerShape(20.dp)
    val Button = RoundedCornerShape(14.dp)
    val Pill = CircleShape
}
