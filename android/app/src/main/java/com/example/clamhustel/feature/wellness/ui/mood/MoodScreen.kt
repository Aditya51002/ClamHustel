package com.example.clamhustel.feature.wellness.ui.mood

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import kotlinx.coroutines.flow.collectLatest

@Composable
fun MoodScreen(
    viewModel: MoodViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()
    val moodHistory by viewModel.moodHistory.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is MoodEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is MoodEvent.MoodLogged -> snackbarHostState.showSnackbar("Mood logged successfully!")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Text("How are you feeling?", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))

            // Score selector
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
                    val isSelected = uiState.score == score
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.onScoreChange(score) },
                        label = { Text(emoji, style = MaterialTheme.typography.headlineMedium) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // Tags
            Text("Tags:", style = MaterialTheme.typography.titleMedium)
            LazyRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.availableTags) { tag ->
                    FilterChip(
                        selected = uiState.selectedTags.contains(tag),
                        onClick = { viewModel.toggleTag(tag) },
                        label = { Text(tag) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = uiState.note,
                onValueChange = viewModel::onNoteChange,
                label = { Text("Add a note (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.isLoading) {
                CircularProgressIndicator()
            } else {
                Button(onClick = viewModel::logMood, modifier = Modifier.fillMaxWidth()) {
                    Text("Log Mood")
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }

        item {
            Divider()
            Spacer(modifier = Modifier.height(16.dp))
            Text("Mood Summary (Last 7 Days)", style = MaterialTheme.typography.titleLarge)
            uiState.summary?.let { summary ->
                Text("Average Score: ${String.format("%.1f", summary.avg)} / 5", style = MaterialTheme.typography.bodyLarge)
                Text("Top Tags: ${summary.topTags.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(modifier = Modifier.height(16.dp))

            // History Chart
            if (moodHistory.isNotEmpty()) {
                Text("Recent Trend", style = MaterialTheme.typography.titleMedium)
                MoodHistoryChart(moods = moodHistory.take(14).reversed()) // show up to 14 latest, oldest first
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
            // Invert y so 5 is at top, 1 is at bottom
            val normalizedY = 1f - (mood.score - 1) / (maxScore - 1)
            val y = normalizedY * size.height

            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }

            // Draw points
            drawCircle(color = Color.Blue, radius = 4.dp.toPx(), center = Offset(x, y))
        }

        drawPath(path = path, color = Color.Cyan, style = Stroke(width = 2.dp.toPx()))
    }
}
