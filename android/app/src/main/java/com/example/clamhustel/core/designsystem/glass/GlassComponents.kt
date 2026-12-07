package com.example.clamhustel.core.designsystem.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = Glass.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget),
        shape = GlassShapes.Button,
        border = BorderStroke(
            GlassSpacing.Space1,
            if (enabled) colors.borderFocal else colors.borderSubtle
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surfaceQuiet,
            contentColor = colors.textPrimary,
            disabledContainerColor = colors.surfaceQuiet,
            disabledContentColor = colors.textTertiary
        )
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun glassOutlinedTextFieldColors(): TextFieldColors {
    val colors = Glass.colors
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderFocal,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.accent,
        errorBorderColor = MaterialTheme.colorScheme.error,
        errorLabelColor = MaterialTheme.colorScheme.error,
        errorCursorColor = MaterialTheme.colorScheme.error
    )
}

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        shape = GlassShapes.Button,
        colors = glassOutlinedTextFieldColors(),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun GlassPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    isError: Boolean = false
) {
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val stateLabel = if (passwordVisible) "Password visible" else "Password hidden"
    val toggleLabel = if (passwordVisible) "Hide" else "Show"
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = supportingText?.let { { Text(it) } },
        isError = isError,
        singleLine = true,
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            TextButton(
                onClick = { passwordVisible = !passwordVisible },
                modifier = Modifier.semantics {
                    contentDescription = "$toggleLabel password"
                    stateDescription = stateLabel
                }
            ) {
                Text(toggleLabel, style = MaterialTheme.typography.labelMedium)
            }
        },
        shape = GlassShapes.Button,
        colors = glassOutlinedTextFieldColors(),
        modifier = modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopAppBarColors(): TopAppBarColors {
    val colors = Glass.colors
    return TopAppBarDefaults.topAppBarColors(
        containerColor = colors.canvas,
        scrolledContainerColor = colors.surfaceSolid,
        titleContentColor = colors.textPrimary,
        navigationIconContentColor = colors.textPrimary,
        actionIconContentColor = colors.textSecondary
    )
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = Glass.colors
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(color = colors.borderSubtle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = GlassSpacing.ItemGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            if (actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = colors.accentAlt)
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    val colors = Glass.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(GlassSpacing.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        if (primaryActionLabel != null && onPrimaryAction != null) {
            PrimaryButton(
                text = primaryActionLabel,
                onClick = onPrimaryAction
            )
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            TextButton(onClick = onSecondaryAction) {
                Text(secondaryActionLabel, color = colors.accentAlt)
            }
        }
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
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(300),
        label = "progress"
    )
    Box(modifier.height(GlassSpacing.ProgressTrackHeight).background(colors.borderSubtle, GlassShapes.Pill)) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animatedProgress)
                .background(Brush.horizontalGradient(listOf(colors.accent, colors.accentAlt)), GlassShapes.Pill)
        )
    }
}

data class GlassNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val badgeCount: Int = 0
)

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
            .padding(
                horizontal = GlassSpacing.DockHorizontal,
                vertical = GlassSpacing.DockVertical
            )
            .fillMaxWidth()
            .height(GlassSpacing.DockHeight)
            .shadow(
                elevation = 14.dp,
                shape = GlassShapes.Pill,
                clip = false
            )
            .glassSurface(
                GlassLevel.Focal,
                GlassShapes.Pill
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("global_navigation_dock"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex

            val animatedWidth by animateDpAsState(
                targetValue = if (selected) 68.dp else 52.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "dockWidth_${item.route}"
            )

            val tint by animateColorAsState(
                targetValue = if (selected) {
                    colors.accentAlt
                } else {
                    colors.textSecondary
                },
                animationSpec = tween(180),
                label = "dockTint"
            )

            val indicatorColor by animateColorAsState(
                targetValue = if (selected) {
                    colors.surfaceRaised
                } else {
                    Color.Transparent
                },
                animationSpec = tween(200),
                label = "dockIndicator"
            )

            val indicatorBorder by animateColorAsState(
                targetValue = if (selected) {
                    colors.borderFocal
                } else {
                    Color.Transparent
                },
                animationSpec = tween(200),
                label = "dockIndicatorBorder"
            )

            Box(
                modifier = Modifier
                    .width(animatedWidth)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(indicatorColor, CircleShape)
                    .border(1.dp, indicatorBorder, CircleShape)
                    .selectable(
                        selected = selected,
                        role = Role.Tab,
                        onClick = { onSelect(index) }
                    )
                    .testTag("global_navigation_item_${item.route}"),
                contentAlignment = Alignment.Center
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = if (selected) {
                            item.selectedIcon
                        } else {
                            item.unselectedIcon
                        },
                        contentDescription = item.label,
                        tint = tint,
                        modifier = Modifier.size(26.dp)
                    )

                    if (item.badgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .offset(x = 6.dp, y = (-5).dp)
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (item.badgeCount > 9) {
                                    "9+"
                                } else {
                                    item.badgeCount.toString()
                                },
                                color = MaterialTheme.colorScheme.onError,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
