package com.example.clamhustel.feature.home.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.network.StudySessionDto
import com.example.clamhustel.core.network.TaskDto
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    if (celebratedLevel != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCelebration() },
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
        item {
            val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
            val overview = (overviewState as? SectionState.Success)?.data
            val streak = overview?.streaks?.find { it.activity == "study" }?.currentStreak ?: 0
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.ItemGap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.home_greeting, userName),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                    if (overview != null) {
                        QuietBadge(
                            text = stringResource(R.string.home_level_format, overview.level),
                            icon = Icons.Default.Star
                        )
                        QuietBadge(
                            text = stringResource(R.string.home_streak_format, streak),
                            icon = Icons.Default.CheckCircle
                        )
                    }
                }
            }
        }

        item {
            val data = (scheduleTasksState as? SectionState.Success)?.data
            val nextSession = data?.schedules
                ?.filter { it.done != true && it.completed != true }
                ?.filter { it.startMin == null || it.startMin >= LocalTime.now().let { time -> time.hour * 60 + time.minute } }
                ?.minByOrNull { it.startMin ?: Int.MAX_VALUE }
            val nextTask = if (nextSession == null) {
                data?.tasks
                    ?.filter { it.status != "done" }
                    ?.minWithOrNull(compareBy<TaskDto> { it.dueAt == null }.thenBy { it.dueAt })
            } else null

            FocalCard {
                val hasUpcoming = nextSession != null || nextTask != null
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
                    is SectionState.Success -> when {
                        nextSession != null -> {
                            Text(stringResource(R.string.home_next_session), style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                            Spacer(Modifier.height(GlassSpacing.Space4))
                            Text(
                                sessionTitle(nextSession, data.tasks),
                                style = MaterialTheme.typography.titleLarge,
                                color = Glass.colors.textPrimary
                            )
                            Text(
                                sessionSubtitle(nextSession),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Glass.colors.textSecondary
                            )
                        }
                        nextTask != null -> {
                            Text(stringResource(R.string.home_next_task), style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                            Spacer(Modifier.height(GlassSpacing.Space4))
                            Text(nextTask.title, style = MaterialTheme.typography.titleLarge, color = Glass.colors.textPrimary)
                            Text(
                                stringResource(R.string.home_task_estimate_format, nextTask.estimatedMin),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Glass.colors.textSecondary
                            )
                        }
                        else -> {
                            Text(stringResource(R.string.home_plan_day_title), style = MaterialTheme.typography.titleLarge, color = Glass.colors.textPrimary)
                            Spacer(Modifier.height(GlassSpacing.Space4))
                            Text(stringResource(R.string.home_plan_day_message), style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(GlassSpacing.ItemGap))
                PrimaryButton(
                    text = if (hasUpcoming) {
                        stringResource(R.string.home_start_focus)
                    } else {
                        stringResource(R.string.home_plan_with_ai)
                    },
                    onClick = if (hasUpcoming) onStartFocus else onPlanWithAi
                )
            }
        }

        item {
            SectionHeader(stringResource(R.string.home_daily_goal))
            Spacer(Modifier.height(GlassSpacing.Space8))
            when (val state = dailyGoalState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(state.message, viewModel::loadDailyGoal)
                is SectionState.Success -> {
                    val goal = state.data
                    ProgressBar(
                        progress = if (goal.targetMin > 0) goal.achievedMin.toFloat() / goal.targetMin else 0f
                    )
                    Spacer(Modifier.height(GlassSpacing.Space4))
                    Text(
                        stringResource(R.string.home_goal_progress_format, goal.achievedMin, goal.targetMin),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Glass.colors.textSecondary
                    )
                }
            }
        }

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
                        Text(stringResource(R.string.home_today_empty), style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textSecondary)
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

        item {
            SectionHeader(stringResource(R.string.home_mood_title))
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
            FeatureRow(
                title = stringResource(R.string.wellness_talk_to_assistant),
                subtitle = stringResource(R.string.wellness_talk_to_assistant_subtitle),
                icon = Icons.Default.Star,
                onClick = onNavigateToAssistant
            )
        }

        item {
            SectionHeader(stringResource(R.string.home_ai_tip_title))
            when (val state = insightsState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(state.message, viewModel::loadInsights)
                is SectionState.Success -> {
                    val tip = state.data.recommendations.firstOrNull()?.text
                        ?: state.data.summary
                    FeatureRow(
                        title = stringResource(R.string.home_ai_tip_label),
                        subtitle = tip,
                        icon = Icons.Default.Star,
                        onClick = onNavigateToInsights
                    )
                }
            }
        }

        item {
            SectionHeader(stringResource(R.string.home_your_progress))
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
private fun QuietBadge(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(color = Glass.colors.surfaceQuiet, shape = GlassShapes.Pill) {
        Row(
            modifier = Modifier.padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
        ) {
            androidx.compose.material3.Icon(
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
    val time = if (startMin != null) {
        val hour = startMin / 60
        val minute = startMin % 60
        stringResource(R.string.home_session_time_format, hour, minute, session.durationMin)
    } else {
        stringResource(R.string.home_session_duration_format, session.durationMin)
    }
    return time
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
