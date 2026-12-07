package com.example.clamhustel.core.designsystem.glass

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalTopBarClearance = staticCompositionLocalOf { 0.dp }

@Composable
fun rememberBackdropBlurSupported(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            false
        } else {
            val highContrast = runCatching {
                val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                am?.isEnabled == true && Settings.Secure.getInt(
                    context.contentResolver,
                    "high_text_contrast_enabled",
                    0
                ) == 1
            }.getOrDefault(false)
            val reducedEffects = runCatching {
                Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }.getOrDefault(false)
            !highContrast && !reducedEffects
        }
    }
}

fun Modifier.hazeSource(state: HazeState?): Modifier = composed {
    if (state == null) {
        this
    } else {
        this.haze(
            state = state,
            style = HazeDefaults.style(backgroundColor = Glass.colors.canvas)
        )
    }
}

fun Modifier.backdropGlass(
    state: HazeState?,
    shape: Shape = GlassShapes.Pill,
    tint: Color? = null,
    fallbackColor: Color? = null,
    borderTop: Color? = null,
    borderBottom: Color? = null,
    borderWidth: Dp = 1.dp,
    blurRadius: Dp? = null,
    noiseFactor: Float? = null,
    overlayGradient: Brush? = null
): Modifier = composed {
    val tokens = Glass.tokens
    val blurSupported = rememberBackdropBlurSupported()
    val effectiveTint = tint ?: tokens.chromeTint
    val effectiveFallback = fallbackColor ?: tokens.fallbackSurface
    val topEdge = borderTop ?: tokens.chromeHighlight
    val bottomEdge = borderBottom ?: tokens.chromeBorder

    val base = if (state != null && blurSupported) {
        clip(shape)
            .hazeChild(
                state = state,
                shape = shape,
                style = HazeStyle(
                    tint = effectiveTint,
                    blurRadius = blurRadius ?: tokens.blurRadius,
                    noiseFactor = noiseFactor ?: tokens.noiseFactor
                )
            )
    } else {
        clip(shape).background(effectiveFallback, shape)
    }

    val tinted = if (overlayGradient != null) base.background(overlayGradient, shape) else base

    if (borderWidth > 0.dp) {
        tinted.border(borderWidth, Brush.verticalGradient(listOf(topEdge, bottomEdge)), shape)
    } else {
        tinted
    }
}
