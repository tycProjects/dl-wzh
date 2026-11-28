package com.example.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiConfigRepository
import com.example.data.ElevenLabsService
import com.example.data.GeminiService
import com.example.data.JarvisSessionStore
import com.example.data.SettingsRepository
import com.example.domain.model.AiCoreStatus
import com.example.domain.model.ApiConfig
import com.example.domain.model.ChatMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class ChatUiState(
    val messages: List<ChatMessage> = emptyList(),
    val inputText: String = "",
    val aiStatus: AiCoreStatus = AiCoreStatus.IDLE,
    val apiConfig: ApiConfig = ApiConfig(),
    val isGenerating: Boolean = false,
    val isSpeaking: Boolean = false,
    val voiceAutoSpeakEnabled: Boolean = true,
)

class ChatViewModel(
    private val sessionStore: JarvisSessionStore,
    private val apiConfigRepository: ApiConfigRepository,
    private val settingsRepository: SettingsRepository,
    private val geminiService: GeminiService,
    private val elevenLabsService: ElevenLabsService,
) : ViewModel() {

    private val inputText = MutableStateFlow("")
    private val isGenerating = MutableStateFlow(false)
    private val isSpeaking = MutableStateFlow(false)

    val uiState: StateFlow<ChatUiState> = combine(
        combine(sessionStore.chatMessages, inputText, sessionStore.aiCoreStatus) { msgs, draft, status ->
            Triple(msgs, draft, status)
        },
        apiConfigRepository.apiConfigFlow,
        settingsRepository.settingsFlow,
        isGenerating,
        isSpeaking,
    ) { (messages, draft, status), apiConfig, settings, generating, speaking ->
        ChatUiState(
            messages = messages,
            inputText = draft,
            aiStatus = status,
            apiConfig = apiConfig,
            isGenerating = generating,
            isSpeaking = speaking,
            voiceAutoSpeakEnabled = settings.voiceFeedbackEnabled,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ChatUiState(
            messages = sessionStore.chatMessages.value,
            aiStatus = sessionStore.aiCoreStatus.value,
        ),
    )

    fun onInputChange(value: String) {
        inputText.value = value
    }

    fun sendMessage(overrideText: String? = null) {
        val text = (overrideText ?: inputText.value).trim()
        if (text.isEmpty() || isGenerating.value) return
        if (overrideText == null) {
            inputText.value = ""
        }

        val currentState = uiState.value
        val apiConfig = currentState.apiConfig
        if (!apiConfig.isGeminiConfigured) {
            sessionStore.submitCommandInput(text, source = "Chat")
            return
        }

        val historySnapshot = currentState.messages
        sessionStore.appendUserMessage(text, source = "Chat")

        viewModelScope.launch {
            isGenerating.value = true
            sessionStore.setAiCoreStatus(AiCoreStatus.THINKING, "Querying ${apiConfig.geminiModel}")
            try {
                val result = withTimeout(45_000L) {
                    geminiService.generateReply(
                        apiKey = apiConfig.geminiApiKey,
                        model = apiConfig.geminiModel,
                        history = historySnapshot,
                        prompt = text,
                    )
                }
                result.fold(
                    onSuccess = { reply ->
                        sessionStore.appendJarvisMessage(reply, isError = false)
                        if (currentState.voiceAutoSpeakEnabled && apiConfig.isElevenLabsConfigured) {
                            speakInternal(apiConfig, reply)
                        } else {
                            sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Response delivered")
                        }
                    },
                    onFailure = { err ->
                        sessionStore.appendJarvisMessage(
                            err.message ?: "Gemini request failed.",
                            isError = true,
                        )
                        sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Gemini request error")
                    },
                )
            } catch (e: TimeoutCancellationException) {
                sessionStore.appendJarvisMessage("Gemini request timed out after 45 seconds.", isError = true)
                sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Request timed out")
            } catch (e: CancellationException) {
                throw e
            } finally {
                isGenerating.value = false
            }
        }
    }

    fun speakMessage(text: String) {
        val apiConfig = uiState.value.apiConfig
        if (!apiConfig.isElevenLabsConfigured) return
        viewModelScope.launch {
            speakInternal(apiConfig, text)
        }
    }

    fun stopSpeaking() {
        elevenLabsService.stopPlayback()
        isSpeaking.value = false
        if (sessionStore.aiCoreStatus.value == AiCoreStatus.EXECUTING) {
            sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Voice playback stopped")
        }
    }

    private suspend fun speakInternal(apiConfig: ApiConfig, text: String) {
        isSpeaking.value = true
        sessionStore.setAiCoreStatus(AiCoreStatus.EXECUTING, "Synthesizing ElevenLabs speech")
        try {
            val speakResult = elevenLabsService.speakText(
                apiKey = apiConfig.elevenLabsApiKey,
                voiceId = apiConfig.elevenLabsVoiceId,
                text = text,
            )
            speakResult.onFailure { err ->
                sessionStore.appendJarvisMessage(
                    "ElevenLabs playback failed: ${err.message ?: "Unknown error"}",
                    isError = true,
                )
            }
        } finally {
            isSpeaking.value = false
            if (sessionStore.aiCoreStatus.value == AiCoreStatus.EXECUTING) {
                sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Speech playback finished")
            }
        }
    }

    fun clearChat() {
        stopSpeaking()
        sessionStore.clearChat()
    }
}
