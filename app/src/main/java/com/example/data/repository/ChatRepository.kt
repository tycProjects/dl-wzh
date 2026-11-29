package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.IqEditDao
import com.example.domain.model.ChatRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ChatRepository(
    private val context: Context,
    private val dao: IqEditDao
) {
    fun observeConversations(searchQuery: String): Flow<List<ConversationEntity>> {
        val q = searchQuery.trim()
        return if (q.isEmpty()) {
            dao.observeConversations()
        } else {
            dao.searchConversations(q)
        }
    }

    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
        dao.observeMessages(conversationId)

    fun observeGeneratedImages(): Flow<List<GeneratedImageEntity>> =
        dao.observeGeneratedImages()

    suspend fun getMessagesOnce(conversationId: String): List<ChatMessageEntity> =
        dao.getMessagesOnce(conversationId)

    suspend fun createConversation(initialTitle: String = "New Conversation"): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        dao.insertConversationIfAbsent(
            ConversationEntity(
                id = id,
                title = initialTitle,
                lastMessagePreview = "",
                createdAt = now,
                updatedAt = now
            )
        )
        return id
    }

    suspend fun appendMessage(
        conversationId: String,
        role: ChatRole,
        content: String,
        isPlaceholder: Boolean = false,
        toolTag: String? = null
    ): ChatMessageEntity {
        val now = System.currentTimeMillis()
        var existing = dao.getConversation(conversationId)
        if (existing == null) {
            val newConv = ConversationEntity(
                id = conversationId,
                title = if (role == ChatRole.USER) buildAutoTitle(content) else "New Conversation",
                lastMessagePreview = content.replace("\n", " ").take(90),
                createdAt = now,
                updatedAt = now
            )
            dao.insertConversationIfAbsent(newConv)
            existing = newConv
        }

        val message = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = role.name,
            content = content,
            timestamp = now,
            isPlaceholder = isPlaceholder,
            toolTag = toolTag
        )
        dao.upsertMessage(message)

        val autoTitle = if (existing.title == "New Conversation" && role == ChatRole.USER) {
            buildAutoTitle(content)
        } else {
            existing.title
        }

        dao.updateConversation(
            existing.copy(
                title = autoTitle,
                lastMessagePreview = content.replace("\n", " ").take(90),
                updatedAt = now
            )
        )
        return message
    }

    suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) {
        dao.deleteMessagesFrom(conversationId, fromTimestamp)
    }

    suspend fun deleteMessageById(messageId: String) {
        dao.deleteMessageById(messageId)
    }

    suspend fun renameConversation(conversationId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isNotEmpty()) {
            dao.renameConversation(conversationId, trimmed.take(60), System.currentTimeMillis())
        }
    }

    suspend fun deleteConversation(conversationId: String) {
        dao.deleteConversation(conversationId)
    }

    suspend fun clearAllConversations() {
        dao.clearAllConversations()
    }

    suspend fun saveGeneratedImageRecord(
        prompt: String,
        style: String,
        aspectRatio: String,
        localFilePath: String,
        modelUsed: String
    ): GeneratedImageEntity {
        val entity = GeneratedImageEntity(
            id = UUID.randomUUID().toString(),
            prompt = prompt,
            style = style,
            aspectRatio = aspectRatio,
            localFilePath = localFilePath,
            modelUsed = modelUsed,
            createdAt = System.currentTimeMillis()
        )
        dao.insertGeneratedImage(entity)
        return entity
    }

    suspend fun deleteGeneratedImage(entity: GeneratedImageEntity) {
        runCatching { File(entity.localFilePath).delete() }
        dao.deleteGeneratedImage(entity.id)
    }

    suspend fun clearAllGeneratedImages() {
        runCatching { File(context.filesDir, "generated_images").deleteRecursively() }
        dao.clearAllGeneratedImages()
    }

    suspend fun saveImageToGallery(localFilePath: String): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val sourceFile = File(localFilePath)
            if (!sourceFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Image file no longer exists on disk."))
            }
            val filename = "IQEdit_${System.currentTimeMillis()}.png"
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/IQ Edit")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("Unable to create MediaStore entry."))

            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to open gallery output stream."))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildAutoTitle(firstPrompt: String): String {
        val cleaned = firstPrompt.trim().replace(Regex("\\s+"), " ")
        return if (cleaned.length <= 38) cleaned else "${cleaned.take(35)}..."
    }
}
