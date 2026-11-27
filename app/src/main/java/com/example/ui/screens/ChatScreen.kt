package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.ui.components.ChatInputBar
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.ConversationDrawerContent
import com.example.ui.components.SettingsSheet
import com.example.ui.components.StreamingAssistantBubble
import com.example.ui.components.WelcomeView
import com.example.ui.theme.LocalChatColors
import com.example.viewmodel.ChatErrorState
import com.example.viewmodel.ChatUiState
import com.example.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var inputText by rememberSaveable { mutableStateOf("") }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ConversationEntity?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    // Handle system Back cleanly for open drawer or settings sheet
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            ConversationDrawerContent(
                conversations = uiState.filteredConversations,
                activeConversationId = uiState.activeConversationId,
                searchQuery = uiState.searchQuery,
                isDarkTheme = isDarkTheme,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onNewChat = {
                    viewModel.startNewConversation()
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    if (!isWideScreen) scope.launch { drawerState.close() }
                },
                onRenameRequest = { renameTarget = it },
                onDeleteRequest = { deleteTarget = it },
                onToggleTheme = { viewModel.cycleThemeQuickly(isDarkTheme) },
                onOpenSettings = {
                    if (!isWideScreen) scope.launch { drawerState.close() }
                    showSettingsSheet = true
                }
            )
        }

        val chatScaffold: @Composable () -> Unit = {
            ChatMainScaffold(
                uiState = uiState,
                isWideScreen = isWideScreen,
                isDarkTheme = isDarkTheme,
                inputText = inputText,
                snackbarHostState = snackbarHostState,
                onInputChange = { inputText = it },
                onOpenDrawer = { scope.launch { drawerState.open() } },
                onNewChat = viewModel::startNewConversation,
                onToggleTheme = { viewModel.cycleThemeQuickly(isDarkTheme) },
                onOpenSettings = { showSettingsSheet = true },
                onToggleHighThinking = viewModel::toggleHighThinking,
                onSend = {
                    val textToSend = inputText
                    inputText = ""
                    viewModel.sendMessage(textToSend)
                },
                onStop = { viewModel.stopGeneration(persistPartial = true) },
                onRegenerate = viewModel::regenerateLastResponse,
                onRetryError = viewModel::retryFailedPrompt,
                onSuggestionClick = { suggestion ->
                    if (suggestion.suggestHighThinking && !uiState.settings.highThinkingEnabled) {
                        viewModel.toggleHighThinking(true)
                    }
                    viewModel.sendMessage(suggestion.prompt)
                },
                onCopiedFeedback = { viewModel.showSnackbar("Đã sao chép vào bộ nhớ tạm") }
            )
        }

        if (isWideScreen) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.width(304.dp)
                    ) {
                        drawerContent()
                    }
                },
                content = chatScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        drawerContent()
                    }
                },
                content = chatScaffold
            )
        }
    }

    // Settings Modal Sheet
    if (showSettingsSheet) {
        SettingsSheet(
            settings = uiState.settings,
            onDismiss = { showSettingsSheet = false },
            onSystemInstructionChange = viewModel::updateSystemInstruction,
            onModelSelect = viewModel::updateSelectedModel,
            onHighThinkingToggle = viewModel::toggleHighThinking,
            onTemperatureChange = viewModel::updateTemperature,
            onHistoryLimitChange = viewModel::updateHistoryLimit,
            onThemeModeChange = viewModel::updateThemeMode,
            onClearAllHistory = viewModel::clearAllHistory
        )
    }

    // Rename Conversation Dialog
    renameTarget?.let { target ->
        var editedTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.dialog_rename_title)) },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    placeholder = { Text(stringResource(R.string.dialog_rename_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_conversation_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.renameConversation(target.id, editedTitle)
                        renameTarget = null
                    },
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Delete Conversation Confirmation Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = {
                Text("\"${target.title}\" sẽ bị xóa khỏi thiết bị. ${stringResource(R.string.dialog_delete_body)}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteConversation(target.id)
                        deleteTarget = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_conversation_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatMainScaffold(
    uiState: ChatUiState,
    isWideScreen: Boolean,
    isDarkTheme: Boolean,
    inputText: String,
    snackbarHostState: SnackbarHostState,
    onInputChange: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleHighThinking: (Boolean) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onRegenerate: () -> Unit,
    onRetryError: () -> Unit,
    onSuggestionClick: (com.example.ui.components.PromptSuggestion) -> Unit,
    onCopiedFeedback: () -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val chatColors = LocalChatColors.current

    val hasContent = uiState.messages.isNotEmpty() || uiState.isStreamingInActiveChat
    val lastAssistantId = remember(uiState.messages) {
        uiState.messages.lastOrNull { it.role == "model" }?.id
    }

    val isScrolledUp by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 1 && lastVisible < total - 2
        }
    }

    // Auto-scroll smoothly when new messages arrive or streaming updates
    LaunchedEffect(
        uiState.messages.size,
        uiState.streaming?.contentText?.length,
        uiState.streaming?.thinkingText?.length,
        uiState.error
    ) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0 && !isScrolledUp) {
            listState.scrollToItem(total - 1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        if (!isWideScreen) {
                            IconButton(
                                onClick = onOpenDrawer,
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.action_open_drawer)
                                )
                            }
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = uiState.activeConversation?.title
                                    ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (uiState.settings.highThinkingEnabled) {
                                    "gemini-4-carbon · Suy luận sâu"
                                } else {
                                    uiState.effectiveModel.displayName
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.settings.highThinkingEnabled) {
                                    chatColors.thinkingAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onNewChat,
                            modifier = Modifier.testTag("topbar_new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = stringResource(R.string.new_chat)
                            )
                        }
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("topbar_theme_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) {
                                    Icons.Outlined.LightMode
                                } else {
                                    Icons.Outlined.DarkMode
                                },
                                contentDescription = stringResource(R.string.action_toggle_theme)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("topbar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = stringResource(R.string.action_settings)
                            )
                        }
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Compact in-app notice when Firebase AI Logic is not enabled
                if (uiState.isPreviewMode) {
                    Surface(
                        color = chatColors.previewBannerContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = chatColors.previewBannerText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.firebase_preview_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = chatColors.previewBannerText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        bottomBar = {
            ChatInputBar(
                inputText = inputText,
                onInputChange = onInputChange,
                isStreaming = uiState.isStreamingInActiveChat,
                highThinkingEnabled = uiState.settings.highThinkingEnabled,
                onToggleHighThinking = onToggleHighThinking,
                onSend = onSend,
                onStop = onStop
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!hasContent && uiState.error == null) {
                WelcomeView(onSuggestionClick = onSuggestionClick)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(
                        horizontal = 14.dp,
                        vertical = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = uiState.messages,
                        key = { it.id }
                    ) { message ->
                        ChatMessageBubble(
                            message = message,
                            isLastAssistantMessage = message.id == lastAssistantId,
                            isStreamingBusy = uiState.isStreamingInActiveChat,
                            onRegenerate = onRegenerate,
                            onCopiedFeedback = onCopiedFeedback
                        )
                    }

                    val activeStream = uiState.streaming
                    if (activeStream != null &&
                        activeStream.conversationId == uiState.activeConversationId
                    ) {
                        item(key = "streaming_${activeStream.messageId}") {
                            StreamingAssistantBubble(streaming = activeStream)
                        }
                    }

                    uiState.error?.let { err ->
                        item(key = "error_banner") {
                            ChatErrorCard(
                                error = err,
                                onRetry = onRetryError
                            )
                        }
                    }
                }

                // Floating scroll-to-bottom button when user scrolls up
                AnimatedVisibility(
                    visible = isScrolledUp,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 12.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                val target = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(target)
                            }
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("scroll_to_bottom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = stringResource(R.string.scroll_to_bottom)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatErrorCard(
    error: ChatErrorState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = error.errorType.titleVi,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }

            Text(
                text = error.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("retry_error_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}
