package com.example.clamhustel.feature.study.ui.schedule

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    onNavigateToAvailability: () -> Unit,
    onNavigateToPreview: () -> Unit,
    onStartSession: (StudySessionEntity) -> Unit,
    snackbarHostState: SnackbarHostState,
    viewModel: PlanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showFabMenu by remember { mutableStateOf(false) }

    val days = remember {
        val today = LocalDate.now()
        (-3..3).map { today.plusDays(it.toLong()) }
    }

    Scaffold(
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { showFabMenu = !showFabMenu }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Options")
                }
                DropdownMenu(
                    expanded = showFabMenu,
                    onDismissRequest = { showFabMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Add Manual Session") },
                        onClick = {
                            showFabMenu = false
                            viewModel.openAddSheet()
                        },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                    )
                    DropdownMenuItem(
                        text = { Text("Plan with AI Availability") },
                        onClick = {
                            showFabMenu = false
                            onNavigateToAvailability()
                        },
                        leadingIcon = { Icon(Icons.Default.Create, contentDescription = null) }
                    )
                }
            }
        },
        snackbarHost = {}
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            // Week strip (7 days)
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(days) { date ->
                    val isSelected = date == uiState.selectedDate
                    val dayOfWeek = date.dayOfWeek.name.take(3)
                    val dayNum = date.dayOfMonth

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { viewModel.setSelectedDate(date) },
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                dayOfWeek,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                dayNum.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No study sessions for this date.", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.sessions, key = { it.localId }) { session ->
                        val subject = uiState.subjects.find {
                            it.remoteId == session.subjectId || it.localId.toString() == session.subjectId
                        }
                        val subjectColor = remember(subject?.color) {
                            try {
                                Color(AndroidColor.parseColor(subject?.color ?: "#4F46E5"))
                            } catch (_: Exception) {
                                Color.Blue
                            }
                        }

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
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Checkbox(
                                        checked = session.done,
                                        onCheckedChange = { viewModel.toggleSessionDone(session) }
                                    )
                                    Column {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(subjectColor)
                                            )
                                            Text(
                                                subject?.name ?: "Study Session",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            timeStr + (session.goal?.let { " • $it" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        onClick = { onStartSession(session) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Start", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Start")
                                    }
                                    IconButton(onClick = { viewModel.deleteSession(session) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isAddSheetOpen) {
                ModalBottomSheet(onDismissRequest = viewModel::closeAddSheet) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text("Add Study Session", style = MaterialTheme.typography.titleLarge)

                        // Subject selection
                        Text("Subject", style = MaterialTheme.typography.bodyMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.subjects, key = { it.localId }) { subject ->
                                val subId = subject.remoteId ?: subject.localId.toString()
                                FilterChip(
                                    selected = uiState.subjectId == subId,
                                    onClick = { viewModel.onSubjectChange(subId) },
                                    label = { Text(subject.name) }
                                )
                            }
                        }

                        Text("Start Time (Minutes from midnight): ${uiState.startMin}", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = uiState.startMin.toFloat(),
                            onValueChange = { viewModel.onStartMinChange(it.toInt()) },
                            valueRange = 0f..1400f,
                            steps = 28
                        )

                        Text("Duration (Minutes): ${uiState.durationMin}", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = uiState.durationMin.toFloat(),
                            onValueChange = { viewModel.onDurationChange(it.toInt()) },
                            valueRange = 15f..180f,
                            steps = 10
                        )

                        OutlinedTextField(
                            value = uiState.goal,
                            onValueChange = viewModel::onGoalChange,
                            label = { Text("Goal / Topic (optional)") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (uiState.overlapError != null) {
                            Text(
                                uiState.overlapError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        Button(
                            onClick = viewModel::saveManualSession,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = uiState.subjectId.isNotBlank()
                        ) {
                            Text("Save Session")
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
