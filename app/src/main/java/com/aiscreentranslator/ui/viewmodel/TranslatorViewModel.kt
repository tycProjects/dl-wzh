package com.aiscreentranslator.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aiscreentranslator.AiScreenTranslatorApp
import com.aiscreentranslator.data.local.db.GlossaryEntity
import com.aiscreentranslator.data.local.db.TranslationHistoryEntity
import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.AiProviderType
import com.aiscreentranslator.domain.model.AppSettings
import com.aiscreentranslator.domain.model.AppThemeMode
import com.aiscreentranslator.domain.model.CaptureMode
import com.aiscreentranslator.domain.model.LiveSubtitleItem
import com.aiscreentranslator.domain.model.PerformanceMode
import com.aiscreentranslator.domain.model.ServiceStatus
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationResult
import com.aiscreentranslator.domain.model.TranslationStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Shared MVVM ViewModel coordinating Dashboard, Translation, History, and Settings screens
 * with the live Foreground Service, Room Database, and encrypted DataStore configuration.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as AiScreenTranslatorApp).container

    val settings: StateFlow<AppSettings> = container.settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val hasApiKey: StateFlow<Boolean> = container.credentialStore.hasApiKey
    val serviceStatus: StateFlow<ServiceStatus> = container.runtimeState.serviceStatus
    val captureMode: StateFlow<CaptureMode> = container.runtimeState.captureMode
    val latestResult: StateFlow<TranslationResult?> = container.runtimeState.latestResult
    val latestError: StateFlow<TranslationError?> = container.runtimeState.latestError
    val protectedScreenNotice: StateFlow<String?> = container.runtimeState.protectedScreenNotice
    val liveSubtitles: StateFlow<List<LiveSubtitleItem>> = container.runtimeState.liveSubtitles
    val isBusy: StateFlow<Boolean> = container.runtimeState.isBusy
    val contextTurnCount: StateFlow<Int> = container.contextMemory.turnCount
    val quotaWarning: StateFlow<String?> = container.translationEngine.quotaWarning

    val recentHistory: StateFlow<List<TranslationHistoryEntity>> = container.historyDao.observeRecent(6)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val glossaryEntries: StateFlow<List<GlossaryEntity>> = container.glossaryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // History search & favorite filter state
    private val _historyQuery = MutableStateFlow("")
    val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

    private val _favoritesOnly = MutableStateFlow(false)
    val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

    val filteredHistory: StateFlow<List<TranslationHistoryEntity>> =
        combine(_historyQuery, _favoritesOnly) { query, favOnly -> query.trim() to favOnly }
            .flatMapLatest { (query, favOnly) ->
                when {
                    query.isNotEmpty() -> container.historyDao.search(query)
                    favOnly -> container.historyDao.observeFavorites()
                    else -> container.historyDao.observeAll()
                }
            }
            .combine(_favoritesOnly) { list, favOnly ->
                if (favOnly) list.filter { it.isFavorite } else list
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Manual translation screen state
    private val _manualInputText = MutableStateFlow("")
    val manualInputText: StateFlow<String> = _manualInputText.asStateFlow()

    private val _connectionTestMessage = MutableStateFlow<String?>(null)
    val connectionTestMessage: StateFlow<String?> = _connectionTestMessage.asStateFlow()

    private val _isTestingConnection = MutableStateFlow(false)
    val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

    fun setManualInputText(text: String) {
        _manualInputText.value = text
    }

    fun translateManualText(forceBypassCache: Boolean = false) {
        val text = _manualInputText.value.trim()
        if (text.isEmpty()) return
        val current = settings.value
        viewModelScope.launch {
            container.runtimeState.setBusy(true)
            val request = TranslationRequest(
                text = text,
                sourceLanguageHint = current.sourceLanguage,
                style = current.translationStyle,
                gamingModeEnabled = current.gamingModeEnabled,
                forceBypassCache = forceBypassCache,
                requestAlternatives = true
            )
            container.performTranslation(request, saveToHistoryIfEnabled = true)
            container.runtimeState.setBusy(false)
        }
    }

    fun retranslateLatest() {
        val latest = latestResult.value ?: return
        _manualInputText.value = latest.originalText
        translateManualText(forceBypassCache = true)
    }

    fun clearContext() {
        container.contextMemory.clearContext()
    }

    fun clearLatestError() {
        container.runtimeState.publishError(null)
    }

    // History actions
    fun setHistoryQuery(query: String) {
        _historyQuery.value = query
    }

    fun setFavoritesOnly(enabled: Boolean) {
        _favoritesOnly.value = enabled
    }

    fun toggleFavorite(item: TranslationHistoryEntity) {
        viewModelScope.launch {
            container.historyDao.setFavorite(item.id, !item.isFavorite)
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            container.historyDao.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            container.historyDao.deleteAll()
        }
    }

    // Gaming Glossary actions
    fun addGlossaryTerm(sourceTerm: String, targetTerm: String, category: String, gameTitle: String) {
        viewModelScope.launch {
            container.addGlossaryEntry(sourceTerm, targetTerm, category, gameTitle)
        }
    }

    fun deleteGlossaryTerm(id: Long) {
        viewModelScope.launch {
            container.glossaryDao.deleteById(id)
        }
    }

    // Settings updates
    fun selectProvider(provider: AiProviderType) {
        viewModelScope.launch { container.settingsRepository.updateProvider(provider) }
    }

    fun saveAiConfig(config: AiConfig) {
        viewModelScope.launch { container.settingsRepository.updateAiConfig(config) }
    }

    fun saveApiKey(rawKey: String) {
        container.credentialStore.saveApiKey(rawKey)
        container.translationEngine.clearCache()
    }

    fun clearApiKey() {
        container.credentialStore.clearApiKey()
    }

    fun testApiConnection() {
        viewModelScope.launch {
            _isTestingConnection.value = true
            _connectionTestMessage.value = null
            val outcome = container.translationEngine.testConnection(
                config = settings.value.aiConfig,
                apiKey = container.credentialStore.getApiKey()
            )
            _connectionTestMessage.value = when (outcome) {
                is TranslationOutcome.Success ->
                    "✓ เชื่อมต่อสำเร็จ (${outcome.result.providerName}, ${outcome.result.latencyMs}ms): \"${outcome.result.translatedText}\""
                is TranslationOutcome.Failure ->
                    "✕ ${outcome.error.userMessage}"
            }
            _isTestingConnection.value = false
        }
    }

    fun setDemoMode(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setDemoMode(enabled) }
    }

    fun setSourceLanguage(language: SourceLanguage) {
        viewModelScope.launch { container.settingsRepository.setSourceLanguage(language) }
    }

    fun setTranslationStyle(style: TranslationStyle) {
        viewModelScope.launch { container.settingsRepository.setTranslationStyle(style) }
    }

    fun setPerformanceMode(mode: PerformanceMode) {
        viewModelScope.launch { container.settingsRepository.setPerformanceMode(mode) }
    }

    fun setGamingMode(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setGamingMode(enabled) }
    }

    fun updateOverlaySettings(sizeDp: Int, buttonOpacity: Float, liveOpacity: Float, showOriginal: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.updateOverlaySettings(sizeDp, buttonOpacity, liveOpacity, showOriginal)
        }
    }

    fun updateOcrSettings(smallTextBoost: Boolean, minConfidence: Float, suppressDuplicates: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.updateOcrSettings(smallTextBoost, minConfidence, suppressDuplicates)
        }
    }

    fun setSaveHistory(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.setSaveHistory(enabled) }
    }

    fun acceptPrivacyNotice() {
        viewModelScope.launch { container.settingsRepository.setPrivacyNoticeAccepted(true) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { container.settingsRepository.setThemeMode(mode) }
    }
}
