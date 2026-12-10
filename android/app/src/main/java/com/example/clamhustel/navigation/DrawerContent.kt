package com.example.clamhustel.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.glassOutlinedTextFieldColors
import com.example.clamhustel.core.network.UserProfileDto
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

internal fun filterDrawerDestinations(
    query: String,
    destinations: List<DrawerDestination> = drawerDestinations
): List<DrawerDestination> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return destinations
    return destinations.filter { destination ->
        destination.label.contains(trimmed, ignoreCase = true) ||
            destination.category.title.contains(trimmed, ignoreCase = true)
    }
}

internal fun computeUserInitials(name: String?): String {
    val parts = name.orEmpty()
        .trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> ""
        parts.size == 1 -> parts[0].take(1).uppercase()
        else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
    }
}

@Composable
fun CalmWeekDrawerContent(
    mainRoute: String?,
    nestedRoute: String?,
    user: UserProfileDto?,
    onSelectDestination: (DrawerTarget) -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val filtered = filterDrawerDestinations(searchQuery)
    val groupedDrawer = filtered.groupBy { it.category }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .testTag("drawer_root")
    ) {
        // Fixed Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.Space10)
                .testTag("drawer_header")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Glass.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.drawer_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        if (searchExpanded && searchQuery.isNotEmpty()) {
                            searchQuery = ""
                        } else {
                            searchExpanded = !searchExpanded
                            if (!searchExpanded) searchQuery = ""
                        }
                    },
                    modifier = Modifier
                        .size(GlassSpacing.ControlTarget)
                        .testTag("drawer_search_toggle")
                ) {
                    Icon(
                        imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                        contentDescription = stringResource(
                            if (searchExpanded) R.string.drawer_clear_search else R.string.drawer_search_action
                        ),
                        tint = Glass.colors.textSecondary
                    )
                }
            }

            AnimatedVisibility(
                visible = searchExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = GlassSpacing.Space8)
                        .testTag("drawer_search_input"),
                    placeholder = { Text(stringResource(R.string.drawer_search_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(GlassSpacing.IconSize)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(GlassSpacing.ControlTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.drawer_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = GlassShapes.Button,
                    colors = glassOutlinedTextFieldColors()
                )
            }
        }

        HorizontalDivider(color = Glass.colors.borderSubtle)

        // Scrollable Category List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = GlassSpacing.Space8)
                .testTag("drawer_nav_list"),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space2)
        ) {
            if (filtered.isEmpty()) {
                item(key = "drawer-search-empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(GlassSpacing.SectionGap)
                            .testTag("drawer_search_empty"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                    ) {
                        Text(
                            text = stringResource(R.string.drawer_search_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Glass.colors.textSecondary
                        )
                        TextButton(onClick = { searchQuery = "" }) {
                            Text(stringResource(R.string.drawer_clear_search))
                        }
                    }
                }
            } else {
                DrawerCategory.entries.forEach { category ->
                    val entries = groupedDrawer[category].orEmpty()
                    if (entries.isNotEmpty()) {
                        item(key = "header-${category.name}") {
                            DrawerSectionLabel(title = category.title)
                        }
                        items(entries, key = { it.id }) { entry ->
                            CalmWeekDrawerItem(
                                entry = entry,
                                selected = isDrawerDestinationSelected(entry, mainRoute, nestedRoute),
                                onClick = { onSelectDestination(entry.target) }
                            )
                        }
                    }
                }
            }
        }

        // Fixed Account Footer
        HorizontalDivider(color = Glass.colors.borderSubtle)
        DrawerAccountFooter(
            user = user,
            onClick = onOpenProfile
        )
    }
}

@Composable
private fun DrawerSectionLabel(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = Glass.colors.textTertiary,
        modifier = Modifier.padding(
            start = GlassSpacing.ScreenHorizontal,
            end = GlassSpacing.ScreenHorizontal,
            top = GlassSpacing.ItemGap,
            bottom = GlassSpacing.Space4
        )
    )
}

@Composable
private fun CalmWeekDrawerItem(
    entry: DrawerDestination,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = Glass.tokens
    val containerColor = if (selected) tokens.drawerSelectedContainer else Color.Transparent
    val borderColor = if (selected) tokens.drawerSelectedBorder else Color.Transparent
    val iconTint = if (selected) Glass.colors.accentAlt else Glass.colors.textSecondary
    val textColor = if (selected) Glass.colors.textPrimary else Glass.colors.textSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GlassSpacing.ItemGap)
            .clip(GlassShapes.Button)
            .background(containerColor, GlassShapes.Button)
            .border(GlassSpacing.Space1, borderColor, GlassShapes.Button)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = GlassSpacing.ControlTarget)
            .padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space8)
            .testTag("drawer_item_${entry.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(GlassSpacing.IconSize)
        )
        Spacer(modifier = Modifier.width(GlassSpacing.RowIconGap))
        Text(
            text = entry.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DrawerAccountFooter(
    user: UserProfileDto?,
    onClick: () -> Unit
) {
    val initials = computeUserInitials(user?.name)
    val primaryLabel = user?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.drawer_account_fallback)
    val secondaryLabel = user?.email?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.drawer_profile_action)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = GlassSpacing.RowMinHeight)
            .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.Space10)
            .testTag("drawer_account_footer"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Glass.tokens.drawerSelectedContainer, CircleShape)
                .border(GlassSpacing.Space1, Glass.tokens.drawerSelectedBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (initials.isNotEmpty()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.colors.accentAlt
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = Glass.colors.accentAlt,
                    modifier = Modifier.size(GlassSpacing.IconSize)
                )
            }
        }
        Spacer(modifier = Modifier.width(GlassSpacing.ItemGap))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = Glass.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryLabel,
                style = MaterialTheme.typography.bodySmall,
                color = Glass.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = stringResource(R.string.drawer_profile_action),
            tint = Glass.colors.textTertiary
        )
    }
}
