package com.balloon.vault.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "chats",
    indices = [
        Index(value = ["updated_at"]),
        Index(value = ["attached_folder_id"]),
        Index(value = ["active_preprompt_id"])
    ]
)
data class ChatEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "model_name")
    val modelName: String = "gemini-helium",
    @ColumnInfo(name = "attached_folder_id")
    val attachedFolderId: Long? = null,
    @ColumnInfo(name = "active_preprompt_id")
    val activePrepromptId: Long? = null,
    @ColumnInfo(name = "max_output_tokens")
    val maxOutputTokens: Int = 2048,
    @ColumnInfo(name = "persistent_context")
    val persistentContext: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatEntity::class,
            parentColumns = ["id"],
            childColumns = ["chat_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["chat_id"]), Index(value = ["created_at"])]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "chat_id")
    val chatId: Long,
    @ColumnInfo(name = "role")
    val role: String, // "user" | "model"
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "tokens_used")
    val tokensUsed: Int = 0,
    @ColumnInfo(name = "prompt_tokens")
    val promptTokens: Int = 0,
    @ColumnInfo(name = "output_tokens")
    val outputTokens: Int = 0,
    @ColumnInfo(name = "feedback")
    val feedback: Int = 0, // 0 none, 1 up, -1 down
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "folders",
    indices = [Index(value = ["sort_order"])]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String = "",
    @ColumnInfo(name = "layout_type")
    val layoutType: String = "list", // "list" | "formula_grid"
    @ColumnInfo(name = "sticker_key")
    val stickerKey: String = "terminal",
    @ColumnInfo(name = "card_theme_key")
    val cardThemeKey: String = "ocean",
    @ColumnInfo(name = "glass_tint_key")
    val glassTintKey: String = "silver",
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saved_cards",
    foreignKeys = [
        ForeignKey(
            entity = FolderEntity::class,
            parentColumns = ["id"],
            childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["folder_id"]),
        Index(value = ["source_chat_id"]),
        Index(value = ["created_at"])
    ]
)
data class SavedCardEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "folder_id")
    val folderId: Long,
    @ColumnInfo(name = "source_chat_id")
    val sourceChatId: Long,
    @ColumnInfo(name = "source_message_id")
    val sourceMessageId: Long? = null,
    @ColumnInfo(name = "type")
    val type: String = "snippet", // "formula" | "snippet" | "full" | "clip"
    @ColumnInfo(name = "title")
    val title: String = "",
    @ColumnInfo(name = "content")
    val content: String,
    @ColumnInfo(name = "image_path")
    val imagePath: String? = null,
    @ColumnInfo(name = "source_url")
    val sourceUrl: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "preprompts",
    indices = [Index(value = ["created_at"])]
)
data class PrepromptEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "subtitle")
    val subtitle: String = "",
    @ColumnInfo(name = "icon_key")
    val iconKey: String = "atom",
    @ColumnInfo(name = "system_script")
    val systemScript: String,
    @ColumnInfo(name = "is_default")
    val isDefault: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

data class FolderWithCount(
    @Embedded val folder: FolderEntity,
    @ColumnInfo(name = "item_count") val itemCount: Int
)

data class SavedCardWithChat(
    @Embedded val card: SavedCardEntity,
    @ColumnInfo(name = "chat_title") val chatTitle: String?
)

data class TokenUsageSummary(
    @ColumnInfo(name = "total_tokens") val totalTokens: Long,
    @ColumnInfo(name = "input_tokens") val inputTokens: Long,
    @ColumnInfo(name = "output_tokens") val outputTokens: Long
)
