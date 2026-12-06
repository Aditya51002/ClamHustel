package com.example.clamhustel.feature.study.ui.subjects

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import java.time.temporal.ChronoUnit

val PresetColors = listOf(
    "#4F46E5", // Indigo
    "#0D9488", // Teal
    "#2563EB", // Blue
    "#9333EA", // Purple
    "#D97706", // Amber
    "#E11D48", // Rose
    "#059669", // Emerald
    "#0891B2"  // Cyan
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectsScreen(
    snackbarHostState: SnackbarHostState,
    viewModel: SubjectsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openAddSheet) {
                Icon(Icons.Default.Add, contentDescription = "Add Subject")
            }
        },
        snackbarHost = {}
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (uiState.subjects.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No subjects yet. Tap + to add one.", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.subjects, key = { it.localId }) { subject ->
                        val parsedColor = remember(subject.color) {
                            try {
                                Color(AndroidColor.parseColor(subject.color))
                            } catch (_: Exception) {
                                Color.Blue
                            }
                        }

                        val daysUntilExam = remember(subject.examDate) {
                            subject.examDate?.let { millis ->
                                val examDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                                ChronoUnit.DAYS.between(LocalDate.now(), examDate)
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(parsedColor)
                                    )
                                    Column {
                                        Text(subject.name, style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            "Difficulty: ${subject.difficulty}/5" + (daysUntilExam?.let { " • Exam in $daysUntilExam days" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row {
                                    IconButton(onClick = { viewModel.openEditSheet(subject) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = {
                                        viewModel.deleteSubject(subject)
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                message = "Subject '${subject.name}' deleted",
                                                actionLabel = "Undo"
                                            )
                                        }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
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
                            if (uiState.editingSubject == null) "Add Subject" else "Edit Subject",
                            style = MaterialTheme.typography.titleLarge
                        )

                        OutlinedTextField(
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = { Text("Subject Name") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Color", style = MaterialTheme.typography.bodyMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PresetColors.forEach { hex ->
                                val color = Color(AndroidColor.parseColor(hex))
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                        .clickable { viewModel.onColorChange(hex) }
                                        .then(
                                            if (uiState.color == hex) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            else Modifier
                                        )
                                )
                            }
                        }

                        Text("Difficulty: ${uiState.difficulty}/5", style = MaterialTheme.typography.bodyMedium)
                        Slider(
                            value = uiState.difficulty.toFloat(),
                            onValueChange = { viewModel.onDifficultyChange(it.toInt()) },
                            valueRange = 1f..5f,
                            steps = 3
                        )

                        Button(
                            onClick = viewModel::saveSubject,
                            modifier = Modifier.fillMaxWidth(),
                            enabled = uiState.name.isNotBlank()
                        ) {
                            Text("Save Subject")
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
