package com.example.clamhustel.feature.wellness.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassChatComposer
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.GlassPromptPill
import com.example.clamhustel.core.designsystem.glass.GlassTopOverlayBar
import com.example.clamhustel.core.designsystem.glass.backdropGlass
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.hazeSource
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onPerformAction: (String) -> Unit,
    viewModel: AssistantViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val initialScroll = viewModel.chatScrollPosition(uiState.messages.lastIndex.coerceAtLeast(0))

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is AssistantEvent.PerformAction -> onPerformAction(event.actionType)
            }
        }
    }

    AssistantScreenContent(
        uiState = uiState,
        initialScrollIndex = initialScroll.first,
        initialScrollOffset = initialScroll.second,
        onSaveScrollPosition = viewModel::saveChatScrollPosition,
        onInputChanged = viewModel::onInputChanged,
        onSendMessage = viewModel::sendMessage,
        onSendQuickPrompt = viewModel::sendQuickPrompt,
        onRetryLastMessage = viewModel::retryLastMessage,
        onActionSelected = viewModel::onActionSelected,
        onBack = onBack,
        onNavigateToSupport = onNavigateToSupport,
        onDismissCrisis = viewModel::dismissCrisis
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreenContent(
    uiState: AssistantUiState,
    onInputChanged: (String) -> Unit,
    onSendMessage: () -> Unit,
    onSendQuickPrompt: (String) -> Unit,
    onRetryLastMessage: () -> Unit,
    onActionSelected: (String) -> Unit,
    onBack: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onDismissCrisis: () -> Unit,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScrollPosition: (Int, Int) -> Unit = { _, _ -> }
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )
    val coroutineScope = rememberCoroutineScope()
    val sendContentDescription = stringResource(R.string.assistant_send_desc)
    val assistantHazeState = remember { HazeState() }
    val density = LocalDensity.current

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val imeOrNavBottom = WindowInsets.ime.union(WindowInsets.navigationBars).asPaddingValues().calculateBottomPadding()
    var topBarHeightDp by remember { mutableStateOf(0.dp) }
    var composerHeightDp by remember { mutableStateOf(0.dp) }
    val topListPadding = (if (topBarHeightDp > 0.dp) topBarHeightDp else statusTop + GlassSpacing.TopBarContentHeight) + GlassSpacing.ItemGap
    val bottomListPadding = (if (composerHeightDp > 0.dp) composerHeightDp else 84.dp + imeOrNavBottom) + GlassSpacing.Space10

    var previousMessageCount by remember { mutableIntStateOf(uiState.messages.size) }
    var newMessages by remember { mutableIntStateOf(0) }
    val nearBottom by remember {
        derivedStateOf {
            val lastIndex = uiState.messages.lastIndex
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= lastIndex - 1 } ?: true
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
            .collect { (index, offset) -> onSaveScrollPosition(index, offset) }
    }

    if (uiState.isCrisis) {
        CrisisSheet(
            onNavigateToSupport = onNavigateToSupport,
            onDismiss = onDismissCrisis
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("assistant_screen_root")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(assistantHazeState)
                .padding(horizontal = GlassSpacing.ScreenHorizontal)
                .testTag("assistant_messages_list"),
            contentPadding = PaddingValues(top = topListPadding, bottom = bottomListPadding),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space10)
        ) {
            if (uiState.messages.isEmpty() && !uiState.isLoading) {
                item(key = "assistant-empty") {
                    AssistantEmptyState(onSelectPrompt = onSendQuickPrompt)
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
                            .glassSurface(GlassLevel.Quiet, GlassShapes.Button)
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
                            onClick = onRetryLastMessage,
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
                            GlassPromptPill(
                                text = actionLabel(action),
                                onClick = { onActionSelected(action) }
                            )
                        }
                    }
                }
            }
        }

        GlassTopOverlayBar(
            title = stringResource(R.string.assistant_title),
            subtitle = stringResource(
                if (uiState.isLoading) R.string.assistant_status_thinking else R.string.assistant_status_ready
            ),
            hazeState = assistantHazeState,
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { size ->
                    topBarHeightDp = with(density) { size.height.toDp() }
                }
                .testTag("assistant_top_bar")
        )

        if (newMessages > 0) {
            GlassPromptPill(
                text = stringResource(R.string.assistant_new_messages),
                onClick = {
                    if (uiState.messages.isNotEmpty()) {
                        coroutineScope.launch {
                            listState.animateScrollToItem(uiState.messages.lastIndex)
                        }
                    }
                    newMessages = 0
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomListPadding)
                    .backdropGlass(assistantHazeState, GlassShapes.Pill)
            )
        }

        GlassChatComposer(
            value = uiState.inputText,
            onValueChange = onInputChanged,
            placeholder = stringResource(R.string.assistant_placeholder),
            onSend = onSendMessage,
            sendContentDescription = sendContentDescription,
            isLoading = uiState.isLoading,
            hazeState = assistantHazeState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { size ->
                    composerHeightDp = with(density) { size.height.toDp() }
                }
        )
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
        modifier = Modifier
            .clip(GlassShapes.Pill)
            .background(Glass.tokens.assistantBubbleFill, GlassShapes.Pill)
            .border(GlassSpacing.Space1, Glass.tokens.assistantBubbleBorder, GlassShapes.Pill)
            .padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space8),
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
    val tokens = Glass.tokens
    val colors = Glass.colors
    val alignment = if (message.isUser) Alignment.CenterEnd else Alignment.CenterStart
    val shape = if (message.isUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
    }
    val foreground = if (message.isUser) colors.onAccent else colors.textPrimary
    val bubbleModifier = if (message.isUser) {
        Modifier
            .widthIn(max = GlassSpacing.Space280)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tokens.userBubbleStart, tokens.userBubbleEnd)), shape)
            .border(GlassSpacing.Space1, tokens.userBubbleBorder, shape)
    } else {
        Modifier
            .widthIn(max = GlassSpacing.Space280)
            .clip(shape)
            .background(tokens.assistantBubbleFill, shape)
            .border(GlassSpacing.Space1, tokens.assistantBubbleBorder, shape)
    }

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Text(
            text = message.content,
            modifier = bubbleModifier.padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.Space10),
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
        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
            starterPrompts.forEach { prompt ->
                GlassPromptPill(
                    text = prompt,
                    onClick = { onSelectPrompt(prompt) }
                )
            }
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
        Spacer(Modifier.height(GlassSpacing.ItemGap))
        Text(
            stringResource(R.string.assistant_crisis_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
        Spacer(Modifier.height(GlassSpacing.SectionGap))
        Button(onClick = onNavigateToSupport, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.assistant_crisis_helplines))
        }
        Spacer(Modifier.height(GlassSpacing.Space8))
        TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.assistant_crisis_back), color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}
