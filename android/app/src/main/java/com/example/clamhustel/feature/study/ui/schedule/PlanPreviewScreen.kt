package com.example.clamhustel.feature.study.ui.schedule

import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanPreviewScreen(
    onAccepted: () -> Unit,
    viewModel: PlanPreviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.generatePreview()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Study Plan Preview") }
            )
        },
        bottomBar = {
            Surface(tonalElevation = GlassSpacing.Space8) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(GlassSpacing.ScreenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal)
                ) {
                    OutlinedButton(
                        onClick = viewModel::regenerate,
                        modifier = Modifier.weight(1f),
                        enabled = !uiState.isLoading
                    ) {
                        Text("Regenerate")
                    }
                    Button(
                        onClick = { viewModel.acceptPreview(onAccepted) },
                        modifier = Modifier.weight(1f),
                        enabled = !uiState.isLoading && uiState.sessions.isNotEmpty()
                    ) {
                        Text("Accept Plan")
                    }
                }
            }
        },
        snackbarHost = {}
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (uiState.isLoading) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    Text(
                        stringResource(R.string.ai_loading_building_plan),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else if (uiState.sessions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No AI sessions generated.", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(GlassSpacing.ScreenHorizontal),
                    contentPadding = dockContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    itemsIndexed(uiState.sessions) { index, session ->
                        val startHour = session.startMin / 60
                        val startMinute = session.startMin % 60
                        val endMinTotal = session.startMin + session.durationMin
                        val endHour = endMinTotal / 60
                        val endMinute = endMinTotal % 60
                        val timeStr = String.format("%02d:%02d - %02d:%02d", startHour, startMinute, endHour, endMinute)

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(GlassSpacing.ScreenHorizontal),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Date: ${session.date}", style = MaterialTheme.typography.titleSmall)
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space2))
                                    Text("Time: $timeStr", style = MaterialTheme.typography.bodyMedium)
                                    session.goal?.let {
                                        Spacer(modifier = Modifier.height(GlassSpacing.Space2))
                                        Text("Goal: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                IconButton(onClick = { viewModel.removeSession(index) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
