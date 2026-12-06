package com.example.clamhustel.feature.study.ui.tasks

import android.graphics.Color as AndroidColor
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    snackbarHostState: SnackbarHostState,
    viewModel: TasksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM dd") }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openAddSheet) {
                Icon(Icons.Default.Add, contentDescription = "Add Task")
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
            // Filter chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TaskFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = uiState.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(filter.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Subject filter row
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedSubjectId == null,
                        onClick = { viewModel.setSubjectFilter(null) },
                        label = { Text("All Subjects") }
                    )
                }
                items(uiState.subjects, key = { it.localId }) { subject ->
                    val subId = subject.remoteId ?: subject.localId.toString()
                    FilterChip(
                        selected = uiState.selectedSubjectId == subId,
                        onClick = { viewModel.setSubjectFilter(subId) },
                        label = { Text(subject.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No tasks found.", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.tasks, key = { it.localId }) { task ->
                        val subject = uiState.subjects.find {
                            it.remoteId == task.subjectId || it.localId.toString() == task.subjectId
                        }
                        val subjectColor = remember(subject?.color) {
                            try {
                                Color(AndroidColor.parseColor(subject?.color ?: "#4F46E5"))
                            } catch (_: Exception) {
                                Color.Blue
                            }
                        }

                        val dueDateStr = task.dueAt?.let { millis ->
                            Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)
                        } ?: "No due date"

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Checkbox(
                                            checked = task.status == "done",
                                            onCheckedChange = { viewModel.toggleTaskComplete(task) }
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
                                                    task.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = if (task.status == "done") MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                "Due: $dueDateStr • Priority: ${task.priority} • ${task.estimatedMin}m",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Row {
                                        IconButton(onClick = { viewModel.openEditSheet(task) }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                                        }
                                        IconButton(onClick = {
                                            viewModel.deleteTask(task)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    message = "Task '${task.title}' deleted",
                                                    actionLabel = "Undo"
                                                )
                                            }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                                        }
                                    }
                                }

                                // +XP Animation badge
                                AnimatedVisibility(
                                    visible = uiState.animatingXpTaskId == task.localId,
                                    enter = fadeIn() + scaleIn(),
                                    exit = fadeOut() + scaleOut()
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape,
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) {
                                        Text(
                                            "+20 XP!",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isSheetOpen) {
                ModalBottomSheet(onDismissRequest = viewModel::closeSheet) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            if (uiState.editingTask == null) "Add Task" else "Edit Task",
                            style = MaterialTheme.typography.titleLarge
                        )

                        OutlinedTextField(
                            value = uiState.title,
                            onValueChange = viewModel::onTitleChange,
                            label = { Text("Task Title") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Subject dropdown selection
                        Text("Subject", style = MaterialTheme.typography.bodyMedium)
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = uiState.subjectId == null,
                                    onClick = { viewModel.onSubjectSelected(null) },
                                    label = { Text("None") }
                                )
                            }
                            items(uiState.subjects, key = { it.localId }) { subject ->
                                val subId = subject.remoteId ?: subject.localId.toString()
                                FilterChip(
                                    selected = uiState.subjectId == subId,
                                    onClick = { viewModel.onSubjectSelected(subId) },
                                    label = { Text(subject.name) }
                                )
                            }
                        }

                        // Priority selection
                        Text("Priority", style = MaterialTheme.typography.bodyMedium)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("low", "med", "high").forEach { pri ->
                                FilterChip(
                                    selected = uiState.priority == pri,
                                    onClick = { viewModel.onPriorityChange(pri) },
                                    label = { Text(pri.uppercase()) }
                                )
                            }
                        }

                        Text("Estimated Minutes: ${uiState.estimatedMin}", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = uiState.estimatedMin.toFloat(),
                            onValueChange = { viewModel.onEstimatedMinChange(it.toInt()) },
                            valueRange = 10f..120f,
                            steps = 11
                        )

                        Button(
                            onClick = viewModel::saveTask,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = uiState.title.isNotBlank()
                        ) {
                            Text("Save Task")
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
