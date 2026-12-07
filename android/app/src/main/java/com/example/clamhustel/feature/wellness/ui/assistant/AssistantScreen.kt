package com.example.clamhustel.feature.wellness.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.glassOutlinedTextFieldColors
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onPerformAction: (String) -> Unit,
    viewModel: AssistantViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val initialScroll = viewModel.chatScrollPosition(uiState.messages.lastIndex.coerceAtLeast(0))
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScroll.first,
        initialFirstVisibleItemScrollOffset = initialScroll.second
    )
    val coroutineScope = rememberCoroutineScope()
    val sendContentDescription = stringResource(R.string.assistant_send_desc)
    var previousMessageCount by remember { mutableIntStateOf(uiState.messages.size) }
    var newMessages by remember { mutableIntStateOf(0) }
    val nearBottom by remember {
        derivedStateOf {
            val lastIndex = uiState.messages.lastIndex
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= lastIndex - 1 } ?: true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is AssistantEvent.PerformAction -> onPerformAction(event.actionType)
            }
        }
    }

    LaunchedEffect(uiState.messages.size) {
        if (previousMessageCount == uiState.messages.size) return@LaunchedEffect
        previousMessageCount = uiState.messages.size
        val lastMessageIsUser = uiState.messages.lastOrNull()?.isUser == true
        if (nearBottom || lastMessageIsUser) {
            if (uiState.messages.isNotEmpty()) listState.animateScrollToItem(uiState.messages.lastIndex)
            newMessages = 0
        } else {
            newMessages += 1
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> viewModel.saveChatScrollPosition(index, offset) }
    }

    if (uiState.isCrisis) {
        CrisisSheet(
            onNavigateToSupport = onNavigateToSupport,
            onDismiss = viewModel::dismissCrisis
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(stringResource(R.string.assistant_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(if (uiState.isLoading) R.string.assistant_status_thinking else R.string.assistant_status_ready),
                        style = MaterialTheme.typography.labelSmall,
                        color = Glass.colors.textSecondary
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
            },
            colors = glassTopAppBarColors()
        )
        HorizontalDivider(color = Glass.colors.borderSubtle)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = GlassSpacing.ScreenHorizontal),
                contentPadding = PaddingValues(vertical = GlassSpacing.ItemGap),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space10)
            ) {
                if (uiState.messages.isEmpty() && !uiState.isLoading) {
                    item(key = "assistant-empty") {
                        AssistantEmptyState(
                            onSelectPrompt = viewModel::sendQuickPrompt
                        )
                    }
                }
                items(uiState.messages, key = { it.id }) { message ->
                    MessageBubble(message)
                }
                if (uiState.isLoading) {
                    item(key = "typing") { TypingIndicator() }
                }
                if (uiState.errorMessage != null) {
                    item(key = "assistant-error") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(GlassShapes.Button)
                                .background(Glass.colors.surfaceQuiet)
                                .padding(GlassSpacing.ItemGap),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                        ) {
                            Text(
                                text = if (uiState.aiTimeout) {
                                    stringResource(R.string.ai_timeout_message)
                                } else {
                                    uiState.errorMessage.orEmpty()
                                },
                                modifier = Modifier.weight(1f),
                                color = Glass.colors.textPrimary
                            )
                            TextButton(
                                onClick = viewModel::retryLastMessage,
                                enabled = !uiState.isLoading
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
                if (uiState.suggestedActions.isNotEmpty()) {
                    item(key = "suggested-actions") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                        ) {
                            uiState.suggestedActions.forEach { action ->
                                SuggestionChip(
                                    onClick = { viewModel.onActionSelected(action) },
                                    label = { Text(actionLabel(action)) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = Glass.colors.surfaceRaised,
                                        labelColor = Glass.colors.textPrimary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (newMessages > 0) {
                TextButton(
                    onClick = {
                        if (uiState.messages.isNotEmpty()) {
                            coroutineScope.launch {
                                listState.animateScrollToItem(uiState.messages.lastIndex)
                            }
                        }
                        newMessages = 0
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Text(stringResource(R.string.assistant_new_messages))
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Glass.colors.surfaceSolid
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = Glass.colors.borderSubtle)
                Row(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                        .padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space8),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = viewModel::onInputChanged,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.assistant_placeholder)) },
                    maxLines = 3,
                    enabled = !uiState.isLoading,
                    shape = GlassShapes.Button,
                    colors = glassOutlinedTextFieldColors()
                )
                IconButton(
                    onClick = viewModel::sendMessage,
                    enabled = uiState.inputText.isNotBlank() && !uiState.isLoading,
                    modifier = Modifier
                        .size(GlassSpacing.ControlTarget)
                        .semantics {
                            contentDescription = sendContentDescription
                        }
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(GlassSpacing.IconSize),
                            strokeWidth = GlassSpacing.Space2
                        )
                    } else {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = if (uiState.inputText.isNotBlank()) Glass.colors.accent else Glass.colors.textTertiary
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun actionLabel(action: String): String = when (action) {
    "START_FOCUS" -> stringResource(R.string.assistant_action_focus)
    "OPEN_BREATHING" -> stringResource(R.string.assistant_action_breathing)
    "LOG_MOOD" -> stringResource(R.string.assistant_action_mood)
    "PLAN_STUDY" -> stringResource(R.string.assistant_action_plan)
    else -> action.replace("_", " ")
}

@Composable
private fun TypingIndicator() {
    Row(
        modifier = Modifier.padding(vertical = GlassSpacing.Space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        repeat(3) {
            Box(
                Modifier
                    .size(GlassSpacing.Space4)
                    .clip(GlassShapes.Pill)
                    .background(Glass.colors.accentMuted)
            )
        }
        Text(
            stringResource(R.string.assistant_status_thinking),
            color = Glass.colors.textSecondary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun MessageBubble(message: AssistantMessage) {
    val alignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val background = if (message.isUser) Glass.colors.accent else Glass.colors.surfaceRaised
    val foreground = if (message.isUser) Glass.colors.onAccent else Glass.colors.textPrimary

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Text(
            text = message.content,
            modifier = Modifier
                .widthIn(max = GlassSpacing.Space280)
                .clip(GlassShapes.Button)
                .background(background)
                .padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space8),
            color = foreground,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun AssistantEmptyState(onSelectPrompt: (String) -> Unit) {
    val starterPrompts = listOf(
        "Help me plan a 45-minute study block",
        "I feel overwhelmed before my exam",
        "Suggest a quick reset between sessions"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = GlassSpacing.SectionGap),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        Text(
            text = stringResource(R.string.assistant_title),
            style = MaterialTheme.typography.titleLarge,
            color = Glass.colors.textPrimary
        )
        Text(
            text = "Ask for help breaking down study goals, adjusting today's schedule, or resetting when stress builds up.",
            style = MaterialTheme.typography.bodyMedium,
            color = Glass.colors.textSecondary
        )
        starterPrompts.forEach { prompt ->
            SuggestionChip(
                onClick = { onSelectPrompt(prompt) },
                label = { Text(prompt) },
                colors = SuggestionChipDefaults.suggestionChipColors(
                    containerColor = Glass.colors.surfaceRaised,
                    labelColor = Glass.colors.textPrimary
                )
            )
        }
    }
}

@Composable
fun CrisisSheet(onNavigateToSupport: () -> Unit, onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.errorContainer)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(GlassSpacing.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            stringResource(R.string.assistant_crisis_title),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        Text(
            stringResource(R.string.assistant_crisis_message),
            color = MaterialTheme.colorScheme.onErrorContainer
        )
        Spacer(modifier = Modifier.height(GlassSpacing.Space32))
        Button(
            onClick = onNavigateToSupport,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
        ) {
            Text(stringResource(R.string.assistant_crisis_helplines))
        }
        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.assistant_crisis_back), color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}
