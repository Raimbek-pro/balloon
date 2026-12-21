package com.balloon.vault.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BalloonDao {

    // --- Folders (sorted by most recently added first) ---
    @Query(
        """
        SELECT f.*, COUNT(sc.id) AS item_count
        FROM folders f
        LEFT JOIN saved_cards sc ON sc.folder_id = f.id
        GROUP BY f.id
        ORDER BY f.created_at DESC, f.id DESC
        """
    )
    fun observeFoldersWithCounts(): Flow<List<FolderWithCount>>

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    fun observeFolderById(folderId: Long): Flow<FolderEntity?>

    @Query("SELECT * FROM folders WHERE id = :folderId LIMIT 1")
    suspend fun getFolderById(folderId: Long): FolderEntity?

    @Query("SELECT COUNT(*) FROM folders")
    suspend fun countFolders(): Int

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM folders")
    suspend fun maxFolderSortOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>): List<Long>

    @Query("SELECT * FROM folders ORDER BY sort_order ASC, id ASC")
    suspend fun getAllFoldersOrdered(): List<FolderEntity>

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: Long)

    @Query("UPDATE folders SET name = :name, description = :description WHERE id = :folderId")
    suspend fun updateFolderDetails(folderId: Long, name: String, description: String)

    @Query("UPDATE folders SET glass_tint_key = :themeKey, card_theme_key = :themeKey WHERE id = :folderId")
    suspend fun updateFolderTheme(folderId: Long, themeKey: String)

    // --- Saved Cards ---
    @Query(
        """
        SELECT sc.*, c.title AS chat_title
        FROM saved_cards sc
        LEFT JOIN chats c ON c.id = sc.source_chat_id
        WHERE sc.folder_id = :folderId
        ORDER BY sc.created_at DESC
        """
    )
    fun observeSavedCardsForFolder(folderId: Long): Flow<List<SavedCardWithChat>>

    @Query("SELECT * FROM saved_cards WHERE folder_id = :folderId ORDER BY created_at DESC")
    suspend fun getSavedCardsForFolder(folderId: Long): List<SavedCardEntity>

    @Query("SELECT * FROM saved_cards WHERE source_chat_id = :chatId ORDER BY created_at DESC")
    suspend fun getSavedCardsForChat(chatId: Long): List<SavedCardEntity>

    @Query("SELECT * FROM saved_cards ORDER BY created_at DESC")
    suspend fun getAllSavedCards(): List<SavedCardEntity>

    @Query(
        """
        SELECT sc.*, c.title AS chat_title
        FROM saved_cards sc
        LEFT JOIN chats c ON c.id = sc.source_chat_id
        WHERE sc.content LIKE '%' || :query || '%' OR sc.title LIKE '%' || :query || '%' OR c.title LIKE '%' || :query || '%'
        ORDER BY sc.created_at DESC
        LIMIT 50
        """
    )
    suspend fun searchSavedCards(query: String): List<SavedCardWithChat>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedCard(card: SavedCardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedCards(cards: List<SavedCardEntity>)

    @Query("DELETE FROM saved_cards WHERE id = :cardId")
    suspend fun deleteSavedCard(cardId: Long)

    // --- Chats ---
    @Query(
        """
        SELECT * FROM chats
        WHERE EXISTS (SELECT 1 FROM messages m WHERE m.chat_id = chats.id)
        ORDER BY updated_at DESC
        """
    )
    fun observeChats(): Flow<List<ChatEntity>>

    @Query("SELECT * FROM chats ORDER BY updated_at DESC")
    suspend fun getAllChats(): List<ChatEntity>

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    fun observeChatById(chatId: Long): Flow<ChatEntity?>

    @Query("SELECT * FROM chats WHERE id = :chatId LIMIT 1")
    suspend fun getChatById(chatId: Long): ChatEntity?

    @Query("SELECT * FROM chats WHERE title LIKE '%' || :query || '%' ORDER BY updated_at DESC LIMIT 30")
    suspend fun searchChats(query: String): List<ChatEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChat(chat: ChatEntity): Long

    @Update
    suspend fun updateChat(chat: ChatEntity)

    @Query("DELETE FROM chats WHERE id = :chatId")
    suspend fun deleteChat(chatId: Long)

    // --- Messages ---
    @Query("SELECT * FROM messages WHERE chat_id = :chatId ORDER BY created_at ASC, id ASC")
    fun observeMessagesForChat(chatId: Long): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE chat_id = :chatId ORDER BY created_at ASC, id ASC")
    suspend fun getMessagesForChat(chatId: Long): List<MessageEntity>

    @Query("SELECT * FROM messages ORDER BY created_at ASC")
    suspend fun getAllMessages(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>): List<Long>

    @Update
    suspend fun updateMessage(message: MessageEntity)

    @Query("UPDATE messages SET feedback = :feedback WHERE id = :messageId")
    suspend fun updateMessageFeedback(messageId: Long, feedback: Int)

    @Query("UPDATE messages SET content = :newContent WHERE id = :messageId")
    suspend fun updateMessageContent(messageId: Long, newContent: String)

    @Query("DELETE FROM messages WHERE chat_id = :chatId AND id > :afterMessageId")
    suspend fun deleteMessagesAfter(chatId: Long, afterMessageId: Long)

    @Query(
        """
        SELECT
            COALESCE(SUM(tokens_used), 0) AS total_tokens,
            COALESCE(SUM(CASE WHEN prompt_tokens > 0 THEN prompt_tokens WHEN role = 'user' THEN tokens_used ELSE 0 END), 0) AS input_tokens,
            COALESCE(SUM(CASE WHEN output_tokens > 0 THEN output_tokens WHEN role = 'model' THEN tokens_used ELSE 0 END), 0) AS output_tokens
        FROM messages
        """
    )
    fun observeTokenUsageSummary(): Flow<TokenUsageSummary>

    @Query("SELECT COALESCE(SUM(tokens_used), 0) FROM messages")
    fun observeTotalTokensUsed(): Flow<Long>

    @Query("SELECT COUNT(*) FROM messages")
    fun observeTotalMessageCount(): Flow<Int>

    // --- Preprompts ---
    @Query("SELECT * FROM preprompts ORDER BY id ASC")
    fun observePreprompts(): Flow<List<PrepromptEntity>>

    @Query("SELECT * FROM preprompts ORDER BY id ASC")
    suspend fun getAllPreprompts(): List<PrepromptEntity>

    @Query("SELECT * FROM preprompts WHERE id = :id LIMIT 1")
    suspend fun getPrepromptById(id: Long): PrepromptEntity?

    @Query("SELECT * FROM preprompts WHERE is_default = 1 LIMIT 1")
    suspend fun getDefaultPreprompt(): PrepromptEntity?

    @Query("UPDATE preprompts SET is_default = 0")
    suspend fun clearDefaultPreprompts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreprompt(preprompt: PrepromptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreprompts(preprompts: List<PrepromptEntity>)

    @Query("DELETE FROM preprompts WHERE id = :id")
    suspend fun deletePreprompt(id: Long)
}
