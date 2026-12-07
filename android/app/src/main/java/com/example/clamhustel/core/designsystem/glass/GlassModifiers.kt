package com.example.clamhustel.core.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

val LocalDockVisible = staticCompositionLocalOf { false }

@Composable
fun dockOverlayBottomClearance(hasFab: Boolean = false): androidx.compose.ui.unit.Dp {
    val dockVisible = LocalDockVisible.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return when {
        hasFab && dockVisible -> GlassSpacing.DockClearance + GlassSpacing.FabClearance + navBottom
        dockVisible -> GlassSpacing.DockClearance + navBottom
        hasFab -> GlassSpacing.FabClearance
        else -> GlassSpacing.ItemGap
    }
}

@Composable
fun dockContentPadding(
    existing: PaddingValues = PaddingValues(),
    hasFab: Boolean = false,
    includeTopBar: Boolean = true
): PaddingValues {
    val layoutDirection = LocalLayoutDirection.current
    val dockVisible = LocalDockVisible.current
    val topOverlay = if (includeTopBar && dockVisible) {
        LocalTopBarClearance.current + GlassSpacing.Space8
    } else {
        GlassSpacing.Space0
    }
    val bottomClearance = dockOverlayBottomClearance(hasFab = hasFab)
    val left = existing.calculateLeftPadding(layoutDirection)
    val right = existing.calculateRightPadding(layoutDirection)
    return PaddingValues(
        start = if (layoutDirection == LayoutDirection.Ltr) left else right,
        top = existing.calculateTopPadding() + topOverlay,
        end = if (layoutDirection == LayoutDirection.Ltr) right else left,
        bottom = existing.calculateBottomPadding() + bottomClearance
    )
}

enum class GlassLevel { Quiet, Raised, Focal }

fun Modifier.glassSurface(
    level: GlassLevel = GlassLevel.Raised,
    shape: Shape = GlassShapes.Card
): Modifier = composed {
    val colors = Glass.colors
    val fill = when (level) {
        GlassLevel.Quiet -> colors.surfaceQuiet
        GlassLevel.Raised -> colors.surfaceRaised
        GlassLevel.Focal -> colors.surfaceFocal
    }
    val edge = if (level == GlassLevel.Focal) colors.borderFocal else colors.borderSubtle
    val top = if (level == GlassLevel.Focal) colors.borderTop else edge
    clip(shape)
        .background(fill, shape)
        .border(GlassSpacing.Space1, Brush.verticalGradient(listOf(top, edge)), shape)
}

fun Modifier.ambientGlow(
    color: androidx.compose.ui.graphics.Color,
    alpha: Float = 0.25f,
    radiusScale: Float = 1.2f
): Modifier = drawWithCache {
    val brush = Brush.radialGradient(
        listOf(color.copy(alpha), color.copy(alpha * 0.3f), androidx.compose.ui.graphics.Color.Transparent),
        center = Offset(size.width / 2f, size.height / 2f),
        radius = (maxOf(size.width, size.height) / 2f) * radiusScale
    )
    onDrawBehind { drawRect(brush) }
}

fun Modifier.pressable(
    role: Role = Role.Button,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = tween(120),
        label = "pressScale"
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interactionSource = source, indication = null, role = role, onClick = onClick)
}
