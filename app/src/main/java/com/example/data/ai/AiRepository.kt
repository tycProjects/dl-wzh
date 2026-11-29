package com.example.data.ai

import com.example.domain.model.AiStreamEvent
import com.example.domain.model.AiToolType
import com.example.domain.model.ChatRole
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ImageAspectRatio
import com.example.domain.model.ImageStylePreset
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

data class ChatTurn(
    val role: ChatRole,
    val content: String
)

data class GeneratedImageOutput(
    val localFilePath: String,
    val modelUsed: String
)

interface AiRepository {
    fun streamChat(
        history: List<ChatTurn>,
        preferences: UserPreferences
    ): Flow<AiStreamEvent>

    fun streamToolExecution(
        tool: AiToolType,
        selectedOption: String,
        userInput: String,
        preferences: UserPreferences
    ): Flow<AiStreamEvent>

    suspend fun generateImage(
        prompt: String,
        style: ImageStylePreset,
        aspectRatio: ImageAspectRatio
    ): Result<GeneratedImageOutput>

    suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        chatModel: String
    ): ConnectionStatus
}
