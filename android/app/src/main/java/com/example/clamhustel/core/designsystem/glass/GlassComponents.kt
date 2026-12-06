package com.example.clamhustel.core.designsystem.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.Icon
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@Composable
fun FocalCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Focal)
            .padding(GlassSpacing.CardPadding),
        content = content
    )
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    contentColor: Color? = null
) {
    val colors = Glass.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget),
        shape = GlassShapes.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor ?: colors.accent,
            contentColor = contentColor ?: colors.onAccent,
            disabledContainerColor = colors.surfaceQuiet,
            disabledContentColor = colors.textTertiary
        )
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget).glassSurface(
            GlassLevel.Quiet,
            GlassShapes.Button
        ),
        shape = GlassShapes.Button
    ) {
        Text(text, color = Glass.colors.textPrimary, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun FeatureRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = Glass.colors
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().pressable(onClick = onClick).heightIn(min = GlassSpacing.RowMinHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.RowIconGap)
        ) {
            Icon(icon, contentDescription = null, tint = colors.accentMuted, modifier = Modifier.size(GlassSpacing.IconSize))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = colors.borderSubtle)
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val colors = Glass.colors
    val clampedProgress = progress.coerceIn(0f, 1f)
    Box(modifier.height(GlassSpacing.ProgressTrackHeight).background(colors.borderSubtle, GlassShapes.Pill)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(clampedProgress)
                .background(Brush.horizontalGradient(listOf(colors.accent, colors.accentAlt)), GlassShapes.Pill)
        )
    }
}

data class GlassNavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun GlassNavDock(
    items: List<GlassNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Glass.colors
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = GlassSpacing.DockHorizontal, vertical = GlassSpacing.DockVertical)
            .fillMaxWidth()
            .height(GlassSpacing.DockHeight)
            .glassSurface(GlassLevel.Focal, GlassShapes.Pill)
            .testTag("global_navigation_dock"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            val tint by animateColorAsState(
                targetValue = if (selected) colors.accentAlt else colors.textSecondary,
                animationSpec = tween(180),
                label = "dockTint"
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = GlassSpacing.ControlTarget)
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelect(index) }
                    )
                    .testTag("global_navigation_item_${item.route}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(GlassSpacing.IconSize))
                Text(
                    item.label,
                    color = tint,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
                        letterSpacing = 0.2.sp
                    )
                )
            }
        }
    }
}
