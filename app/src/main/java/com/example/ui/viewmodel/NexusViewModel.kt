package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.GuardrailsEngine
import com.example.core.RagContextBuilder
import com.example.data.local.SettingsDataStore
import com.example.data.model.AgentRole
import com.example.data.model.AiEngineOption
import com.example.data.model.AuditLog
import com.example.data.model.CanvasDoc
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.KnowledgeDoc
import com.example.data.model.LocalAppSettings
import com.example.data.model.SecondaryAiConfig
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.remote.ConnectionTestResult
import com.example.data.remote.GeminiAiService
import com.example.data.remote.SecondaryAiService
import com.example.data.remote.StudioAspectRatio
import com.example.data.remote.StudioImageModel
import com.example.data.repository.NexusFirestoreRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NexusViewModel"

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap, val prompt: String, val modelLabel: String) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

data class StreamingChatState(
    val isGenerating: Boolean = false,
    val primaryEngineLabel: String = "",
    val primaryText: String = "",
    val secondaryEngineLabel: String = "",
    val secondaryText: String = "",
    val isDualMode: Boolean = false,
    val ragMatchedTitles: List<String> = emptyList(),
    val lastPiiRedactedCount: Int = 0
)

data class CanvasAiState(
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class NexusViewModel(
    private val repository: NexusFirestoreRepository,
    private val settingsStore: SettingsDataStore,
    private val geminiService: GeminiAiService,
    private val secondaryAiService: SecondaryAiService,
    private val currentUserId: String
) : ViewModel() {

    val settings: StateFlow<LocalAppSettings> = settingsStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LocalAppSettings()
        )

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .toUiStateFlow("Failed to load profile")

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .toUiStateFlow("Failed to load conversations")

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, convId)
                    .toUiStateFlowRaw("Failed to load messages")
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Success(emptyList())
        )

    val canvasDocsState: StateFlow<UiState<List<CanvasDoc>>> =
        repository.observeCanvasDocs(currentUserId)
            .toUiStateFlow("Failed to load canvas documents")

    val knowledgeDocsState: StateFlow<UiState<List<KnowledgeDoc>>> =
        repository.observeKnowledgeDocs(currentUserId)
            .toUiStateFlow("Failed to load knowledge base")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        repository.observeAuditLogs(currentUserId)
            .toUiStateFlow("Failed to load audit logs")

    private val _streamingState = MutableStateFlow(StreamingChatState())
    val streamingState: StateFlow<StreamingChatState> = _streamingState.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    private val _canvasAiState = MutableStateFlow(CanvasAiState())
    val canvasAiState: StateFlow<CanvasAiState> = _canvasAiState.asStateFlow()

    private val _connectionTestState = MutableStateFlow<ConnectionTestResult?>(null)
    val connectionTestState: StateFlow<ConnectionTestResult?> = _connectionTestState.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private var activeStreamJob: Job? = null

    private fun <T> Flow<T>.toUiStateFlowRaw(fallbackError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, fallbackError, rootError)
                emit(UiState.Error(rootError.message ?: fallbackError))
            }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
        toUiStateFlowRaw(fallbackError).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun startNewConversation() {
        activeStreamJob?.cancel()
        _streamingState.value = StreamingChatState()
        _activeConversationId.value = null
    }

    fun stopGenerating() {
        activeStreamJob?.cancel()
        _streamingState.value = _streamingState.value.copy(isGenerating = false)
    }

    fun setActiveEngine(engine: AiEngineOption) {
        viewModelScope.launch { settingsStore.setActiveEngine(engine) }
    }

    fun setActiveAgent(agent: AgentRole) {
        viewModelScope.launch { settingsStore.setActiveAgent(agent) }
    }

    fun setPiiGuardrail(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setPiiGuardrailEnabled(enabled) }
    }

    fun setAutoRag(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoRagEnabled(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun saveSecondaryAiConfig(config: SecondaryAiConfig) {
        viewModelScope.launch {
            if (config.baseUrl.isNotBlank()) {
                val urlCheck = GuardrailsEngine.validateExternalEndpointUrl(config.baseUrl)
                if (urlCheck.isFailure) {
                    _bannerMessage.value = urlCheck.exceptionOrNull()?.message
                    return@launch
                }
            }
            settingsStore.saveSecondaryAiConfig(config)
            _bannerMessage.value = "Secondary AI engine saved securely on this device."
        }
    }

    fun clearSecondaryApiKey() {
        viewModelScope.launch {
            settingsStore.clearSecondaryApiKey()
            _connectionTestState.value = null
            _bannerMessage.value = "Secondary AI API key removed from this device."
        }
    }

    fun testSecondaryConnection(config: SecondaryAiConfig) {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestState.value = null
            try {
                val result = secondaryAiService.testConnection(config)
                _connectionTestState.value = result
                repository.addAuditLog(
                    userId = currentUserId,
                    engine = config.providerPreset.displayName,
                    modelName = config.modelName.ifBlank { "custom" },
                    agentRole = settings.value.activeAgent,
                    actionType = "connection_test",
                    status = if (result.success) "success" else "error",
                    latencyMs = result.latencyMs,
                    piiRedacted = 0
                )
            } finally {
                _isTestingConnection.value = false
            }
        }
    }

    fun sendChatMessage(rawPrompt: String, attachedImage: Bitmap? = null) {
        val trimmed = rawPrompt.trim()
        if (trimmed.isEmpty() && attachedImage == null) return

        val currentSettings = settings.value
        val engine = currentSettings.activeEngine
        val agent = currentSettings.activeAgent
        val secondaryConfig = currentSettings.secondaryAi

        if ((engine == AiEngineOption.SECONDARY_CUSTOM || engine == AiEngineOption.DUAL_COMPARE) &&
            !secondaryConfig.isConfigured
        ) {
            _bannerMessage.value =
                "Connect your Secondary AI API key in the Engines tab before using ${engine.displayName}."
            return
        }

        val promptForModel = trimmed.ifEmpty { "Analyze this attached image in detail." }
        val guardrail = GuardrailsEngine.scrubPii(
            input = promptForModel,
            enabled = currentSettings.piiGuardrailEnabled
        )
        val cleanPrompt = guardrail.sanitizedText

        val profile = (profileState.value as? UiState.Success)?.data
        val kbDocs = (knowledgeDocsState.value as? UiState.Success)?.data.orEmpty()
        val ragBuilt = RagContextBuilder.build(
            query = cleanPrompt,
            agentRole = agent,
            profile = profile,
            knowledgeDocs = kbDocs,
            ragEnabled = currentSettings.autoRagEnabled
        )
        val existingHistory = (messagesState.value as? UiState.Success)?.data.orEmpty()

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            try {
                // Ensure conversation exists
                val convId = _activeConversationId.value ?: run {
                    val autoTitle = cleanPrompt.replace("\n", " ").take(48)
                    val created = repository.createConversation(
                        userId = currentUserId,
                        title = autoTitle,
                        agentRole = agent,
                        engineId = engine.id,
                        initialPreview = cleanPrompt.take(120)
                    )
                    created.getOrElse { err ->
                        _bannerMessage.value = "Failed to create session: ${err.localizedMessage}"
                        return@launch
                    }.also { newId ->
                        _activeConversationId.value = newId
                    }
                }

                // Persist user message
                val userMsgDisplay = if (attachedImage != null) {
                    "[Image Attached]\n$cleanPrompt"
                } else {
                    cleanPrompt
                }
                repository.addMessage(
                    userId = currentUserId,
                    conversationId = convId,
                    role = "user",
                    content = userMsgDisplay,
                    engineLabel = "User",
                    agentRole = agent,
                    latencyMs = 0L,
                    ragSourcesCount = ragBuilt.matchedSources.size,
                    piiScrubbedCount = guardrail.redactedCount
                ).onFailure {
                    _bannerMessage.value = "Could not save message: ${it.localizedMessage}"
                }

                val isDual = engine.isDualCompare
                val secondaryLabel = "${secondaryConfig.providerPreset.displayName} (${secondaryConfig.modelName})"

                _streamingState.value = StreamingChatState(
                    isGenerating = true,
                    primaryEngineLabel = if (engine.isGemini) engine.displayName else secondaryLabel,
                    primaryText = "",
                    secondaryEngineLabel = if (isDual) secondaryLabel else "",
                    secondaryText = "",
                    isDualMode = isDual,
                    ragMatchedTitles = ragBuilt.matchedSources.map { it.title },
                    lastPiiRedactedCount = guardrail.redactedCount
                )

                if (isDual) {
                    val geminiStart = System.currentTimeMillis()
                    val secondaryStart = System.currentTimeMillis()

                    val geminiJob = async {
                        runCatching {
                            var latest = ""
                            geminiService.streamChatResponse(
                                modelName = AiEngineOption.GEMINI_FLASH.id,
                                systemInstruction = ragBuilt.systemPrompt,
                                history = existingHistory,
                                userPrompt = cleanPrompt,
                                attachedImage = attachedImage
                            ).collect { text ->
                                latest = text
                                _streamingState.value = _streamingState.value.copy(primaryText = text)
                            }
                            latest to (System.currentTimeMillis() - geminiStart)
                        }
                    }

                    val secondaryJob = async {
                        runCatching {
                            var latest = ""
                            secondaryAiService.streamChatResponse(
                                config = secondaryConfig,
                                systemInstruction = ragBuilt.systemPrompt,
                                history = existingHistory,
                                userPrompt = cleanPrompt,
                                attachedImage = attachedImage
                            ).collect { text ->
                                latest = text
                                _streamingState.value = _streamingState.value.copy(secondaryText = text)
                            }
                            latest to (System.currentTimeMillis() - secondaryStart)
                        }
                    }

                    val gResult = geminiJob.await()
                    val sResult = secondaryJob.await()

                    var savedCount = 1L
                    var lastPreview = ""

                    gResult.onSuccess { (text, latency) ->
                        savedCount++
                        lastPreview = text.take(180)
                        repository.addMessage(
                            userId = currentUserId,
                            conversationId = convId,
                            role = "assistant",
                            content = text,
                            engineLabel = "Gemini 3.8 Flash",
                            agentRole = agent,
                            latencyMs = latency,
                            ragSourcesCount = ragBuilt.matchedSources.size,
                            piiScrubbedCount = guardrail.redactedCount
                        )
                        repository.addAuditLog(
                            userId = currentUserId,
                            engine = "Gemini AI Logic",
                            modelName = AiEngineOption.GEMINI_FLASH.id,
                            agentRole = agent,
                            actionType = if (attachedImage != null) "vision" else "dual_chat",
                            status = "success",
                            latencyMs = latency,
                            piiRedacted = guardrail.redactedCount
                        )
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        _bannerMessage.value = "Gemini failed: ${err.localizedMessage}"
                        repository.addAuditLog(
                            userId = currentUserId,
                            engine = "Gemini AI Logic",
                            modelName = AiEngineOption.GEMINI_FLASH.id,
                            agentRole = agent,
                            actionType = "dual_chat",
                            status = "error",
                            latencyMs = System.currentTimeMillis() - geminiStart,
                            piiRedacted = guardrail.redactedCount
                        )
                    }

                    sResult.onSuccess { (text, latency) ->
                        savedCount++
                        lastPreview = text.take(180)
                        repository.addMessage(
                            userId = currentUserId,
                            conversationId = convId,
                            role = "assistant",
                            content = text,
                            engineLabel = secondaryLabel,
                            agentRole = agent,
                            latencyMs = latency,
                            ragSourcesCount = ragBuilt.matchedSources.size,
                            piiScrubbedCount = guardrail.redactedCount
                        )
                        repository.addAuditLog(
                            userId = currentUserId,
                            engine = secondaryConfig.providerPreset.displayName,
                            modelName = secondaryConfig.modelName,
                            agentRole = agent,
                            actionType = if (attachedImage != null) "vision" else "dual_chat",
                            status = "success",
                            latencyMs = latency,
                            piiRedacted = guardrail.redactedCount
                        )
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        _bannerMessage.value = "Secondary AI failed: ${err.localizedMessage}"
                        repository.addAuditLog(
                            userId = currentUserId,
                            engine = secondaryConfig.providerPreset.displayName,
                            modelName = secondaryConfig.modelName,
                            agentRole = agent,
                            actionType = "dual_chat",
                            status = "error",
                            latencyMs = System.currentTimeMillis() - secondaryStart,
                            piiRedacted = guardrail.redactedCount
                        )
                    }

                    repository.updateConversationMeta(
                        userId = currentUserId,
                        conversationId = convId,
                        agentRole = agent,
                        engineId = engine.id,
                        lastMessagePreview = lastPreview.ifBlank { cleanPrompt.take(120) },
                        incrementMessagesBy = savedCount
                    )
                } else {
                    val startMs = System.currentTimeMillis()
                    var finalReply = ""
                    val usedEngineName = if (engine.isGemini) "Gemini AI Logic" else secondaryConfig.providerPreset.displayName
                    val usedModelName = if (engine.isGemini) engine.id else secondaryConfig.modelName
                    val displayEngineLabel = if (engine.isGemini) engine.displayName else secondaryLabel

                    try {
                        val streamFlow = if (engine.isGemini) {
                            geminiService.streamChatResponse(
                                modelName = engine.id,
                                systemInstruction = ragBuilt.systemPrompt,
                                history = existingHistory,
                                userPrompt = cleanPrompt,
                                attachedImage = attachedImage
                            )
                        } else {
                            secondaryAiService.streamChatResponse(
                                config = secondaryConfig,
                                systemInstruction = ragBuilt.systemPrompt,
                                history = existingHistory,
                                userPrompt = cleanPrompt,
                                attachedImage = attachedImage
                            )
                        }

                        streamFlow.collect { chunkedAccumulated ->
                            finalReply = chunkedAccumulated
                            _streamingState.value = _streamingState.value.copy(
                                primaryText = chunkedAccumulated
                            )
                        }

                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        repository.addMessage(
                            userId = currentUserId,
                            conversationId = convId,
                            role = "assistant",
                            content = finalReply,
                            engineLabel = displayEngineLabel,
                            agentRole = agent,
                            latencyMs = elapsed,
                            ragSourcesCount = ragBuilt.matchedSources.size,
                            piiScrubbedCount = guardrail.redactedCount
                        )
                        repository.updateConversationMeta(
                            userId = currentUserId,
                            conversationId = convId,
                            agentRole = agent,
                            engineId = engine.id,
                            lastMessagePreview = finalReply.take(180),
                            incrementMessagesBy = 2L
                        )
                        repository.addAuditLog(
                            userId = currentUserId,
                            engine = usedEngineName,
                            modelName = usedModelName,
                            agentRole = agent,
                            actionType = if (attachedImage != null) "vision" else "chat",
                            status = "success",
                            latencyMs = elapsed,
                            piiRedacted = guardrail.redactedCount
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        val elapsed = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                        Log.e(TAG, "Chat inference failed", e)
                        _bannerMessage.value = e.localizedMessage ?: "AI generation failed."
                        repository.addAuditLog(
                            userId = currentUserId,
                            engine = usedEngineName,
                            modelName = usedModelName,
                            agentRole = agent,
                            actionType = if (attachedImage != null) "vision" else "chat",
                            status = "error",
                            latencyMs = elapsed,
                            piiRedacted = guardrail.redactedCount
                        )
                    }
                }
            } finally {
                _streamingState.value = _streamingState.value.copy(
                    isGenerating = false,
                    primaryText = "",
                    secondaryText = ""
                )
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            repository.deleteConversation(currentUserId, conversationId).onFailure {
                _bannerMessage.value = "Failed to delete session: ${it.localizedMessage}"
            }
        }
    }

    // --- Image Studio ---

    fun generateStudioImage(
        prompt: String,
        model: StudioImageModel,
        aspectRatio: StudioAspectRatio,
        referenceBitmap: Bitmap? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return

        viewModelScope.launch {
            _imageGenState.value = ImageGenUiState.Loading
            val started = System.currentTimeMillis()
            try {
                val bitmap = geminiService.generateImage(
                    studioModel = model,
                    aspectRatio = aspectRatio,
                    prompt = cleanPrompt,
                    referenceBitmap = referenceBitmap
                )
                val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                _imageGenState.value = ImageGenUiState.Success(
                    bitmap = bitmap,
                    prompt = cleanPrompt,
                    modelLabel = "${model.displayName} • ${aspectRatio.label}"
                )
                repository.addAuditLog(
                    userId = currentUserId,
                    engine = "Gemini AI Logic",
                    modelName = model.modelId,
                    agentRole = AgentRole.ORCHESTRATOR,
                    actionType = if (referenceBitmap != null) "image_edit" else "image_gen",
                    status = "success",
                    latencyMs = elapsed,
                    piiRedacted = 0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                Log.e(TAG, "Studio image generation failed", e)
                _imageGenState.value = ImageGenUiState.Error(
                    e.localizedMessage ?: "Image generation failed."
                )
                repository.addAuditLog(
                    userId = currentUserId,
                    engine = "Gemini AI Logic",
                    modelName = model.modelId,
                    agentRole = AgentRole.ORCHESTRATOR,
                    actionType = "image_gen",
                    status = "error",
                    latencyMs = elapsed,
                    piiRedacted = 0
                )
            }
        }
    }

    fun resetImageStudio() {
        _imageGenState.value = ImageGenUiState.Idle
    }

    // --- Canvas Workspace ---

    fun saveCanvasDoc(
        docId: String?,
        title: String,
        language: String,
        content: String,
        summary: String,
        onSaved: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveCanvasDoc(
                userId = currentUserId,
                docId = docId,
                title = title,
                language = language,
                content = content,
                summary = summary
            ).onSuccess { savedId ->
                _bannerMessage.value = "Canvas artifact saved to cloud."
                onSaved(savedId)
            }.onFailure { err ->
                _bannerMessage.value = "Failed to save canvas: ${err.localizedMessage}"
            }
        }
    }

    fun sendResponseToCanvas(title: String, content: String) {
        val detectedLanguage = when {
            content.contains("```kotlin") || content.contains("fun ") -> "Kotlin"
            content.contains("```python") || content.contains("def ") -> "Python"
            content.contains("```json") -> "JSON"
            content.contains("```sql") -> "SQL"
            content.contains("```") -> "Code"
            else -> "Markdown"
        }
        saveCanvasDoc(
            docId = null,
            title = title.take(80).ifBlank { "AI Canvas Export" },
            language = detectedLanguage,
            content = content,
            summary = content.replace("\n", " ").take(120)
        )
    }

    fun deleteCanvasDoc(docId: String) {
        viewModelScope.launch {
            repository.deleteCanvasDoc(currentUserId, docId).onFailure {
                _bannerMessage.value = "Failed to delete canvas: ${it.localizedMessage}"
            }
        }
    }

    fun runCanvasAiAction(
        actionLabel: String,
        language: String,
        currentContent: String,
        onResult: (String) -> Unit
    ) {
        if (currentContent.isBlank()) return
        val currentSettings = settings.value
        val engine = currentSettings.activeEngine
        val useSecondary = engine == AiEngineOption.SECONDARY_CUSTOM && currentSettings.secondaryAi.isConfigured

        viewModelScope.launch {
            _canvasAiState.value = CanvasAiState(isBusy = true, statusMessage = "$actionLabel...")
            val started = System.currentTimeMillis()
            val systemPrompt = "You are Nexus Canvas Studio AI ($language specialist). Return clean, directly usable output without unnecessary filler."
            val taskPrompt = "$actionLabel the following $language content:\n\n$currentContent"
            try {
                val output = if (useSecondary) {
                    secondaryAiService.generateSingleText(
                        config = currentSettings.secondaryAi,
                        systemInstruction = systemPrompt,
                        prompt = taskPrompt
                    )
                } else {
                    val modelId = if (engine.isGemini && !engine.isDualCompare) engine.id else AiEngineOption.GEMINI_FLASH.id
                    geminiService.generateSingleText(
                        modelName = modelId,
                        systemInstruction = systemPrompt,
                        prompt = taskPrompt
                    )
                }
                val elapsed = (System.currentTimeMillis() - started).coerceAtLeast(1L)
                onResult(output)
                repository.addAuditLog(
                    userId = currentUserId,
                    engine = if (useSecondary) currentSettings.secondaryAi.providerPreset.displayName else "Gemini AI Logic",
                    modelName = if (useSecondary) currentSettings.secondaryAi.modelName else AiEngineOption.GEMINI_FLASH.id,
                    agentRole = AgentRole.CODING,
                    actionType = "canvas_ai",
                    status = "success",
                    latencyMs = elapsed,
                    piiRedacted = 0
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Canvas AI action failed", e)
                _bannerMessage.value = e.localizedMessage ?: "Canvas AI transform failed."
            } finally {
                _canvasAiState.value = CanvasAiState(isBusy = false, statusMessage = null)
            }
        }
    }

    // --- RAG Knowledge Base & Long-Term Profile ---

    fun saveUserProfile(
        displayName: String,
        roleTitle: String,
        customInstructions: String,
        preferredLanguage: String
    ) {
        viewModelScope.launch {
            repository.saveUserProfile(
                userId = currentUserId,
                displayName = displayName,
                roleTitle = roleTitle,
                customInstructions = customInstructions,
                preferredLanguage = preferredLanguage
            ).onSuccess {
                _bannerMessage.value = "Long-term AI profile synced."
            }.onFailure { err ->
                _bannerMessage.value = "Failed to save profile: ${err.localizedMessage}"
            }
        }
    }

    fun saveKnowledgeDoc(
        docId: String?,
        title: String,
        category: String,
        content: String,
        tagsRaw: String,
        active: Boolean = true
    ) {
        viewModelScope.launch {
            val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(10)
            repository.saveKnowledgeDoc(
                userId = currentUserId,
                docId = docId,
                title = title,
                category = category,
                content = content,
                tags = tags,
                active = active
            ).onSuccess {
                _bannerMessage.value = "Knowledge indexed for RAG retrieval."
            }.onFailure { err ->
                _bannerMessage.value = "Failed to save knowledge: ${err.localizedMessage}"
            }
        }
    }

    fun toggleKnowledgeDoc(docId: String, active: Boolean) {
        viewModelScope.launch {
            repository.toggleKnowledgeDocActive(currentUserId, docId, active).onFailure {
                _bannerMessage.value = "Update failed: ${it.localizedMessage}"
            }
        }
    }

    fun deleteKnowledgeDoc(docId: String) {
        viewModelScope.launch {
            repository.deleteKnowledgeDoc(currentUserId, docId).onFailure {
                _bannerMessage.value = "Delete failed: ${it.localizedMessage}"
            }
        }
    }

    fun clearAuditLogs() {
        viewModelScope.launch {
            repository.clearAuditLogs(currentUserId).onSuccess {
                _bannerMessage.value = "Audit logs cleared."
            }.onFailure {
                _bannerMessage.value = "Failed to clear logs: ${it.localizedMessage}"
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5000L

        fun provideFactory(currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NexusViewModel(
                    repository = NexusFirestoreRepository(db),
                    settingsStore = SettingsDataStore(app),
                    geminiService = GeminiAiService(),
                    secondaryAiService = SecondaryAiService(),
                    currentUserId = currentUserId
                )
            }
        }
    }
}
