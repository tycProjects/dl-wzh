package com.example.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApiConfigRepository
import com.example.data.AppLauncherRepository
import com.example.data.DeviceTelemetryRepository
import com.example.data.ElevenLabsService
import com.example.data.GeminiService
import com.example.data.JarvisSessionStore
import com.example.data.SettingsRepository
import com.example.domain.model.AiCoreStatus
import com.example.domain.model.ApiConfig
import com.example.domain.model.AppShortcutItem
import com.example.domain.model.DeviceTelemetry
import com.example.domain.model.EventCategory
import com.example.domain.model.IntegrationConnector
import com.example.domain.model.JarvisSettings
import com.example.domain.model.JarvisTask
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HomeUiState(
    val dateLabel: String = "",
    val timeLabel: String = "",
    val aiStatus: AiCoreStatus = AiCoreStatus.IDLE,
    val telemetry: DeviceTelemetry = DeviceTelemetry(),
    val activeTasks: List<JarvisTask> = emptyList(),
    val shortcuts: List<AppShortcutItem> = emptyList(),
    val connectors: List<IntegrationConnector> = emptyList(),
    val apiConfig: ApiConfig = ApiConfig(),
    val hudAnimationsEnabled: Boolean = true,
    val voiceFeedbackEnabled: Boolean = true,
    val isVoiceSheetOpen: Boolean = false,
)

class HomeViewModel(
    private val telemetryRepository: DeviceTelemetryRepository,
    private val appLauncherRepository: AppLauncherRepository,
    private val settingsRepository: SettingsRepository,
    private val apiConfigRepository: ApiConfigRepository,
    private val geminiService: GeminiService,
    private val elevenLabsService: ElevenLabsService,
    private val sessionStore: JarvisSessionStore,
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val dateFormatter = SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault())
    private val timeFormatter = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())

    private val isVoiceSheetOpen = MutableStateFlow(false)
    private val shortcutsState = MutableStateFlow(appLauncherRepository.getShortcuts())

    private val clockFlow = flow {
        while (true) {
            val now = timeProvider()
            emit(
                dateFormatter.format(Date(now)).uppercase(Locale.getDefault()) to
                    timeFormatter.format(Date(now)),
            )
            delay(1_000L)
        }
    }

    private val coreAndSystemFlow = combine(
        clockFlow,
        sessionStore.aiCoreStatus,
        telemetryRepository.observeTelemetry(),
        sessionStore.tasks,
        shortcutsState,
    ) { clock, status, telemetry, tasks, shortcuts ->
        CoreBundle(clock, status, telemetry, tasks, shortcuts)
    }

    private data class CoreBundle(
        val clock: Pair<String, String>,
        val status: AiCoreStatus,
        val telemetry: DeviceTelemetry,
        val tasks: List<JarvisTask>,
        val shortcuts: List<AppShortcutItem>,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        coreAndSystemFlow,
        settingsRepository.settingsFlow,
        apiConfigRepository.apiConfigFlow,
        isVoiceSheetOpen,
    ) { core, settings: JarvisSettings, apiConfig: ApiConfig, voiceOpen: Boolean ->
        HomeUiState(
            dateLabel = core.clock.first,
            timeLabel = core.clock.second,
            aiStatus = core.status,
            telemetry = core.telemetry,
            activeTasks = core.tasks,
            shortcuts = core.shortcuts,
            connectors = sessionStore.plannedConnectors,
            apiConfig = apiConfig,
            hudAnimationsEnabled = settings.hudAnimationsEnabled,
            voiceFeedbackEnabled = settings.voiceFeedbackEnabled,
            isVoiceSheetOpen = voiceOpen,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(
            dateLabel = dateFormatter.format(Date(timeProvider())).uppercase(Locale.getDefault()),
            timeLabel = timeFormatter.format(Date(timeProvider())),
            telemetry = telemetryRepository.readSnapshot(),
            shortcuts = shortcutsState.value,
            connectors = sessionStore.plannedConnectors,
        ),
    )

    fun setAiCoreStatus(status: AiCoreStatus, reason: String? = null) {
        sessionStore.setAiCoreStatus(status, reason)
    }

    fun openVoiceSheet() {
        isVoiceSheetOpen.value = true
        if (sessionStore.aiCoreStatus.value != AiCoreStatus.STOPPED) {
            sessionStore.setAiCoreStatus(AiCoreStatus.LISTENING, "Voice command sheet opened")
        }
    }

    fun closeVoiceSheet() {
        isVoiceSheetOpen.value = false
        if (sessionStore.aiCoreStatus.value == AiCoreStatus.LISTENING) {
            sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Voice command sheet closed")
        }
    }

    fun submitVoiceCommand(command: String) {
        val current = uiState.value
        val apiConfig = current.apiConfig
        if (!apiConfig.isGeminiConfigured) {
            sessionStore.submitCommandInput(command, source = "Voice")
            sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Voice command logged")
            return
        }

        val history = sessionStore.chatMessages.value
        sessionStore.appendUserMessage(command, source = "Voice")
        viewModelScope.launch {
            sessionStore.setAiCoreStatus(AiCoreStatus.THINKING, "Processing voice command via ${apiConfig.geminiModel}")
            try {
                val res = withTimeout(45_000L) {
                    geminiService.generateReply(
                        apiKey = apiConfig.geminiApiKey,
                        model = apiConfig.geminiModel,
                        history = history,
                        prompt = command,
                    )
                }
                res.fold(
                    onSuccess = { reply ->
                        sessionStore.appendJarvisMessage(reply, isError = false)
                        if (current.voiceFeedbackEnabled && apiConfig.isElevenLabsConfigured) {
                            sessionStore.setAiCoreStatus(AiCoreStatus.EXECUTING, "Speaking via ElevenLabs")
                            elevenLabsService.speakText(
                                apiKey = apiConfig.elevenLabsApiKey,
                                voiceId = apiConfig.elevenLabsVoiceId,
                                text = reply,
                            ).onFailure { err ->
                                sessionStore.appendJarvisMessage(
                                    "ElevenLabs playback failed: ${err.message ?: "Error"}",
                                    isError = true,
                                )
                            }
                        }
                        if (sessionStore.aiCoreStatus.value != AiCoreStatus.STOPPED) {
                            sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Voice command complete")
                        }
                    },
                    onFailure = { err ->
                        sessionStore.appendJarvisMessage(
                            err.message ?: "Gemini request failed.",
                            isError = true,
                        )
                        sessionStore.setAiCoreStatus(AiCoreStatus.IDLE, "Voice command failed")
                    },
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun triggerEmergencyStop() {
        isVoiceSheetOpen.value = false
        elevenLabsService.stopPlayback()
        sessionStore.triggerEmergencyStop()
    }

    fun resumeSystem() {
        sessionStore.resumeSystem()
    }

    fun launchAppShortcut(shortcut: AppShortcutItem): Boolean {
        val launched = appLauncherRepository.launchShortcut(shortcut)
        sessionStore.logEvent(
            category = EventCategory.SYSTEM,
            title = if (launched) "Launched ${shortcut.label}" else "${shortcut.label} Unavailable",
            detail = if (launched) {
                "Opened system handler for ${shortcut.label}."
            } else {
                "No compatible app handler found on this device."
            },
        )
        return launched
    }
}
