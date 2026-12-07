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
import androidx.compose.ui.unit.Dp

@Immutable
data class GlassTokens(
    val blurRadius: Dp,
    val noiseFactor: Float,
    val chromeTint: Color,
    val chromeTintStrong: Color,
    val chromeScrimTop: Color,
    val chromeScrimBottom: Color,
    val chromeBorder: Color,
    val chromeHighlight: Color,
    val fallbackSurface: Color,
    val shadowElevation: Dp,
    val drawerShadowElevation: Dp,
    val drawerTintTop: Color,
    val drawerTintBottom: Color,
    val drawerFallbackSurface: Color,
    val drawerSelectedContainer: Color,
    val drawerSelectedBorder: Color,
    val drawerScrim: Color,
    val assistantBubbleFill: Color,
    val assistantBubbleBorder: Color,
    val userBubbleStart: Color,
    val userBubbleEnd: Color,
    val userBubbleBorder: Color
)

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

val DarkGlassTokens = GlassTokens(
    blurRadius = 22.dp,
    noiseFactor = 0.08f,
    chromeTint = Color(0x6E12131F),
    chromeTintStrong = Color(0x94141625),
    chromeScrimTop = Color(0xCC090A0F),
    chromeScrimBottom = Color(0x28090A0F),
    chromeBorder = Color(0x29FFFFFF),
    chromeHighlight = Color(0x47FFFFFF),
    fallbackSurface = Color(0xEB151622),
    shadowElevation = 14.dp,
    drawerShadowElevation = 20.dp,
    drawerTintTop = Color(0xB3161829),
    drawerTintBottom = Color(0xCC0D0E18),
    drawerFallbackSurface = Color(0xF5151622),
    drawerSelectedContainer = Color(0x335B5CE6),
    drawerSelectedBorder = Color(0x4DA78BFA),
    drawerScrim = Color(0xA6090A0F),
    assistantBubbleFill = Color(0x20FFFFFF),
    assistantBubbleBorder = Color(0x29FFFFFF),
    userBubbleStart = Color(0xE05B5CE6),
    userBubbleEnd = Color(0xE07C5CE6),
    userBubbleBorder = Color(0x42FFFFFF)
)

val LightGlassTokens = GlassTokens(
    blurRadius = 20.dp,
    noiseFactor = 0.04f,
    chromeTint = Color(0xADFFFFFF),
    chromeTintStrong = Color(0xC7F7F5FF),
    chromeScrimTop = Color(0xE0F7F5FF),
    chromeScrimBottom = Color(0x38F7F5FF),
    chromeBorder = Color(0x8CD1C9E8),
    chromeHighlight = Color(0xCCFFFFFF),
    fallbackSurface = Color(0xF0FFFFFF),
    shadowElevation = 12.dp,
    drawerShadowElevation = 18.dp,
    drawerTintTop = Color(0xCCF7F5FF),
    drawerTintBottom = Color(0xE0EDE8FA),
    drawerFallbackSurface = Color(0xF7F7F5FF),
    drawerSelectedContainer = Color(0x1F5947D8),
    drawerSelectedBorder = Color(0x405947D8),
    drawerScrim = Color(0x6B17172B),
    assistantBubbleFill = Color(0xDBFFFFFF),
    assistantBubbleBorder = Color(0xB8DCD7EA),
    userBubbleStart = Color(0xEB5947D8),
    userBubbleEnd = Color(0xEB7255D6),
    userBubbleBorder = Color(0x40FFFFFF)
)

val LocalGlassColors = staticCompositionLocalOf { DarkGlassColors }
val LocalGlassTokens = staticCompositionLocalOf { DarkGlassTokens }

object Glass {
    val colors: GlassColors
        @Composable @ReadOnlyComposable get() = LocalGlassColors.current
    val tokens: GlassTokens
        @Composable @ReadOnlyComposable get() = LocalGlassTokens.current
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
    val tokens = if (darkTheme) DarkGlassTokens else LightGlassTokens
    androidx.compose.runtime.CompositionLocalProvider(
        LocalGlassColors provides glass,
        LocalGlassTokens provides tokens
    ) {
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
    val TopBarContentHeight = 56.dp
    val RowMinHeight = 56.dp
    val DockHeight = 60.dp
    val IconSize = 22.dp
    val RowIconGap = 14.dp
    val DockHorizontal = 24.dp
    val DockVertical = 10.dp
    val ProgressTrackHeight = 6.dp
}

object GlassShapes {
    val Card = RoundedCornerShape(20.dp)
    val Button = RoundedCornerShape(14.dp)
    val ChatBubble = RoundedCornerShape(18.dp)
    val Composer = RoundedCornerShape(28.dp)
    val DrawerSheet = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
    val Pill = CircleShape
}
