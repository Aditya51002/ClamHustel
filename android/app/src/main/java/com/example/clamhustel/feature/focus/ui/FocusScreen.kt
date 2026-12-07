package com.example.clamhustel.feature.focus.ui

import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.text.KeyboardOptions
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ambientGlow
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.domain.loadFocusThemes
import com.example.clamhustel.R
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel = hiltViewModel(),
    onNestedRouteChanged: (String?) -> Unit = {},
    onNavigateToMood: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val themes = remember { loadFocusThemes(context) }
    val currentTheme = themes.find { it.id == uiState.selectedThemeId } ?: themes.first()

    val primaryColor = focusThemeColor(currentTheme.primaryColor)
    val backgroundColor = focusThemeColor(currentTheme.backgroundColor)
    val focusRoute = when {
        uiState.showResultScreen -> "focus_result"
        uiState.isRunning && !uiState.isMinimized -> "focus_running"
        else -> "focus_setup"
    }

    LaunchedEffect(focusRoute) {
        onNestedRouteChanged(focusRoute.takeUnless { it == "focus_setup" })
    }
    BackHandler(enabled = focusRoute == "focus_running" || focusRoute == "focus_result") {
        when {
            focusRoute == "focus_result" -> viewModel.dismissResultScreen()
            uiState.activeTab == "Deep Focus" && uiState.isStrict ->
                viewModel.requestEndSession(context)
            else -> viewModel.minimizePausedSession(context)
        }
    }

    val isImmersiveFocus = uiState.showResultScreen || (uiState.isRunning && !uiState.isMinimized)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isImmersiveFocus) backgroundColor else Color.Transparent)
    ) {
        when {
            uiState.showResultScreen -> {
                FocusResultScreen(
                    result = uiState.lastSessionResult,
                    primaryColor = primaryColor,
                    backgroundColor = backgroundColor,
                    onLogMood = {
                        viewModel.dismissResultScreen()
                        onNavigateToMood()
                    },
                    onDone = {
                        viewModel.dismissResultScreen()
                    }
                )
            }
            uiState.isRunning && !uiState.isMinimized -> {
                FocusRunningScreen(
                    uiState = uiState,
                    primaryColor = primaryColor,
                    onPause = { viewModel.pauseSession(context) },
                    onResume = { viewModel.resumeSession(context) },
                    onMinimize = { viewModel.minimizePausedSession(context) },
                    onEnd = { viewModel.requestEndSession(context) },
                    onConfirmStrictEnd = { viewModel.confirmStrictEnd(context) },
                    onDismissCooldown = { viewModel.dismissCooldown() }
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.Space8)
                ) {
                    if (uiState.isRunning && uiState.isMinimized) {
                        FocalCard(modifier = Modifier.padding(top = GlassSpacing.SectionGap)) {
                            Text(
                                stringResource(R.string.focus_session_paused),
                                style = MaterialTheme.typography.titleMedium,
                                color = Glass.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(GlassSpacing.Space8))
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
                    } else {
                    val presetMinutes = listOf(15, 25, 45, 60)
                    val isPresetSelected = presetMinutes.any {
                        uiState.selectedDurationMinutes == it && uiState.customDurationInput == it.toString()
                    }
                    var customExpanded by remember(isPresetSelected) { mutableStateOf(!isPresetSelected) }
                    val customMinutes = uiState.customDurationInput.toIntOrNull()
                    val invalidDuration = customMinutes == null || customMinutes <= 0 ||
                        customMinutes > Int.MAX_VALUE / 60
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

                    Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = dockContentPadding(),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                    ) {
                        item {
                            FocalCard {
                                    Text(stringResource(R.string.focus_duration), style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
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

                                    Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                                    Text(stringResource(R.string.focus_theme), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                        themes.forEach { theme ->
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
                                        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                                        HorizontalDivider(color = Glass.colors.borderSubtle)
                                        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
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
                                            Switch(
                                                checked = uiState.isStrict,
                                                onCheckedChange = null,
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = if (primaryColor.luminance() > 0.5f) {
                                                        Glass.colors.textPrimary
                                                    } else {
                                                        Glass.colors.onAccent
                                                    },
                                                    checkedTrackColor = primaryColor,
                                                    uncheckedThumbColor = Glass.colors.textSecondary,
                                                    uncheckedTrackColor = Glass.colors.surfaceQuiet
                                                )
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth()
                                                .heightIn(min = GlassSpacing.ControlTarget)
                                                .clickable { viewModel.openAppPicker(true) },
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = Glass.colors.accentMuted)
                                            Text(
                                                stringResource(R.string.apps_to_block_format, uiState.blockedApps.size),
                                                modifier = Modifier.weight(1f),
                                                color = Glass.colors.textPrimary
                                            )
                                        }
                                    }
                            }
                        }

                        item {
                            PrimaryButton(
                                text = stringResource(
                                    if (uiState.isRunning && uiState.isMinimized) {
                                        R.string.focus_resume_minimized
                                    } else {
                                        R.string.focus_start
                                    }
                                ),
                                onClick = {
                                    if (uiState.isRunning && uiState.isMinimized) {
                                        viewModel.resumeSession(context)
                                    } else {
                                        viewModel.startSession(context)
                                    }
                                },
                                enabled = !invalidDuration,
                                containerColor = primaryColor,
                                contentColor = if (primaryColor.luminance() > 0.5f) {
                                    Glass.colors.textPrimary
                                } else {
                                    Glass.colors.onAccent
                                },
                                modifier = if (Glass.colors.isDark) {
                                    Modifier.ambientGlow(primaryColor, alpha = 0.18f)
                                } else Modifier
                            )
                        }

                        item {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                    HorizontalDivider(color = Glass.colors.borderSubtle)
                                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                                    Text(stringResource(R.string.focus_stats_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                                    val stats = uiState.focusStats
                                    if (uiState.statsLoading) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(GlassSpacing.IconSize),
                                                strokeWidth = GlassSpacing.Space2
                                            )
                                            Text(
                                                stringResource(R.string.focus_stats_loading),
                                                color = Glass.colors.textSecondary
                                            )
                                        }
                                    } else if (stats != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            StatItem(stringResource(R.string.focus_stat_minutes), stringResource(R.string.progress_minutes_format, stats.totalMinutes))
                                            StatItem(stringResource(R.string.focus_stat_completion), stringResource(R.string.focus_percent_format, stats.completionRate))
                                            StatItem(stringResource(R.string.focus_stat_sessions), stats.totalSessions.toString())
                                        }
                                    } else if (uiState.statsError != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                                        ) {
                                            Text(
                                                stringResource(R.string.focus_stats_error),
                                                modifier = Modifier.weight(1f),
                                                color = Glass.colors.textSecondary
                                            )
                                            TextButton(onClick = viewModel::loadStats) {
                                                Text(stringResource(R.string.retry))
                                            }
                                        }
                                    } else {
                                        Text(stringResource(R.string.no_focus_stats), color = Glass.colors.textSecondary)
                                    }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    if (uiState.showPermissionWizard) {
        PermissionWizardDialog(
            step = uiState.permissionStep,
            onNext = { viewModel.nextPermissionStep() },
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
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PermissionWizardDialog(
    step: Int,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    context: android.content.Context
) {
    val titles = listOf(
        stringResource(R.string.permission_accessibility_title),
        stringResource(R.string.permission_usage_title),
        stringResource(R.string.permission_notification_title),
        stringResource(R.string.permission_battery_title)
    )
    val descriptions = listOf(
        stringResource(R.string.permission_accessibility_desc),
        stringResource(R.string.permission_usage_desc),
        stringResource(R.string.permission_notification_desc),
        stringResource(R.string.permission_battery_desc)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(titles[step]) },
        text = {
            Column {
                Text(descriptions[step])
                Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                val granted = when (step) {
                    0 -> PermissionHelper.isAccessibilityEnabled(context)
                    1 -> PermissionHelper.isUsageAccessGranted(context)
                    2 -> PermissionHelper.isNotificationGranted(context)
                    else -> PermissionHelper.isBatteryOptimizationIgnored(context)
                }
                Text(
                    stringResource(if (granted) R.string.permission_status_granted else R.string.permission_status_not_granted),
                    fontWeight = FontWeight.Bold,
                    color = if (granted) Glass.colors.accent else MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                when (step) {
                    0 -> context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    1 -> context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    2 -> {}
                    3 -> {}
                }
                onNext()
            }) {
                Text(stringResource(R.string.open_setting_next))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.skip_close))
            }
        }
    )
}

@Composable
fun AppPickerDialog(
    currentBlocked: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    context: android.content.Context
) {
    val pm = context.packageManager
    val installedApps = remember {
        pm.getInstalledApplications(0).filter { (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
    }
    var selected by remember { mutableStateOf(currentBlocked) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = installedApps.filter {
        it.loadLabel(pm).toString().contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(stringResource(R.string.select_apps_to_block)) },
        text = {
            Column(modifier = Modifier.height(GlassSpacing.Space400)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(stringResource(R.string.search_apps)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filteredApps) { app ->
                        val pkg = app.packageName
                        val label = app.loadLabel(pm).toString()
                        val isChecked = selected.contains(pkg)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (isChecked) selected - pkg else selected + pkg
                                }
                                .padding(vertical = GlassSpacing.Space8),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + pkg else selected - pkg
                                }
                            )
                            Spacer(modifier = Modifier.width(GlassSpacing.Space8))
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selected) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
fun FocusRunningScreen(
    uiState: FocusUiState,
    primaryColor: Color,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onMinimize: () -> Unit = {},
    onEnd: () -> Unit,
    onConfirmStrictEnd: () -> Unit,
    onDismissCooldown: () -> Unit
) {
    val minutes = uiState.timeLeftSec / 60
    val seconds = uiState.timeLeftSec % 60
    val timeStr = String.format("%02d:%02d", minutes, seconds)
    val progress = if (uiState.totalPlannedSec > 0) {
        (uiState.timeLeftSec.toFloat() / uiState.totalPlannedSec.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val trackColor = Glass.colors.borderSubtle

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
            Text(
                text = stringResource(
                    if (uiState.activeTab == "Deep Focus") R.string.focus_mode_deep else R.string.focus_mode_pomodoro
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Glass.colors.textPrimary
            )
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
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = Glass.colors.textPrimary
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
                color = Glass.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(GlassSpacing.Space8))
            Text(
                stringResource(R.string.focus_distractions_count, uiState.distractionCount),
                style = MaterialTheme.typography.bodyMedium,
                color = Glass.colors.textSecondary
            )

            Spacer(modifier = Modifier.height(GlassSpacing.ControlTarget))

            Row(
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal),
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

                Button(
                    onClick = onEnd,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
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
    primaryColor: Color,
    backgroundColor: Color,
    onLogMood: () -> Unit,
    onDone: () -> Unit
) {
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
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(GlassSpacing.Space64)
                )
                Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                Text(
                    text = stringResource(
                        if (result?.completed == true) R.string.focus_result_completed else R.string.focus_result_ended
                    ),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = Glass.colors.textPrimary
                )
                Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                Text(
                    stringResource(R.string.focus_result_minutes, result?.actualMin ?: 0),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Glass.colors.textPrimary
                )
                Text(
                    stringResource(R.string.focus_distractions_count, result?.distractionCount ?: 0),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Glass.colors.textPrimary
                )
                Text(
                    stringResource(R.string.focus_result_xp, (result?.actualMin ?: 0) * 2),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = primaryColor
                )

                Spacer(modifier = Modifier.height(GlassSpacing.Space32))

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
