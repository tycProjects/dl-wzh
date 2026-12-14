package com.aiscreentranslator.domain.live

import com.aiscreentranslator.domain.capture.FrameChangeDetector
import com.aiscreentranslator.domain.model.LiveSubtitleItem
import com.aiscreentranslator.domain.model.OcrResult
import com.aiscreentranslator.domain.model.PerformanceMode
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationResult
import com.aiscreentranslator.domain.model.TranslationStyle
import com.aiscreentranslator.domain.ocr.OcrPostProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates the Continuous Live Translation pipeline:
 * Screen Frame -> Visual Diff Check -> OCR -> Text Hash & Similarity Dedup ->
 * Cache Lookup -> Debounce & Rate Limit -> Priority Queue (cancelling stale jobs) ->
 * AI Translation -> Ordered Live Subtitle Feed.
 */
class LiveTranslationCoordinator(
    private val scope: CoroutineScope,
    private val translateAction: suspend (TranslationRequest) -> TranslationOutcome,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val frameChangeDetector = FrameChangeDetector()
    private val cacheLock = Any()
    private val translationCache = object : LinkedHashMap<String, TranslationResult>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, TranslationResult>?): Boolean =
            size > 120
    }

    private val requestTimestamps = ArrayDeque<Long>()
    private val itemIdGenerator = AtomicLong(1L)

    private var lastProcessedText: String = ""
    private var lastProcessedHash: String = ""
    private var activeTranslationJob: Job? = null

    private val _subtitles = MutableStateFlow<List<LiveSubtitleItem>>(emptyList())
    val subtitles: StateFlow<List<LiveSubtitleItem>> = _subtitles.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _isTranslating = MutableStateFlow(false)
    val isTranslating: StateFlow<Boolean> = _isTranslating.asStateFlow()

    private val _lastError = MutableStateFlow<TranslationError?>(null)
    val lastError: StateFlow<TranslationError?> = _lastError.asStateFlow()

    private val _stats = MutableStateFlow(LivePipelineStats())
    val stats: StateFlow<LivePipelineStats> = _stats.asStateFlow()

    data class LivePipelineStats(
        val framesEvaluated: Int = 0,
        val framesSkippedUnchanged: Int = 0,
        val ocrDedupSkipped: Int = 0,
        val cacheHits: Int = 0,
        val apiCallsMade: Int = 0,
        val rateLimitedSkips: Int = 0
    )

    fun setPaused(paused: Boolean) {
        _isPaused.value = paused
        if (paused) {
            activeTranslationJob?.cancel()
            _isTranslating.value = false
        }
    }

    fun clearSubtitles() {
        _subtitles.value = emptyList()
        lastProcessedText = ""
        lastProcessedHash = ""
        _lastError.value = null
    }

    fun clearCache() {
        synchronized(cacheLock) {
            translationCache.clear()
        }
    }

    fun reset() {
        activeTranslationJob?.cancel()
        frameChangeDetector.reset()
        lastProcessedText = ""
        lastProcessedHash = ""
        _isTranslating.value = false
        _lastError.value = null
    }

    /**
     * Step 1: Decide whether a new screen frame has changed enough to justify running OCR.
     */
    fun shouldRunOcrForFrame(
        signature: FrameChangeDetector.FrameSignature,
        performanceMode: PerformanceMode
    ): Boolean {
        if (_isPaused.value) return false
        _stats.value = _stats.value.copy(framesEvaluated = _stats.value.framesEvaluated + 1)

        if (signature.isLikelyProtectedOrBlank) {
            return false
        }

        val changed = frameChangeDetector.hasSignificantChange(signature, performanceMode.visualDiffThreshold)
        if (!changed) {
            _stats.value = _stats.value.copy(framesSkippedUnchanged = _stats.value.framesSkippedUnchanged + 1)
        }
        return changed
    }

    /**
     * Step 2: Process OCR result with hash dedup, similarity threshold, LRU cache, debounce,
     * rate limiting, and stale-job cancellation.
     */
    fun onOcrResult(
        ocrResult: OcrResult,
        sourceLanguage: SourceLanguage,
        style: TranslationStyle,
        performanceMode: PerformanceMode,
        gamingModeEnabled: Boolean
    ) {
        if (_isPaused.value || ocrResult.isEmpty) return

        val text = ocrResult.fullOrderedText.trim()
        val hash = ocrResult.textHash.ifEmpty { OcrPostProcessor.computeNormalizedHash(text) }

        // Deduplicate exact hash or near-identical OCR jitter (> 92% similarity)
        if (hash == lastProcessedHash ||
            (lastProcessedText.isNotEmpty() && OcrPostProcessor.computeTextSimilarity(lastProcessedText, text) >= 0.92f)
        ) {
            _stats.value = _stats.value.copy(ocrDedupSkipped = _stats.value.ocrDedupSkipped + 1)
            return
        }

        val cacheKey = buildCacheKey(hash, style, gamingModeEnabled)
        val cached = synchronized(cacheLock) { translationCache[cacheKey] }
        if (cached != null) {
            lastProcessedHash = hash
            lastProcessedText = text
            _stats.value = _stats.value.copy(cacheHits = _stats.value.cacheHits + 1)
            appendSubtitle(cached, ocrResult.hasLowConfidenceSegments)
            return
        }

        // Cancel any older queued/in-flight translation so stale frames never pile up
        activeTranslationJob?.cancel()
        activeTranslationJob = scope.launch {
            // Debounce rapid frame transitions (e.g., scrolling or typing animations)
            if (performanceMode.debounceMs > 0L) {
                delay(performanceMode.debounceMs)
            }
            if (_isPaused.value) return@launch

            if (!tryAcquireRateLimitSlot(performanceMode.maxRequestsPerMinute)) {
                _stats.value = _stats.value.copy(rateLimitedSkips = _stats.value.rateLimitedSkips + 1)
                return@launch
            }

            _isTranslating.value = true
            _stats.value = _stats.value.copy(apiCallsMade = _stats.value.apiCallsMade + 1)

            val request = TranslationRequest(
                text = text,
                sourceLanguageHint = if (sourceLanguage == SourceLanguage.AUTO) ocrResult.detectedLanguage else sourceLanguage,
                style = style,
                gamingModeEnabled = gamingModeEnabled,
                ocrHasLowConfidence = ocrResult.hasLowConfidenceSegments,
                requestAlternatives = false // Faster response for live subtitles
            )

            when (val outcome = translateAction(request)) {
                is TranslationOutcome.Success -> {
                    lastProcessedHash = hash
                    lastProcessedText = text
                    _lastError.value = null
                    synchronized(cacheLock) {
                        translationCache[cacheKey] = outcome.result
                    }
                    appendSubtitle(outcome.result, ocrResult.hasLowConfidenceSegments)
                }
                is TranslationOutcome.Failure -> {
                    _lastError.value = outcome.error
                }
            }
            _isTranslating.value = false
        }
    }

    private fun tryAcquireRateLimitSlot(maxRequestsPerMinute: Int): Boolean {
        val now = timeProvider()
        val windowStart = now - 60_000L
        while (requestTimestamps.isNotEmpty() && requestTimestamps.first() < windowStart) {
            requestTimestamps.removeFirst()
        }
        if (requestTimestamps.size >= maxRequestsPerMinute) {
            return false
        }
        requestTimestamps.addLast(now)
        return true
    }

    private fun appendSubtitle(result: TranslationResult, isLowConfidence: Boolean) {
        val current = _subtitles.value
        val last = current.lastOrNull()
        // Prevent duplicate consecutive subtitle rows
        if (last != null && last.translatedText == result.translatedText) return

        val newItem = LiveSubtitleItem(
            id = itemIdGenerator.getAndIncrement(),
            originalText = result.originalText,
            translatedText = result.translatedText,
            detectedLanguage = result.detectedLanguage,
            timestampMs = timeProvider(),
            isLowConfidence = isLowConfidence,
            isDemo = result.isDemoResult
        )
        _subtitles.value = (current + newItem).takeLast(12)
    }

    private fun buildCacheKey(hash: String, style: TranslationStyle, gamingMode: Boolean): String =
        "$hash|${style.id}|$gamingMode"
}
