package com.example.clamhustel.feature.study.ui.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.SecondaryButton
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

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
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("AI study plan preview") },
                colors = glassTopAppBarColors()
            )
        },
        bottomBar = {
            Surface(color = Glass.colors.surfaceSolid) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(GlassSpacing.ScreenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    SecondaryButton(
                        text = "Regenerate",
                        onClick = viewModel::regenerate,
                        modifier = Modifier.weight(1f),
                        enabled = !uiState.isLoading
                    )
                    PrimaryButton(
                        text = "Accept plan",
                        onClick = { viewModel.acceptPreview(onAccepted) },
                        modifier = Modifier.weight(1f),
                        enabled = !uiState.isLoading && uiState.sessions.isNotEmpty()
                    )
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
                        style = MaterialTheme.typography.bodyMedium,
                        color = Glass.colors.textSecondary
                    )
                }
            } else if (uiState.sessions.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No AI sessions generated.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Glass.colors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = GlassSpacing.ScreenHorizontal),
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

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(GlassLevel.Raised, GlassShapes.Card)
                                .padding(GlassSpacing.CardPadding),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Date: ${session.date}", style = MaterialTheme.typography.titleSmall, color = Glass.colors.textPrimary)
                                Spacer(modifier = Modifier.height(GlassSpacing.Space2))
                                Text("Time: $timeStr", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textSecondary)
                                session.goal?.let {
                                    Spacer(modifier = Modifier.height(GlassSpacing.Space2))
                                    Text("Goal: $it", style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
                                }
                            }

                            IconButton(onClick = { viewModel.removeSession(index) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "Remove session",
                                    tint = Glass.colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
