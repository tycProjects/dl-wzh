package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.AiRepository
import com.example.data.ai.AiRepositoryImpl
import com.example.data.ai.ChatTurn
import com.example.data.ai.GeminiApiClient
import com.example.data.ai.OpenAiCompatibleClient
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.GeneratedImageEntity
import com.example.data.local.IqEditDatabase
import com.example.data.local.SettingsRepository
import com.example.data.repository.ChatRepository
import com.example.domain.model.AiProviderType
import com.example.domain.model.AiStreamEvent
import com.example.domain.model.AiToolType
import com.example.domain.model.ApiConfig
import com.example.domain.model.AppDestination
import com.example.domain.model.ChatRole
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ImageAspectRatio
import com.example.domain.model.ImageStylePreset
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed interface ImageStudioUiState {
    data object Idle : ImageStudioUiState
    data object Loading : ImageStudioUiState
    data class Success(val image: GeneratedImageEntity) : ImageStudioUiState
    data class Error(val message: String) : ImageStudioUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val chatRepository: ChatRepository,
    private val settingsRepository: SettingsRepository,
    private val aiRepository: AiRepository
) : ViewModel() {

    private val _destination = MutableStateFlow(AppDestination.CHAT)
    val destination: StateFlow<AppDestination> = _destination.asStateFlow()

    private val _activeTool = MutableStateFlow(AiToolType.WRITING)
    val activeTool: StateFlow<AiToolType> = _activeTool.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> = _searchQuery
        .flatMapLatest { query -> chatRepository.observeConversations(query) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeMessages: StateFlow<List<ChatMessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else chatRepository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val imageHistory: StateFlow<List<GeneratedImageEntity>> = chatRepository.observeGeneratedImages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val apiConfig: StateFlow<ApiConfig> = settingsRepository.apiConfigFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ApiConfig())

    val userPreferences: StateFlow<UserPreferences> = settingsRepository.userPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPreferences())

    private val _isGeneratingChat = MutableStateFlow(false)
    val isGeneratingChat: StateFlow<Boolean> = _isGeneratingChat.asStateFlow()

    private val _streamingAssistantText = MutableStateFlow("")
    val streamingAssistantText: StateFlow<String> = _streamingAssistantText.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessageEntity?>(null)
    val editingMessage: StateFlow<ChatMessageEntity?> = _editingMessage.asStateFlow()

    private val _isGeneratingTool = MutableStateFlow(false)
    val isGeneratingTool: StateFlow<Boolean> = _isGeneratingTool.asStateFlow()

    private val _toolOutputText = MutableStateFlow("")
    val toolOutputText: StateFlow<String> = _toolOutputText.asStateFlow()

    private val _toolIsPlaceholder = MutableStateFlow(false)
    val toolIsPlaceholder: StateFlow<Boolean> = _toolIsPlaceholder.asStateFlow()

    private val _toolError = MutableStateFlow<String?>(null)
    val toolError: StateFlow<String?> = _toolError.asStateFlow()

    private val _imageStudioState = MutableStateFlow<ImageStudioUiState>(ImageStudioUiState.Idle)
    val imageStudioState: StateFlow<ImageStudioUiState> = _imageStudioState.asStateFlow()

    private val _connectionStatus = MutableStateFlow<ConnectionStatus>(ConnectionStatus.RequiresFirebase)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private var chatJob: Job? = null
    private var toolJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.apiConfigFlow.collect { cfg ->
                val current = _connectionStatus.value
                if (current is ConnectionStatus.Testing) return@collect
                _connectionStatus.value = when {
                    cfg.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE ->
                        ConnectionStatus.RequiresFirebase
                    !cfg.hasApiKey ->
                        ConnectionStatus.NotConfigured
                    current is ConnectionStatus.Error -> current
                    current is ConnectionStatus.Connected -> current
                    else -> ConnectionStatus.Connected("Key saved (${cfg.chatModel})")
                }
            }
        }
    }

    fun navigateTo(dest: AppDestination) {
        _destination.value = dest
    }

    fun openTool(tool: AiToolType) {
        if (tool == AiToolType.IMAGE_CREATOR) {
            _destination.value = AppDestination.IMAGE_STUDIO
            return
        }
        _activeTool.value = tool
        _toolOutputText.value = ""
        _toolError.value = null
        _toolIsPlaceholder.value = false
        _destination.value = AppDestination.TOOL_WORKSPACE
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun startNewChat() {
        chatJob?.cancel()
        _isGeneratingChat.value = false
        _streamingAssistantText.value = ""
        _chatError.value = null
        _editingMessage.value = null
        _activeConversationId.value = null
        _destination.value = AppDestination.CHAT
    }

    fun selectConversation(conversationId: String) {
        chatJob?.cancel()
        _isGeneratingChat.value = false
        _streamingAssistantText.value = ""
        _chatError.value = null
        _editingMessage.value = null
        _activeConversationId.value = conversationId
        _destination.value = AppDestination.CHAT
    }

    fun startEditingMessage(message: ChatMessageEntity) {
        _editingMessage.value = message
    }

    fun cancelEditingMessage() {
        _editingMessage.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) {
            showToast("Please enter a message before sending.")
            return
        }
        if (_isGeneratingChat.value) return

        val editing = _editingMessage.value
        chatJob = viewModelScope.launch {
            _chatError.value = null
            _isGeneratingChat.value = true
            _streamingAssistantText.value = ""

            try {
                val convId = if (editing != null) {
                    chatRepository.deleteMessagesFrom(editing.conversationId, editing.timestamp)
                    _editingMessage.value = null
                    editing.conversationId
                } else {
                    _activeConversationId.value ?: chatRepository.createConversation().also {
                        _activeConversationId.value = it
                    }
                }

                chatRepository.appendMessage(convId, ChatRole.USER, text)
                streamAssistantReply(convId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed sending message", e)
                _chatError.value = e.localizedMessage ?: "Failed to send message."
            } finally {
                _isGeneratingChat.value = false
                _streamingAssistantText.value = ""
            }
        }
    }

    fun regenerateLastResponse() {
        val convId = _activeConversationId.value ?: return
        if (_isGeneratingChat.value) return

        chatJob = viewModelScope.launch {
            _chatError.value = null
            _isGeneratingChat.value = true
            _streamingAssistantText.value = ""
            try {
                val currentMessages = chatRepository.getMessagesOnce(convId)
                val lastAssistant = currentMessages.lastOrNull { it.role == ChatRole.ASSISTANT.name }
                if (lastAssistant != null) {
                    chatRepository.deleteMessageById(lastAssistant.id)
                }
                streamAssistantReply(convId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed regenerating response", e)
                _chatError.value = e.localizedMessage ?: "Regeneration failed."
            } finally {
                _isGeneratingChat.value = false
                _streamingAssistantText.value = ""
            }
        }
    }

    private suspend fun streamAssistantReply(conversationId: String) {
        val historyEntities = chatRepository.getMessagesOnce(conversationId)
        val turns = historyEntities.map {
            ChatTurn(
                role = if (it.role == ChatRole.USER.name) ChatRole.USER else ChatRole.ASSISTANT,
                content = it.content
            )
        }
        val prefs = userPreferences.value

        var finalContent = ""
        var finalIsPlaceholder = false
        var errorMessage: String? = null

        withTimeout(95_000L) {
            aiRepository.streamChat(turns, prefs).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        _streamingAssistantText.value = event.text
                    }
                    is AiStreamEvent.Completed -> {
                        finalContent = event.fullText
                        finalIsPlaceholder = event.isPlaceholder
                    }
                    is AiStreamEvent.Error -> {
                        errorMessage = event.message
                    }
                }
            }
        }

        if (errorMessage != null) {
            _chatError.value = errorMessage
        } else if (finalContent.isNotBlank()) {
            chatRepository.appendMessage(
                conversationId = conversationId,
                role = ChatRole.ASSISTANT,
                content = finalContent,
                isPlaceholder = finalIsPlaceholder
            )
        } else {
            _chatError.value = "No response received from AI provider."
        }
    }

    fun executeTool(tool: AiToolType, selectedOption: String, input: String) {
        val cleanInput = input.trim()
        if (cleanInput.isEmpty()) {
            showToast("Please enter input text first.")
            return
        }
        toolJob?.cancel()
        toolJob = viewModelScope.launch {
            _isGeneratingTool.value = true
            _toolError.value = null
            _toolOutputText.value = ""
            _toolIsPlaceholder.value = false
            try {
                withTimeout(95_000L) {
                    aiRepository.streamToolExecution(
                        tool = tool,
                        selectedOption = selectedOption,
                        userInput = cleanInput,
                        preferences = userPreferences.value
                    ).collect { event ->
                        when (event) {
                            is AiStreamEvent.Delta -> _toolOutputText.value = event.text
                            is AiStreamEvent.Completed -> {
                                _toolOutputText.value = event.fullText
                                _toolIsPlaceholder.value = event.isPlaceholder
                            }
                            is AiStreamEvent.Error -> _toolError.value = event.message
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tool execution error", e)
                _toolError.value = e.localizedMessage ?: "Tool execution failed."
            } finally {
                _isGeneratingTool.value = false
            }
        }
    }

    fun continueToolResultInChat(tool: AiToolType, prompt: String, output: String, isPlaceholder: Boolean) {
        viewModelScope.launch {
            val convId = chatRepository.createConversation("${tool.title}: ${prompt.take(24)}")
            chatRepository.appendMessage(convId, ChatRole.USER, prompt, toolTag = tool.title)
            chatRepository.appendMessage(convId, ChatRole.ASSISTANT, output, isPlaceholder = isPlaceholder, toolTag = tool.title)
            _activeConversationId.value = convId
            _destination.value = AppDestination.CHAT
        }
    }

    fun generateImage(prompt: String, style: ImageStylePreset, aspectRatio: ImageAspectRatio) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            showToast("Enter an image description first.")
            return
        }
        viewModelScope.launch {
            _imageStudioState.value = ImageStudioUiState.Loading
            try {
                val result = withTimeout(90_000L) {
                    aiRepository.generateImage(cleanPrompt, style, aspectRatio)
                }
                result.fold(
                    onSuccess = { output ->
                        val saved = chatRepository.saveGeneratedImageRecord(
                            prompt = cleanPrompt,
                            style = style.label,
                            aspectRatio = aspectRatio.label,
                            localFilePath = output.localFilePath,
                            modelUsed = output.modelUsed
                        )
                        _imageStudioState.value = ImageStudioUiState.Success(saved)
                    },
                    onFailure = { err ->
                        _imageStudioState.value = ImageStudioUiState.Error(
                            err.localizedMessage ?: "Image generation failed."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _imageStudioState.value = ImageStudioUiState.Error(
                    e.localizedMessage ?: "Image generation timed out or failed."
                )
            }
        }
    }

    fun selectHistoryImage(entity: GeneratedImageEntity) {
        _imageStudioState.value = ImageStudioUiState.Success(entity)
    }

    fun deleteHistoryImage(entity: GeneratedImageEntity) {
        viewModelScope.launch {
            chatRepository.deleteGeneratedImage(entity)
            val current = _imageStudioState.value
            if (current is ImageStudioUiState.Success && current.image.id == entity.id) {
                _imageStudioState.value = ImageStudioUiState.Idle
            }
            showToast("Image removed from history.")
        }
    }

    fun saveImageToGallery(entity: GeneratedImageEntity) {
        viewModelScope.launch {
            val res = chatRepository.saveImageToGallery(entity.localFilePath)
            res.fold(
                onSuccess = { showToast("Saved to Pictures/IQ Edit") },
                onFailure = { showToast("Save failed: ${it.localizedMessage ?: "Unknown error"}") }
            )
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            chatRepository.renameConversation(conversationId, newTitle)
            showToast("Conversation renamed.")
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            chatRepository.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            showToast("Conversation deleted.")
        }
    }

    fun saveApiConfiguration(
        provider: AiProviderType,
        baseUrl: String,
        chatModel: String,
        imageModel: String,
        newRawApiKey: String?
    ) {
        viewModelScope.launch {
            val trimmedKey = newRawApiKey?.trim()?.takeIf { it.isNotBlank() }
            val resolvedProvider = when {
                trimmedKey != null && AiProviderType.isVertexExpressKey(trimmedKey) &&
                    (provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE || provider == AiProviderType.GOOGLE_GEMINI ||
                        provider == AiProviderType.OPENAI || provider == AiProviderType.OPENROUTER ||
                        provider == AiProviderType.GROQ || provider == AiProviderType.CUSTOM_OPENAI) ->
                    AiProviderType.VERTEX_EXPRESS
                trimmedKey != null && AiProviderType.isGoogleKey(trimmedKey) &&
                    provider != AiProviderType.GOOGLE_GEMINI && provider != AiProviderType.VERTEX_EXPRESS ->
                    AiProviderType.preferredGoogleProviderForKey(trimmedKey)
                else -> provider
            }

            val isGoogle = resolvedProvider == AiProviderType.GOOGLE_GEMINI || resolvedProvider == AiProviderType.VERTEX_EXPRESS
            val resolvedBase = when {
                resolvedProvider == AiProviderType.VERTEX_EXPRESS &&
                    (baseUrl.isBlank() || !baseUrl.contains("aiplatform.googleapis.com")) ->
                    AiProviderType.VERTEX_EXPRESS.defaultBaseUrl
                isGoogle && (baseUrl.isBlank() || !baseUrl.contains("googleapis.com")) ->
                    resolvedProvider.defaultBaseUrl
                else -> baseUrl
            }
            val resolvedModel = when {
                isGoogle && (chatModel.isBlank() || chatModel == "preview-placeholder" || !chatModel.contains("gemini", ignoreCase = true)) ->
                    resolvedProvider.defaultChatModel
                else -> chatModel
            }
            val resolvedImageModel = when {
                isGoogle && imageModel.isBlank() -> resolvedProvider.defaultImageModel
                else -> imageModel
            }

            settingsRepository.saveApiConfiguration(
                resolvedProvider,
                resolvedBase,
                resolvedModel,
                resolvedImageModel,
                trimmedKey
            )

            if (resolvedProvider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
                _connectionStatus.value = ConnectionStatus.RequiresFirebase
                showToast("Switched to Preview Mode.")
                return@launch
            }

            val keyToVerify = trimmedKey ?: settingsRepository.getDecryptedApiKey()
            if (keyToVerify.isBlank()) {
                _connectionStatus.value = ConnectionStatus.NotConfigured
                showToast("Settings saved. Add an API key to connect.")
            } else {
                _connectionStatus.value = ConnectionStatus.Testing
                val status = aiRepository.testConnection(resolvedBase, keyToVerify, resolvedModel)
                _connectionStatus.value = status
                if (status is ConnectionStatus.Connected) {
                    showToast("API key saved & verified!")
                } else {
                    showToast("API key saved, but connection check failed.")
                }
            }
        }
    }

    fun removeApiKey() {
        viewModelScope.launch {
            settingsRepository.removeApiKey()
            _connectionStatus.value = ConnectionStatus.NotConfigured
            showToast("Saved API key removed.")
        }
    }

    fun testApiConnection(
        provider: AiProviderType,
        baseUrl: String,
        chatModel: String,
        pendingRawKey: String
    ) {
        viewModelScope.launch {
            val trimmedPending = pendingRawKey.trim()
            if (provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE && !AiProviderType.isGoogleKey(trimmedPending)) {
                _connectionStatus.value = ConnectionStatus.RequiresFirebase
                return@launch
            }
            val effectiveProvider = when {
                trimmedPending.isNotBlank() && AiProviderType.isVertexExpressKey(trimmedPending) ->
                    AiProviderType.VERTEX_EXPRESS
                trimmedPending.isNotBlank() && AiProviderType.isGoogleKey(trimmedPending) &&
                    provider != AiProviderType.GOOGLE_GEMINI && provider != AiProviderType.VERTEX_EXPRESS ->
                    AiProviderType.preferredGoogleProviderForKey(trimmedPending)
                else -> provider
            }
            val isGoogle = effectiveProvider == AiProviderType.GOOGLE_GEMINI ||
                effectiveProvider == AiProviderType.VERTEX_EXPRESS
            val effectiveBase = when {
                effectiveProvider == AiProviderType.VERTEX_EXPRESS &&
                    (baseUrl.isBlank() || !baseUrl.contains("aiplatform.googleapis.com")) ->
                    AiProviderType.VERTEX_EXPRESS.defaultBaseUrl
                else -> baseUrl.trim().ifBlank { effectiveProvider.defaultBaseUrl }
            }
            val effectiveModel = when {
                isGoogle && (chatModel.isBlank() || chatModel == "preview-placeholder" || !chatModel.contains("gemini", ignoreCase = true)) ->
                    effectiveProvider.defaultChatModel
                else -> chatModel.trim().ifBlank { effectiveProvider.defaultChatModel }
            }

            // Save pending edits first so testing matches active configuration
            if (trimmedPending.isNotBlank()) {
                settingsRepository.saveApiConfiguration(
                    effectiveProvider,
                    effectiveBase,
                    effectiveModel,
                    effectiveProvider.defaultImageModel,
                    trimmedPending
                )
            }

            _connectionStatus.value = ConnectionStatus.Testing
            val keyToUse = trimmedPending.ifBlank { settingsRepository.getDecryptedApiKey() }
            val result = aiRepository.testConnection(effectiveBase, keyToUse, effectiveModel)
            _connectionStatus.value = result
        }
    }

    fun updateUserPreferences(preferences: UserPreferences) {
        viewModelScope.launch {
            settingsRepository.updateUserPreferences(preferences)
            showToast("Preferences updated.")
        }
    }

    fun clearAllChatHistory() {
        viewModelScope.launch {
            chatRepository.clearAllConversations()
            _activeConversationId.value = null
            showToast("All chat history cleared.")
        }
    }

    fun clearAllImageHistory() {
        viewModelScope.launch {
            chatRepository.clearAllGeneratedImages()
            _imageStudioState.value = ImageStudioUiState.Idle
            showToast("Image history cleared.")
        }
    }

    fun showToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    companion object {
        private const val TAG = "MainViewModel"

        fun provideFactory(appContext: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val db = IqEditDatabase.getInstance(appContext)
                val settingsRepo = SettingsRepository(appContext)
                val chatRepo = ChatRepository(appContext, db.iqEditDao())
                val openAiClient = OpenAiCompatibleClient(appContext)
                val geminiClient = GeminiApiClient(appContext)
                val aiRepo = AiRepositoryImpl(settingsRepo, openAiClient, geminiClient)
                MainViewModel(chatRepo, settingsRepo, aiRepo)
            }
        }
    }
}
