package com.balloon.vault.data.repository

import com.balloon.vault.data.local.BalloonDao
import com.balloon.vault.data.local.ChatEntity
import com.balloon.vault.data.local.FolderEntity
import com.balloon.vault.data.local.FolderWithCount
import com.balloon.vault.data.local.MessageEntity
import com.balloon.vault.data.local.PrepromptEntity
import com.balloon.vault.data.local.SavedCardEntity
import com.balloon.vault.data.local.SavedCardWithChat
import com.balloon.vault.data.local.SeedData
import com.balloon.vault.data.local.TokenUsageSummary
import com.balloon.vault.data.remote.GeminiApiClient
import com.balloon.vault.data.remote.GeminiStreamEvent
import com.balloon.vault.data.remote.TokenValidationResult
import com.balloon.vault.data.security.SecureKeyStore
import com.balloon.vault.domain.ContextWindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BalloonRepository(
    private val dao: BalloonDao,
    private val keyStore: SecureKeyStore,
    private val apiClient: GeminiApiClient
) {
    private val exportJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    private val initMutex = Mutex()
    private var isInitialized = false

    val hasApiKeyFlow: StateFlow<Boolean> = keyStore.hasApiKeyFlow
    val rollingWindowTurns: StateFlow<Int> = keyStore.rollingWindowTurns
    val defaultMaxOutputTokens: StateFlow<Int> = keyStore.defaultMaxOutputTokens

    suspend fun initializeVault() = withContext(Dispatchers.IO) {
        initMutex.withLock {
            if (isInitialized) return@withLock
            keyStore.initialize()
            SeedData.populateInitialVault(dao)
            deduplicateSeedFoldersIfNeeded()
            isInitialized = true
        }
    }

    private suspend fun deduplicateSeedFoldersIfNeeded() {
        val all = dao.getAllFoldersOrdered()
        val seenNames = HashSet<String>()
        for (folder in all) {
            val key = folder.name.trim().lowercase()
            if (!seenNames.add(key)) {
                val cards = dao.getSavedCardsForFolder(folder.id)
                if (cards.isEmpty()) {
                    dao.deleteFolder(folder.id)
                }
            }
        }
    }

    // --- Key & Settings ---
    suspend fun getApiKey(): String = keyStore.getApiKey()
    suspend fun saveApiKey(key: String) = keyStore.saveApiKey(key)
    suspend fun clearApiKey() = keyStore.clearApiKey()
    suspend fun validateApiKey(key: String): TokenValidationResult = apiClient.validateApiKey(key)
    suspend fun setRollingWindowTurns(turns: Int) = keyStore.setRollingWindowTurns(turns)
    suspend fun setDefaultMaxOutputTokens(tokens: Int) = keyStore.setDefaultMaxOutputTokens(tokens)

    // --- Observables ---
    fun observeFoldersWithCounts(): Flow<List<FolderWithCount>> = dao.observeFoldersWithCounts()
    fun observeFolderById(folderId: Long): Flow<FolderEntity?> = dao.observeFolderById(folderId)
    fun observeSavedCardsForFolder(folderId: Long): Flow<List<SavedCardWithChat>> =
        dao.observeSavedCardsForFolder(folderId)
    fun observeChats(): Flow<List<ChatEntity>> = dao.observeChats()
    fun observeChatById(chatId: Long): Flow<ChatEntity?> = dao.observeChatById(chatId)
    fun observeMessagesForChat(chatId: Long): Flow<List<MessageEntity>> = dao.observeMessagesForChat(chatId)
    fun observePreprompts(): Flow<List<PrepromptEntity>> = dao.observePreprompts()
    fun observeTotalTokensUsed(): Flow<Long> = dao.observeTotalTokensUsed()
    fun observeTokenUsageSummary(): Flow<TokenUsageSummary> = dao.observeTokenUsageSummary()
    fun observeTotalMessageCount(): Flow<Int> = dao.observeTotalMessageCount()

    // --- Search ---
    suspend fun searchVault(query: String): Pair<List<ChatEntity>, List<SavedCardWithChat>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList<ChatEntity>() to emptyList()
            val chats = dao.searchChats(trimmed)
            val cards = dao.searchSavedCards(trimmed)
            chats to cards
        }

    // --- Folders & Saved Cards ---
    suspend fun createFolder(
        name: String,
        stickerKey: String,
        cardThemeKey: String,
        glassTintKey: String
    ): Long = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifEmpty { "Untitled Folder" }
        val nextOrder = dao.maxFolderSortOrder() + 1
        // Automatically use formula_grid if Sigma math icon is picked and name hints formulas, otherwise list
        val layoutType = if (stickerKey == "sigma") "formula_grid" else "list"
        dao.insertFolder(
            FolderEntity(
                name = cleanName,
                layoutType = layoutType,
                stickerKey = stickerKey,
                cardThemeKey = cardThemeKey,
                glassTintKey = glassTintKey,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun saveCardToFolder(
        folderId: Long,
        sourceChatId: Long,
        sourceMessageId: Long?,
        rawContent: String,
        explicitType: String? = null,
        fallbackTitle: String = ""
    ): Long = withContext(Dispatchers.IO) {
        val folder = dao.getFolderById(folderId)
        val chat = dao.getChatById(sourceChatId)
        val trimmed = rawContent.trim()

        val extractedFormula = extractPrimaryFormulaIfNeeded(trimmed)
        val resolvedType = when {
            explicitType != null -> explicitType
            folder?.layoutType == "formula_grid" -> "formula"
            isPureLatexExpression(trimmed) -> "formula"
            else -> "snippet"
        }

        val finalContent = if (resolvedType == "formula") {
            extractedFormula ?: stripLatexDelimiters(trimmed)
        } else {
            trimmed
        }

        val resolvedTitle = when {
            fallbackTitle.isNotBlank() -> fallbackTitle.trim()
            // Highlighted text-selection quotes stay title-free (Mode 1 Quote-Only Liquid Glass pill)
            resolvedType == "snippet" && explicitType != "full" -> ""
            chat != null && chat.title.isNotBlank() && chat.title != "New Chat" -> chat.title
            else -> deriveCleanTitle(trimmed)
        }

        val cardId = dao.insertSavedCard(
            SavedCardEntity(
                folderId = folderId,
                sourceChatId = sourceChatId,
                sourceMessageId = sourceMessageId,
                type = resolvedType,
                title = resolvedTitle,
                content = finalContent
            )
        )
        // Automatically link this chat to the folder when a topic/message is saved to it
        if (chat != null && chat.attachedFolderId == null) {
            dao.updateChat(chat.copy(attachedFolderId = folderId))
        }
        cardId
    }

    suspend fun saveClippedImageCard(
        folderId: Long,
        sourceChatId: Long,
        sourceMessageId: Long?,
        title: String,
        ocrText: String,
        imagePath: String,
        sourceUrl: String
    ): Long = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifEmpty { "Web Clip" }
        val cleanSnippet = ocrText.trim().ifEmpty { cleanTitle }
        dao.insertSavedCard(
            SavedCardEntity(
                folderId = folderId,
                sourceChatId = sourceChatId,
                sourceMessageId = sourceMessageId,
                type = "clip",
                title = cleanTitle,
                content = cleanSnippet,
                imagePath = imagePath,
                sourceUrl = sourceUrl
            )
        )
    }

    suspend fun deleteSavedCard(cardId: Long) = withContext(Dispatchers.IO) {
        dao.deleteSavedCard(cardId)
    }

    suspend fun updateFolderDetails(folderId: Long, name: String, description: String) = withContext(Dispatchers.IO) {
        val cleanName = name.trim().ifEmpty { "Untitled Folder" }
        dao.updateFolderDetails(folderId, cleanName, description.trim())
    }

    suspend fun updateFolderTheme(folderId: Long, themeKey: String) = withContext(Dispatchers.IO) {
        dao.updateFolderTheme(folderId, themeKey)
    }

    suspend fun deleteFolder(folderId: Long) = withContext(Dispatchers.IO) {
        dao.deleteFolder(folderId)
    }

    // --- Preprompts ---
    suspend fun createPreprompt(
        title: String,
        iconKey: String,
        systemScript: String,
        setAsDefaultForChatId: Long?
    ): Long = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim().ifEmpty { "Custom Preprompt" }
        val cleanScript = systemScript.trim()
        val subtitle = cleanScript.lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.take(72)
            .orEmpty()

        val newId = dao.insertPreprompt(
            PrepromptEntity(
                title = cleanTitle,
                subtitle = subtitle,
                iconKey = iconKey,
                systemScript = cleanScript,
                isDefault = false
            )
        )

        if (setAsDefaultForChatId != null && setAsDefaultForChatId > 0L) {
            dao.getChatById(setAsDefaultForChatId)?.let { chat ->
                dao.updateChat(chat.copy(activePrepromptId = newId, updatedAt = System.currentTimeMillis()))
            }
        }
        newId
    }

    // --- Chats & Streaming ---
    suspend fun createNewChat(
        attachedFolderId: Long? = null,
        activePrepromptId: Long? = null,
        maxOutputTokens: Int? = null,
        persistentContext: Boolean = true
    ): Long = withContext(Dispatchers.IO) {
        val defaultPreprompt = dao.getDefaultPreprompt()
        val resolvedMaxTokens = maxOutputTokens ?: keyStore.defaultMaxOutputTokens.value
        val now = System.currentTimeMillis()
        dao.insertChat(
            ChatEntity(
                title = "New Chat",
                modelName = SecureKeyStore.SOLE_MODEL_ID,
                attachedFolderId = attachedFolderId,
                activePrepromptId = activePrepromptId ?: defaultPreprompt?.id,
                maxOutputTokens = resolvedMaxTokens,
                persistentContext = persistentContext,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun getChatById(chatId: Long): ChatEntity? = withContext(Dispatchers.IO) {
        dao.getChatById(chatId)
    }

    suspend fun updateChatSettings(
        chatId: Long,
        maxOutputTokens: Int? = null,
        persistentContext: Boolean? = null,
        activePrepromptId: Long? = KEEP_CURRENT_ID,
        attachedFolderId: Long? = KEEP_CURRENT_ID
    ) = withContext(Dispatchers.IO) {
        val chat = dao.getChatById(chatId) ?: return@withContext
        val updated = chat.copy(
            maxOutputTokens = maxOutputTokens ?: chat.maxOutputTokens,
            persistentContext = persistentContext ?: chat.persistentContext,
            activePrepromptId = if (activePrepromptId == KEEP_CURRENT_ID) chat.activePrepromptId else activePrepromptId,
            attachedFolderId = if (attachedFolderId == KEEP_CURRENT_ID) chat.attachedFolderId else attachedFolderId
        )
        dao.updateChat(updated)
    }

    suspend fun deleteChat(chatId: Long) = withContext(Dispatchers.IO) {
        dao.deleteChat(chatId)
    }

    suspend fun updateMessageFeedback(messageId: Long, feedback: Int) = withContext(Dispatchers.IO) {
        dao.updateMessageFeedback(messageId, feedback)
    }

    suspend fun editUserMessageAndTruncate(chatId: Long, messageId: Long, newContent: String) =
        withContext(Dispatchers.IO) {
            val trimmed = newContent.trim()
            if (trimmed.isEmpty()) return@withContext
            dao.updateMessageContent(messageId, trimmed)
            dao.deleteMessagesAfter(chatId, messageId)
            dao.getChatById(chatId)?.let { chat ->
                val messages = dao.getMessagesForChat(chatId)
                val updatedTitle = if (messages.firstOrNull()?.id == messageId) {
                    deriveCleanTitle(trimmed)
                } else {
                    chat.title
                }
                dao.updateChat(chat.copy(title = updatedTitle, updatedAt = System.currentTimeMillis()))
            }
        }

    suspend fun recordUserMessage(chatId: Long, text: String): MessageEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val chat = dao.getChatById(chatId)
        val msg = MessageEntity(
            chatId = chatId,
            role = "user",
            content = text.trim(),
            tokensUsed = ContextWindowManager.estimateTokens(text),
            createdAt = now
        )
        val msgId = dao.insertMessage(msg)

        if (chat != null) {
            val newTitle = if (chat.title == "New Chat" || chat.title.isBlank()) {
                deriveCleanTitle(text)
            } else {
                chat.title
            }
            dao.updateChat(chat.copy(title = newTitle, updatedAt = now))
        }
        msg.copy(id = msgId)
    }

    suspend fun saveCompletedAssistantMessage(
        chatId: Long,
        content: String,
        tokensUsed: Int,
        promptTokens: Int = 0,
        outputTokens: Int = 0
    ): MessageEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val resolvedOut = if (outputTokens > 0) outputTokens else ContextWindowManager.estimateTokens(content)
        val resolvedTotal = if (tokensUsed > 0) tokensUsed else (promptTokens + resolvedOut)
        val msg = MessageEntity(
            chatId = chatId,
            role = "model",
            content = content,
            tokensUsed = resolvedTotal,
            promptTokens = promptTokens,
            outputTokens = resolvedOut,
            createdAt = now
        )
        val msgId = dao.insertMessage(msg)
        dao.getChatById(chatId)?.let { chat ->
            dao.updateChat(chat.copy(updatedAt = now))
        }
        msg.copy(id = msgId)
    }

    suspend fun buildAndStreamResponse(chatId: Long): Flow<GeminiStreamEvent> = withContext(Dispatchers.IO) {
        val apiKey = keyStore.getApiKey()
        val chat = dao.getChatById(chatId) ?: error("Chat not found")
        val history = dao.getMessagesForChat(chatId)
        val preprompt = chat.activePrepromptId?.let { dao.getPrepromptById(it) }
        val attachedFolder = chat.attachedFolderId?.let { dao.getFolderById(it) }
        val folderCards = if (attachedFolder != null && chat.persistentContext) {
            dao.getSavedCardsForFolder(attachedFolder.id)
        } else {
            emptyList()
        }
        val chatHighlights = dao.getSavedCardsForChat(chatId)

        val request = ContextWindowManager.buildRequest(
            historyMessages = history,
            activePreprompt = preprompt,
            attachedFolder = attachedFolder,
            persistentContextEnabled = chat.persistentContext,
            attachedFolderCards = folderCards,
            chatSavedHighlights = chatHighlights,
            requestedAnswerMaxTokens = chat.maxOutputTokens,
            rollingWindowTurns = keyStore.rollingWindowTurns.value
        )

        apiClient.streamGenerateContent(
            apiKey = apiKey,
            requestPayload = request,
            throttleWindowMs = 40L
        )
    }

    // --- Export (JSON & Markdown) ---
    @Serializable
    data class VaultExportPayload(
        val exportedAtIso: String,
        val model: String = SecureKeyStore.SOLE_MODEL_ID,
        val folders: List<ExportFolder>,
        val preprompts: List<ExportPreprompt>,
        val chats: List<ExportChat>
    )

    @Serializable
    data class ExportFolder(
        val id: Long,
        val name: String,
        val layoutType: String,
        val cards: List<ExportCard>
    )

    @Serializable
    data class ExportCard(
        val type: String,
        val title: String,
        val content: String,
        val sourceChatId: Long
    )

    @Serializable
    data class ExportPreprompt(
        val title: String,
        val systemScript: String
    )

    @Serializable
    data class ExportChat(
        val id: Long,
        val title: String,
        val messages: List<ExportMessage>
    )

    @Serializable
    data class ExportMessage(
        val role: String,
        val content: String,
        val tokensUsed: Int
    )

    suspend fun exportVaultAsJson(): String = withContext(Dispatchers.IO) {
        val allCards = dao.getAllSavedCards().groupBy { it.folderId }
        val allMessages = dao.getAllMessages().groupBy { it.chatId }
        val allChats = dao.getAllChats()
        val allPreprompts = dao.getAllPreprompts()

        // Collect folders via chats/cards + direct queries
        val folderList = buildList {
            for (id in 1L..200L) {
                dao.getFolderById(id)?.let { add(it) }
            }
        }

        val payload = VaultExportPayload(
            exportedAtIso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()),
            folders = folderList.map { f ->
                ExportFolder(
                    id = f.id,
                    name = f.name,
                    layoutType = f.layoutType,
                    cards = allCards[f.id].orEmpty().map { c ->
                        ExportCard(c.type, c.title, c.content, c.sourceChatId)
                    }
                )
            },
            preprompts = allPreprompts.map { ExportPreprompt(it.title, it.systemScript) },
            chats = allChats.map { c ->
                ExportChat(
                    id = c.id,
                    title = c.title,
                    messages = allMessages[c.id].orEmpty().map { m ->
                        ExportMessage(m.role, m.content, m.tokensUsed)
                    }
                )
            }
        )
        exportJson.encodeToString(payload)
    }

    suspend fun exportVaultAsMarkdown(): String = withContext(Dispatchers.IO) {
        val allCards = dao.getAllSavedCards().groupBy { it.folderId }
        val allMessages = dao.getAllMessages().groupBy { it.chatId }
        val allChats = dao.getAllChats()
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        buildString {
            appendLine("# Balloon Knowledge Vault Export")
            appendLine("_Exported: $stamp • Model: Gemini Helium_")
            appendLine()
            appendLine("## Knowledge Folders")
            for (id in 1L..200L) {
                val folder = dao.getFolderById(id) ?: continue
                val cards = allCards[folder.id].orEmpty()
                appendLine("### ${folder.name} (${cards.size} items)")
                cards.forEach { card ->
                    if (card.type == "formula") {
                        appendLine("- **${card.title}**: $$${card.content}$$")
                    } else {
                        appendLine("- **${card.title}**: ${card.content.replace("\n", " ")}")
                    }
                }
                appendLine()
            }
            appendLine("## Saved Conversations")
            allChats.forEach { chat ->
                appendLine("### ${chat.title}")
                allMessages[chat.id].orEmpty().forEach { msg ->
                    val roleLabel = if (msg.role == "user") "**You**" else "**Gemini Helium**"
                    appendLine("$roleLabel:")
                    appendLine(msg.content)
                    appendLine()
                }
            }
        }
    }

    private fun deriveCleanTitle(raw: String): String {
        val firstLine = raw.lineSequence()
            .map { it.trim().removePrefix("#").trim() }
            .firstOrNull { it.isNotBlank() && !it.startsWith("```") }
            ?: "Saved Snippet"
        return if (firstLine.length <= 44) firstLine else firstLine.take(41).trimEnd() + "..."
    }

    private fun isPureLatexExpression(text: String): Boolean {
        val t = text.trim()
        if (t.startsWith("$$") && t.endsWith("$$") && t.length > 4) return true
        if (t.startsWith("\\[") && t.endsWith("\\]") && t.length > 4) return true
        if (t.startsWith("$") && t.endsWith("$") && !t.drop(1).dropLast(1).contains("$")) return true
        return !t.contains("\n\n") && t.length < 140 &&
            (t.contains("\\frac") || t.contains("\\partial") || t.contains("\\Delta") ||
                t.contains("\\nabla") || t.contains("\\hbar") || t.contains("\\int") ||
                t.contains("\\sum"))
    }

    private fun extractPrimaryFormulaIfNeeded(text: String): String? {
        DISPLAY_LATEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it
        }
        BRACKET_LATEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it
        }
        INLINE_LATEX_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it
        }
        return null
    }

    private fun stripLatexDelimiters(text: String): String {
        return text.trim()
            .removePrefix("$$").removeSuffix("$$")
            .removePrefix("\\[").removeSuffix("\\]")
            .removePrefix("\\(").removeSuffix("\\)")
            .removePrefix("$").removeSuffix("$")
            .trim()
    }

    companion object {
        const val KEEP_CURRENT_ID = -999_999L
        private val DISPLAY_LATEX_REGEX = Regex("\\$\\$([\\s\\S]+?)\\$\\$")
        private val BRACKET_LATEX_REGEX = Regex("\\\\\\[([\\s\\S]+?)\\\\\\]")
        private val INLINE_LATEX_REGEX = Regex("(?<!\\$)\\$([^\\$\\n]+?)\\$(?!\\$)")
    }
}
