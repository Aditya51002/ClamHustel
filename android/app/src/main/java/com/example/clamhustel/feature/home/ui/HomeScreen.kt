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
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.pressable
import com.example.clamhustel.core.network.DailyGoalDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StudySessionDto
import com.example.clamhustel.core.network.TaskDto
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface HomePrimaryFocus {
    data class ActiveSession(val session: StudySessionDto) : HomePrimaryFocus
    data class UpcomingSession(val session: StudySessionDto) : HomePrimaryFocus
    data class PendingTask(val task: TaskDto) : HomePrimaryFocus
    data object EmptyDay : HomePrimaryFocus
}

data class HomeScheduleItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isDone: Boolean,
    val statusLabel: String
)

data class HomeStudyMetrics(
    val todayMinutes: Int,
    val dailyTargetMinutes: Int,
    val goalPercent: Int,
    val weeklyMinutes: Int,
    val focusMinutes: Int,
    val completedTodayCount: Int,
    val level: Int,
    val xp: Int,
    val xpIntoLevel: Int,
    val xpForNext: Int,
    val quizAverage: Int,
    val activeChallengesCount: Int
)

fun resolveHomePrimaryFocus(
    schedules: List<StudySessionDto>,
    tasks: List<TaskDto>,
    nowMinutes: Int
): HomePrimaryFocus {
    val openSessions = schedules.filter {
        it.done != true &&
            it.completed != true &&
            it.status !in setOf("COMPLETED", "MISSED", "CANCELLED")
    }
    val inProgressSession = openSessions.firstOrNull { it.status == "IN_PROGRESS" }
    if (inProgressSession != null) return HomePrimaryFocus.ActiveSession(inProgressSession)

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

internal fun computeHomeStudyMetrics(
    overview: ProgressOverviewDto,
    dailyGoal: DailyGoalDto?,
    scheduleTasks: ScheduleTasksData?
): HomeStudyMetrics {
    val targetMin = dailyGoal?.targetMin ?: 0
    val achievedMin = dailyGoal?.achievedMin ?: 0
    val goalPercent = if (targetMin > 0) ((achievedMin * 100f) / targetMin).toInt().coerceIn(0, 100) else 0
    val weeklyMinutes = overview.weeklyStudyMinutes.sumOf { it.totalMin }
    val completedToday = scheduleTasks?.schedules?.count { it.done == true || it.completed == true } ?: 0
    val activeChallenges = overview.activeChallenges.count { it.completedAt == null }
    return HomeStudyMetrics(
        todayMinutes = achievedMin,
        dailyTargetMinutes = targetMin,
        goalPercent = goalPercent,
        weeklyMinutes = weeklyMinutes,
        focusMinutes = overview.focusMinutes,
        completedTodayCount = completedToday,
        level = overview.level,
        xp = overview.xp,
        xpIntoLevel = overview.xpIntoLevel,
        xpForNext = overview.xpForNext,
        quizAverage = overview.quizAverage,
        activeChallengesCount = activeChallenges
    )
}

internal fun buildHomeTodayScheduleItems(
    schedules: List<StudySessionDto>,
    tasks: List<TaskDto>,
    today: LocalDate,
    limit: Int = 3
): Pair<List<HomeScheduleItem>, Int> {
    val sortedSessions = schedules.sortedBy { it.startMin ?: Int.MAX_VALUE }
    val dueTodayTasks = tasks.filter { task ->
        task.dueAt == null || Instant.ofEpochMilli(task.dueAt)
            .atZone(ZoneId.systemDefault())
            .toLocalDate() == today
    }

    val allItems = buildList {
        sortedSessions.filter { it.status != "CANCELLED" }.forEach { session ->
            val isDone = session.done == true || session.completed == true || session.status == "COMPLETED"
            val title = session.title?.takeIf { it.isNotBlank() }
                ?: session.taskId?.let { taskId -> tasks.find { it._id == taskId }?.title }
                ?: session.goal?.takeIf { it.isNotBlank() }
                ?: "Study session"
            val timePart = session.startMin?.let { startMin ->
                String.format(Locale.getDefault(), "%02d:%02d", startMin / 60, startMin % 60)
            } ?: "Unscheduled"
            val subtitle = "$timePart · ${session.durationMin} min"
            val badgeLabel = when {
                isDone -> "+${session.xpEarned} XP"
                session.status == "MISSED" -> "Missed · 0 XP"
                session.status == "IN_PROGRESS" -> "Active · ${session.potentialXp} XP"
                else -> "${session.potentialXp} XP"
            }
            add(
                HomeScheduleItem(
                    id = "session-${session._id}",
                    title = title,
                    subtitle = subtitle,
                    isDone = isDone,
                    statusLabel = badgeLabel
                )
            )
        }
        dueTodayTasks.forEach { task ->
            val isDone = task.status == "done"
            add(
                HomeScheduleItem(
                    id = "task-${task._id}",
                    title = task.title,
                    subtitle = "${task.estimatedMin} min est · ${task.priority.replaceFirstChar { it.uppercase() }}",
                    isDone = isDone,
                    statusLabel = if (isDone) "Done" else "Task"
                )
            )
        }
    }
    return allItems.take(limit) to allItems.size
}

@Composable
fun HomeScreen(
    onNavigateToProgress: () -> Unit = {},
    onNavigateToChallenges: () -> Unit = {},
    onStartFocus: () -> Unit = {},
    onStartFocusForSession: (StudySessionDto) -> Unit = { _ -> onStartFocus() },
    onPlanWithAi: () -> Unit = {},
    onNavigateToStudy: () -> Unit = {},
    onNavigateToMood: () -> Unit = {},
    onNavigateToInsights: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val overviewState by viewModel.overviewState.collectAsState()
    val dailyGoalState by viewModel.dailyGoalState.collectAsState()
    val scheduleTasksState by viewModel.scheduleTasksState.collectAsState()
    val wellnessState by viewModel.wellnessState.collectAsState()
    val insightsState by viewModel.insightsState.collectAsState()
    val userState by viewModel.userState.collectAsState()
    val celebratedLevel by viewModel.celebratedLevel.collectAsState()

    HomeDashboardContent(
        overviewState = overviewState,
        dailyGoalState = dailyGoalState,
        scheduleTasksState = scheduleTasksState,
        wellnessState = wellnessState,
        insightsState = insightsState,
        userState = userState,
        celebratedLevel = celebratedLevel,
        today = LocalDate.now(),
        nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute },
        onDismissCelebration = viewModel::dismissCelebration,
        onRetryGoal = viewModel::loadDailyGoal,
        onRetrySchedule = viewModel::loadScheduleTasks,
        onRetryOverview = viewModel::loadOverview,
        onRetryWellness = viewModel::loadWellness,
        onRetryInsights = viewModel::loadInsights,
        onNavigateToProgress = onNavigateToProgress,
        onNavigateToChallenges = onNavigateToChallenges,
        onStartFocus = onStartFocus,
        onStartFocusForSession = onStartFocusForSession,
        onPlanWithAi = onPlanWithAi,
        onNavigateToStudy = onNavigateToStudy,
        onNavigateToMood = onNavigateToMood,
        onNavigateToInsights = onNavigateToInsights
    )
}

@Composable
fun HomeDashboardContent(
    overviewState: SectionState<ProgressOverviewDto>,
    dailyGoalState: SectionState<DailyGoalDto>,
    scheduleTasksState: SectionState<ScheduleTasksData>,
    wellnessState: SectionState<com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse>,
    insightsState: SectionState<com.example.clamhustel.feature.wellness.data.remote.InsightsResponse>,
    userState: SectionState<com.example.clamhustel.core.network.UserProfileDto>,
    celebratedLevel: Int?,
    today: LocalDate,
    nowMinutes: Int,
    onDismissCelebration: () -> Unit,
    onRetryGoal: () -> Unit,
    onRetrySchedule: () -> Unit,
    onRetryOverview: () -> Unit,
    onRetryWellness: () -> Unit,
    onRetryInsights: () -> Unit,
    onNavigateToProgress: () -> Unit,
    onNavigateToChallenges: () -> Unit,
    onStartFocus: () -> Unit,
    onPlanWithAi: () -> Unit,
    onNavigateToStudy: () -> Unit,
    onNavigateToMood: () -> Unit,
    onNavigateToInsights: () -> Unit,
    onStartFocusForSession: (StudySessionDto) -> Unit = { _ -> onStartFocus() }
) {
    val userName = (userState as? SectionState.Success)?.data?.name?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.home_default_name)

    if (celebratedLevel != null) {
        AlertDialog(
            onDismissRequest = onDismissCelebration,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.level_up_title)) },
            text = { Text(stringResource(R.string.level_up_message, celebratedLevel)) },
            confirmButton = {
                Button(onClick = onDismissCelebration) {
                    Text(stringResource(R.string.awesome))
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = GlassSpacing.ScreenHorizontal)
            .testTag("home_dashboard_list"),
        contentPadding = dockContentPadding(),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        // A. Daily overview: greeting, date, streak, daily study goal
        item {
            val dateLabel = today.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
            val overview = (overviewState as? SectionState.Success)?.data
            val streak = overview?.streaks?.find { it.activity == "study" }?.currentStreak ?: 0
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = GlassSpacing.Space4),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_greeting, userName),
                            style = MaterialTheme.typography.titleLarge,
                            color = Glass.colors.textPrimary
                        )
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textSecondary
                        )
                    }
                    if (overview != null) {
                        QuietBadge(
                            text = stringResource(R.string.home_streak_format, streak),
                            icon = Icons.Default.CheckCircle
                        )
                    }
                }

                when (dailyGoalState) {
                    is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    is SectionState.Error -> ErrorRow(dailyGoalState.message, onRetryGoal)
                    is SectionState.Success -> {
                        val goal = dailyGoalState.data
                        val pct = if (goal.targetMin > 0) {
                            ((goal.achievedMin * 100f) / goal.targetMin).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.home_daily_goal),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Text(
                                    text = "${stringResource(R.string.home_goal_progress_format, goal.achievedMin, goal.targetMin)} · $pct%",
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

            FocalCard(modifier = Modifier.testTag("home_primary_focus_card")) {
                when (scheduleTasksState) {
                    is SectionState.Loading -> {
                        Text(stringResource(R.string.home_next_up), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(GlassSpacing.Space8))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                    is SectionState.Error -> {
                        Text(stringResource(R.string.home_next_up), style = MaterialTheme.typography.titleMedium)
                        ErrorRow(scheduleTasksState.message, onRetrySchedule)
                    }
                    is SectionState.Success -> {
                        when (primaryFocus) {
                            is HomePrimaryFocus.ActiveSession -> {
                                Text("Active session · ${primaryFocus.session.potentialXp} XP", style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    sessionTitle(primaryFocus.session, scheduleTasksState.data.tasks),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    sessionSubtitle(primaryFocus.session),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(
                                    text = "Resume active session",
                                    onClick = { onStartFocusForSession(primaryFocus.session) }
                                )
                            }
                            is HomePrimaryFocus.UpcomingSession -> {
                                Text("${stringResource(R.string.home_next_session)} · ${primaryFocus.session.potentialXp} XP", style = MaterialTheme.typography.labelLarge, color = Glass.colors.accentAlt)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    sessionTitle(primaryFocus.session, scheduleTasksState.data.tasks),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    sessionSubtitle(primaryFocus.session),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                                Spacer(Modifier.height(GlassSpacing.ItemGap))
                                PrimaryButton(
                                    text = stringResource(R.string.home_start_focus),
                                    onClick = { onStartFocusForSession(primaryFocus.session) }
                                )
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

        // C. Today's schedule (up to 3 items + View all -> Planner)
        item {
            SectionHeader(
                title = stringResource(R.string.home_today_schedule),
                actionLabel = stringResource(R.string.home_view_all),
                onAction = onNavigateToStudy
            )
            when (scheduleTasksState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(scheduleTasksState.message, onRetrySchedule)
                is SectionState.Success -> {
                    val todaySessions = scheduleTasksState.data.schedules.filter { it.status != "CANCELLED" }
                    if (todaySessions.isNotEmpty()) {
                        val completedSessions = todaySessions.filter { it.done == true || it.completed == true || it.status == "COMPLETED" }
                        val missedSessions = todaySessions.filter { it.status == "MISSED" }
                        val activeSessions = todaySessions.filter { it.status == "IN_PROGRESS" }
                        val upcomingSessions = todaySessions.filter {
                            it.done != true && it.completed != true && it.status !in setOf("COMPLETED", "MISSED", "IN_PROGRESS")
                        }
                        val xpEarnedToday = completedSessions.sumOf { it.xpEarned }
                        val remainingPlannedMin = (activeSessions + upcomingSessions).sumOf { it.durationMin }
                        val nextUpcomingMin = upcomingSessions
                            .mapNotNull { it.startMin }
                            .filter { it >= nowMinutes }
                            .minOrNull()
                        val countdownText = nextUpcomingMin?.let {
                            val diff = it - nowMinutes
                            if (diff == 0) "Starting now" else "Next in ${diff}m"
                        } ?: if (remainingPlannedMin > 0) "${remainingPlannedMin}m left" else "All settled"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(GlassLevel.Quiet, GlassShapes.Button)
                                .padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.Space8),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${upcomingSessions.size} upcoming · ${activeSessions.size} active · ${completedSessions.size} done · ${missedSessions.size} missed",
                                style = MaterialTheme.typography.labelSmall,
                                color = Glass.colors.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "+$xpEarnedToday XP · $countdownText",
                                style = MaterialTheme.typography.labelMedium,
                                color = Glass.colors.accentAlt
                            )
                        }
                        Spacer(Modifier.height(GlassSpacing.Space8))
                    }

                    val (items, totalCount) = buildHomeTodayScheduleItems(
                        schedules = scheduleTasksState.data.schedules,
                        tasks = scheduleTasksState.data.tasks,
                        today = today,
                        limit = 3
                    )
                    if (items.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                                .padding(GlassSpacing.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                        ) {
                            Text(
                                text = stringResource(R.string.home_today_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Glass.colors.textSecondary
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                                .padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.Space8)
                        ) {
                            items.forEachIndexed { index, item ->
                                ScheduleDashboardRow(
                                    item = item,
                                    onClick = onNavigateToStudy
                                )
                                if (index < items.lastIndex) {
                                    HorizontalDivider(color = Glass.colors.borderSubtle)
                                }
                            }
                            if (totalCount > items.size) {
                                HorizontalDivider(color = Glass.colors.borderSubtle)
                                Text(
                                    text = stringResource(R.string.home_more_today_format, totalCount - items.size),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Glass.colors.textSecondary,
                                    modifier = Modifier.padding(top = GlassSpacing.Space8)
                                )
                            }
                        }
                    }
                }
            }
        }

        // D. Study progress (real metrics from ProgressOverviewDto & DailyGoalDto)
        item {
            SectionHeader(
                title = stringResource(R.string.home_study_progress),
                actionLabel = stringResource(R.string.progress),
                onAction = onNavigateToProgress
            )
            when (overviewState) {
                is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                is SectionState.Error -> ErrorRow(overviewState.message, onRetryOverview)
                is SectionState.Success -> {
                    val goal = (dailyGoalState as? SectionState.Success)?.data
                    val scheduleData = (scheduleTasksState as? SectionState.Success)?.data
                    val metrics = computeHomeStudyMetrics(overviewState.data, goal, scheduleData)
                    val xpProgress = if (metrics.xpForNext > 0) {
                        (metrics.xpIntoLevel.toFloat() / metrics.xpForNext).coerceIn(0f, 1f)
                    } else 0f

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                            .padding(GlassSpacing.CardPadding)
                            .testTag("home_study_progress_card"),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                        ) {
                            MetricTile(
                                label = stringResource(R.string.home_metric_weekly),
                                value = "${metrics.weeklyMinutes} min",
                                detail = "${metrics.focusMinutes} min focus",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = stringResource(R.string.home_metric_today),
                                value = "${metrics.completedTodayCount} done",
                                detail = if (metrics.dailyTargetMinutes > 0) "${metrics.goalPercent}% goal" else "${metrics.todayMinutes} min",
                                modifier = Modifier.weight(1f)
                            )
                            MetricTile(
                                label = stringResource(R.string.home_level_format, metrics.level),
                                value = "${metrics.xp} XP",
                                detail = "${metrics.xpIntoLevel}/${metrics.xpForNext}",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        ProgressBar(progress = xpProgress)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val quizText = if (metrics.quizAverage > 0) {
                                "Quiz avg ${metrics.quizAverage}%"
                            } else {
                                "No quizzes scored yet"
                            }
                            Text(
                                text = quizText,
                                style = MaterialTheme.typography.bodySmall,
                                color = Glass.colors.textSecondary
                            )
                            TextButton(onClick = onNavigateToChallenges) {
                                Text(
                                    text = stringResource(R.string.home_active_challenges_format, metrics.activeChallengesCount),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        // E. Wellness overview (real mood average, tags, and AI insight)
        item {
            SectionHeader(
                title = stringResource(R.string.home_wellness_overview),
                actionLabel = stringResource(R.string.wellness_tab_mood),
                onAction = onNavigateToMood
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                    .padding(GlassSpacing.CardPadding)
                    .testTag("home_wellness_overview_card"),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space10)
            ) {
                when (wellnessState) {
                    is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    is SectionState.Error -> ErrorRow(wellnessState.message, onRetryWellness)
                    is SectionState.Success -> {
                        val summary = wellnessState.data
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressable(onClick = onNavigateToMood),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.home_mood_check_in),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    text = if (summary.avg > 0.0) {
                                        stringResource(R.string.home_mood_score_short, summary.avg)
                                    } else {
                                        "No entries"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Glass.colors.accentAlt
                                )
                            }
                            val moodMeta = when {
                                summary.avg <= 0.0 -> stringResource(R.string.home_mood_empty)
                                summary.topTags.isNotEmpty() -> stringResource(
                                    R.string.home_mood_tags_format,
                                    summary.topTags.take(3).joinToString()
                                )
                                else -> stringResource(R.string.home_mood_average_format, summary.avg)
                            }
                            Text(
                                text = moodMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = Glass.colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                HorizontalDivider(color = Glass.colors.borderSubtle)

                when (insightsState) {
                    is SectionState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    is SectionState.Error -> ErrorRow(insightsState.message, onRetryInsights)
                    is SectionState.Success -> {
                        val tip = insightsState.data.recommendations.firstOrNull()?.text
                            ?: insightsState.data.summary
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressable(onClick = onNavigateToInsights),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                        ) {
                            Text(
                                text = stringResource(R.string.home_ai_tip_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = Glass.colors.accent
                            )
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = Glass.colors.textPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleDashboardRow(
    item: HomeScheduleItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(vertical = GlassSpacing.Space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        Icon(
            imageVector = if (item.isDone) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = item.statusLabel,
            tint = if (item.isDone) Glass.colors.accent else Glass.colors.textSecondary,
            modifier = Modifier.size(GlassSpacing.IconSize)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (item.isDone) Glass.colors.textSecondary else Glass.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Glass.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            color = Glass.colors.surfaceRaised,
            shape = GlassShapes.Pill
        ) {
            Text(
                text = item.statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (item.isDone) Glass.colors.accentAlt else Glass.colors.textSecondary,
                modifier = Modifier.padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space4)
            )
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .glassSurface(GlassLevel.Raised, GlassShapes.Button)
            .padding(GlassSpacing.Space10),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Glass.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Glass.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.labelSmall,
            color = Glass.colors.textSecondary,
            maxLines = 1,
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
