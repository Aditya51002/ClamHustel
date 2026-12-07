package com.example.clamhustel.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.pressable
import com.example.clamhustel.core.network.StudySessionDto
import com.example.clamhustel.core.network.TaskDto
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface HomePrimaryFocus {
    data class ActiveSession(val session: StudySessionDto) : HomePrimaryFocus
    data class UpcomingSession(val session: StudySessionDto) : HomePrimaryFocus
    data class PendingTask(val task: TaskDto) : HomePrimaryFocus
    data object EmptyDay : HomePrimaryFocus
}

fun resolveHomePrimaryFocus(
    schedules: List<StudySessionDto>,
    tasks: List<TaskDto>,
    nowMinutes: Int
): HomePrimaryFocus {
    val openSessions = schedules.filter { it.done != true && it.completed != true }
    val activeSession = openSessions
        .filter { session ->
            val start = session.startMin ?: return@filter false
            val end = start + session.durationMin
            start <= nowMinutes && end > nowMinutes
        }
        .minByOrNull { it.startMin ?: Int.MAX_VALUE }
    if (activeSession != null) return HomePrimaryFocus.ActiveSession(activeSession)

    val upcomingSession = openSessions
        .filter { it.startMin == null || it.startMin > nowMinutes }
        .minByOrNull { it.startMin ?: Int.MAX_VALUE }
    if (upcomingSession != null) return HomePrimaryFocus.UpcomingSession(upcomingSession)

    val pendingTask = tasks
        .filter { it.status != "done" }
        .minWithOrNull(compareBy<TaskDto> { it.dueAt == null }.thenBy { it.dueAt })
    if (pendingTask != null) return HomePrimaryFocus.PendingTask(pendingTask)

    return HomePrimaryFocus.EmptyDay
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    onNavigateToProgress: () -> Unit = {},
    onNavigateToChallenges: () -> Unit = {},
    onStartFocus: () -> Unit = {},
    onPlanWithAi: () -> Unit = {},
    onNavigateToStudy: () -> Unit = {},
    onNavigateToMood: () -> Unit = {},
    onNavigateToInsights: () -> Unit = {},
    onNavigateToAssistant: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val overviewState by viewModel.overviewState.collectAsState()
    val dailyGoalState by viewModel.dailyGoalState.collectAsState()
    val scheduleTasksState by viewModel.scheduleTasksState.collectAsState()
    val wellnessState by viewModel.wellnessState.collectAsState()
    val insightsState by viewModel.insightsState.collectAsState()
    val userState by viewModel.userState.collectAsState()
    val celebratedLevel by viewModel.celebratedLevel.collectAsState()
    val userName = (userState as? SectionState.Success)?.data?.name
        ?: stringResource(R.string.home_default_name)
    val today = LocalDate.now()
    val nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute }

    if (celebratedLevel != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCelebration() },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.level_up_title)) },
            text = { Text(stringResource(R.string.level_up_message, celebratedLevel ?: 1)) },
            confirmButton = {
                Button(onClick = { viewModel.dismissCelebration() }) {
                    Text(stringResource(R.string.awesome))
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = GlassSpacing.ScreenHorizontal),
        contentPadding = dockContentPadding(),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        // A. Daily overview: greeting, date, streak, daily study progress
        item {
            val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
            val overview = (overviewState as? SectionState.Success)?.data
            val streak = overview?.streaks?.find { it.activity == "study" }?.currentStreak ?: 0
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = GlassSpacing.Space8),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.home_greeting, userName),
                            style = MaterialTheme.typography.titleLarge,
                            color = Glass.colors.textPrimary
                        )
                        Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
                    }
                    if (overview != null) {
                        QuietBadge(
                            text = stringResource(R.string.home_streak_format, streak),
                            icon = Icons.Default.CheckCircle
                        )
                    }
                }

                when (val goalState = dailyGoalState) {
                    is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    is SectionState.Error -> ErrorRow(goalState.message, viewModel::loadDailyGoal)
                    is SectionState.Success -> {
                        val goal = goalState.data
                        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.home_daily_goal),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Text(
                                    stringResource(R.string.home_goal_progress_format, goal.achievedMin, goal.targetMin),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Glass.colors.textPrimary
                                )
                            }
                            ProgressBar(
                                progress = if (goal.targetMin > 0) goal.achievedMin.toFloat() / goal.targetMin else 0f
                            )
                        }
                    }
                }
            }
        }

        // B. Adaptive primary action card
        item {
            val data = (scheduleTasksState as? SectionState.Success)?.data
            val primaryFocus = data?.let { resolveHomePrimaryFocus(it.schedules, it.tasks, nowMinutes) }
                ?: HomePrimaryFocus.EmptyDay

            FocalCard {
                when (val state = scheduleTasksState) {
                    is SectionState.Loading -> {
                        Text(stringResource(R.string.home_next_up), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(GlassSpacing.Space8))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    is SectionState.Error -> {
                        Text(stringResource(R.string.home_next_up), style = MaterialTheme.typography.titleMedium)
                        ErrorRow(state.message, viewModel::loadScheduleTasks)
                    }
                    is SectionState.Success -> {
                        when (primaryFocus) {
                            is HomePrimaryFocus.ActiveSession -> {
                                Text("Active session", style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    sessionTitle(primaryFocus.session, state.data.tasks),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    sessionSubtitle(primaryFocus.session),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(text = "Resume active session", onClick = onStartFocus)
                            }
                            is HomePrimaryFocus.UpcomingSession -> {
                                Text(stringResource(R.string.home_next_session), style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    sessionTitle(primaryFocus.session, state.data.tasks),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    sessionSubtitle(primaryFocus.session),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(text = stringResource(R.string.home_start_focus), onClick = onStartFocus)
                            }
                            is HomePrimaryFocus.PendingTask -> {
                                Text(stringResource(R.string.home_next_task), style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    primaryFocus.task.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    stringResource(R.string.home_task_estimate_format, primaryFocus.task.estimatedMin),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(text = "Start pending task", onClick = onStartFocus)
                            }
                            HomePrimaryFocus.EmptyDay -> {
                                Text(stringResource(R.string.home_plan_day_title), style = MaterialTheme.typography.titleLarge, color = Glass.colors.textPrimary)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(stringResource(R.string.home_plan_day_message), style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textSecondary)
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(text = stringResource(R.string.home_plan_with_ai), onClick = onPlanWithAi)
                            }
                        }
                    }
                }
            }
        }

        // C. Quick actions (aligned equal-width tiles; wraps gracefully at large font scale)
        item {
            val largeFont = LocalDensity.current.fontScale >= 1.3f
            if (largeFont) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                    maxItemsInEachRow = 2
                ) {
                    QuickActionChip("Assistant", Icons.Default.Star, onNavigateToAssistant, Modifier.weight(1f))
                    QuickActionChip("Planner", Icons.Default.DateRange, onNavigateToStudy, Modifier.weight(1f))
                    QuickActionChip("Focus", Icons.Default.PlayArrow, onStartFocus, Modifier.weight(1f))
                    QuickActionChip("Mood", Icons.Default.Favorite, onNavigateToMood, Modifier.weight(1f))
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    QuickActionChip("Assistant", Icons.Default.Star, onNavigateToAssistant, Modifier.weight(1f))
                    QuickActionChip("Planner", Icons.Default.DateRange, onNavigateToStudy, Modifier.weight(1f))
                    QuickActionChip("Focus", Icons.Default.PlayArrow, onStartFocus, Modifier.weight(1f))
                    QuickActionChip("Mood", Icons.Default.Favorite, onNavigateToMood, Modifier.weight(1f))
                }
            }
        }

        // D. Activity summary: Today's schedule
        item {
            SectionHeader(
                title = stringResource(R.string.home_today_list),
                actionLabel = "Planner",
                onAction = onNavigateToStudy
            )
            when (val state = scheduleTasksState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(state.message, viewModel::loadScheduleTasks)
                is SectionState.Success -> {
                    val sessions = state.data.schedules
                        .sortedBy { it.startMin ?: Int.MAX_VALUE }
                        .take(3)
                    val tasks = state.data.tasks
                        .filter { task ->
                            task.dueAt == null || java.time.Instant.ofEpochMilli(task.dueAt)
                                .atZone(java.time.ZoneId.systemDefault())
                                .toLocalDate() == today
                        }
                        .take(3)
                    if (sessions.isEmpty() && tasks.isEmpty()) {
                        Text(
                            stringResource(R.string.home_today_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Glass.colors.textSecondary,
                            modifier = Modifier.padding(vertical = GlassSpacing.Space8)
                        )
                    } else {
                        sessions.forEach { session ->
                            FeatureRow(
                                title = sessionTitle(session, state.data.tasks),
                                subtitle = sessionSubtitle(session),
                                icon = Icons.Default.CheckCircle,
                                onClick = onNavigateToStudy
                            )
                        }
                        tasks.forEach { task ->
                            FeatureRow(
                                title = task.title,
                                subtitle = stringResource(R.string.home_task_estimate_format, task.estimatedMin),
                                icon = Icons.Default.CheckCircle,
                                onClick = onNavigateToStudy
                            )
                        }
                    }
                }
            }
        }

        // Recent wellness & AI insight (grouped under one concise section)
        item {
            SectionHeader(title = "Wellness & insights")
            when (val state = wellnessState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(state.message, viewModel::loadWellness)
                is SectionState.Success -> {
                    val summary = state.data
                    val average = stringResource(R.string.home_mood_average_format, summary.avg)
                    val tags = summary.topTags.takeIf { it.isNotEmpty() }?.let {
                        stringResource(R.string.home_mood_tags_format, it.joinToString())
                    }
                    val subtitle = if (summary.avg > 0.0) {
                        listOfNotNull(average, tags).joinToString(" · ")
                    } else {
                        stringResource(R.string.home_mood_empty)
                    }
                    FeatureRow(
                        title = stringResource(R.string.home_mood_check_in),
                        subtitle = subtitle,
                        icon = Icons.Default.Favorite,
                        onClick = onNavigateToMood
                    )
                }
            }
            when (val state = insightsState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(state.message, viewModel::loadInsights)
                is SectionState.Success -> {
                    val tip = state.data.recommendations.firstOrNull()?.text ?: state.data.summary
                    FeatureRow(
                        title = stringResource(R.string.home_ai_tip_label),
                        subtitle = tip,
                        icon = Icons.Default.Star,
                        onClick = onNavigateToInsights
                    )
                }
            }
        }

        // Weekly progress
        item {
            SectionHeader(title = stringResource(R.string.home_your_progress))
            FeatureRow(
                title = stringResource(R.string.progress),
                subtitle = stringResource(R.string.home_progress_subtitle),
                icon = Icons.Default.Star,
                onClick = onNavigateToProgress
            )
            FeatureRow(
                title = stringResource(R.string.challenges),
                subtitle = stringResource(R.string.home_challenges_subtitle),
                icon = Icons.Default.CheckCircle,
                onClick = onNavigateToChallenges
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Glass.colors
    Column(
        modifier = modifier
            .heightIn(min = GlassSpacing.RowMinHeight)
            .glassSurface(GlassLevel.Quiet, GlassShapes.Button)
            .pressable(onClick = onClick)
            .padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.accentAlt, modifier = Modifier.size(GlassSpacing.IconSize))
        Spacer(Modifier.height(GlassSpacing.Space4))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuietBadge(text: String, icon: ImageVector) {
    Surface(color = Glass.colors.surfaceQuiet, shape = GlassShapes.Pill) {
        Row(
            modifier = Modifier.padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Glass.colors.accentMuted,
                modifier = Modifier.size(GlassSpacing.IconSize)
            )
            Text(text, style = MaterialTheme.typography.labelSmall, color = Glass.colors.textPrimary)
        }
    }
}

@Composable
private fun sessionTitle(session: StudySessionDto, tasks: List<TaskDto>): String =
    session.title?.takeIf { it.isNotBlank() }
        ?: session.taskId?.let { taskId -> tasks.find { it._id == taskId }?.title }
        ?: session.goal?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.home_session_default_title)

@Composable
private fun sessionSubtitle(session: StudySessionDto): String {
    val startMin = session.startMin
    return if (startMin != null) {
        val hour = startMin / 60
        val minute = startMin % 60
        stringResource(R.string.home_session_time_format, hour, minute, session.durationMin)
    } else {
        stringResource(R.string.home_session_duration_format, session.durationMin)
    }
}

@Composable
fun ErrorRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.retry))
        }
    }
}
