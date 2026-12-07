package com.example.clamhustel.feature.focus.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ambientGlow
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.feature.focus.domain.BlockingCapability
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import com.example.clamhustel.feature.focus.domain.loadFocusThemes
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.util.Locale

data class PlannedFocusLaunch(
    val plannedSessionId: String?,
    val subjectId: String?,
    val taskName: String,
    val durationMin: Int,
    val nonce: Int
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    onNestedRouteChanged: (String?) -> Unit = {},
    onNavigateToMood: () -> Unit = {},
    onNavigateToPlanner: () -> Unit = {},
    plannedFocusLaunch: PlannedFocusLaunch? = null,
    focusNotificationAction: Pair<String, Int>? = null,
    viewModel: FocusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusThemes = remember { loadFocusThemes(context) }

    LaunchedEffect(plannedFocusLaunch?.nonce) {
        val launch = plannedFocusLaunch ?: return@LaunchedEffect
        viewModel.startSessionForPlannedStudy(
            context = context,
            plannedSessionId = launch.plannedSessionId,
            subjectId = launch.subjectId,
            taskName = launch.taskName,
            durationMin = launch.durationMin
        )
    }

    LaunchedEffect(focusNotificationAction?.second) {
        val notif = focusNotificationAction ?: return@LaunchedEffect
        viewModel.applyNotificationFocusAction(notif.first, context)
    }

    // Recheck permissions immediately when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.showResultScreen, uiState.isRunning, uiState.isMinimized) {
        val route = when {
            uiState.showResultScreen -> "focus_result"
            uiState.isRunning && !uiState.isMinimized -> "focus_running"
            else -> null
        }
        onNestedRouteChanged(route)
    }

    val currentTheme = focusThemes.find { it.id == uiState.selectedThemeId } ?: focusThemes.first()
    val primaryColor = focusThemeColor(currentTheme.primaryColor)
    val backgroundColor = focusThemeColor(currentTheme.backgroundColor)
    val isImmersiveFocus = uiState.showResultScreen || (uiState.isRunning && !uiState.isMinimized)

    val selectedSubjectName = uiState.subjects.find {
        (it.remoteId ?: it.localId.toString()) == uiState.selectedSubjectId
    }?.name

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isImmersiveFocus) backgroundColor else Color.Transparent)
    ) {
        when {
            uiState.showResultScreen -> {
                FocusResultScreen(
                    result = uiState.lastSessionResult,
                    statusNotice = uiState.statusNotice,
                    primaryColor = primaryColor,
                    backgroundColor = backgroundColor,
                    onLogMood = {
                        viewModel.dismissResultScreen()
                        onNavigateToMood()
                    },
                    onDone = { viewModel.dismissResultScreen() }
                )
            }
            uiState.isRunning && !uiState.isMinimized -> {
                FocusRunningScreen(
                    uiState = uiState,
                    subjectName = selectedSubjectName,
                    primaryColor = primaryColor,
                    onPause = { viewModel.pauseSession(context) },
                    onResume = { viewModel.resumeSession(context) },
                    onSkipPhase = { viewModel.skipPomodoroPhase(context) },
                    onMinimize = { viewModel.minimizePausedSession(context) },
                    onEnd = { viewModel.requestEndSession(context) },
                    onConfirmStrictEnd = { viewModel.confirmStrictEnd(context) },
                    onDismissCooldown = { viewModel.dismissCooldown() }
                )
            }
            else -> {
                val presetMinutes = listOf(15, 25, 45, 60)
                val isPresetSelected = presetMinutes.any {
                    uiState.selectedDurationMinutes == it && uiState.customDurationInput == it.toString()
                }
                var customExpanded by remember(isPresetSelected) { mutableStateOf(!isPresetSelected) }
                val customMinutes = uiState.customDurationInput.toIntOrNull()
                val invalidDuration = customMinutes == null || customMinutes <= 0 ||
                    customMinutes > Int.MAX_VALUE / 60

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = GlassSpacing.ScreenHorizontal),
                    contentPadding = dockContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    if (uiState.statusNotice != null) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(GlassLevel.Raised, GlassShapes.Button)
                                    .padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.Space8),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.statusNotice.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::dismissNotice) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }

                    if (uiState.isRunning && uiState.isMinimized) {
                        item {
                            FocalCard {
                                Text(
                                    stringResource(R.string.focus_session_paused),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(GlassSpacing.Space4))
                                Text(
                                    uiState.taskName.ifBlank { stringResource(R.string.focus_session_default_name) },
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(
                                    text = stringResource(R.string.focus_resume_minimized),
                                    onClick = { viewModel.resumeSession(context) }
                                )
                                Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                TextButton(
                                    onClick = { viewModel.requestEndSession(context) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.end_session), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    } else {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(GlassShapes.Pill)
                                        .background(Glass.colors.surfaceQuiet)
                                        .padding(GlassSpacing.Space4)
                                ) {
                                    listOf(
                                        "Pomodoro" to stringResource(R.string.focus_mode_pomodoro),
                                        "Deep Focus" to stringResource(R.string.focus_mode_deep)
                                    ).forEach { (mode, label) ->
                                        val selected = uiState.activeTab == mode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(GlassShapes.Pill)
                                                .background(if (selected) Glass.colors.surfaceFocal else Color.Transparent)
                                                .selectable(
                                                    selected = selected,
                                                    role = Role.Tab,
                                                    onClick = { viewModel.setActiveTab(mode) }
                                                )
                                                .heightIn(min = GlassSpacing.ControlTarget),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                color = if (selected) primaryColor else Glass.colors.textSecondary,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = if (uiState.activeTab == "Pomodoro") {
                                        "Pomodoro: ${uiState.selectedDurationMinutes}m focus with ${uiState.pomodoroConfig.shortBreakMin}m short breaks and ${uiState.pomodoroConfig.longBreakMin}m long breaks every ${uiState.pomodoroConfig.cyclesBeforeLongBreak} cycles."
                                    } else {
                                        "Deep Focus: single distraction-blocking block with optional Strict Mode."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textSecondary
                                )
                            }
                        }

                        item {
                                FocalCard {
                                    Text(
                                        stringResource(R.string.focus_duration),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Glass.colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                                    ) {
                                        presetMinutes.forEach { min ->
                                            val selected = uiState.selectedDurationMinutes == min &&
                                                uiState.customDurationInput == min.toString() && !customExpanded
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    customExpanded = false
                                                    viewModel.selectDuration(min)
                                                },
                                                label = { Text(stringResource(R.string.focus_minutes_short, min)) }
                                            )
                                        }
                                        FilterChip(
                                            selected = customExpanded,
                                            onClick = { customExpanded = !customExpanded },
                                            label = { Text("Custom") }
                                        )
                                    }
                                    if (customExpanded) {
                                        Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                        GlassTextField(
                                            value = uiState.customDurationInput,
                                            onValueChange = { viewModel.updateCustomDuration(it) },
                                            label = stringResource(R.string.custom_duration_min),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            isError = invalidDuration,
                                            supportingText = if (invalidDuration) stringResource(R.string.focus_duration_invalid) else null
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                                    GlassTextField(
                                        value = uiState.taskName,
                                        onValueChange = viewModel::updateTaskName,
                                        label = stringResource(R.string.focus_task_name)
                                    )

                                    if (uiState.subjects.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                                        Text(
                                            text = "Subject (optional)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Glass.colors.textSecondary
                                        )
                                        Spacer(modifier = Modifier.height(GlassSpacing.Space4))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                            item {
                                                FilterChip(
                                                    selected = uiState.selectedSubjectId == null,
                                                    onClick = { viewModel.selectSubject(null) },
                                                    label = { Text("General") }
                                                )
                                            }
                                            items(uiState.subjects.size) { index ->
                                                val subj = uiState.subjects[index]
                                                val key = subj.remoteId ?: subj.localId.toString()
                                                FilterChip(
                                                    selected = uiState.selectedSubjectId == key,
                                                    onClick = { viewModel.selectSubject(key) },
                                                    label = { Text(subj.name) }
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                                    Text(
                                        stringResource(R.string.focus_theme),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                        focusThemes.forEach { theme ->
                                            val isSelected = theme.id == uiState.selectedThemeId
                                            item {
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = { viewModel.setTheme(theme.id) },
                                                    label = { Text(theme.name) },
                                                    leadingIcon = {
                                                        Box(
                                                            Modifier.size(GlassSpacing.Space10)
                                                                .clip(GlassShapes.Pill)
                                                                .background(focusThemeColor(theme.primaryColor))
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    if (uiState.activeTab == "Deep Focus") {
                                        Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                                        HorizontalDivider(color = Glass.colors.borderSubtle)
                                        Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .toggleable(
                                                    value = uiState.isStrict,
                                                    role = Role.Switch,
                                                    onValueChange = { viewModel.setStrict(it, context) }
                                                )
                                                .padding(vertical = GlassSpacing.Space4),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f).padding(end = GlassSpacing.ItemGap)) {
                                                Text(
                                                    stringResource(R.string.focus_strict_title),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Glass.colors.textPrimary
                                                )
                                                Text(
                                                    stringResource(R.string.focus_strict_explanation),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Glass.colors.textSecondary
                                                )
                                            }
                                            Switch(checked = uiState.isStrict, onCheckedChange = null)
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = GlassSpacing.ControlTarget)
                                                .clickable { viewModel.openAppPicker(true) },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.List,
                                                contentDescription = null,
                                                tint = Glass.colors.accentMuted
                                            )
                                            Text(
                                                stringResource(R.string.apps_to_block_format, uiState.blockedApps.size),
                                                modifier = Modifier.weight(1f),
                                                color = Glass.colors.textPrimary
                                            )
                                        }
                                    }

                                    // Permission readiness card
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                    HorizontalDivider(color = Glass.colors.borderSubtle)
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                    val permStatus = uiState.permissionStatus
                                    val permText = when (permStatus.blockingCapability) {
                                        BlockingCapability.ACCESSIBILITY -> "App blocking ready (Accessibility)"
                                        BlockingCapability.USAGE_STATS_FALLBACK -> "App blocking ready (Usage Access)"
                                        BlockingCapability.NONE -> if (uiState.activeTab == "Deep Focus") {
                                            "Blocking permission needed for Deep Focus"
                                        } else {
                                            "Pomodoro ready · Tap to configure blocking or notifications"
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = GlassSpacing.ControlTarget)
                                            .clickable { viewModel.openPermissionsDialog(true, context) },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                                    ) {
                                        Icon(
                                            imageVector = if (permStatus.canBlockApps) Icons.Default.CheckCircle else Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = if (permStatus.canBlockApps) Glass.colors.accent else Glass.colors.textSecondary,
                                            modifier = Modifier.size(GlassSpacing.IconSize)
                                        )
                                        Text(
                                            text = permText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Glass.colors.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Configure",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Glass.colors.accent
                                        )
                                    }
                                }
                            }

                            item {
                                PrimaryButton(
                                    text = stringResource(R.string.focus_start),
                                    onClick = { viewModel.startSession(context) },
                                    enabled = !invalidDuration,
                                    containerColor = primaryColor,
                                    contentColor = if (primaryColor.luminance() > 0.5f) Glass.colors.textPrimary else Glass.colors.onAccent,
                                    modifier = if (Glass.colors.isDark) {
                                        Modifier.ambientGlow(primaryColor, alpha = 0.18f)
                                    } else Modifier
                                )
                            }

                            item {
                                FocusAnalyticsSection(
                                    uiState = uiState,
                                    onRetry = viewModel::loadStats
                                )
                            }
                        }
                    }
                }
            }
        }

    if (uiState.showPermissionWizard) {
        FocusPermissionsDialog(
            status = uiState.permissionStatus,
            onRefreshPermissions = { viewModel.refreshPermissions(context) },
            onDismiss = { viewModel.dismissPermissionWizard() },
            context = context
        )
    }

    if (uiState.showAppPicker) {
        AppPickerDialog(
            currentBlocked = uiState.blockedApps,
            onSave = { apps ->
                viewModel.setBlockedApps(apps)
                viewModel.openAppPicker(false)
            },
            onDismiss = { viewModel.openAppPicker(false) },
            context = context
        )
    }

    if (uiState.showContinuityPrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissContinuityPrompt() },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.focus_continuity_prompt_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                    Text(stringResource(R.string.focus_continuity_prompt_body))
                    if (!uiState.continuityConflictNotice.isNullOrBlank()) {
                        Text(
                            text = uiState.continuityConflictNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.accentAlt
                        )
                    }
                    PrimaryButton(
                        text = stringResource(R.string.focus_continuity_continue, uiState.preferredExtensionMin),
                        onClick = { viewModel.continuePlannedSessionStudying(context) }
                    )
                    OutlinedButton(
                        onClick = { viewModel.finishPlannedSession() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget)
                    ) {
                        Text(stringResource(R.string.focus_continuity_finish))
                    }
                    OutlinedButton(
                        onClick = { viewModel.takeBreakAfterPlannedFocus(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget)
                    ) {
                        Text(stringResource(R.string.focus_continuity_break))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = {
                    viewModel.dismissContinuityPrompt()
                    onNavigateToPlanner()
                }) {
                    Text(stringResource(R.string.focus_continuity_reschedule))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusAnalyticsSection(
    uiState: FocusUiState,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        Text(
            stringResource(R.string.focus_stats_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Glass.colors.textPrimary
        )
        val stats = uiState.focusStats
        when {
            uiState.statsLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(GlassSpacing.IconSize),
                        strokeWidth = GlassSpacing.Space2
                    )
                    Text(stringResource(R.string.focus_stats_loading), color = Glass.colors.textSecondary)
                }
            }
            stats != null -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem(stringResource(R.string.focus_stat_minutes), stringResource(R.string.progress_minutes_format, stats.totalMinutes))
                    StatItem(stringResource(R.string.focus_stat_completion), stringResource(R.string.focus_percent_format, stats.completionRate))
                    StatItem(stringResource(R.string.focus_stat_sessions), stats.totalSessions.toString())
                    StatItem("Distractions", stats.totalDistractions.toString())
                }
                if (stats.topDistractingApps.isNotEmpty()) {
                    HorizontalDivider(color = Glass.colors.borderSubtle)
                    Text("Top blocked apps", style = MaterialTheme.typography.labelMedium, color = Glass.colors.textSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                    ) {
                        stats.topDistractingApps.take(4).forEach { app ->
                            val label = app.label?.takeIf { it.isNotBlank() } ?: app._id ?: "App"
                            Surface(color = Glass.colors.surfaceRaised, shape = GlassShapes.Pill) {
                                Text(
                                    text = "$label · ${app.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Glass.colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
            uiState.statsError != null -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    Text(
                        stringResource(R.string.focus_stats_error),
                        modifier = Modifier.weight(1f),
                        color = Glass.colors.textSecondary
                    )
                    TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                }
            }
            else -> Text(stringResource(R.string.no_focus_stats), color = Glass.colors.textSecondary)
        }
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun FocusRunningScreen(
    uiState: FocusUiState,
    subjectName: String?,
    primaryColor: Color,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onSkipPhase: () -> Unit,
    onMinimize: () -> Unit = {},
    onEnd: () -> Unit,
    onConfirmStrictEnd: () -> Unit,
    onDismissCooldown: () -> Unit
) {
    val minutes = uiState.timeLeftSec.coerceAtLeast(0) / 60
    val seconds = uiState.timeLeftSec.coerceAtLeast(0) % 60
    val timeStr = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    val rawProgress = if (uiState.totalPlannedSec > 0) {
        (uiState.timeLeftSec.toFloat() / uiState.totalPlannedSec.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 300),
        label = "focus_progress"
    )
    val trackColor = Glass.colors.borderFocal.copy(alpha = if (Glass.colors.isDark) 0.45f else 0.75f)
    val innerGlowColor = primaryColor.copy(alpha = if (Glass.colors.isDark) 0.08f else 0.06f)

    val phaseText = when {
        uiState.activeTab == "Deep Focus" -> if (uiState.isStrict) "Deep Focus · Strict Mode" else "Deep Focus"
        uiState.pomodoroPhase == PomodoroPhase.SHORT_BREAK -> "Short Break"
        uiState.pomodoroPhase == PomodoroPhase.LONG_BREAK -> "Long Break"
        else -> "Focus · Cycle ${uiState.pomodoroCycle + 1}/${uiState.totalFocusCycles}"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(GlassSpacing.SectionGap),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = Glass.colors.surfaceRaised,
                shape = GlassShapes.Pill,
                border = BorderStroke(GlassSpacing.Space1, Glass.colors.borderFocal)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space4),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    if (uiState.isStrict && uiState.activeTab == "Deep Focus") {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = "Strict mode locked",
                            tint = primaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = phaseText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = Glass.colors.textPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(GlassSpacing.Space220)
            ) {
                Canvas(
                    modifier = Modifier.fillMaxSize().drawWithCache {
                        val strokeWidth = GlassSpacing.ItemGap.toPx()
                        val arcSize = androidx.compose.ui.geometry.Size(
                            size.width - strokeWidth,
                            size.height - strokeWidth
                        )
                        val arcTopLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                        onDrawBehind {
                            drawCircle(
                                color = innerGlowColor,
                                radius = (size.minDimension - strokeWidth * 2f) / 2f
                            )
                            drawArc(
                                color = trackColor,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }
                ) {}
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = Glass.colors.textPrimary,
                        modifier = Modifier.testTag("focus_running_timer")
                    )
                    Spacer(modifier = Modifier.height(GlassSpacing.Space4))
                    Text(
                        text = stringResource(if (uiState.isPaused) R.string.focus_paused else R.string.focus_remaining),
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(GlassSpacing.Space32))
            Text(
                uiState.taskName.ifBlank { stringResource(R.string.focus_session_default_name) },
                style = MaterialTheme.typography.titleMedium,
                color = Glass.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subjectName.isNullOrBlank()) {
                Text(
                    text = subjectName,
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryColor
                )
            }
            Spacer(modifier = Modifier.height(GlassSpacing.Space8))
            Surface(
                color = Glass.colors.surfaceQuiet,
                shape = GlassShapes.Pill,
                border = BorderStroke(GlassSpacing.Space1, Glass.colors.borderSubtle)
            ) {
                Text(
                    stringResource(R.string.focus_distractions_count, uiState.distractionCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = Glass.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space4)
                )
            }

            Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))

            Row(
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.activeTab != "Deep Focus" || !uiState.isStrict) {
                    Button(
                        onClick = { if (uiState.isPaused) onResume() else onPause() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Glass.colors.surfaceRaised,
                            contentColor = Glass.colors.textPrimary
                        ),
                        modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget)
                    ) {
                        Text(stringResource(if (uiState.isPaused) R.string.focus_resume else R.string.focus_pause))
                    }
                }

                if (uiState.activeTab == "Pomodoro" && uiState.pomodoroPhase.isBreak) {
                    OutlinedButton(
                        onClick = onSkipPhase,
                        modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget)
                    ) {
                        Text("Skip Break")
                    }
                }

                OutlinedButton(
                    onClick = onEnd,
                    border = BorderStroke(GlassSpacing.Space1, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget)
                ) {
                    Text(stringResource(R.string.end_session))
                }
            }

            if (uiState.activeTab != "Deep Focus" || !uiState.isStrict) {
                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))
                TextButton(onClick = onMinimize) {
                    Text("Minimize timer", color = Glass.colors.textSecondary)
                }
            }
        }

        if (uiState.requiresCooldown) {
            var confirmText by remember { mutableStateOf("") }
            val confirmationPhrase = stringResource(R.string.type_i_am_focused)
            AlertDialog(
                onDismissRequest = onDismissCooldown,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                title = { Text(stringResource(R.string.end_strict_session_title)) },
                text = {
                    Column {
                        Text(stringResource(R.string.end_strict_session_message))
                        Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                        OutlinedTextField(
                            value = confirmText,
                            onValueChange = { confirmText = it },
                            label = { Text(stringResource(R.string.type_i_am_focused)) },
                            shape = GlassShapes.Button
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (confirmText.trim().equals(confirmationPhrase, ignoreCase = true)) {
                                onConfirmStrictEnd()
                            }
                        },
                        enabled = confirmText.trim().equals(confirmationPhrase, ignoreCase = true)
                    ) {
                        Text(stringResource(R.string.confirm_end))
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissCooldown) {
                        Text(stringResource(R.string.continue_focusing))
                    }
                }
            )
        }
    }
}

@Composable
fun FocusResultScreen(
    result: FocusSessionResponse?,
    statusNotice: String? = null,
    primaryColor: Color,
    backgroundColor: Color,
    onLogMood: () -> Unit,
    onDone: () -> Unit
) {
    val completed = result?.completed == true
    val plannedMin = result?.plannedMin ?: 0
    val actualMin = result?.actualMin ?: 0
    val xpEarned = result?.xpEarned ?: if (completed) {
        val mult = if (result?.mode == "strict") 3 else 2
        actualMin * mult
    } else 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(GlassSpacing.SectionGap),
        contentAlignment = Alignment.Center
    ) {
        FocalCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (completed) primaryColor else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(GlassSpacing.Space64)
                )
                Text(
                    text = stringResource(
                        if (completed) R.string.focus_result_completed else R.string.focus_result_ended
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = Glass.colors.textPrimary
                )
                Text(
                    text = "Planned: $plannedMin min · Actual: $actualMin min",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Glass.colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.focus_distractions_count, result?.distractionCount ?: 0),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Glass.colors.textSecondary
                )
                if (completed) {
                    Text(
                        text = stringResource(R.string.focus_result_xp, xpEarned),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = primaryColor
                    )
                } else {
                    Text(
                        text = "Session ended early — no completion XP awarded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary
                    )
                }

                if (!statusNotice.isNullOrBlank()) {
                    Text(
                        text = statusNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal)
                ) {
                    OutlinedButton(
                        onClick = onLogMood,
                        modifier = Modifier.weight(1f).heightIn(min = GlassSpacing.ControlTarget)
                    ) {
                        Text(stringResource(R.string.log_mood))
                    }
                    Button(
                        onClick = onDone,
                        modifier = Modifier.weight(1f).heightIn(min = GlassSpacing.ControlTarget),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryColor,
                            contentColor = if (primaryColor.luminance() > 0.5f) Glass.colors.textPrimary else Glass.colors.onAccent
                        )
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }
            }
        }
    }
}
