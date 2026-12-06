package com.example.clamhustel.feature.wellness.ui.mood

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import kotlinx.coroutines.flow.collectLatest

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
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Text(stringResource(R.string.mood_prompt_title), style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        (1..5).forEach { score ->
                            val emoji = when(score) {
                                1 -> "😢"
                                2 -> "😕"
                                3 -> "😐"
                                4 -> "🙂"
                                5 -> "😁"
                                else -> ""
                            }
                            val isSelected = data.score == score
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.onScoreChange(score) },
                                label = { Text(emoji, style = MaterialTheme.typography.headlineMedium) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(stringResource(R.string.mood_tags_title), style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        data.availableTags.forEach { tag ->
                            FilterChip(
                                selected = data.selectedTags.contains(tag),
                                onClick = { viewModel.toggleTag(tag) },
                                label = { Text(tag) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = data.note,
                        onValueChange = viewModel::onNoteChange,
                        label = { Text(stringResource(R.string.mood_note_hint)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = viewModel::logMood,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !data.isLogging
                    ) {
                        if (data.isLogging) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(stringResource(R.string.mood_log_button))
                        }
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }

                item {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.mood_summary_title), style = MaterialTheme.typography.titleLarge)

                    val summary = data.summary
                    val hasEntries = data.history.isNotEmpty() || (summary != null && summary.avg > 0.0)

                    if (!hasEntries || summary == null) {
                        Text(stringResource(R.string.mood_empty_state), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Text(stringResource(R.string.mood_avg_score, String.format("%.1f", summary.avg)), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.mood_top_tags, summary.topTags.joinToString(", ")), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    if (hasEntries && data.history.isNotEmpty()) {
                        Text(stringResource(R.string.mood_recent_trend), style = MaterialTheme.typography.titleMedium)
                        MoodHistoryChart(moods = data.history.take(14).reversed())
                    }
                }
            }
        }
    }
}

@Composable
fun MoodHistoryChart(moods: List<MoodEntity>) {
    Canvas(modifier = Modifier
        .fillMaxWidth()
        .height(150.dp)
        .padding(16.dp)) {

        if (moods.isEmpty()) return@Canvas

        val maxScore = 5f
        val widthPerItem = size.width / (moods.size - 1).coerceAtLeast(1)
        val path = Path()

        moods.forEachIndexed { index, mood ->
            val x = index * widthPerItem
            val normalizedY = 1f - (mood.score - 1) / (maxScore - 1)
            val y = normalizedY * size.height

            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }

            drawCircle(color = Color.Blue, radius = 4.dp.toPx(), center = Offset(x, y))
        }

        drawPath(path = path, color = Color.Cyan, style = Stroke(width = 2.dp.toPx()))
    }
}
