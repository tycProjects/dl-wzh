package com.example.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiConfigRepository
import com.example.data.DeviceTelemetryRepository
import com.example.data.ElevenLabsService
import com.example.data.GeminiService
import com.example.data.JarvisSessionStore
import com.example.data.SettingsRepository
import com.example.domain.model.ApiConfig
import com.example.domain.model.ApiConnectionTestResult
import com.example.domain.model.DeviceTelemetry
import com.example.domain.model.ElevenLabsVoiceOption
import com.example.domain.model.EventCategory
import com.example.domain.model.IntegrationConnector
import com.example.domain.model.JarvisSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: JarvisSettings = JarvisSettings(),
    val apiConfig: ApiConfig = ApiConfig(),
    val geminiKeyDraft: String = "",
    val geminiModelDraft: String = ApiConfig.DEFAULT_GEMINI_MODEL,
    val elevenLabsKeyDraft: String = "",
    val elevenLabsVoiceIdDraft: String = ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID,
    val availableElevenLabsVoices: List<ElevenLabsVoiceOption> = ApiConfig.ELEVENLABS_PRESET_VOICES,
    val geminiTestResult: ApiConnectionTestResult = ApiConnectionTestResult.Idle,
    val elevenLabsTestResult: ApiConnectionTestResult = ApiConnectionTestResult.Idle,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val connectors: List<IntegrationConnector> = emptyList(),
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val apiConfigRepository: ApiConfigRepository,
    private val geminiService: GeminiService,
    private val elevenLabsService: ElevenLabsService,
    private val telemetryRepository: DeviceTelemetryRepository,
    private val sessionStore: JarvisSessionStore,
) : ViewModel() {

    private val geminiKeyDraft = MutableStateFlow("")
    private val geminiModelDraft = MutableStateFlow(ApiConfig.DEFAULT_GEMINI_MODEL)
    private val elevenLabsKeyDraft = MutableStateFlow("")
    private val elevenLabsVoiceIdDraft = MutableStateFlow(ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID)
    private val availableVoices = MutableStateFlow(ApiConfig.ELEVENLABS_PRESET_VOICES)
    private val geminiTestResult = MutableStateFlow<ApiConnectionTestResult>(ApiConnectionTestResult.Idle)
    private val elevenLabsTestResult = MutableStateFlow<ApiConnectionTestResult>(ApiConnectionTestResult.Idle)

    private var draftsInitialized = false

    init {
        viewModelScope.launch {
            val saved = apiConfigRepository.apiConfigFlow.first()
            if (!draftsInitialized) {
                geminiKeyDraft.value = saved.geminiApiKey
                geminiModelDraft.value = saved.geminiModel
                elevenLabsKeyDraft.value = saved.elevenLabsApiKey
                elevenLabsVoiceIdDraft.value = saved.elevenLabsVoiceId
                draftsInitialized = true
            }
        }
    }

    private data class DraftState(
        val geminiKey: String,
        val geminiModel: String,
        val elevenKey: String,
        val elevenVoice: String,
        val voices: List<ElevenLabsVoiceOption>,
        val geminiTest: ApiConnectionTestResult,
        val elevenTest: ApiConnectionTestResult,
    )

    private val draftFlow = combine(
        combine(geminiKeyDraft, geminiModelDraft, elevenLabsKeyDraft, elevenLabsVoiceIdDraft) { gk, gm, ek, ev ->
            listOf(gk, gm, ek, ev)
        },
        availableVoices,
        geminiTestResult,
        elevenLabsTestResult,
    ) { strings, voices, gTest, eTest ->
        DraftState(
            geminiKey = strings[0],
            geminiModel = strings[1],
            elevenKey = strings[2],
            elevenVoice = strings[3],
            voices = voices,
            geminiTest = gTest,
            elevenTest = eTest,
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settingsFlow,
        apiConfigRepository.apiConfigFlow,
        telemetryRepository.observeTelemetry(),
        draftFlow,
    ) { settings, apiConfig, telemetry, drafts ->
        SettingsUiState(
            settings = settings,
            apiConfig = apiConfig,
            geminiKeyDraft = drafts.geminiKey,
            geminiModelDraft = drafts.geminiModel,
            elevenLabsKeyDraft = drafts.elevenKey,
            elevenLabsVoiceIdDraft = drafts.elevenVoice,
            availableElevenLabsVoices = drafts.voices,
            geminiTestResult = drafts.geminiTest,
            elevenLabsTestResult = drafts.elevenTest,
            telemetry = telemetry,
            connectors = sessionStore.plannedConnectors,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(
            telemetry = telemetryRepository.readSnapshot(),
            connectors = sessionStore.plannedConnectors,
        ),
    )

    fun onGeminiKeyDraftChange(value: String) {
        draftsInitialized = true
        geminiKeyDraft.value = value
        geminiTestResult.value = ApiConnectionTestResult.Idle
    }

    fun onGeminiModelDraftChange(model: String) {
        draftsInitialized = true
        geminiModelDraft.value = model
        geminiTestResult.value = ApiConnectionTestResult.Idle
    }

    fun saveGeminiConfig() {
        val key = geminiKeyDraft.value.trim()
        val model = geminiModelDraft.value.trim().ifEmpty { ApiConfig.DEFAULT_GEMINI_MODEL }
        viewModelScope.launch {
            apiConfigRepository.saveGeminiConfig(key, model)
            geminiKeyDraft.value = key
            geminiModelDraft.value = model
            geminiTestResult.value = if (key.isNotEmpty()) {
                ApiConnectionTestResult.Success("Gemini API key saved ($model)")
            } else {
                ApiConnectionTestResult.Idle
            }
            sessionStore.logEvent(
                category = EventCategory.SYSTEM,
                title = "Gemini API Updated",
                detail = if (key.isNotEmpty()) "Configured for model $model." else "Gemini key cleared.",
            )
        }
    }

    fun clearGeminiConfig() {
        viewModelScope.launch {
            apiConfigRepository.clearGeminiKey()
            geminiKeyDraft.value = ""
            geminiTestResult.value = ApiConnectionTestResult.Idle
            sessionStore.logEvent(
                category = EventCategory.SYSTEM,
                title = "Gemini API Cleared",
                detail = "Removed Gemini API key from device storage.",
            )
        }
    }

    fun testGeminiConnection() {
        val key = geminiKeyDraft.value.trim()
        val model = geminiModelDraft.value.trim().ifEmpty { ApiConfig.DEFAULT_GEMINI_MODEL }
        if (key.isEmpty()) {
            geminiTestResult.value = ApiConnectionTestResult.Error("Enter a Gemini API key first.")
            return
        }
        viewModelScope.launch {
            geminiTestResult.value = ApiConnectionTestResult.Testing
            try {
                val result = geminiService.testConnection(key, model)
                geminiTestResult.value = result.fold(
                    onSuccess = { msg ->
                        apiConfigRepository.saveGeminiConfig(key, model)
                        ApiConnectionTestResult.Success(msg)
                    },
                    onFailure = { err ->
                        ApiConnectionTestResult.Error(err.message ?: "Gemini verification failed.")
                    },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun onElevenLabsKeyDraftChange(value: String) {
        draftsInitialized = true
        elevenLabsKeyDraft.value = value
        elevenLabsTestResult.value = ApiConnectionTestResult.Idle
    }

    fun onElevenLabsVoiceIdDraftChange(value: String) {
        draftsInitialized = true
        elevenLabsVoiceIdDraft.value = value
        elevenLabsTestResult.value = ApiConnectionTestResult.Idle
    }

    fun saveElevenLabsConfig() {
        val key = elevenLabsKeyDraft.value.trim()
        val voiceId = elevenLabsVoiceIdDraft.value.trim().ifEmpty { ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID }
        viewModelScope.launch {
            apiConfigRepository.saveElevenLabsConfig(key, voiceId)
            elevenLabsKeyDraft.value = key
            elevenLabsVoiceIdDraft.value = voiceId
            elevenLabsTestResult.value = if (key.isNotEmpty()) {
                ApiConnectionTestResult.Success("ElevenLabs API key saved")
            } else {
                ApiConnectionTestResult.Idle
            }
            sessionStore.logEvent(
                category = EventCategory.SYSTEM,
                title = "ElevenLabs API Updated",
                detail = if (key.isNotEmpty()) "Configured Voice ID $voiceId." else "ElevenLabs key cleared.",
            )
        }
    }

    fun clearElevenLabsConfig() {
        viewModelScope.launch {
            elevenLabsService.stopPlayback()
            apiConfigRepository.clearElevenLabsKey()
            elevenLabsKeyDraft.value = ""
            elevenLabsTestResult.value = ApiConnectionTestResult.Idle
            sessionStore.logEvent(
                category = EventCategory.SYSTEM,
                title = "ElevenLabs API Cleared",
                detail = "Removed ElevenLabs API key from device storage.",
            )
        }
    }

    fun testElevenLabsConnection() {
        val key = elevenLabsKeyDraft.value.trim()
        val voiceId = elevenLabsVoiceIdDraft.value.trim().ifEmpty { ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID }
        if (key.isEmpty()) {
            elevenLabsTestResult.value = ApiConnectionTestResult.Error("Enter an ElevenLabs API key first.")
            return
        }
        viewModelScope.launch {
            elevenLabsTestResult.value = ApiConnectionTestResult.Testing
            try {
                val result = elevenLabsService.testConnection(key)
                elevenLabsTestResult.value = result.fold(
                    onSuccess = { voices ->
                        apiConfigRepository.saveElevenLabsConfig(key, voiceId)
                        if (voices.isNotEmpty()) {
                            availableVoices.value = voices
                        }
                        ApiConnectionTestResult.Success("Connected (${voices.size} voices loaded)")
                    },
                    onFailure = { err ->
                        ApiConnectionTestResult.Error(err.message ?: "ElevenLabs verification failed.")
                    },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun testElevenLabsVoiceSpeak() {
        val key = elevenLabsKeyDraft.value.trim()
        val voiceId = elevenLabsVoiceIdDraft.value.trim().ifEmpty { ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID }
        if (key.isEmpty()) {
            elevenLabsTestResult.value = ApiConnectionTestResult.Error("Enter an ElevenLabs API key first.")
            return
        }
        viewModelScope.launch {
            elevenLabsTestResult.value = ApiConnectionTestResult.Testing
            try {
                apiConfigRepository.saveElevenLabsConfig(key, voiceId)
                val res = elevenLabsService.speakText(
                    apiKey = key,
                    voiceId = voiceId,
                    text = "J.A.R.V.I.S. neural voice synthesis online.",
                )
                elevenLabsTestResult.value = res.fold(
                    onSuccess = { ApiConnectionTestResult.Success("Voice sample played successfully") },
                    onFailure = { err -> ApiConnectionTestResult.Error(err.message ?: "Voice test failed.") },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setDarkThemeEnabled(enabled)
            sessionStore.logEvent(
                category = EventCategory.SYSTEM,
                title = "Theme Updated",
                detail = if (enabled) "Dark HUD Mode enabled." else "Arctic Light HUD Mode enabled.",
            )
        }
    }

    fun setVoiceFeedbackEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setVoiceFeedbackEnabled(enabled)
        }
    }

    fun setHudAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHudAnimationsEnabled(enabled)
        }
    }

    fun setConfirmBeforeActions(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setConfirmBeforeActions(enabled)
        }
    }
}
