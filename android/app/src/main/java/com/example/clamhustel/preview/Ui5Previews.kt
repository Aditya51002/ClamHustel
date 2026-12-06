@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.clamhustel.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassNavDock
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.feature.wellness.ui.assistant.AssistantMessage
import com.example.clamhustel.feature.wellness.ui.assistant.MessageBubble
import com.example.clamhustel.navigation.glassNavItems
import com.example.clamhustel.ui.theme.AppTheme
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@Composable
private fun PreviewScreen(
    darkTheme: Boolean,
    selectedIndex: Int?,
    content: @Composable ColumnScope.() -> Unit
) {
    AppTheme(darkTheme = darkTheme) {
        Scaffold(
            containerColor = Glass.colors.canvas,
            bottomBar = {
                if (selectedIndex != null) {
                    GlassNavDock(
                        items = glassNavItems(),
                        selectedIndex = selectedIndex,
                        onSelect = {}
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Glass.colors.canvas)
                    .padding(horizontal = GlassSpacing.ScreenHorizontal)
                    .verticalScroll(rememberScrollState()),
                content = content
            )
        }
    }
}

@Composable
private fun HomePreviewContent() {
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Text(
        stringResource(R.string.home_greeting, stringResource(R.string.ui_preview_name)),
        style = MaterialTheme.typography.headlineSmall,
        color = Glass.colors.textPrimary
    )
    Text(
        stringResource(R.string.ui_preview_date),
        style = MaterialTheme.typography.bodySmall,
        color = Glass.colors.textSecondary
    )
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    FocalCard {
        Text(stringResource(R.string.home_next_session), color = Glass.colors.accentMuted)
        Spacer(Modifier.height(GlassSpacing.Space4))
        Text(stringResource(R.string.ui_preview_home_session), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.ui_preview_session_time), color = Glass.colors.textSecondary)
        Spacer(Modifier.height(GlassSpacing.ItemGap))
        PrimaryButton(stringResource(R.string.home_start_focus), {})
    }
    Spacer(Modifier.height(GlassSpacing.SectionGap))
    Text(stringResource(R.string.home_daily_goal), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(GlassSpacing.Space8))
    ProgressBar(progress = 0.6f)
    Text(
        stringResource(R.string.ui_preview_goal_progress),
        color = Glass.colors.textSecondary,
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    FeatureRow(
        stringResource(R.string.ui_preview_task_title),
        stringResource(R.string.ui_preview_task_subtitle),
        Icons.Default.CheckCircle,
        {}
    )
}

@Composable
private fun PlanPreviewContent() {
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Text(stringResource(R.string.study_tab_plan), style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
        listOf("Mon 7", "Tue 8", "Wed 9", "Thu 10").forEachIndexed { index, day ->
            FilterChip(
                selected = index == 0,
                onClick = {},
                label = { Text(day) },
                leadingIcon = if (index == 0) {
                    { Icon(Icons.Default.CheckCircle, contentDescription = null) }
                } else null
            )
        }
    }
    Spacer(Modifier.height(GlassSpacing.SectionGap))
    AgendaPreviewRow(
        time = stringResource(R.string.ui_preview_plan_time),
        title = stringResource(R.string.ui_preview_plan_session),
        status = stringResource(R.string.study_status_upcoming)
    )
    AgendaPreviewRow(
        time = stringResource(R.string.ui_preview_plan_time_done),
        title = stringResource(R.string.ui_preview_plan_done),
        status = stringResource(R.string.study_status_done)
    )
}

@Composable
private fun AgendaPreviewRow(time: String, title: String, status: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space8),
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap),
        verticalAlignment = Alignment.Top
    ) {
        Text(time, style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
            Text(status, style = MaterialTheme.typography.bodySmall, color = Glass.colors.accentAlt)
            HorizontalDivider(
                modifier = Modifier.padding(top = GlassSpacing.ItemGap),
                color = Glass.colors.borderSubtle
            )
        }
    }
}

@Composable
private fun FocusSetupPreviewContent() {
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Text(stringResource(R.string.nav_focus), style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Glass.colors.surfaceQuiet, GlassShapes.Pill)
            .padding(GlassSpacing.Space4),
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
    ) {
        listOf(
            stringResource(R.string.focus_mode_pomodoro),
            stringResource(R.string.focus_mode_deep)
        ).forEachIndexed { index, mode ->
            Surface(
                modifier = Modifier.weight(1f),
                color = if (index == 0) Glass.colors.surfaceFocal else Glass.colors.surfaceQuiet,
                shape = GlassShapes.Pill
            ) {
                Text(
                    mode,
                    modifier = Modifier.padding(GlassSpacing.Space8),
                    color = if (index == 0) Glass.colors.accent else Glass.colors.textSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    FocalCard {
        Text(stringResource(R.string.focus_duration), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(GlassSpacing.Space8))
        Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
            listOf(15, 25, 45).forEach { duration ->
                FilterChip(
                    selected = duration == 25,
                    onClick = {},
                    label = { Text(stringResource(R.string.focus_minutes_short, duration)) }
                )
            }
        }
        Text(stringResource(R.string.ui_preview_focus_theme), color = Glass.colors.textSecondary)
        Spacer(Modifier.height(GlassSpacing.ItemGap))
        PrimaryButton(stringResource(R.string.focus_start), {})
    }
}

@Composable
private fun AssistantPreviewContent() {
    TopAppBar(
        title = {
            Column {
                Text(stringResource(R.string.assistant_title))
                Text(
                    stringResource(R.string.assistant_status_ready),
                    style = MaterialTheme.typography.labelSmall,
                    color = Glass.colors.textSecondary
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = {}) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Glass.colors.canvas,
            titleContentColor = Glass.colors.textPrimary,
            navigationIconContentColor = Glass.colors.textPrimary
        )
    )
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    MessageBubble(
        AssistantMessage(
            id = "preview-user",
            isUser = true,
            content = stringResource(R.string.ui_preview_assistant_question)
        )
    )
    Spacer(Modifier.height(GlassSpacing.Space8))
    MessageBubble(
        AssistantMessage(
            id = "preview-assistant",
            isUser = false,
            content = stringResource(R.string.ui_preview_assistant_reply)
        )
    )
    Spacer(Modifier.height(GlassSpacing.SectionGap))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        OutlinedTextField(
            value = "",
            onValueChange = {},
            modifier = Modifier.weight(1f),
            placeholder = { Text(stringResource(R.string.assistant_placeholder)) },
            shape = GlassShapes.Button
        )
        IconButton(onClick = {}, modifier = Modifier.size(GlassSpacing.ControlTarget)) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.assistant_send_desc),
                tint = Glass.colors.accent
            )
        }
    }
}

@Composable
private fun ProfilePreviewContent() {
    Spacer(Modifier.height(GlassSpacing.ItemGap))
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        Surface(
            color = Glass.colors.surfaceRaised,
            shape = GlassShapes.Pill,
            modifier = Modifier.size(GlassSpacing.ControlTarget)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("A", color = Glass.colors.accent, style = MaterialTheme.typography.titleLarge)
            }
        }
        Column {
            Text(stringResource(R.string.ui_preview_name), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.ui_preview_email), color = Glass.colors.textSecondary)
            Text(stringResource(R.string.profile_level_format, 4, 860), color = Glass.colors.accentAlt)
        }
    }
    Spacer(Modifier.height(GlassSpacing.SectionGap))
    FeatureRow(
        stringResource(R.string.profile_account_title),
        stringResource(R.string.profile_account_subtitle, "Asia/Kolkata"),
        Icons.Default.Person,
        {}
    )
    FeatureRow(
        stringResource(R.string.profile_learning_title),
        stringResource(R.string.profile_learning_subtitle),
        Icons.Default.Face,
        {}
    )
    FeatureRow(
        stringResource(R.string.profile_focus_title),
        stringResource(R.string.profile_focus_subtitle, 25, 5),
        Icons.Default.CheckCircle,
        {}
    )
    FeatureRow(
        stringResource(R.string.profile_appearance_title),
        stringResource(R.string.profile_theme_value, stringResource(R.string.theme_system)),
        Icons.Default.Star,
        {}
    )
    FeatureRow(
        stringResource(R.string.profile_permissions_title),
        stringResource(R.string.profile_permissions_summary, 3, 4),
        Icons.Default.Info,
        {}
    )
}

@Preview(name = "Home light large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun HomeLightPreview() = PreviewScreen(false, 0) { HomePreviewContent() }

@Preview(name = "Home dark large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeDarkPreview() = PreviewScreen(true, 0) { HomePreviewContent() }

@Preview(name = "Plan light large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun PlanLightPreview() = PreviewScreen(false, 1) { PlanPreviewContent() }

@Preview(name = "Plan dark large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PlanDarkPreview() = PreviewScreen(true, 1) { PlanPreviewContent() }

@Preview(name = "Focus setup light large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun FocusSetupLightPreview() = PreviewScreen(false, 2) { FocusSetupPreviewContent() }

@Preview(name = "Focus setup dark large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FocusSetupDarkPreview() = PreviewScreen(true, 2) { FocusSetupPreviewContent() }

@Preview(name = "Assistant thread light large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun AssistantLightPreview() = PreviewScreen(false, null) { AssistantPreviewContent() }

@Preview(name = "Assistant thread dark large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AssistantDarkPreview() = PreviewScreen(true, null) { AssistantPreviewContent() }

@Preview(name = "Profile light large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ProfileLightPreview() = PreviewScreen(false, 4) { ProfilePreviewContent() }

@Preview(name = "Profile dark large font", widthDp = 360, heightDp = 780, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ProfileDarkPreview() = PreviewScreen(true, 4) { ProfilePreviewContent() }
