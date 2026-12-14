package com.aiscreentranslator.data.ai

import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.AiProviderType
import com.aiscreentranslator.domain.model.GameContentCategory
import com.aiscreentranslator.domain.model.GlossaryEntry
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationResult
import com.aiscreentranslator.domain.ocr.OcrPostProcessor
import com.aiscreentranslator.domain.translation.ContextMemoryManager
import com.aiscreentranslator.domain.translation.GamingGlossaryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient

/**
 * Central Translation Engine orchestrating:
 * - Provider selection (Gemini / OpenAI-Compatible / Custom Proxy / explicit Demo Mode)
 * - In-memory LRU caching (bypassable on Re-translate)
 * - Short-term Context Memory injection & updates
 * - Smart Gaming category classification & glossary injection
 * - API quota & health status reporting
 */
class TranslationEngine(
    private val contextMemory: ContextMemoryManager,
    okHttpClient: OkHttpClient = OkHttpClient(),
    private val geminiProvider: AiTranslationProvider = GeminiTranslationProvider(okHttpClient),
    private val openAiProvider: AiTranslationProvider = OpenAiCompatibleProvider(okHttpClient),
    private val customProvider: AiTranslationProvider = CustomEndpointProvider(okHttpClient),
    private val demoProvider: AiTranslationProvider = DemoTranslationProvider()
) {
    private val cacheLock = Any()
    private val lruCache = object : LinkedHashMap<String, TranslationResult>(150, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TranslationResult>?): Boolean =
            size > 150
    }

    private val _quotaWarning = MutableStateFlow<String?>(null)
    val quotaWarning: StateFlow<String?> = _quotaWarning.asStateFlow()

    suspend fun translate(
        rawRequest: TranslationRequest,
        config: AiConfig,
        apiKey: String,
        glossaryEntries: List<GlossaryEntry> = emptyList(),
        saveToContext: Boolean = true
    ): TranslationOutcome {
        val trimmedText = rawRequest.text.trim()
        if (trimmedText.isEmpty()) {
            return TranslationOutcome.Failure(
                TranslationError.InvalidInput("ไม่พบข้อความสำหรับแปล")
            )
        }

        // Strict rule: If Demo Mode is OFF and API key is missing (and no backend proxy), never fake results!
        if (!config.demoModeEnabled && apiKey.isBlank() && !config.useBackendProxy) {
            return TranslationOutcome.Failure(TranslationError.ApiKeyMissing)
        }

        val activeContext = if (rawRequest.contextTurns.isNotEmpty()) {
            rawRequest.contextTurns
        } else {
            contextMemory.getActiveContext()
        }

        val gameCategory = if (rawRequest.gamingModeEnabled && rawRequest.gameContentCategory == GameContentCategory.GENERAL) {
            GamingGlossaryManager.classifyContent(trimmedText)
        } else {
            rawRequest.gameContentCategory
        }

        val enrichedRequest = rawRequest.copy(
            text = trimmedText,
            contextTurns = activeContext,
            glossaryEntries = rawRequest.glossaryEntries.ifEmpty { glossaryEntries },
            gameContentCategory = gameCategory
        )

        val cacheKey = buildCacheKey(enrichedRequest, config)
        if (!enrichedRequest.forceBypassCache) {
            val cached = synchronized(cacheLock) { lruCache[cacheKey] }
            if (cached != null) {
                return TranslationOutcome.Success(cached.copy(fromCache = true))
            }
        }

        val provider = selectProvider(config)
        val outcome = provider.translate(enrichedRequest, config, apiKey)

        when (outcome) {
            is TranslationOutcome.Success -> {
                _quotaWarning.value = null
                synchronized(cacheLock) {
                    lruCache[cacheKey] = outcome.result
                }
                if (saveToContext && !outcome.result.isDemoResult) {
                    contextMemory.addTurn(
                        originalText = outcome.result.originalText,
                        translatedText = outcome.result.translatedText,
                        sourceLanguage = outcome.result.detectedLanguage
                    )
                }
            }
            is TranslationOutcome.Failure -> {
                if (outcome.error is TranslationError.QuotaExceeded) {
                    _quotaWarning.value = outcome.error.userMessage
                }
            }
        }

        return outcome
    }

    suspend fun testConnection(config: AiConfig, apiKey: String): TranslationOutcome {
        if (!config.demoModeEnabled && apiKey.isBlank() && !config.useBackendProxy) {
            return TranslationOutcome.Failure(TranslationError.ApiKeyMissing)
        }
        return selectProvider(config).testConnection(config, apiKey)
    }

    fun clearCache() {
        synchronized(cacheLock) {
            lruCache.clear()
        }
    }

    private fun selectProvider(config: AiConfig): AiTranslationProvider {
        if (config.demoModeEnabled) return demoProvider
        return when (config.providerType) {
            AiProviderType.GEMINI -> geminiProvider
            AiProviderType.OPENAI_COMPATIBLE -> openAiProvider
            AiProviderType.CUSTOM_ENDPOINT -> customProvider
        }
    }

    private fun buildCacheKey(request: TranslationRequest, config: AiConfig): String {
        val textHash = OcrPostProcessor.computeNormalizedHash(request.text)
        val contextSig = request.contextTurns.lastOrNull()?.originalText?.hashCode() ?: 0
        return "${config.providerType.id}|${config.modelName}|${config.demoModeEnabled}|${request.style.id}|${request.gamingModeEnabled}|$textHash|$contextSig"
    }
}
