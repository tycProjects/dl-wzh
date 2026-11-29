package com.example.data.ai

import com.example.data.local.SettingsRepository
import com.example.domain.model.AiProviderType
import com.example.domain.model.AiStreamEvent
import com.example.domain.model.AiToolType
import com.example.domain.model.ChatRole
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ImageAspectRatio
import com.example.domain.model.ImageStylePreset
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

class AiRepositoryImpl(
    private val settingsRepository: SettingsRepository,
    private val openAiClient: OpenAiCompatibleClient,
    private val geminiClient: GeminiApiClient,
    private val placeholderService: FirebaseRequiredPlaceholderService = FirebaseRequiredPlaceholderService()
) : AiRepository {

    override fun streamChat(
        history: List<ChatTurn>,
        preferences: UserPreferences
    ): Flow<AiStreamEvent> = flow {
        val config = settingsRepository.apiConfigFlow.first()
        if (config.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
            emitAll(placeholderService.streamPlaceholderChat(history))
            return@flow
        }

        val apiKey = settingsRepository.getDecryptedApiKey()
        if (apiKey.isBlank()) {
            emit(
                AiStreamEvent.Error(
                    "No API key saved for ${config.provider.displayName}. Open API Settings to enter and save your key."
                )
            )
            return@flow
        }

        val systemPrompt = IqEditPrompts.buildSystemPrompt(preferences)
        if (isGoogleRoute(config.provider, config.baseUrl, apiKey)) {
            emitAll(
                geminiClient.streamChat(
                    baseUrl = config.baseUrl,
                    apiKey = apiKey,
                    model = config.chatModel,
                    systemPrompt = systemPrompt,
                    turns = history
                )
            )
        } else {
            emitAll(
                openAiClient.streamChatCompletions(
                    baseUrl = config.baseUrl,
                    apiKey = apiKey,
                    model = config.chatModel,
                    systemPrompt = systemPrompt,
                    turns = history
                )
            )
        }
    }

    override fun streamToolExecution(
        tool: AiToolType,
        selectedOption: String,
        userInput: String,
        preferences: UserPreferences
    ): Flow<AiStreamEvent> = flow {
        val config = settingsRepository.apiConfigFlow.first()
        if (config.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
            emitAll(placeholderService.streamPlaceholderTool(tool, selectedOption, userInput))
            return@flow
        }

        val apiKey = settingsRepository.getDecryptedApiKey()
        if (apiKey.isBlank()) {
            emit(
                AiStreamEvent.Error(
                    "No API key saved for ${config.provider.displayName}. Configure your API key in API Settings."
                )
            )
            return@flow
        }

        val systemPrompt = IqEditPrompts.buildSystemPrompt(preferences)
        val prompt = IqEditPrompts.buildToolPrompt(tool, selectedOption, userInput)
        val turns = listOf(ChatTurn(ChatRole.USER, prompt))

        if (isGoogleRoute(config.provider, config.baseUrl, apiKey)) {
            emitAll(
                geminiClient.streamChat(
                    baseUrl = config.baseUrl,
                    apiKey = apiKey,
                    model = config.chatModel,
                    systemPrompt = systemPrompt,
                    turns = turns
                )
            )
        } else {
            emitAll(
                openAiClient.streamChatCompletions(
                    baseUrl = config.baseUrl,
                    apiKey = apiKey,
                    model = config.chatModel,
                    systemPrompt = systemPrompt,
                    turns = turns
                )
            )
        }
    }

    override suspend fun generateImage(
        prompt: String,
        style: ImageStylePreset,
        aspectRatio: ImageAspectRatio
    ): Result<GeneratedImageOutput> {
        val config = settingsRepository.apiConfigFlow.first()
        if (config.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
            return Result.failure(
                IllegalStateException(
                    "No Image API configured. Select Google AI Studio, Vertex Express, or OpenAI in API Settings and enter your API key."
                )
            )
        }

        val apiKey = settingsRepository.getDecryptedApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(
                IllegalStateException("No API key configured. Open API Settings to enter your API key.")
            )
        }

        return if (isGoogleRoute(config.provider, config.baseUrl, apiKey)) {
            val effectiveImageModel = config.imageModel.ifBlank { AiProviderType.GOOGLE_GEMINI.defaultImageModel }
            geminiClient.generateImage(
                baseUrl = config.baseUrl,
                apiKey = apiKey,
                imageModel = effectiveImageModel,
                prompt = prompt,
                style = style,
                aspectRatio = aspectRatio
            )
        } else {
            if (config.imageModel.isBlank()) {
                return Result.failure(
                    IllegalStateException(
                        "No Image Model configured for ${config.provider.displayName}. Specify an image model in API Settings."
                    )
                )
            }
            openAiClient.generateImage(
                baseUrl = config.baseUrl,
                apiKey = apiKey,
                imageModel = config.imageModel,
                prompt = prompt,
                style = style,
                aspectRatio = aspectRatio
            )
        }
    }

    override suspend fun testConnection(
        baseUrl: String,
        apiKey: String,
        chatModel: String
    ): ConnectionStatus {
        val config = settingsRepository.apiConfigFlow.first()
        return if (isGoogleRoute(config.provider, baseUrl, apiKey)) {
            val effectiveBase = when {
                baseUrl.contains("googleapis.com", ignoreCase = true) -> baseUrl
                AiProviderType.isVertexExpressKey(apiKey) -> GeminiApiClient.DEFAULT_VERTEX_EXPRESS_BASE_URL
                else -> GeminiApiClient.DEFAULT_GEMINI_BASE_URL
            }
            val effectiveModel = if (chatModel.startsWith("gemini", ignoreCase = true)) {
                chatModel
            } else {
                AiProviderType.GOOGLE_GEMINI.defaultChatModel
            }
            geminiClient.testConnection(effectiveBase, apiKey, effectiveModel)
        } else {
            openAiClient.testConnection(baseUrl, apiKey, chatModel)
        }
    }

    private fun isGoogleRoute(provider: AiProviderType, baseUrl: String, apiKey: String): Boolean {
        return provider == AiProviderType.GOOGLE_GEMINI ||
            provider == AiProviderType.VERTEX_EXPRESS ||
            baseUrl.contains("googleapis.com", ignoreCase = true) ||
            AiProviderType.isGoogleKey(apiKey)
    }
}
