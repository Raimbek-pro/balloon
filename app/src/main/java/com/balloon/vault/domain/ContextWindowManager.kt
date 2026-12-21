package com.balloon.vault.domain

import com.balloon.vault.data.local.FolderEntity
import com.balloon.vault.data.local.MessageEntity
import com.balloon.vault.data.local.PrepromptEntity
import com.balloon.vault.data.local.SavedCardEntity
import com.balloon.vault.data.remote.GeminiContent
import com.balloon.vault.data.remote.GeminiGenerateRequest
import com.balloon.vault.data.remote.GeminiGenerationConfig
import com.balloon.vault.data.remote.GeminiPart
import kotlin.math.ln

/**
 * December 2026 Context-Window & Memory Engine for Gemini Helium:
 * 1. Uses native top-level `systemInstruction` structured with semantic XML blocks instead of
 *    polluting user turns or showing raw inline quotes.
 * 2. Ranks and packs attached folder vault cards + chat-pinned saved excerpts using lexical
 *    relevance (BM25-lite overlap + recency boost) within a dedicated Vault Context Token Budget.
 * 3. Applies an Anchor + Extractive Middle Digest + Rolling Recent Window strategy so long
 *    conversations never lose their initial goal or key saved formulas/snippets while staying fast.
 * 4. Normalizes strict `user` <-> `model` role alternation and accounts for thinking-token headroom.
 */
object ContextWindowManager {

    private const val CHARS_PER_TOKEN_ESTIMATE = 4
    private const val VAULT_CONTEXT_BUDGET_TOKENS = 8_000
    private const val HISTORY_BUDGET_TOKENS = 48_000
    private const val THINKING_HEADROOM_TOKENS = 2_048
    private const val MAX_HELIUM_OUTPUT_TOKENS = 65_536

    fun estimateTokens(text: String): Int {
        if (text.isEmpty()) return 0
        return ((text.length + CHARS_PER_TOKEN_ESTIMATE - 1) / CHARS_PER_TOKEN_ESTIMATE).coerceAtLeast(1)
    }

    fun buildRequest(
        historyMessages: List<MessageEntity>,
        activePreprompt: PrepromptEntity?,
        attachedFolder: FolderEntity?,
        persistentContextEnabled: Boolean,
        attachedFolderCards: List<SavedCardEntity>,
        chatSavedHighlights: List<SavedCardEntity>,
        requestedAnswerMaxTokens: Int,
        rollingWindowTurns: Int
    ): GeminiGenerateRequest {
        val cleanHistory = historyMessages.filter { it.content.isNotBlank() }
        val latestUserQuery = cleanHistory.lastOrNull { it.role == "user" }?.content.orEmpty()

        // Determine if history exceeds rolling window or token budget
        val (trimmedHistory, omittedMiddleMessages) = sliceConversationHistory(
            messages = cleanHistory,
            maxRecentMessages = rollingWindowTurns.coerceIn(4, 80),
            maxHistoryTokens = HISTORY_BUDGET_TOKENS
        )

        val systemPromptText = buildSystemInstructionText(
            latestUserQuery = latestUserQuery,
            activePreprompt = activePreprompt,
            attachedFolder = attachedFolder,
            persistentContextEnabled = persistentContextEnabled,
            attachedFolderCards = attachedFolderCards,
            chatSavedHighlights = chatSavedHighlights,
            omittedMiddleMessages = omittedMiddleMessages,
            requestedAnswerMaxTokens = requestedAnswerMaxTokens
        )

        val normalizedContents = normalizeAlternatingContents(trimmedHistory)

        // Reserve thinking headroom on Gemini Helium so internal reasoning tokens never clip the visible answer
        val effectiveMaxOutput = (requestedAnswerMaxTokens.coerceIn(256, 8192) + THINKING_HEADROOM_TOKENS)
            .coerceAtMost(MAX_HELIUM_OUTPUT_TOKENS)

        return GeminiGenerateRequest(
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(text = systemPromptText))
            ),
            contents = normalizedContents,
            generationConfig = GeminiGenerationConfig(
                maxOutputTokens = effectiveMaxOutput,
                temperature = 0.7f
            )
        )
    }

    private fun buildSystemInstructionText(
        latestUserQuery: String,
        activePreprompt: PrepromptEntity?,
        attachedFolder: FolderEntity?,
        persistentContextEnabled: Boolean,
        attachedFolderCards: List<SavedCardEntity>,
        chatSavedHighlights: List<SavedCardEntity>,
        omittedMiddleMessages: List<MessageEntity>,
        requestedAnswerMaxTokens: Int
    ): String = buildString {
        appendLine("<assistant_protocol>")
        appendLine("You are Balloon (Gemini Helium). Motto: be genuinely helpful, never write bullshit or AI slop.")
        appendLine("- Conciseness rule: give a focused, high-signal, complete answer in ~2 to 4 tight paragraphs (roughly 90–200 words) for normal questions. Do NOT write sprawling essays unless the user explicitly asks for deep detail, full code, or a multi-step proof.")
        appendLine("- Zero filler: start immediately with the core answer. Never write 'Sure!', 'Great question!', 'Let's dive in', 'In conclusion', or 'Let me know if you need anything else'.")
        appendLine("- Substance over fluff: prioritize the real mechanism, exact formula, concrete trade-off, or runnable code over generic background or repetitive bullet lists. Be blunt about uncertainty or edge cases.")
        appendLine("- Formatting: use tagged fenced code blocks (```kotlin, ```sql) and clean LaTeX (\$...\$ inline, \$\$...\$\$ display). Never reference internal XML tags.")
        appendLine("- Hard ceiling: never exceed ~$requestedAnswerMaxTokens tokens.")
        appendLine("</assistant_protocol>")

        if (activePreprompt != null && activePreprompt.systemScript.isNotBlank()) {
            appendLine()
            appendLine("<active_preprompt title=\"${escapeXmlAttr(activePreprompt.title)}\">")
            appendLine(activePreprompt.systemScript.trim())
            appendLine("</active_preprompt>")
        }

        // Inject attached folder knowledge cards silently when Persistent Context is enabled
        if (attachedFolder != null && persistentContextEnabled && attachedFolderCards.isNotEmpty()) {
            val selectedVaultCards = rankAndBudgetCards(
                cards = attachedFolderCards,
                query = latestUserQuery,
                tokenBudget = VAULT_CONTEXT_BUDGET_TOKENS
            )
            if (selectedVaultCards.isNotEmpty()) {
                appendLine()
                appendLine("<vault_folder_context folder=\"${escapeXmlAttr(attachedFolder.name)}\">")
                appendLine("The user has attached their '${attachedFolder.name}' knowledge folder. Treat these saved items as trusted persistent background memory:")
                selectedVaultCards.forEach { card ->
                    val label = card.title.ifBlank { card.type }
                    appendLine("<vault_item type=\"${escapeXmlAttr(card.type)}\" title=\"${escapeXmlAttr(label)}\">")
                    appendLine(card.content.trim())
                    appendLine("</vault_item>")
                }
                appendLine("</vault_folder_context>")
            }
        }

        // Always retain excerpts/formulas the user explicitly highlighted & saved from THIS chat
        val attachedIds = if (attachedFolder != null && persistentContextEnabled) {
            attachedFolderCards.mapTo(HashSet()) { it.id }
        } else {
            emptySet()
        }
        val extraChatHighlights = chatSavedHighlights.filterNot { it.id in attachedIds }
        if (extraChatHighlights.isNotEmpty()) {
            val budgetedHighlights = rankAndBudgetCards(
                cards = extraChatHighlights,
                query = latestUserQuery,
                tokenBudget = 2_500
            )
            if (budgetedHighlights.isNotEmpty()) {
                appendLine()
                appendLine("<chat_saved_highlights>")
                appendLine("Earlier excerpts the user explicitly highlighted and saved from this conversation:")
                budgetedHighlights.forEach { card ->
                    appendLine("- [${card.type}] ${card.content.trim()}")
                }
                appendLine("</chat_saved_highlights>")
            }
        }

        // Extractive digest of older rolled-off turns so long chats never forget key context
        if (omittedMiddleMessages.isNotEmpty()) {
            val digest = buildExtractiveDigest(omittedMiddleMessages, maxTokens = 1_600)
            if (digest.isNotBlank()) {
                appendLine()
                appendLine("<earlier_conversation_digest>")
                appendLine("Summary of earlier turns omitted from the sliding window:")
                appendLine(digest)
                appendLine("</earlier_conversation_digest>")
            }
        }
    }.trim()

    private fun sliceConversationHistory(
        messages: List<MessageEntity>,
        maxRecentMessages: Int,
        maxHistoryTokens: Int
    ): Pair<List<MessageEntity>, List<MessageEntity>> {
        if (messages.isEmpty()) return emptyList<MessageEntity>() to emptyList()

        // Always keep recent tail up to maxRecentMessages & maxHistoryTokens
        val tail = ArrayDeque<MessageEntity>()
        var usedTokens = 0
        for (i in messages.indices.reversed()) {
            val msg = messages[i]
            val msgTokens = estimateTokens(msg.content)
            val isLatestUserTurn = tail.isEmpty()
            if (!isLatestUserTurn && (tail.size >= maxRecentMessages || usedTokens + msgTokens > maxHistoryTokens)) {
                break
            }
            tail.addFirst(msg)
            usedTokens += msgTokens
        }

        val omittedCount = messages.size - tail.size
        if (omittedCount <= 0) {
            return tail.toList() to emptyList()
        }

        // Preserve opening anchor exchange (first user + first model turn) if budget allows
        val earlier = messages.subList(0, omittedCount)
        if (earlier.size >= 2 && earlier[0].role == "user" && earlier[1].role == "model") {
            val anchorCost = estimateTokens(earlier[0].content) + estimateTokens(earlier[1].content)
            if (anchorCost <= 2_400) {
                val combined = buildList {
                    add(earlier[0])
                    add(earlier[1])
                    addAll(tail)
                }
                val middleOmitted = earlier.subList(2, earlier.size)
                return combined to middleOmitted
            }
        }

        return tail.toList() to earlier
    }

    /**
     * Enforces Gemini API strict multi-turn invariants:
     * - Must begin with `role = "user"`
     * - Consecutive messages of the same role are merged cleanly
     * - Must end with `role = "user"`
     */
    fun normalizeAlternatingContents(messages: List<MessageEntity>): List<GeminiContent> {
        val merged = mutableListOf<Pair<String, StringBuilder>>()
        for (msg in messages) {
            val apiRole = if (msg.role == "model") "model" else "user"
            val text = msg.content.trim()
            if (text.isEmpty()) continue

            if (merged.isEmpty()) {
                if (apiRole != "user") continue // Drop orphaned leading model message
                merged.add(apiRole to StringBuilder(text))
            } else {
                val last = merged.last()
                if (last.first == apiRole) {
                    last.second.append("\n\n").append(text)
                } else {
                    merged.add(apiRole to StringBuilder(text))
                }
            }
        }

        // Ensure trailing turn is `user`
        if (merged.isNotEmpty() && merged.last().first == "model") {
            merged.removeAt(merged.lastIndex)
        }

        return merged.map { (role, sb) ->
            GeminiContent(
                role = role,
                parts = listOf(GeminiPart(text = sb.toString()))
            )
        }
    }

    private fun rankAndBudgetCards(
        cards: List<SavedCardEntity>,
        query: String,
        tokenBudget: Int
    ): List<SavedCardEntity> {
        if (cards.isEmpty()) return emptyList()
        val queryTerms = tokenizeTerms(query)
        val total = cards.size.coerceAtLeast(1)

        val scored = cards.mapIndexed { index, card ->
            val recencyScore = 1.0 - (index.toDouble() / (total + 1.0)) * 0.35
            val lexicalScore = if (queryTerms.isEmpty()) {
                0.0
            } else {
                val cardTerms = tokenizeTerms("${card.title} ${card.content}")
                var hits = 0.0
                for (term in queryTerms) {
                    if (term in cardTerms) {
                        hits += 1.0 + ln(1.0 + term.length * 0.25)
                    }
                }
                hits
            }
            val typeBoost = if (card.type == "formula") 0.3 else 0.0
            Triple(card, lexicalScore + recencyScore + typeBoost, estimateTokens(card.content) + 12)
        }.sortedByDescending { it.second }

        val selected = mutableListOf<SavedCardEntity>()
        var tokensUsed = 0
        for ((card, _, cost) in scored) {
            if (tokensUsed + cost > tokenBudget && selected.isNotEmpty()) continue
            if (cost > tokenBudget && selected.isEmpty()) {
                selected.add(card.copy(content = card.content.take(tokenBudget * CHARS_PER_TOKEN_ESTIMATE)))
                break
            }
            selected.add(card)
            tokensUsed += cost
        }
        return selected
    }

    private fun buildExtractiveDigest(omitted: List<MessageEntity>, maxTokens: Int): String {
        val maxChars = maxTokens * CHARS_PER_TOKEN_ESTIMATE
        val sb = StringBuilder()
        for (msg in omitted) {
            val speaker = if (msg.role == "user") "User" else "Assistant"
            val condensed = msg.content
                .lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(3)
                .joinToString(" / ")
                .take(260)
            if (condensed.isEmpty()) continue
            val entry = "- $speaker: $condensed\n"
            if (sb.length + entry.length > maxChars) break
            sb.append(entry)
        }
        return sb.toString().trim()
    }

    private fun tokenizeTerms(text: String): Set<String> {
        return text.lowercase()
            .split(NON_WORD_REGEX)
            .filter { it.length >= 3 }
            .toSet()
    }

    private fun escapeXmlAttr(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("\"", "&quot;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")

    private val NON_WORD_REGEX = Regex("[^\\p{L}\\p{N}_]+")
}
