package com.balloon.vault.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.balloon.vault.data.local.ChatEntity
import com.balloon.vault.data.local.FolderWithCount
import com.balloon.vault.data.local.MessageEntity
import com.balloon.vault.data.local.PrepromptEntity
import com.balloon.vault.data.local.SavedCardWithChat
import com.balloon.vault.data.local.TokenUsageSummary
import com.balloon.vault.data.remote.GeminiApiException
import com.balloon.vault.data.remote.GeminiStreamEvent
import com.balloon.vault.data.remote.TokenValidationResult
import com.balloon.vault.data.repository.BalloonRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// --- 1. Onboarding ViewModel ---
class OnboardingViewModel(
    private val repository: BalloonRepository
) : ViewModel() {

    private val _apiKeyInput = MutableStateFlow("")
    val apiKeyInput: StateFlow<String> = _apiKeyInput.asStateFlow()

    private val _validationState = MutableStateFlow<TokenValidationResult>(TokenValidationResult.Idle)
    val validationState: StateFlow<TokenValidationResult> = _validationState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private var debounceJob: Job? = null

    fun onKeyChanged(newKey: String, immediateValidate: Boolean = false) {
        _apiKeyInput.value = newKey
        debounceJob?.cancel()
        val trimmed = newKey.trim()
        if (trimmed.isEmpty()) {
            _validationState.value = TokenValidationResult.Idle
            return
        }
        if (trimmed.length < 14 && !immediateValidate) {
            _validationState.value = TokenValidationResult.Idle
            return
        }
        debounceJob = viewModelScope.launch {
            if (!immediateValidate) delay(450L)
            _validationState.value = TokenValidationResult.Validating
            _validationState.value = repository.validateApiKey(trimmed)
        }
    }

    fun connectAndSave(onSuccess: () -> Unit) {
        val trimmed = _apiKeyInput.value.trim()
        if (trimmed.length < 12 || _isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            val currentValidation = _validationState.value
            val result = if (currentValidation is TokenValidationResult.Valid ||
                currentValidation is TokenValidationResult.RateLimited
            ) {
                currentValidation
            } else {
                _validationState.value = TokenValidationResult.Validating
                repository.validateApiKey(trimmed).also { _validationState.value = it }
            }

            if (result is TokenValidationResult.Valid || result is TokenValidationResult.RateLimited) {
                repository.saveApiKey(trimmed)
                _isSaving.value = false
                onSuccess()
            } else {
                _isSaving.value = false
            }
        }
    }
}

// --- 2. Vault Sidebar & Folder ViewModel ---
class VaultViewModel(
    private val repository: BalloonRepository
) : ViewModel() {

    val foldersWithCounts: StateFlow<List<FolderWithCount>> = repository.observeFoldersWithCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentChats: StateFlow<List<ChatEntity>> = repository.observeChats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preprompts: StateFlow<List<PrepromptEntity>> = repository.observePreprompts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isSidebarOpen = MutableStateFlow(false)
    val isSidebarOpen: StateFlow<Boolean> = _isSidebarOpen.asStateFlow()

    private val _isCategoriesExpanded = MutableStateFlow(false)
    val isCategoriesExpanded: StateFlow<Boolean> = _isCategoriesExpanded.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchChatsResult = MutableStateFlow<List<ChatEntity>>(emptyList())
    val searchChatsResult: StateFlow<List<ChatEntity>> = _searchChatsResult.asStateFlow()

    private val _searchCardsResult = MutableStateFlow<List<SavedCardWithChat>>(emptyList())
    val searchCardsResult: StateFlow<List<SavedCardWithChat>> = _searchCardsResult.asStateFlow()

    private var searchJob: Job? = null

    fun setSidebarOpen(open: Boolean) {
        _isSidebarOpen.value = open
    }

    fun toggleCategoriesExpanded() {
        _isCategoriesExpanded.value = !_isCategoriesExpanded.value
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchChatsResult.value = emptyList()
            _searchCardsResult.value = emptyList()
            return
        }
        searchJob = viewModelScope.launch {
            delay(160L)
            val (chats, cards) = repository.searchVault(query)
            _searchChatsResult.value = chats
            _searchCardsResult.value = cards
        }
    }

    fun observeFolder(folderId: Long) = repository.observeFolderById(folderId)
    fun observeFolderCards(folderId: Long) = repository.observeSavedCardsForFolder(folderId)

    private val _pendingFocusFolderSearch = MutableStateFlow(false)
    val pendingFocusFolderSearch: StateFlow<Boolean> = _pendingFocusFolderSearch.asStateFlow()

    fun requestFocusFolderSearch() {
        _pendingFocusFolderSearch.value = true
    }

    fun consumeFocusFolderSearch() {
        _pendingFocusFolderSearch.value = false
    }

    fun createFolder(
        name: String,
        stickerKey: String,
        cardThemeKey: String,
        glassTintKey: String,
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val id = repository.createFolder(name, stickerKey, cardThemeKey, glassTintKey)
            onCreated(id)
        }
    }

    fun updateFolderDetails(folderId: Long, name: String, description: String) {
        viewModelScope.launch {
            repository.updateFolderDetails(folderId, name, description)
        }
    }

    fun updateFolderTheme(folderId: Long, themeKey: String) {
        viewModelScope.launch {
            repository.updateFolderTheme(folderId, themeKey)
        }
    }

    fun deleteFolder(folderId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteFolder(folderId)
            onDeleted()
        }
    }
}

// --- 3. Active Chat ViewModel (Lazy DB creation — never inserts empty "New Chat" rows!) ---
sealed class ChatErrorBanner {
    data class RateLimit(val message: String) : ChatErrorBanner()
    data class InvalidKey(val message: String) : ChatErrorBanner()
    data class General(val message: String) : ChatErrorBanner()
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: BalloonRepository
) : ViewModel() {

    private val _activeChatId = MutableStateFlow(0L)
    val activeChatId: StateFlow<Long> = _activeChatId.asStateFlow()

    // Draft settings used before the first message of a fresh chat is sent
    private val _draftAttachedFolderId = MutableStateFlow<Long?>(null)
    val draftAttachedFolderId: StateFlow<Long?> = _draftAttachedFolderId.asStateFlow()

    private val _draftPrepromptId = MutableStateFlow<Long?>(null)
    val draftPrepromptId: StateFlow<Long?> = _draftPrepromptId.asStateFlow()

    private val _draftMaxOutputTokens = MutableStateFlow(2048)
    val draftMaxOutputTokens: StateFlow<Int> = _draftMaxOutputTokens.asStateFlow()

    private val _draftPersistentContext = MutableStateFlow(true)
    val draftPersistentContext: StateFlow<Boolean> = _draftPersistentContext.asStateFlow()

    private val _pendingScrollMessageId = MutableStateFlow<Long?>(null)
    val pendingScrollMessageId: StateFlow<Long?> = _pendingScrollMessageId.asStateFlow()

    private val _pendingHighlightTarget = MutableStateFlow<Pair<Long?, String>?>(null)
    val pendingHighlightTarget: StateFlow<Pair<Long?, String>?> = _pendingHighlightTarget.asStateFlow()

    val currentChat: StateFlow<ChatEntity?> = _activeChatId
        .flatMapLatest { id -> if (id > 0L) repository.observeChatById(id) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val messages: StateFlow<List<MessageEntity>> = _activeChatId
        .flatMapLatest { id -> if (id > 0L) repository.observeMessagesForChat(id) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val foldersWithCounts: StateFlow<List<FolderWithCount>> = repository.observeFoldersWithCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val preprompts: StateFlow<List<PrepromptEntity>> = repository.observePreprompts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Per-chat background streaming maps so switching chats NEVER cancels an in-flight response!
    private val activeStreamJobs = mutableMapOf<Long, Job>()
    private val _streamingByChat = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val _errorsByChat = MutableStateFlow<Map<Long, ChatErrorBanner>>(emptyMap())

    val streamingText: StateFlow<String?> = combine(_activeChatId, _streamingByChat) { id, map ->
        if (id > 0L) map[id] else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isStreaming: StateFlow<Boolean> = combine(_activeChatId, _streamingByChat) { id, map ->
        id > 0L && map.containsKey(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val errorBanner: StateFlow<ChatErrorBanner?> = combine(_activeChatId, _errorsByChat) { id, map ->
        if (id > 0L) map[id] else null
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _transientFeedback = MutableStateFlow<String?>(null)
    val transientFeedback: StateFlow<String?> = _transientFeedback.asStateFlow()

    fun openExistingChat(
        chatId: Long,
        scrollToMessageId: Long? = null,
        highlightSnippet: String? = null
    ) {
        if (chatId <= 0L) {
            startFreshChat(null)
            return
        }
        // Do NOT cancel active streams in other chats — let them finish & save in background!
        if (_activeChatId.value != chatId) {
            _activeChatId.value = chatId
        }
        _pendingScrollMessageId.value = scrollToMessageId
        val cleanSnippet = highlightSnippet?.trim()?.takeIf { it.isNotEmpty() }
        _pendingHighlightTarget.value = if (cleanSnippet != null) {
            scrollToMessageId to cleanSnippet
        } else {
            null
        }
    }

    fun consumePendingScrollMessageId() {
        _pendingScrollMessageId.value = null
    }

    fun consumePendingHighlightTarget() {
        _pendingHighlightTarget.value = null
    }

    /**
     * Switches to a clean empty chat draft WITHOUT cancelling background streams in other chats
     * and WITHOUT inserting a dummy "New Chat" row into SQLite.
     */
    fun startFreshChat(attachedFolderId: Long? = null) {
        _activeChatId.value = 0L
        _draftAttachedFolderId.value = attachedFolderId
        _draftMaxOutputTokens.value = repository.defaultMaxOutputTokens.value
        _draftPersistentContext.value = true
        _pendingScrollMessageId.value = null
    }

    fun sendMessage(userPrompt: String, replyExcerpt: String? = null) {
        val trimmed = userPrompt.trim()
        val currentId = _activeChatId.value
        if (trimmed.isEmpty() || (currentId > 0L && _streamingByChat.value.containsKey(currentId))) return

        val finalMessage = if (!replyExcerpt.isNullOrBlank()) {
            val cleanExcerpt = replyExcerpt.trim().replace(Regex("\\s+"), " ").take(280)
            "Regarding \"$cleanExcerpt\":\n\n$trimmed"
        } else {
            trimmed
        }

        viewModelScope.launch {
            var chatId = _activeChatId.value
            if (chatId <= 0L) {
                chatId = repository.createNewChat(
                    attachedFolderId = _draftAttachedFolderId.value,
                    activePrepromptId = _draftPrepromptId.value,
                    maxOutputTokens = _draftMaxOutputTokens.value,
                    persistentContext = _draftPersistentContext.value
                )
                _activeChatId.value = chatId
            }
            _errorsByChat.update { it - chatId }
            repository.recordUserMessage(chatId, finalMessage)
            startStreamingTurn(chatId)
        }
    }

    fun editUserMessageAndReask(messageId: Long, newContent: String) {
        val chatId = _activeChatId.value
        val trimmed = newContent.trim()
        if (chatId <= 0L || trimmed.isEmpty() || _streamingByChat.value.containsKey(chatId)) return
        viewModelScope.launch {
            _errorsByChat.update { it - chatId }
            repository.editUserMessageAndTruncate(chatId, messageId, trimmed)
            startStreamingTurn(chatId)
        }
    }

    fun retryLastTurn() {
        val chatId = _activeChatId.value
        if (chatId <= 0L || _streamingByChat.value.containsKey(chatId)) return
        _errorsByChat.update { it - chatId }
        startStreamingTurn(chatId)
    }

    /**
     * Cancels streaming ONLY for the currently viewed chat (leaves any other chats generating).
     */
    fun cancelStreaming() {
        val chatId = _activeChatId.value
        if (chatId <= 0L) return
        activeStreamJobs.remove(chatId)?.cancel()
        val partial = _streamingByChat.value[chatId]
        _streamingByChat.update { it - chatId }
        if (!partial.isNullOrBlank()) {
            viewModelScope.launch {
                repository.saveCompletedAssistantMessage(chatId, partial, tokensUsed = 0)
            }
        }
    }

    private fun startStreamingTurn(chatId: Long) {
        activeStreamJobs.remove(chatId)?.cancel()
        _streamingByChat.update { it + (chatId to "") }

        val job = viewModelScope.launch {
            val flow = runCatching { repository.buildAndStreamResponse(chatId) }
                .getOrElse { err ->
                    _streamingByChat.update { it - chatId }
                    activeStreamJobs.remove(chatId)
                    _errorsByChat.update {
                        it + (chatId to ChatErrorBanner.General(err.localizedMessage ?: "Failed to build request"))
                    }
                    return@launch
                }

            flow.catch { throwable ->
                val partial = _streamingByChat.value[chatId]
                if (!partial.isNullOrBlank()) {
                    repository.saveCompletedAssistantMessage(chatId, partial, tokensUsed = 0)
                }
                _streamingByChat.update { it - chatId }
                activeStreamJobs.remove(chatId)
                val banner = when (throwable) {
                    is GeminiApiException.RateLimited -> ChatErrorBanner.RateLimit(throwable.message)
                    is GeminiApiException.InvalidApiKey -> ChatErrorBanner.InvalidKey(throwable.message)
                    else -> ChatErrorBanner.General(throwable.message ?: "Connection failed")
                }
                _errorsByChat.update { it + (chatId to banner) }
            }.collect { event ->
                when (event) {
                    is GeminiStreamEvent.PartialText -> {
                        _streamingByChat.update { it + (chatId to event.accumulatedText) }
                    }
                    is GeminiStreamEvent.Completed -> {
                        val finalAnswer = event.fullText.ifBlank {
                            _streamingByChat.value[chatId].orEmpty()
                        }
                        _streamingByChat.update { it - chatId }
                        activeStreamJobs.remove(chatId)
                        if (finalAnswer.isNotBlank()) {
                            repository.saveCompletedAssistantMessage(
                                chatId = chatId,
                                content = finalAnswer,
                                tokensUsed = event.totalTokensUsed,
                                promptTokens = event.promptTokens,
                                outputTokens = event.outputTokens
                            )
                        }
                    }
                }
            }
        }
        activeStreamJobs[chatId] = job
    }

    fun dismissErrorBanner() {
        val chatId = _activeChatId.value
        if (chatId > 0L) {
            _errorsByChat.update { it - chatId }
        }
    }

    fun clearTransientFeedback() {
        _transientFeedback.value = null
    }

    fun updateTokenLimit(tokens: Int) {
        val clamped = tokens.coerceIn(256, 8192)
        val id = _activeChatId.value
        if (id <= 0L) {
            _draftMaxOutputTokens.value = clamped
        } else {
            viewModelScope.launch {
                repository.updateChatSettings(chatId = id, maxOutputTokens = clamped)
            }
        }
    }

    fun updatePersistentContext(enabled: Boolean) {
        val id = _activeChatId.value
        if (id <= 0L) {
            _draftPersistentContext.value = enabled
        } else {
            viewModelScope.launch {
                repository.updateChatSettings(chatId = id, persistentContext = enabled)
            }
        }
    }

    fun selectPreprompt(prepromptId: Long?) {
        val id = _activeChatId.value
        if (id <= 0L) {
            _draftPrepromptId.value = if (_draftPrepromptId.value == prepromptId) null else prepromptId
        } else {
            viewModelScope.launch {
                val current = currentChat.value?.activePrepromptId
                val next = if (current == prepromptId) null else prepromptId
                repository.updateChatSettings(chatId = id, activePrepromptId = next)
            }
        }
    }

    fun attachFolderToChat(folderId: Long?) {
        val id = _activeChatId.value
        if (id <= 0L) {
            _draftAttachedFolderId.value = folderId
        } else {
            viewModelScope.launch {
                repository.updateChatSettings(chatId = id, attachedFolderId = folderId)
            }
        }
    }

    fun setMessageFeedback(messageId: Long, targetFeedback: Int) {
        viewModelScope.launch {
            val existing = messages.value.firstOrNull { it.id == messageId }?.feedback ?: 0
            val next = if (existing == targetFeedback) 0 else targetFeedback
            repository.updateMessageFeedback(messageId, next)
        }
    }

    fun saveItemToFolder(
        folderId: Long,
        folderName: String,
        sourceMessageId: Long?,
        content: String,
        explicitType: String? = null
    ) {
        val chatId = _activeChatId.value
        if (chatId <= 0L || content.isBlank()) return
        viewModelScope.launch {
            repository.saveCardToFolder(
                folderId = folderId,
                sourceChatId = chatId,
                sourceMessageId = sourceMessageId,
                rawContent = content,
                explicitType = explicitType
            )
            _transientFeedback.value = "Saved to $folderName"
        }
    }

    fun saveClippedImageToFolder(
        folderId: Long,
        folderName: String,
        sourceMessageId: Long?,
        title: String,
        ocrText: String,
        imagePath: String,
        sourceUrl: String
    ) {
        val chatId = _activeChatId.value
        viewModelScope.launch {
            repository.saveClippedImageCard(
                folderId = folderId,
                sourceChatId = chatId,
                sourceMessageId = sourceMessageId,
                title = title,
                ocrText = ocrText,
                imagePath = imagePath,
                sourceUrl = sourceUrl
            )
            _transientFeedback.value = "Clip saved to $folderName"
        }
    }

    fun createFolderAndSavePending(
        name: String,
        stickerKey: String,
        cardThemeKey: String,
        glassTintKey: String,
        pendingContent: String?,
        pendingMessageId: Long?,
        pendingType: String?
    ) {
        val chatId = _activeChatId.value
        viewModelScope.launch {
            val folderId = repository.createFolder(name, stickerKey, cardThemeKey, glassTintKey)
            if (!pendingContent.isNullOrBlank() && chatId > 0L) {
                repository.saveCardToFolder(
                    folderId = folderId,
                    sourceChatId = chatId,
                    sourceMessageId = pendingMessageId,
                    rawContent = pendingContent,
                    explicitType = pendingType
                )
                _transientFeedback.value = "Saved to ${name.trim().ifEmpty { "New Folder" }}"
            } else {
                _transientFeedback.value = "Created folder ${name.trim().ifEmpty { "New Folder" }}"
            }
        }
    }

    fun createCustomPreprompt(
        title: String,
        iconKey: String,
        systemScript: String,
        setAsDefaultForThisChat: Boolean
    ) {
        val chatId = _activeChatId.value.takeIf { setAsDefaultForThisChat && it > 0L }
        viewModelScope.launch {
            val newId = repository.createPreprompt(
                title = title,
                iconKey = iconKey,
                systemScript = systemScript,
                setAsDefaultForChatId = chatId
            )
            if (setAsDefaultForThisChat && _activeChatId.value <= 0L) {
                _draftPrepromptId.value = newId
            }
            _transientFeedback.value = "Saved preprompt '${title.trim()}'"
        }
    }
}

// --- 4. Settings ViewModel ---
class SettingsViewModel(
    private val repository: BalloonRepository
) : ViewModel() {

    val rollingWindowTurns: StateFlow<Int> = repository.rollingWindowTurns
    val defaultMaxOutputTokens: StateFlow<Int> = repository.defaultMaxOutputTokens

    val tokenUsageSummary: StateFlow<TokenUsageSummary> = repository.observeTokenUsageSummary()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TokenUsageSummary(totalTokens = 0L, inputTokens = 0L, outputTokens = 0L)
        )

    private val _apiKeyField = MutableStateFlow("")
    val apiKeyField: StateFlow<String> = _apiKeyField.asStateFlow()

    private val _validationResult = MutableStateFlow<TokenValidationResult>(TokenValidationResult.Idle)
    val validationResult: StateFlow<TokenValidationResult> = _validationResult.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repository.getApiKey()
            _apiKeyField.value = saved
            if (saved.isNotEmpty()) {
                _validationResult.value = TokenValidationResult.Validating
                _validationResult.value = repository.validateApiKey(saved)
            }
        }
    }

    fun onApiKeyEdited(newValue: String) {
        _apiKeyField.value = newValue
    }

    fun testAndSaveKey(onSuccess: () -> Unit = {}) {
        val trimmed = _apiKeyField.value.trim()
        if (trimmed.isEmpty()) {
            _validationResult.value = TokenValidationResult.Invalid("API key cannot be empty.")
            return
        }
        viewModelScope.launch {
            _validationResult.value = TokenValidationResult.Validating
            val res = repository.validateApiKey(trimmed)
            _validationResult.value = res
            if (res is TokenValidationResult.Valid || res is TokenValidationResult.RateLimited) {
                repository.saveApiKey(trimmed)
                _statusToast.value = "Connected to Gemini Helium"
                onSuccess()
            }
        }
    }

    fun updateRollingWindow(turns: Int) {
        viewModelScope.launch { repository.setRollingWindowTurns(turns) }
    }

    fun exportJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val content = repository.exportVaultAsJson()
            onReady(content)
        }
    }

    fun exportMarkdown(onReady: (String) -> Unit) {
        viewModelScope.launch {
            val content = repository.exportVaultAsMarkdown()
            onReady(content)
        }
    }

    fun clearStatusToast() {
        _statusToast.value = null
    }
}

class BalloonViewModelFactory(
    private val repository: BalloonRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(OnboardingViewModel::class.java) -> OnboardingViewModel(repository) as T
            modelClass.isAssignableFrom(VaultViewModel::class.java) -> VaultViewModel(repository) as T
            modelClass.isAssignableFrom(ChatViewModel::class.java) -> ChatViewModel(repository) as T
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(repository) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
