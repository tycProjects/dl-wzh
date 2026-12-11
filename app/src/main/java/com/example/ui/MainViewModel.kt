package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiStreamEvent
import com.example.ai.GeminiDirectClient
import com.example.ai.ScreenAiRepository
import com.example.automation.ScreenAutomationService
import com.example.data.BubbleImageStorage
import com.example.data.PreferencesRepository
import com.example.model.AnalysisMode
import com.example.model.AutoActionMode
import com.example.model.AutomationExecutionStatus
import com.example.model.BubbleSizeOption
import com.example.model.CaptureHistoryItem
import com.example.model.OutputLanguage
import com.example.model.UserPreferences
import com.example.overlay.OverlayStateHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

sealed interface InAppPreviewState {
    data object Idle : InAppPreviewState
    data class Loading(val mode: AnalysisMode) : InAppPreviewState
    data class Streaming(val mode: AnalysisMode, val text: String) : InAppPreviewState
    data class Success(val mode: AnalysisMode, val text: String) : InAppPreviewState
    data class Error(val message: String) : InAppPreviewState
}

sealed interface ApiKeyTestState {
    data object Idle : ApiKeyTestState
    data object Verifying : ApiKeyTestState
    data object Valid : ApiKeyTestState
    data class Invalid(val message: String) : ApiKeyTestState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferencesRepository = PreferencesRepository(appContext)
    private val screenAiRepository = ScreenAiRepository(appContext, preferencesRepository)

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences()
        )

    val history: StateFlow<List<CaptureHistoryItem>> = preferencesRepository.historyFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val isServiceRunning: StateFlow<Boolean> = OverlayStateHolder.isServiceRunning
    val isBubbleHidden: StateFlow<Boolean> = OverlayStateHolder.isBubbleHidden
    val hasActiveProjection: StateFlow<Boolean> = OverlayStateHolder.hasActiveProjection
    val isAccessibilityConnected: StateFlow<Boolean> = ScreenAutomationService.isConnected
    val automationStatus: StateFlow<AutomationExecutionStatus> = OverlayStateHolder.automationStatus
    val statusBannerMessage: StateFlow<String?> = OverlayStateHolder.statusBannerMessage

    private val _inAppPreviewState = MutableStateFlow<InAppPreviewState>(InAppPreviewState.Idle)
    val inAppPreviewState: StateFlow<InAppPreviewState> = _inAppPreviewState.asStateFlow()

    private val _apiKeyTestState = MutableStateFlow<ApiKeyTestState>(ApiKeyTestState.Idle)
    val apiKeyTestState: StateFlow<ApiKeyTestState> = _apiKeyTestState.asStateFlow()

    private var previewJob: Job? = null
    private var apiKeyJob: Job? = null

    fun setDefaultMode(mode: AnalysisMode) {
        OverlayStateHolder.setActiveMode(mode)
        viewModelScope.launch {
            preferencesRepository.setDefaultMode(mode)
        }
    }

    fun setAutoActionMode(mode: AutoActionMode) {
        OverlayStateHolder.setAutoActionConfig(mode, preferences.value.autoActionDelayMs)
        viewModelScope.launch {
            preferencesRepository.setAutoActionMode(mode)
        }
    }

    fun setAutoActionDelayMs(delayMs: Long) {
        val bounded = delayMs.coerceIn(500L, 2500L)
        OverlayStateHolder.setAutoActionConfig(preferences.value.autoActionMode, bounded)
        viewModelScope.launch {
            preferencesRepository.setAutoActionDelayMs(bounded)
        }
    }

    fun setOutputLanguage(language: OutputLanguage) {
        viewModelScope.launch {
            preferencesRepository.setOutputLanguage(language)
        }
    }

    fun setAutoCopy(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoCopy(enabled)
        }
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticFeedback(enabled)
        }
    }

    fun setCustomBubbleImageFromUri(uri: Uri, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val savedPath = BubbleImageStorage.saveBubbleImageFromUri(appContext, uri)
            if (savedPath != null) {
                val revision = System.currentTimeMillis()
                preferencesRepository.setCustomBubbleImage(savedPath, revision)
                val current = preferences.value
                OverlayStateHolder.updateBubbleAppearance(
                    imagePath = savedPath,
                    revision = revision,
                    size = current.bubbleSize,
                    opacity = current.bubbleOpacity
                )
                onComplete(true)
            } else {
                onComplete(false)
            }
        }
    }

    fun resetCustomBubbleImage() {
        viewModelScope.launch {
            BubbleImageStorage.clearBubbleImage(appContext)
            preferencesRepository.setCustomBubbleImage(null, 0L)
            val current = preferences.value
            OverlayStateHolder.updateBubbleAppearance(
                imagePath = null,
                revision = 0L,
                size = current.bubbleSize,
                opacity = current.bubbleOpacity
            )
        }
    }

    fun setBubbleSize(size: BubbleSizeOption) {
        val current = preferences.value
        OverlayStateHolder.updateBubbleAppearance(
            imagePath = current.customBubbleImagePath,
            revision = current.customBubbleImageRevision,
            size = size,
            opacity = current.bubbleOpacity
        )
        viewModelScope.launch {
            preferencesRepository.setBubbleSize(size)
        }
    }

    fun setBubbleOpacity(opacity: Float) {
        val bounded = opacity.coerceIn(0.4f, 1.0f)
        val current = preferences.value
        OverlayStateHolder.updateBubbleAppearance(
            imagePath = current.customBubbleImagePath,
            revision = current.customBubbleImageRevision,
            size = current.bubbleSize,
            opacity = bounded
        )
        viewModelScope.launch {
            preferencesRepository.setBubbleOpacity(bounded)
        }
    }

    fun deleteHistoryItem(id: String) {
        viewModelScope.launch {
            preferencesRepository.deleteHistoryItem(id)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            preferencesRepository.clearHistory()
        }
    }

    fun dismissStatusBanner() {
        OverlayStateHolder.setStatusBannerMessage(null)
    }

    fun resetApiKeyTestState() {
        if (_apiKeyTestState.value !is ApiKeyTestState.Verifying) {
            _apiKeyTestState.value = ApiKeyTestState.Idle
        }
    }

    fun saveAndVerifyGeminiApiKey(rawKey: String) {
        val cleaned = rawKey.trim()
        if (!GeminiDirectClient.isUsableApiKey(cleaned)) {
            _apiKeyTestState.value = ApiKeyTestState.Invalid(
                "Masukkan Gemini API Key yang valid terlebih dahulu."
            )
            return
        }

        apiKeyJob?.cancel()
        apiKeyJob = viewModelScope.launch {
            _apiKeyTestState.value = ApiKeyTestState.Verifying
            if (!screenAiRepository.isNetworkAvailable()) {
                preferencesRepository.setGeminiApiKey(cleaned)
                _apiKeyTestState.value = ApiKeyTestState.Invalid(
                    "Key disimpan secara lokal, tetapi internet sedang mati sehingga verifikasi online belum bisa dilakukan."
                )
                return@launch
            }

            val result = GeminiDirectClient.verifyApiKey(cleaned)
            result.fold(
                onSuccess = {
                    preferencesRepository.setGeminiApiKey(cleaned)
                    _apiKeyTestState.value = ApiKeyTestState.Valid
                },
                onFailure = { error ->
                    _apiKeyTestState.value = ApiKeyTestState.Invalid(
                        ScreenAiRepository.toUserFriendlyErrorMessage(error, appContext)
                    )
                }
            )
        }
    }

    fun clearGeminiApiKey() {
        apiKeyJob?.cancel()
        viewModelScope.launch {
            preferencesRepository.setGeminiApiKey("")
            _apiKeyTestState.value = ApiKeyTestState.Idle
        }
    }

    fun runInAppScreenAnalysis(bitmap: Bitmap) {
        val currentPrefs = preferences.value
        val mode = currentPrefs.defaultMode

        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            _inAppPreviewState.value = InAppPreviewState.Loading(mode)
            try {
                screenAiRepository.analyzeScreenStream(
                    screenshot = bitmap,
                    mode = mode,
                    language = currentPrefs.outputLanguage
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Streaming -> {
                            _inAppPreviewState.value =
                                InAppPreviewState.Streaming(mode, event.accumulatedText)
                        }
                        is AiStreamEvent.Completed -> {
                            _inAppPreviewState.value =
                                InAppPreviewState.Success(mode, event.fullText)
                            preferencesRepository.addHistoryItem(mode, event.fullText)
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "In-app screen analysis failed", e)
                _inAppPreviewState.value = InAppPreviewState.Error(
                    ScreenAiRepository.toUserFriendlyErrorMessage(e, appContext)
                )
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun dismissInAppPreview() {
        previewJob?.cancel()
        _inAppPreviewState.value = InAppPreviewState.Idle
    }
}
