package com.example.clamhustel.feature.progress.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.gamification.LevelUnlockCatalog
import com.example.clamhustel.core.network.AchievementDto
import com.example.clamhustel.core.network.ChallengeDto
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.GamificationProfileDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.feature.progress.ui.DailyChartBar
import com.example.clamhustel.feature.progress.ui.SubjectProgressBreakdown
import com.example.clamhustel.feature.progress.ui.WeeklyStudySummary
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.util.Locale

@Composable
fun ProgressMetricCard(
    overview: ProgressOverviewDto,
    modifier: Modifier = Modifier
) {
    val xpProgress = if (overview.xpForNext > 0) {
        (overview.xpIntoLevel.toFloat() / overview.xpForNext).coerceIn(0f, 1f)
    } else 0f
    val xpRemaining = (overview.xpForNext - overview.xpIntoLevel).coerceAtLeast(0)

    FocalCard(modifier = modifier.testTag("progress_level_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Level ${overview.level}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Glass.colors.textPrimary
                )
                Text(
                    text = "${overview.xp} XP earned",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Glass.colors.accentAlt
                )
            }
            Surface(color = Glass.colors.surfaceRaised, shape = GlassShapes.Pill) {
                Text(
                    text = "$xpRemaining XP to Lv ${overview.level + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Glass.colors.textPrimary,
                    modifier = Modifier.padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space4)
                )
            }
        }
        Spacer(Modifier.height(GlassSpacing.ItemGap))
        ProgressBar(progress = xpProgress)
        Spacer(Modifier.height(GlassSpacing.Space4))
        Text(
            text = "${overview.xpIntoLevel} / ${overview.xpForNext} XP in current level",
            style = MaterialTheme.typography.labelSmall,
            color = Glass.colors.textSecondary
        )
    }
}

@Composable
fun WeeklyStudyChart(
    selectedDays: Int,
    summary: WeeklyStudySummary,
    dailyBars: List<DailyChartBar>,
    onSelectDays: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Glass.colors.accent
    val track = Glass.colors.surfaceRaised

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("weekly_study_chart_card"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Completed study",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.colors.textPrimary
                )
                Text(
                    text = "Last $selectedDays days",
                    style = MaterialTheme.typography.bodySmall,
                    color = Glass.colors.textSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                listOf(7, 30).forEach { days ->
                    FilterChip(
                        selected = selectedDays == days,
                        onClick = { onSelectDays(days) },
                        label = { Text("${days}d") },
                        modifier = Modifier.testTag("progress_period_${days}d")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            BentoMetricBox("Total study", "${summary.totalMinutes} min", Modifier.weight(1f))
            BentoMetricBox("Sessions", "${summary.completedSessions}", Modifier.weight(1f))
            BentoMetricBox(
                "Active avg",
                if (summary.activeDaysCount > 0) "${summary.avgMinutesPerActiveDay} min/d" else "—",
                Modifier.weight(1f)
            )
        }

        summary.topSubjectName?.let { top ->
            Text(
                text = "Top subject: $top",
                style = MaterialTheme.typography.labelMedium,
                color = Glass.colors.accentAlt
            )
        }

        val maxMinutes = dailyBars.maxOfOrNull { it.minutes } ?: 0
        if (maxMinutes <= 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(GlassShapes.Button)
                    .background(Glass.colors.surfaceRaised)
                    .padding(GlassSpacing.CardPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No completed study sessions in the last $selectedDays days yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Glass.colors.textSecondary
                )
            }
        } else {
            val barCount = dailyBars.size.coerceAtLeast(1)
            val displayBars = if (selectedDays == 30) dailyBars else dailyBars
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .testTag("weekly_study_bar_canvas")
            ) {
                val slotWidth = size.width / barCount
                val barWidth = (slotWidth * 0.56f).coerceIn(4.dp.toPx(), 26.dp.toPx())
                val horizontalOffset = (slotWidth - barWidth) / 2f
                val maxBarHeight = size.height - 8.dp.toPx()

                displayBars.forEachIndexed { idx, bar ->
                    val x = idx * slotWidth + horizontalOffset
                    drawRoundRect(
                        color = track,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, maxBarHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    if (bar.minutes > 0) {
                        val heightRatio = (bar.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.08f, 1f)
                        val barH = maxBarHeight * heightRatio
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(x, maxBarHeight - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }

            if (selectedDays <= 7) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    dailyBars.forEach { bar ->
                        Text(
                            text = bar.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (bar.minutes > 0) Glass.colors.textPrimary else Glass.colors.textTertiary
                        )
                    }
                }
            } else if (dailyBars.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(dailyBars.first().shortLabel, style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
                    Text("Peak ${maxMinutes}m", style = MaterialTheme.typography.labelSmall, color = Glass.colors.accent)
                    Text(dailyBars.last().shortLabel, style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
                }
            }
        }
    }
}

@Composable
fun SubjectProgressCard(
    breakdowns: List<SubjectProgressBreakdown>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("subject_progress_card"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space10)
    ) {
        SectionHeader(title = "Subject breakdown")
        if (breakdowns.isEmpty()) {
            Text(
                text = "Complete scheduled sessions to compare study distribution across subjects.",
                style = MaterialTheme.typography.bodySmall,
                color = Glass.colors.textSecondary
            )
        } else {
            val topMin = breakdowns.maxOf { it.minutes }.coerceAtLeast(1)
            breakdowns.forEachIndexed { idx, row ->
                Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Glass.colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildList {
                                if (row.sessionCount > 0) add("${row.sessionCount} sessions")
                                row.difficulty?.let { add("Diff $it/5") }
                                row.examDate?.let { add("Exam $it") }
                            }.joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
                            }
                        }
                        Text(
                            text = "${row.minutes}m (${row.sharePercent}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = Glass.colors.accentAlt
                        )
                    }
                    ProgressBar(progress = row.minutes.toFloat() / topMin.toFloat())
                }
                if (idx < breakdowns.lastIndex) {
                    HorizontalDivider(color = Glass.colors.borderSubtle)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusStatsCard(
    focusStats: FocusStatsDto?,
    selectedDays: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("focus_stats_card"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        SectionHeader(title = "Focus timer ($selectedDays days)")
        if (focusStats == null || (focusStats.totalSessions == 0 && focusStats.totalMinutes == 0)) {
            Text(
                text = "No focus timer sessions logged in the last $selectedDays days.",
                style = MaterialTheme.typography.bodySmall,
                color = Glass.colors.textSecondary
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                BentoMetricBox("Focus time", "${focusStats.totalMinutes} min", Modifier.weight(1f))
                BentoMetricBox("Sessions", "${focusStats.totalSessions}", Modifier.weight(1f))
                BentoMetricBox("Completion", "${focusStats.completionRate}%", Modifier.weight(1f))
            }

            if (focusStats.topDistractingApps.isNotEmpty()) {
                Text(
                    text = "Most distracting apps",
                    style = MaterialTheme.typography.labelMedium,
                    color = Glass.colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    focusStats.topDistractingApps.forEach { app ->
                        val label = app.label?.takeIf { it.isNotBlank() } ?: app._id ?: "App"
                        Surface(color = Glass.colors.surfaceRaised, shape = GlassShapes.Pill) {
                            Text(
                                text = "$label (${app.count})",
                                style = MaterialTheme.typography.labelSmall,
                                color = Glass.colors.textPrimary,
                                modifier = Modifier.padding(horizontal = GlassSpacing.Space10, vertical = GlassSpacing.Space4)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuizPerformanceCard(
    overview: ProgressOverviewDto,
    onAttemptQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("quiz_performance_card"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        SectionHeader(
            title = "Quiz performance",
            actionLabel = "Quizzes",
            onAction = onAttemptQuiz
        )
        if (overview.quizAttemptCount <= 0 && overview.recentQuizScores.isEmpty()) {
            Text(
                text = "No quizzes attempted yet. Take a practice quiz to track mastery.",
                style = MaterialTheme.typography.bodySmall,
                color = Glass.colors.textSecondary
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                BentoMetricBox("Average score", "${overview.quizAverage}%", Modifier.weight(1f))
                BentoMetricBox("Attempts", "${overview.quizAttemptCount}", Modifier.weight(1f))
            }
            if (overview.recentQuizScores.isNotEmpty()) {
                Text(
                    text = "Recent scores: ${overview.recentQuizScores.joinToString(" · ") { "${it.score}%" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Glass.colors.textSecondary
                )
            }
        }
    }
}

@Composable
fun WellnessSnapshotCard(
    overview: ProgressOverviewDto,
    selectedDays: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("wellness_snapshot_card"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        SectionHeader(title = "Wellness snapshot ($selectedDays days)")
        if (overview.moodEntryCount <= 0 && overview.moodAverage <= 0.0) {
            Text(
                text = "No mood check-ins recorded in this period.",
                style = MaterialTheme.typography.bodySmall,
                color = Glass.colors.textSecondary
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                BentoMetricBox(
                    "Avg mood",
                    String.format(Locale.getDefault(), "%.1f / 5", overview.moodAverage),
                    Modifier.weight(1f)
                )
                BentoMetricBox("Check-ins", "${overview.moodEntryCount}", Modifier.weight(1f))
                val trendLabel = overview.moodTrend?.let { delta ->
                    when {
                        delta > 0.1 -> "+${String.format(Locale.getDefault(), "%.1f", delta)}"
                        delta < -0.1 -> String.format(Locale.getDefault(), "%.1f", delta)
                        else -> "Steady"
                    }
                } ?: "—"
                BentoMetricBox("Trend", trendLabel, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun StreakCardRow(
    streaks: List<StreakDto>,
    modifier: Modifier = Modifier
) {
    val activeStreaks = streaks.filter { it.currentStreak > 0 || it.longestStreak > 0 }
    if (activeStreaks.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth().testTag("progress_streaks_section"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        SectionHeader(title = "Streaks")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            activeStreaks.sortedByDescending { it.currentStreak }.forEach { streak ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                        .padding(GlassSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    Text(
                        text = streak.activity.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.labelMedium,
                        color = Glass.colors.textSecondary
                    )
                    Text(
                        text = "${streak.currentStreak} day${if (streak.currentStreak == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Glass.colors.accentAlt
                    )
                    Text(
                        text = "Best: ${streak.longestStreak}d",
                        style = MaterialTheme.typography.labelSmall,
                        color = Glass.colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun ChallengeProgressCard(
    challenge: ChallengeDto,
    modifier: Modifier = Modifier
) {
    val target = (challenge.target ?: 0).coerceAtLeast(1)
    val ratio = (challenge.progress.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val completed = challenge.completedAt != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = challenge.title ?: challenge.challengeId.replace("_", " "),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Glass.colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            challenge.xpReward?.let { xp ->
                Surface(color = Glass.colors.surfaceRaised, shape = GlassShapes.Pill) {
                    Text(
                        text = if (completed) "Done · +$xp XP" else "+$xp XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = Glass.colors.accentAlt,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        ProgressBar(progress = ratio)
        Text(
            text = if (challenge.target != null) {
                "${challenge.progress} / ${challenge.target} completed"
            } else {
                "Progress: ${challenge.progress}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = Glass.colors.textSecondary
        )
    }
}

@Composable
fun ProgressEmptyState(
    onStartFocus: () -> Unit,
    onPlanStudy: () -> Unit,
    onAttemptQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
            .padding(GlassSpacing.CardPadding)
            .testTag("progress_empty_state"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        Text(
            text = "Your first-week dashboard is ready",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Glass.colors.textPrimary
        )
        Text(
            text = "Completed study sessions, focus runs, mood check-ins, and practice quizzes automatically populate your charts and earn XP.",
            style = MaterialTheme.typography.bodySmall,
            color = Glass.colors.textSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                PrimaryButton(text = "Start Focus", onClick = onStartFocus)
            }
            TextButton(onClick = onPlanStudy) { Text("Plan Study") }
            TextButton(onClick = onAttemptQuiz) { Text("Quizzes") }
        }
    }
}

@Composable
private fun BentoMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .glassSurface(GlassLevel.Raised, GlassShapes.Button)
            .padding(GlassSpacing.Space10),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space2)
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
    }
}

@Composable
fun LevelUnlocksCard(
    currentLevel: Int,
    unlockedIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier
) {
    FocalCard(modifier = modifier.testTag("progress_level_unlocks_card")) {
        Text(
            text = "Level Feature Unlocks",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Glass.colors.textPrimary
        )
        Spacer(Modifier.height(GlassSpacing.ItemGap))
        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
            LevelUnlockCatalog.all.forEach { reward ->
                val isUnlocked = LevelUnlockCatalog.isUnlocked(reward.id, currentLevel, unlockedIds)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glassSurface(
                            if (isUnlocked) GlassLevel.Raised else GlassLevel.Quiet,
                            GlassShapes.Button
                        )
                        .padding(GlassSpacing.Space10),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = reward.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isUnlocked) Glass.colors.textPrimary else Glass.colors.textSecondary
                        )
                        Text(
                            text = reward.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textSecondary
                        )
                    }
                    Surface(
                        color = if (isUnlocked) Glass.tokens.drawerSelectedContainer else Glass.colors.surfaceQuiet,
                        shape = GlassShapes.Pill
                    ) {
                        Text(
                            text = if (isUnlocked) "Lv ${reward.level} · Unlocked" else "Locks until Lv ${reward.level}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnlocked) Glass.colors.accentAlt else Glass.colors.textTertiary,
                            modifier = Modifier.padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space2)
                        )
                    }
                }
            }
        }
    }
}
