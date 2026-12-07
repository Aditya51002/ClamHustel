package com.example.clamhustel.feature.wellness.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassOutlinedTextFieldColors
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.flow.collectLatest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JournalScreen(
    viewModel: JournalViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenEditor: () -> Unit = {},
    onBack: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val editorState by viewModel.editorState.collectAsState()
    val savedMessage = stringResource(R.string.journal_saved)

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is JournalEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is JournalEvent.EntrySaved -> {
                    snackbarHostState.showSnackbar(savedMessage)
                    onBack()
                }
            }
        }
    }
    BackHandler(enabled = editorState.isEditing) {
        viewModel.setIsEditing(false)
        onBack()
    }

    if (editorState.isEditing) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = GlassSpacing.ScreenHorizontal)
        ) {
            TopAppBar(
                title = { Text(stringResource(R.string.journal_editor_title)) },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.setIsEditing(false)
                        onBack()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = glassTopAppBarColors()
            )
            OutlinedTextField(
                value = editorState.title,
                onValueChange = viewModel::onTitleChange,
                label = { Text(stringResource(R.string.journal_title_optional)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = GlassShapes.Button,
                colors = glassOutlinedTextFieldColors()
            )
            Spacer(Modifier.height(GlassSpacing.Space8))
            OutlinedTextField(
                value = editorState.body,
                onValueChange = viewModel::onBodyChange,
                label = { Text(stringResource(R.string.journal_body_hint)) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                minLines = 5,
                maxLines = 12,
                shape = GlassShapes.Button,
                colors = glassOutlinedTextFieldColors()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                    .padding(vertical = GlassSpacing.Space8),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    viewModel.setIsEditing(false)
                    onBack()
                }) {
                    Text(stringResource(R.string.cancel))
                }
                Spacer(Modifier.width(GlassSpacing.Space8))
                Button(
                    onClick = viewModel::saveJournal,
                    enabled = !editorState.isSaving && editorState.body.isNotBlank(),
                    modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget)
                ) {
                    if (editorState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(GlassSpacing.IconSize),
                            strokeWidth = GlassSpacing.Space2
                        )
                    } else {
                        Text(stringResource(R.string.save))
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = GlassSpacing.ScreenHorizontal)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = GlassSpacing.Space8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    stringResource(R.string.journal_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Glass.colors.textPrimary
                )
                TextButton(onClick = onOpenEditor) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(GlassSpacing.Space4))
                    Text(stringResource(R.string.journal_new_entry))
                }
            }
            StateContainer(
                state = uiState,
                onRetry = viewModel::refresh,
                isList = true,
                emptyText = stringResource(R.string.journal_empty)
            ) { entries ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = dockContentPadding(includeTopBar = false),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    items(entries, key = { it.localId }) { entry ->
                        JournalRow(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalRow(entry: JournalEntity) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = GlassSpacing.Space8)
    ) {
        Text(
            text = remember(entry.createdAt) {
                SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(entry.createdAt))
            },
            style = MaterialTheme.typography.labelMedium,
            color = Glass.colors.textSecondary
        )
        Text(
            text = entry.body.lineSequence().firstOrNull().orEmpty(),
            style = MaterialTheme.typography.bodyLarge,
            color = Glass.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (entry.crisis) {
            Text(
                stringResource(R.string.journal_priority_support),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall
            )
        }
        HorizontalDivider(color = Glass.colors.borderSubtle)
    }
}
