package com.example.clamhustel.feature.study.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.EmptyState
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.LocalDockVisible
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.SecondaryButton
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.dockOverlayBottomClearance
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlanScreen(
    onNavigateToAvailability: () -> Unit,
    snackbarHostState: SnackbarHostState,
    requestedSessionAction: Triple<String, String, Int>? = null,
    onStartFocusForSession: (StudySessionEntity, String?) -> Unit = { _, _ -> },
    viewModel: PlanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sessionMenuId by remember { mutableStateOf<Long?>(null) }
    var permissionHintDismissed by remember { mutableStateOf(false) }

    val today = LocalDate.now()
    val firstDayOfWeek = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val days = remember(firstDayOfWeek) { (0..6).map { firstDayOfWeek.plusDays(it.toLong()) } }
    val sessionDeletedMessage = stringResource(R.string.study_session_deleted)

    val notifGranted = remember { PermissionHelper.isNotificationGranted(context) }
    val exactAlarmGranted = remember { PermissionHelper.isExactAlarmGranted(context) }

    LaunchedEffect(requestedSessionAction?.third) {
        val actionData = requestedSessionAction ?: return@LaunchedEffect
        viewModel.openSessionFromNotification(
            sessionKey = actionData.first,
            action = actionData.second,
            onLaunchFocus = onStartFocusForSession
        )
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissStatusMessage()
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = viewModel::openAddSheet,
                modifier = Modifier.padding(
                    bottom = if (LocalDockVisible.current) {
                        dockOverlayBottomClearance() - GlassSpacing.Space18
                    } else {
                        GlassSpacing.Space0
                    }
                ),
                containerColor = Glass.colors.accent,
                contentColor = Glass.colors.onAccent
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.study_add_session))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = GlassSpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space10)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space8),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                days.forEach { date ->
                    val selected = date == uiState.selectedDate
                    val textColor = if (selected) Glass.colors.accentAlt else Glass.colors.textSecondary
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(GlassShapes.Button)
                            .background(if (selected) Glass.colors.surfaceFocal else Glass.colors.surfaceRaised)
                            .border(
                                GlassSpacing.Space1,
                                if (selected) Glass.colors.accent else Glass.colors.borderSubtle,
                                GlassShapes.Button
                            )
                            .selectable(selected = selected, role = Role.Tab) { viewModel.setSelectedDate(date) }
                            .padding(vertical = GlassSpacing.ItemGap),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())),
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = date.dayOfMonth.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = textColor
                        )
                    }
                }
            }

            if ((!notifGranted || !exactAlarmGranted) && !permissionHintDismissed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                        .padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.Space8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = null,
                        tint = Glass.colors.accentAlt,
                        modifier = Modifier.size(GlassSpacing.IconSize)
                    )
                    Text(
                        text = stringResource(R.string.study_notif_permission_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        if (!notifGranted) {
                            PermissionHelper.launchNotificationSettings(context)
                        } else {
                            PermissionHelper.launchExactAlarmSettings(context)
                        }
                    }) {
                        Text("Enable")
                    }
                    TextButton(onClick = { permissionHintDismissed = true }) {
                        Text("Hide")
                    }
                }
            }

            // Compact Today Accountability Strip
            AccountabilitySummaryStrip(metrics = uiState.todayAccountability)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
                    style = MaterialTheme.typography.titleMedium,
                    color = Glass.colors.textPrimary
                )
                OutlinedButton(
                    onClick = onNavigateToAvailability,
                    shape = GlassShapes.Button,
                    border = BorderStroke(GlassSpacing.Space1, Glass.colors.borderFocal)
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(GlassSpacing.IconSize)
                    )
                    Spacer(Modifier.width(GlassSpacing.Space4))
                    Text(stringResource(R.string.study_plan_with_ai))
                }
            }

            if (uiState.sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = dockOverlayBottomClearance(hasFab = true)),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = stringResource(R.string.study_empty_day),
                        message = stringResource(R.string.home_plan_day_message),
                        primaryActionLabel = stringResource(R.string.study_plan_with_ai),
                        onPrimaryAction = onNavigateToAvailability,
                        secondaryActionLabel = stringResource(R.string.study_add_session),
                        onSecondaryAction = viewModel::openAddSheet
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = dockContentPadding(hasFab = true, includeTopBar = false),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    items(uiState.sessions, key = { it.localId }) { session ->
                        val subject = uiState.subjects.find {
                            it.remoteId == session.subjectId || it.localId.toString() == session.subjectId
                        }
                        val subjectName = subject?.name ?: stringResource(R.string.study_no_subject)
                        StudyAccountabilitySessionCard(
                            session = session,
                            subjectName = subjectName,
                            menuExpanded = sessionMenuId == session.localId,
                            onOpenMenu = { sessionMenuId = session.localId },
                            onDismissMenu = { sessionMenuId = null },
                            onStart = { viewModel.startSession(session) },
                            onStartFocus = { onStartFocusForSession(session, subjectName) },
                            onComplete = { viewModel.completeSession(session) },
                            onMiss = {
                                sessionMenuId = null
                                viewModel.missSession(session)
                            },
                            onReschedule = {
                                sessionMenuId = null
                                viewModel.openRescheduleSheet(session)
                            },
                            onDelete = {
                                sessionMenuId = null
                                viewModel.deleteSession(session)
                                scope.launch { snackbarHostState.showSnackbar(sessionDeletedMessage) }
                            }
                        )
                    }
                }
            }
        }

        if (uiState.isAddSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeAddSheet,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(GlassSpacing.SectionGap),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal)
                ) {
                    Text(stringResource(R.string.study_add_session_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.study_subject_label), style = MaterialTheme.typography.bodyMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                        items(uiState.subjects, key = { it.localId }) { subject ->
                            val subjectId = subject.remoteId ?: subject.localId.toString()
                            FilterChip(
                                selected = uiState.subjectId == subjectId,
                                onClick = { viewModel.onSubjectChange(subjectId) },
                                label = { Text(subject.name) }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.study_start_time, uiState.startMin / 60, uiState.startMin % 60),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = uiState.startMin.toFloat(),
                        onValueChange = { viewModel.onStartMinChange(it.toInt()) },
                        valueRange = 0f..1400f,
                        steps = 28
                    )
                    Text(stringResource(R.string.study_duration, uiState.durationMin), style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = uiState.durationMin.toFloat(),
                        onValueChange = { viewModel.onDurationChange(it.toInt()) },
                        valueRange = 15f..180f,
                        steps = 10
                    )
                    GlassTextField(
                        value = uiState.goal,
                        onValueChange = viewModel::onGoalChange,
                        label = stringResource(R.string.goal_topic_optional)
                    )
                    uiState.overlapError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    PrimaryButton(
                        text = stringResource(R.string.save_session),
                        onClick = viewModel::saveManualSession,
                        enabled = uiState.subjectId.isNotBlank()
                    )
                    Spacer(Modifier.height(GlassSpacing.ScreenHorizontal))
                }
            }
        }

        if (uiState.rescheduleSession != null) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeRescheduleSheet,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                val dateOptions = remember(today) { (0..6).map { today.plusDays(it.toLong()) } }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(GlassSpacing.SectionGap),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    Text("Reschedule Study Session", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                        items(dateOptions, key = { it.toString() }) { option ->
                            FilterChip(
                                selected = uiState.rescheduleDate == option,
                                onClick = { viewModel.onRescheduleDateChange(option) },
                                label = {
                                    Text(option.format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())))
                                }
                            )
                        }
                    }
                    Text(
                        stringResource(
                            R.string.study_start_time,
                            uiState.rescheduleStartMin / 60,
                            uiState.rescheduleStartMin % 60
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = uiState.rescheduleStartMin.toFloat(),
                        onValueChange = { viewModel.onRescheduleStartMinChange(it.toInt()) },
                        valueRange = 0f..1400f,
                        steps = 28
                    )
                    Text(
                        stringResource(R.string.study_duration, uiState.rescheduleDurationMin),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = uiState.rescheduleDurationMin.toFloat(),
                        onValueChange = { viewModel.onRescheduleDurationChange(it.toInt()) },
                        valueRange = 15f..240f,
                        steps = 14
                    )
                    uiState.rescheduleError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                    ) {
                        SecondaryButton(
                            text = stringResource(R.string.cancel),
                            onClick = viewModel::closeRescheduleSheet,
                            modifier = Modifier.weight(0.4f)
                        )
                        PrimaryButton(
                            text = "Save Schedule",
                            onClick = viewModel::confirmReschedule,
                            modifier = Modifier.weight(0.6f)
                        )
                    }
                    Spacer(Modifier.height(GlassSpacing.ScreenHorizontal))
                }
            }
        }
    }
}

@Composable
private fun AccountabilitySummaryStrip(metrics: TodayAccountabilityMetrics) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("planner_accountability_strip"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Today's Accountability",
                    style = MaterialTheme.typography.labelLarge,
                    color = Glass.colors.textPrimary
                )
                val nextText = metrics.nextSessionCountdownMinutes?.let { mins ->
                    if (mins == 0) "Next session starting now" else "Next session in ${mins}m"
                } ?: if (metrics.remainingPlannedMinutes > 0) {
                    "${metrics.remainingPlannedMinutes}m planned remaining"
                } else {
                    "All scheduled sessions settled"
                }
                Text(
                    text = nextText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Glass.colors.textSecondary
                )
            }
            StatusCountPill("+${metrics.xpEarnedToday} XP today", Glass.colors.accentAlt)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            StatusCountPill("${metrics.upcomingCount} Upcoming", Glass.colors.accent, Modifier.weight(1f))
            StatusCountPill("${metrics.inProgressCount + metrics.attentionCount} Active", Glass.colors.accentAlt, Modifier.weight(1f))
            StatusCountPill("${metrics.completedCount} Done", Glass.colors.textPrimary, Modifier.weight(1f))
            StatusCountPill("${metrics.missedCount} Missed", Glass.colors.textSecondary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatusCountPill(label: String, tint: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(GlassShapes.Pill)
            .background(Glass.colors.surfaceRaised)
            .padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space4),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyAccountabilitySessionCard(
    session: StudySessionEntity,
    subjectName: String,
    menuExpanded: Boolean,
    onOpenMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onStart: () -> Unit,
    onStartFocus: () -> Unit,
    onComplete: () -> Unit,
    onMiss: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: () -> Unit
) {
    val nowMs = System.currentTimeMillis()
    val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
    val isCompleted = session.done || session.status == StudySessionStatus.COMPLETED
    val isMissed = session.status == StudySessionStatus.MISSED
    val isInProgress = session.status == StudySessionStatus.IN_PROGRESS
    val requiresAttention = !isCompleted && !isMissed && (session.requiresAttention || nowMs >= endMs)

    val statusText = when {
        isCompleted -> "Status: Completed"
        isMissed -> "Status: Missed"
        requiresAttention -> "Status: Needs Confirmation"
        isInProgress -> "Status: In Progress"
        else -> "Status: Upcoming"
    }
    val statusColor = when {
        isCompleted -> Glass.colors.accentAlt
        isMissed -> Glass.colors.textSecondary
        requiresAttention -> Glass.colors.accent
        isInProgress -> Glass.colors.accent
        else -> Glass.colors.textSecondary
    }

    val livePotentialXp = when {
        isCompleted -> session.xpEarned
        isMissed -> 0
        isInProgress -> StudyRepository.computePotentialXp(session.durationMin, session.lateStartMinutes)
        else -> {
            val prospectiveLate = ((nowMs - startMs) / 60_000L).toInt().coerceAtLeast(0)
            StudyRepository.computePotentialXp(session.durationMin, prospectiveLate)
        }
    }

    val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    val zone = remember(session.timezone) {
        runCatching { ZoneId.of(session.timezone) }.getOrDefault(ZoneId.systemDefault())
    }
    val rangeLabel = remember(session.startMin, session.durationMin) {
        val startClock = LocalTime.of((session.startMin / 60).coerceIn(0, 23), (session.startMin % 60).coerceIn(0, 59))
        val endTotal = (session.startMin + session.durationMin).coerceAtMost(1439)
        val endClock = LocalTime.of(endTotal / 60, endTotal % 60)
        "${startClock.format(timeFormatter)} – ${endClock.format(timeFormatter)}"
    }

    FocalCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_session_card_${session.localId}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space2)) {
                    Text(
                        text = subjectName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Glass.colors.textPrimary
                    )
                    val subtitle = session.title?.takeIf { it.isNotBlank() && it != subjectName }
                        ?: session.goal?.takeIf { it.isNotBlank() }
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textSecondary
                        )
                    }
                }
                Box {
                    IconButton(onClick = onOpenMenu) {
                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.study_session_actions))
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
                        if (!isCompleted) {
                            DropdownMenuItem(
                                text = { Text("Reschedule") },
                                leadingIcon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                                onClick = onReschedule
                            )
                        }
                        if (!isCompleted && !isMissed) {
                            DropdownMenuItem(
                                text = { Text("Mark Incomplete / Missed") },
                                onClick = onMiss
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                            onClick = onDelete
                        )
                    }
                }
            }

            when {
                isCompleted -> {
                    val completedTime = session.completedAt?.let {
                        Instant.ofEpochMilli(it).atZone(zone).toLocalTime().format(timeFormatter)
                    } ?: rangeLabel
                    Text("Completed at $completedTime", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textSecondary)
                    Text("+${session.xpEarned} XP earned", style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                }
                isMissed -> {
                    Text(rangeLabel, style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
                    Text("Session missed · 0 XP earned", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textSecondary)
                }
                isInProgress -> {
                    val startedTime = session.actualStartedAt?.let {
                        Instant.ofEpochMilli(it).atZone(zone).toLocalTime().format(timeFormatter)
                    } ?: rangeLabel
                    Text("Started at $startedTime", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textPrimary)
                    if (session.lateStartMinutes > 0) {
                        Text("${session.lateStartMinutes} minutes late", style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
                    }
                    Text("Potential reward: $livePotentialXp XP", style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                }
                else -> {
                    Text("$rangeLabel · ${session.durationMin} minutes", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textPrimary)
                    Text("Reward: $livePotentialXp XP", style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(statusText, style = MaterialTheme.typography.labelMedium, color = statusColor)
            }

            if (!isCompleted) {
                HorizontalDivider(color = Glass.colors.borderSubtle)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    if (isMissed) {
                        OutlinedButton(onClick = onReschedule, shape = GlassShapes.Button) {
                            Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(GlassSpacing.Space4))
                            Text("Reschedule")
                        }
                    } else {
                        if (!isInProgress && !requiresAttention) {
                            OutlinedButton(onClick = onStart, shape = GlassShapes.Button) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(GlassSpacing.Space4))
                                Text("Start")
                            }
                        }
                        if (!requiresAttention) {
                            OutlinedButton(onClick = onStartFocus, shape = GlassShapes.Button) {
                                Text("Start Focus")
                            }
                        }
                        PrimaryButton(
                            text = if (requiresAttention) "Confirm Complete (+$livePotentialXp XP)" else "Complete",
                            onClick = onComplete
                        )
                        if (requiresAttention) {
                            OutlinedButton(onClick = onMiss, shape = GlassShapes.Button) {
                                Text("Missed")
                            }
                            OutlinedButton(onClick = onReschedule, shape = GlassShapes.Button) {
                                Text("Reschedule")
                            }
                        }
                    }
                }
            }
        }
    }
}
