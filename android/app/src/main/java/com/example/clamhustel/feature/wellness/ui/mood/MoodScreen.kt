package com.example.clamhustel.feature.wellness.ui.mood

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassOutlinedTextFieldColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.flow.collectLatest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoodScreen(
    viewModel: MoodViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }
    val successMsg = stringResource(R.string.mood_logged_success)

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is MoodEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is MoodEvent.MoodLogged -> snackbarHostState.showSnackbar(successMsg)
            }
        }
    }

    StateContainer(
        state = uiState,
        onRetry = { viewModel.loadData() },
        isList = true
    ) { data ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.loadData()
                isRefreshing = false
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = GlassSpacing.ScreenHorizontal),
                contentPadding = dockContentPadding(includeTopBar = false),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
            ) {
                item {
                    Text(
                        stringResource(R.string.mood_prompt_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Glass.colors.textPrimary
                    )
                    Spacer(Modifier.height(GlassSpacing.Space8))
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                    ) {
                        val emojiDescriptions = listOf(
                            R.string.mood_emoji_1,
                            R.string.mood_emoji_2,
                            R.string.mood_emoji_3,
                            R.string.mood_emoji_4,
                            R.string.mood_emoji_5
                        )
                        val emojis = listOf("😢", "😕", "😐", "🙂", "😁")
                        emojis.forEachIndexed { index, emoji ->
                            val description = stringResource(emojiDescriptions[index])
                            FilterChip(
                                selected = data.score == index + 1,
                                onClick = { viewModel.onScoreChange(index + 1) },
                                label = { Text(emoji, style = MaterialTheme.typography.titleLarge) },
                                modifier = Modifier
                                    .heightIn(min = GlassSpacing.ControlTarget)
                                    .semantics {
                                        contentDescription = description
                                    }
                            )
                        }
                    }
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    Text(
                        stringResource(R.string.mood_tags_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = Glass.colors.textSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                    ) {
                        data.availableTags.forEach { tag ->
                            FilterChip(
                                selected = data.selectedTags.contains(tag),
                                onClick = { viewModel.toggleTag(tag) },
                                label = { Text(tag) }
                            )
                        }
                    }
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    OutlinedTextField(
                        value = data.note,
                        onValueChange = viewModel::onNoteChange,
                        label = { Text(stringResource(R.string.mood_note_hint)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        shape = GlassShapes.Button,
                        colors = glassOutlinedTextFieldColors()
                    )
                    Spacer(Modifier.height(GlassSpacing.Space8))
                    Button(
                        onClick = viewModel::logMood,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = GlassSpacing.ControlTarget),
                        enabled = !data.isLogging
                    ) {
                        if (data.isLogging) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(GlassSpacing.IconSize),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = GlassSpacing.Space2
                            )
                        } else {
                            Text(stringResource(R.string.mood_log_button))
                        }
                    }
                }

                item {
                    HorizontalDivider(color = Glass.colors.borderSubtle)
                    Text(
                        stringResource(R.string.mood_summary_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = Glass.colors.textPrimary
                    )
                    val summary = data.summary
                    val recentMoods = remember(data.history) { data.historyInLastSevenDays() }
                    if (summary == null || recentMoods.isEmpty()) {
                        Text(
                            stringResource(R.string.mood_empty_state),
                            color = Glass.colors.textSecondary
                        )
                    } else {
                        Text(
                            stringResource(R.string.mood_avg_score, summary.avg),
                            color = Glass.colors.textPrimary,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (summary.topTags.isNotEmpty()) {
                            Text(
                                stringResource(R.string.mood_top_tags, summary.topTags.joinToString(", ")),
                                color = Glass.colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Spacer(Modifier.height(GlassSpacing.Space8))
                        MoodHistoryChart(recentMoods)
                    }
                }
            }
        }
    }
}

private fun MoodContentData.historyInLastSevenDays(): List<MoodEntity> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val firstDay = today.minusDays(6)
    return history.filter { mood ->
        val date = Instant.ofEpochMilli(mood.loggedAt).atZone(zone).toLocalDate()
        date >= firstDay && date <= today
    }
}

private data class MoodDay(val label: String, val score: Float?)

@Composable
fun MoodHistoryChart(moods: List<MoodEntity>) {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEE", Locale.getDefault()) }
    val averages = remember(moods) {
        moods.groupBy { Instant.ofEpochMilli(it.loggedAt).atZone(zone).toLocalDate() }
            .mapValues { (_, entries) -> entries.map { it.score }.average().toFloat() }
    }
    val days = remember(moods) {
        (6 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            MoodDay(date.format(dateFormat), averages[date])
        }
    }
    val description = stringResource(
        R.string.mood_chart_accessibility,
        days.mapNotNull { day -> day.score?.let { "${day.label}: ${it.toInt()}" } }
            .joinToString()
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = description }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.mood_chart_axis_score),
                style = MaterialTheme.typography.labelSmall,
                color = Glass.colors.textSecondary
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(GlassSpacing.Space150),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.height(GlassSpacing.Space150),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text("5", style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
                Text("3", style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
                Text("1", style = MaterialTheme.typography.labelSmall, color = Glass.colors.textSecondary)
            }
            val colors = Glass.colors
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = GlassSpacing.Space8)
            ) {
                val yForScore: (Float) -> Float = { score ->
                    size.height * (1f - (score - 1f) / 4f)
                }
                listOf(1f, 3f, 5f).forEach { score ->
                    val y = yForScore(score)
                    drawLine(
                        colors.borderSubtle,
                        Offset(0f, y),
                        Offset(size.width, y),
                        strokeWidth = GlassSpacing.Space2.toPx()
                    )
                }
                val stepX = size.width / (days.size - 1).coerceAtLeast(1)
                val path = Path()
                var previousWasPoint = false
                days.forEachIndexed { index, day ->
                    val score = day.score
                    if (score == null) {
                        previousWasPoint = false
                    } else {
                        val point = Offset(index * stepX, yForScore(score))
                        if (previousWasPoint) path.lineTo(point.x, point.y) else path.moveTo(point.x, point.y)
                        drawCircle(colors.accent, GlassSpacing.Space4.toPx(), point)
                        previousWasPoint = true
                    }
                }
                drawPath(path, colors.accentAlt, style = Stroke(width = GlassSpacing.Space2.toPx()))
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            days.forEach { day ->
                Text(
                    day.label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = Glass.colors.textTertiary
                )
            }
        }
        Text(
            stringResource(R.string.mood_chart_axis_day),
            modifier = Modifier.align(Alignment.End),
            style = MaterialTheme.typography.labelSmall,
            color = Glass.colors.textSecondary
        )
    }
}
