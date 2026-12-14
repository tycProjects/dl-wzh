package com.aiscreentranslator

import android.app.Application
import com.aiscreentranslator.data.ai.TranslationEngine
import com.aiscreentranslator.data.local.db.AppDatabase
import com.aiscreentranslator.data.local.db.GlossaryEntity
import com.aiscreentranslator.data.local.db.TranslationHistoryEntity
import com.aiscreentranslator.data.local.preferences.SecureCredentialStore
import com.aiscreentranslator.data.local.preferences.SettingsRepository
import com.aiscreentranslator.data.ocr.MlKitOcrEngine
import com.aiscreentranslator.data.ocr.ScreenOcrEngine
import com.aiscreentranslator.domain.model.CaptureMode
import com.aiscreentranslator.domain.model.GlossaryEntry
import com.aiscreentranslator.domain.model.LiveSubtitleItem
import com.aiscreentranslator.domain.model.ServiceStatus
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationResult
import com.aiscreentranslator.domain.translation.ContextMemoryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * Shared runtime state bus synchronized between Foreground Service, Floating Overlays, and Compose UI.
 */
class RuntimeTranslatorState {
    private val _serviceStatus = MutableStateFlow(ServiceStatus.STOPPED)
    val serviceStatus: StateFlow<ServiceStatus> = _serviceStatus.asStateFlow()

    private val _captureMode = MutableStateFlow(CaptureMode.INSTANT)
    val captureMode: StateFlow<CaptureMode> = _captureMode.asStateFlow()

    private val _latestResult = MutableStateFlow<TranslationResult?>(null)
    val latestResult: StateFlow<TranslationResult?> = _latestResult.asStateFlow()

    private val _latestError = MutableStateFlow<TranslationError?>(null)
    val latestError: StateFlow<TranslationError?> = _latestError.asStateFlow()

    private val _protectedScreenNotice = MutableStateFlow<String?>(null)
    val protectedScreenNotice: StateFlow<String?> = _protectedScreenNotice.asStateFlow()

    private val _liveSubtitles = MutableStateFlow<List<LiveSubtitleItem>>(emptyList())
    val liveSubtitles: StateFlow<List<LiveSubtitleItem>> = _liveSubtitles.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun updateServiceStatus(status: ServiceStatus) {
        _serviceStatus.value = status
    }

    fun updateCaptureMode(mode: CaptureMode) {
        _captureMode.value = mode
    }

    fun publishResult(result: TranslationResult) {
        _latestResult.value = result
        _latestError.value = null
    }

    fun publishError(error: TranslationError?) {
        _latestError.value = error
    }

    fun setProtectedScreenNotice(message: String?) {
        _protectedScreenNotice.value = message
    }

    fun updateLiveSubtitles(items: List<LiveSubtitleItem>) {
        _liveSubtitles.value = items
    }

    fun setBusy(busy: Boolean) {
        _isBusy.value = busy
    }
}

/**
 * Manual dependency container keeping architecture clean, modular, and testable without heavy boilerplate.
 */
class AppContainer(application: Application) {
    val database: AppDatabase = AppDatabase.getInstance(application)
    val historyDao = database.translationHistoryDao()
    val glossaryDao = database.glossaryDao()

    val settingsRepository = SettingsRepository(application)
    val credentialStore = SecureCredentialStore(application)
    val contextMemory = ContextMemoryManager()
    val runtimeState = RuntimeTranslatorState()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .retryOnConnectionFailure(true)
        .build()

    val ocrEngine: ScreenOcrEngine = MlKitOcrEngine()
    val translationEngine = TranslationEngine(
        contextMemory = contextMemory,
        okHttpClient = okHttpClient
    )

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Unified translation entry point used by Instant Overlay, Live Pipeline, and Manual Translation Screen.
     */
    suspend fun performTranslation(
        request: TranslationRequest,
        saveToHistoryIfEnabled: Boolean = true
    ): TranslationOutcome {
        val settings = settingsRepository.getCurrentSettings()
        val apiKey = credentialStore.getApiKey()
        val userGlossary = glossaryDao.getAllOnce().map {
            GlossaryEntry(
                id = it.id,
                sourceTerm = it.sourceTerm,
                targetTerm = it.targetTerm,
                category = it.category,
                gameTitle = it.gameTitle,
                encounterCount = it.encounterCount
            )
        }

        val outcome = translationEngine.translate(
            rawRequest = request,
            config = settings.aiConfig,
            apiKey = apiKey,
            glossaryEntries = userGlossary,
            saveToContext = true
        )

        when (outcome) {
            is TranslationOutcome.Success -> {
                val res = outcome.result
                runtimeState.publishResult(res)
                if (saveToHistoryIfEnabled && settings.saveTranslationHistory) {
                    historyDao.insert(
                        TranslationHistoryEntity(
                            originalText = res.originalText,
                            translatedText = res.translatedText,
                            alternativesJson = json.encodeToString(res.alternatives),
                            sourceLanguage = res.detectedLanguage.code,
                            translationStyle = res.style.id,
                            timestampMs = res.timestampMs,
                            providerName = res.providerName,
                            isDemo = res.isDemoResult
                        )
                    )
                }
                // Record recurring preserved game terms into glossary when in Gaming Mode
                if (request.gamingModeEnabled && res.preservedTerms.isNotEmpty()) {
                    res.preservedTerms.take(5).forEach { term ->
                        glossaryDao.incrementEncounter(term)
                    }
                }
            }
            is TranslationOutcome.Failure -> {
                runtimeState.publishError(outcome.error)
            }
        }
        return outcome
    }

    suspend fun addGlossaryEntry(sourceTerm: String, targetTerm: String, category: String, gameTitle: String) {
        if (sourceTerm.isBlank() || targetTerm.isBlank()) return
        glossaryDao.upsert(
            GlossaryEntity(
                sourceTerm = sourceTerm.trim(),
                targetTerm = targetTerm.trim(),
                category = category.ifBlank { "Gaming" },
                gameTitle = gameTitle.trim()
            )
        )
    }
}

class AiScreenTranslatorApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
