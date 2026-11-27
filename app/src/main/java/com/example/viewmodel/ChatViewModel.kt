package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiGenerationConfig
import com.example.data.ai.AiModel
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.ChatErrorType
import com.example.data.ai.ChatTurn
import com.example.data.ai.ThinkingLevel
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.preferences.ChatSettings
import com.example.data.preferences.SettingsRepository
import com.example.data.preferences.ThemeMode
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "ChatViewModel"

data class StreamingState(
    val conversationId: String,
    val messageId: String,
    val isWaitingFirstToken: Boolean = true,
    val isHighThinking: Boolean = false,
    val modelId: String = AiModel.GEMINI_3_8_FLASH.modelId,
    val thinkingText: String = "",
    val contentText: String = ""
)

data class ChatErrorState(
    val conversationId: String,
    val errorType: ChatErrorType,
    val message: String,
    val failedPrompt: String
)

data class ChatUiState(
    val conversations: List<ConversationEntity> = emptyList(),
    val activeConversationId: String? = null,
    val messages: List<MessageEntity> = emptyList(),
    val settings: ChatSettings = ChatSettings(),
    val streaming: StreamingState? = null,
    val error: ChatErrorState? = null,
    val searchQuery: String = "",
    val isPreviewMode: Boolean = true,
    val snackbarMessage: String? = null
) {
    val activeConversation: ConversationEntity?
        get() = conversations.firstOrNull { it.id == activeConversationId }

    val filteredConversations: List<ConversationEntity>
        get() = if (searchQuery.isBlank()) {
            conversations
        } else {
            val q = searchQuery.trim().lowercase()
            conversations.filter { it.title.lowercase().contains(q) }
        }

    val isStreamingInActiveChat: Boolean
        get() = streaming != null && streaming.conversationId == activeConversationId

    val effectiveModel: AiModel
        get() = if (settings.highThinkingEnabled) AiModel.GEMINI_4_CARBON else settings.selectedModel
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val settingsRepository: SettingsRepository,
    private val aiRepository: AiRepository
) : ViewModel() {

    private val _activeConversationId = MutableStateFlow<String?>(null)
    private val _streaming = MutableStateFlow<StreamingState?>(null)
    private val _error = MutableStateFlow<ChatErrorState?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _snackbarMessage = MutableStateFlow<String?>(null)

    private var activeStreamJob: Job? = null

    private val conversationsFlow = chatRepository.observeConversations()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val settingsFlow = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ChatSettings())

    private val activeMessagesFlow = _activeConversationId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else chatRepository.observeMessages(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val uiFlagsFlow = combine(
        _streaming,
        _error,
        _searchQuery,
        _snackbarMessage
    ) { streaming, error, searchQuery, snackbar ->
        Quad(streaming, error, searchQuery, snackbar)
    }

    val uiState: StateFlow<ChatUiState> = combine(
        conversationsFlow,
        _activeConversationId,
        activeMessagesFlow,
        settingsFlow,
        uiFlagsFlow
    ) { conversations, activeId, messages, settings, flags ->
        ChatUiState(
            conversations = conversations,
            activeConversationId = activeId,
            messages = messages,
            settings = settings,
            streaming = flags.first,
            error = flags.second?.takeIf { it.conversationId == activeId },
            searchQuery = flags.third,
            isPreviewMode = aiRepository.isPreviewMode,
            snackbarMessage = flags.fourth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChatUiState(isPreviewMode = aiRepository.isPreviewMode)
    )

    init {
        // Restore most recent conversation automatically if available
        viewModelScope.launch {
            conversationsFlow.collect { list ->
                val currentId = _activeConversationId.value
                if (currentId != null && list.none { it.id == currentId }) {
                    _activeConversationId.value = list.firstOrNull()?.id
                }
            }
        }
    }

    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        stopGeneration(persistPartial = true)
        _error.value = null
        _activeConversationId.value = conversationId
    }

    fun startNewConversation() {
        stopGeneration(persistPartial = true)
        _error.value = null
        _activeConversationId.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _streaming.value != null) return

        viewModelScope.launch {
            _error.value = null

            val conversationId = _activeConversationId.value ?: run {
                val created = chatRepository.createConversation()
                _activeConversationId.value = created.id
                created.id
            }

            // Capture recent history BEFORE inserting the new prompt
            val historyLimit = settingsFlow.value.historyLimit
            val existingMessages = chatRepository.getMessagesOnce(conversationId)
                .filter { !it.isError }
                .takeLast(historyLimit)
                .map { ChatTurn(role = it.role, content = it.content) }

            val userMsg = MessageEntity(
                id = UUID.randomUUID().toString(),
                conversationId = conversationId,
                role = "user",
                content = text,
                timestamp = System.currentTimeMillis()
            )
            chatRepository.saveMessage(userMsg)
            chatRepository.autoTitleIfNeeded(conversationId, text)

            launchAiStream(
                conversationId = conversationId,
                history = existingMessages,
                prompt = text
            )
        }
    }

    fun stopGeneration(persistPartial: Boolean = true) {
        val currentStreaming = _streaming.value ?: return
        activeStreamJob?.cancel()
        activeStreamJob = null
        _streaming.value = null

        if (persistPartial && currentStreaming.contentText.isNotBlank()) {
            viewModelScope.launch {
                val partialMessage = MessageEntity(
                    id = currentStreaming.messageId,
                    conversationId = currentStreaming.conversationId,
                    role = "model",
                    content = currentStreaming.contentText.trimEnd() +
                        "\n\n*(Đã dừng tạo phản hồi)*",
                    thinkingContent = currentStreaming.thinkingText.takeIf { it.isNotBlank() },
                    timestamp = System.currentTimeMillis(),
                    modelUsed = currentStreaming.modelId
                )
                chatRepository.saveMessage(partialMessage)
            }
        }
    }

    fun regenerateLastResponse() {
        val conversationId = _activeConversationId.value ?: return
        if (_streaming.value != null) return

        viewModelScope.launch {
            _error.value = null
            val allMessages = chatRepository.getMessagesOnce(conversationId)
            val lastMessage = allMessages.lastOrNull() ?: return@launch

            // Remove last model message if present, then re-run on the preceding user prompt
            val remaining = if (lastMessage.role == "model") {
                chatRepository.deleteMessage(lastMessage.id)
                allMessages.dropLast(1)
            } else {
                allMessages
            }

            val lastUserMessage = remaining.lastOrNull { it.role == "user" } ?: return@launch
            val historyLimit = settingsFlow.value.historyLimit
            val priorHistory = remaining
                .dropLastWhile { it.id != lastUserMessage.id }
                .dropLast(1)
                .filter { !it.isError }
                .takeLast(historyLimit)
                .map { ChatTurn(role = it.role, content = it.content) }

            launchAiStream(
                conversationId = conversationId,
                history = priorHistory,
                prompt = lastUserMessage.content
            )
        }
    }

    fun retryFailedPrompt() {
        val currentError = _error.value ?: return
        val conversationId = currentError.conversationId
        if (_streaming.value != null) return

        viewModelScope.launch {
            _error.value = null
            val allMessages = chatRepository.getMessagesOnce(conversationId)
            val historyLimit = settingsFlow.value.historyLimit
            // Exclude the last user message since it is passed as the active prompt
            val priorHistory = allMessages
                .dropLast(1)
                .filter { !it.isError }
                .takeLast(historyLimit)
                .map { ChatTurn(role = it.role, content = it.content) }

            launchAiStream(
                conversationId = conversationId,
                history = priorHistory,
                prompt = currentError.failedPrompt
            )
        }
    }

    fun dismissError() {
        _error.value = null
    }

    private fun launchAiStream(
        conversationId: String,
        history: List<ChatTurn>,
        prompt: String
    ) {
        val settings = settingsFlow.value
        val useHighThinking = settings.highThinkingEnabled ||
            settings.selectedModel == AiModel.GEMINI_4_CARBON

        // Always enforce gemini-4-carbon + ThinkingLevel.HIGH without maxOutputTokens when Thinking Mode is active
        val effectiveModelId = if (useHighThinking) {
            AiModel.GEMINI_4_CARBON.modelId
        } else {
            settings.selectedModel.modelId
        }
        val config = AiGenerationConfig(
            modelId = effectiveModelId,
            systemInstruction = settings.systemInstruction,
            temperature = settings.temperature,
            thinkingLevel = if (useHighThinking) ThinkingLevel.HIGH else null
        )

        val responseMessageId = UUID.randomUUID().toString()
        _streaming.value = StreamingState(
            conversationId = conversationId,
            messageId = responseMessageId,
            isWaitingFirstToken = true,
            isHighThinking = useHighThinking,
            modelId = effectiveModelId
        )

        activeStreamJob = viewModelScope.launch {
            val thinkingBuffer = StringBuilder()
            val contentBuffer = StringBuilder()
            try {
                aiRepository.streamResponse(
                    history = history,
                    prompt = prompt,
                    config = config
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.ThinkingStarted -> {
                            _streaming.update { state ->
                                state?.copy(isWaitingFirstToken = true)
                            }
                        }

                        is AiStreamEvent.ThinkingDelta -> {
                            thinkingBuffer.append(event.text)
                            _streaming.update { state ->
                                state?.copy(
                                    isWaitingFirstToken = false,
                                    thinkingText = thinkingBuffer.toString()
                                )
                            }
                        }

                        is AiStreamEvent.ContentDelta -> {
                            contentBuffer.append(event.text)
                            _streaming.update { state ->
                                state?.copy(
                                    isWaitingFirstToken = false,
                                    contentText = contentBuffer.toString()
                                )
                            }
                        }

                        is AiStreamEvent.Completed -> {
                            _streaming.value = null
                            val finalEntity = MessageEntity(
                                id = responseMessageId,
                                conversationId = conversationId,
                                role = "model",
                                content = event.fullContent,
                                thinkingContent = event.fullThinking,
                                timestamp = System.currentTimeMillis(),
                                modelUsed = effectiveModelId
                            )
                            chatRepository.saveMessage(finalEntity)
                        }

                        is AiStreamEvent.Error -> {
                            _streaming.value = null
                            // Preserve any partial text generated before mid-stream error
                            if (contentBuffer.isNotBlank()) {
                                chatRepository.saveMessage(
                                    MessageEntity(
                                        id = responseMessageId,
                                        conversationId = conversationId,
                                        role = "model",
                                        content = contentBuffer.toString().trimEnd() +
                                            "\n\n*(Bị gián đoạn do lỗi)*",
                                        thinkingContent = thinkingBuffer.toString()
                                            .takeIf { it.isNotBlank() },
                                        timestamp = System.currentTimeMillis(),
                                        modelUsed = effectiveModelId
                                    )
                                )
                            }
                            _error.value = ChatErrorState(
                                conversationId = conversationId,
                                errorType = event.errorType,
                                message = event.message,
                                failedPrompt = prompt
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during AI stream", e)
                _streaming.value = null
                _error.value = ChatErrorState(
                    conversationId = conversationId,
                    errorType = ChatErrorType.UNKNOWN,
                    message = e.localizedMessage
                        ?: "Không thể hoàn tất phản hồi. Vui lòng thử lại.",
                    failedPrompt = prompt
                )
            } finally {
                if (_streaming.value?.messageId == responseMessageId) {
                    _streaming.value = null
                }
            }
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            chatRepository.renameConversation(conversationId, newTitle, isAutoTitled = false)
            showSnackbar("Đã đổi tên cuộc trò chuyện")
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                stopGeneration(persistPartial = false)
                _activeConversationId.value = null
            }
            chatRepository.deleteConversation(conversationId)
            showSnackbar("Đã xóa cuộc trò chuyện")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            stopGeneration(persistPartial = false)
            _activeConversationId.value = null
            _error.value = null
            chatRepository.clearAllHistory()
            showSnackbar("Đã xóa toàn bộ lịch sử trò chuyện")
        }
    }

    // Settings updates
    fun updateSystemInstruction(value: String) {
        viewModelScope.launch { settingsRepository.updateSystemInstruction(value) }
    }

    fun updateSelectedModel(model: AiModel) {
        viewModelScope.launch {
            settingsRepository.updateSelectedModel(model)
            if (model != AiModel.GEMINI_4_CARBON && settingsFlow.value.highThinkingEnabled) {
                settingsRepository.updateHighThinkingEnabled(false)
            }
        }
    }

    fun toggleHighThinking(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateHighThinkingEnabled(enabled)
        }
    }

    fun updateTemperature(value: Float) {
        viewModelScope.launch { settingsRepository.updateTemperature(value) }
    }

    fun updateHistoryLimit(limit: Int) {
        viewModelScope.launch { settingsRepository.updateHistoryLimit(limit) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.updateThemeMode(mode) }
    }

    fun cycleThemeQuickly(isCurrentlyDark: Boolean) {
        val nextMode = if (isCurrentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        updateThemeMode(nextMode)
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    class Factory(
        private val chatRepository: ChatRepository,
        private val settingsRepository: SettingsRepository,
        private val aiRepository: AiRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChatViewModel(chatRepository, settingsRepository, aiRepository) as T
        }
    }
}

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
