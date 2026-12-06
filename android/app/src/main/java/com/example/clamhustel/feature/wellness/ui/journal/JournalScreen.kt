package com.example.clamhustel.feature.wellness.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun JournalScreen(
    viewModel: JournalViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()
    val editorState by viewModel.editorState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is JournalEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is JournalEvent.EntrySaved -> snackbarHostState.showSnackbar("Journal entry saved")
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            if (!editorState.isEditing) {
                FloatingActionButton(onClick = { viewModel.setIsEditing(true) }) {
                    Icon(Icons.Default.Add, contentDescription = "Add Journal")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            if (editorState.isEditing) {
                Text("New Entry", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = editorState.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text("Title (Optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = editorState.body,
                    onValueChange = viewModel::onBodyChange,
                    label = { Text("What's on your mind?") },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    maxLines = 10
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { viewModel.setIsEditing(false) }) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = viewModel::saveJournal, enabled = !editorState.isSaving) {
                        if (editorState.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Text("Save")
                        }
                    }
                }
            } else {
                Text("Your Journal", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))
                StateContainer(
                    state = uiState,
                    onRetry = viewModel::refresh,
                    isList = true,
                    emptyText = "No journal entries yet."
                ) { journals ->
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            isRefreshing = true
                            viewModel.refresh()
                            isRefreshing = false
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(journals) { journal ->
                                JournalItem(journal)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun JournalItem(journal: JournalEntity) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            val format = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
            val dateStr = format.format(Date(journal.createdAt))

            Text(text = dateStr, style = MaterialTheme.typography.labelSmall)
            if (!journal.title.isNullOrBlank()) {
                Text(text = journal.title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = journal.body, style = MaterialTheme.typography.bodyMedium, maxLines = 3)

            if (journal.crisis) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Priority Support Recommended", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
