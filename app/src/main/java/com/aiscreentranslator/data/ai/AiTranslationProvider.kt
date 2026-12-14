package com.aiscreentranslator.data.ai

import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.StructuredAiTranslationPayload
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationResult
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/**
 * Provider-agnostic interface so AI backends (Gemini, OpenAI-compatible, Custom Proxy, Demo)
 * can be swapped cleanly without changing OCR or UI layers.
 */
interface AiTranslationProvider {
    val providerName: String

    suspend fun translate(
        request: TranslationRequest,
        config: AiConfig,
        apiKey: String
    ): TranslationOutcome

    suspend fun testConnection(
        config: AiConfig,
        apiKey: String
    ): TranslationOutcome {
        return translate(
            request = TranslationRequest(
                text = "Hello! Ready to translate.",
                sourceLanguageHint = SourceLanguage.ENGLISH,
                requestAlternatives = false
            ),
            config = config,
            apiKey = apiKey
        )
    }
}

/**
 * Shared JSON parsing, retry with exponential backoff, HTTP error mapping, and API-key redaction helpers.
 */
object AiProviderSupport {

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun buildHttpClient(baseClient: OkHttpClient, timeoutSeconds: Int): OkHttpClient {
        val safeTimeout = timeoutSeconds.coerceIn(5, 120).toLong()
        return baseClient.newBuilder()
            .connectTimeout(safeTimeout, TimeUnit.SECONDS)
            .readTimeout(safeTimeout, TimeUnit.SECONDS)
            .writeTimeout(safeTimeout, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Retries transient network/5xx errors up to [maxRetries] times with exponential backoff.
     * Never retries 401/403/400 errors.
     */
    suspend fun executeWithRetry(
        maxRetries: Int = 2,
        apiKeyToRedact: String = "",
        block: suspend () -> TranslationOutcome
    ): TranslationOutcome {
        var attempt = 0
        var lastOutcome: TranslationOutcome = TranslationOutcome.Failure(TranslationError.NetworkUnavailable)
        while (attempt <= maxRetries) {
            lastOutcome = try {
                block()
            } catch (e: SocketTimeoutException) {
                TranslationOutcome.Failure(TranslationError.Timeout)
            } catch (e: UnknownHostException) {
                TranslationOutcome.Failure(TranslationError.NetworkUnavailable)
            } catch (e: IOException) {
                TranslationOutcome.Failure(TranslationError.NetworkUnavailable)
            } catch (e: Exception) {
                TranslationOutcome.Failure(
                    TranslationError.ProviderFailure(
                        code = -1,
                        detail = redactSecrets(e.message ?: "Unexpected error", apiKeyToRedact)
                    )
                )
            }

            if (lastOutcome is TranslationOutcome.Success) return lastOutcome

            val failure = (lastOutcome as TranslationOutcome.Failure).error
            val isRetryable = when (failure) {
                is TranslationError.Timeout,
                is TranslationError.NetworkUnavailable -> true
                is TranslationError.ProviderFailure -> failure.code in 500..599
                else -> false
            }

            if (!isRetryable || attempt == maxRetries) {
                return lastOutcome
            }
            val backoffMs = 600L * (1 shl attempt)
            delay(backoffMs)
            attempt++
        }
        return lastOutcome
    }

    fun mapHttpError(
        code: Int,
        rawBody: String?,
        retryAfterHeader: String?,
        apiKeyToRedact: String
    ): TranslationError {
        val safeDetail = redactSecrets(rawBody.orEmpty().take(300), apiKeyToRedact)
        return when (code) {
            401, 403 -> TranslationError.Unauthorized
            429 -> TranslationError.QuotaExceeded(retryAfterHeader?.toIntOrNull())
            408, 504 -> TranslationError.Timeout
            else -> TranslationError.ProviderFailure(code = code, detail = safeDetail)
        }
    }

    /**
     * Parses structured JSON emitted by the LLM (gracefully stripping accidental markdown code fences
     * and falling back to plain text if the model returned non-JSON prose).
     */
    fun parseStructuredResponse(
        rawText: String,
        request: TranslationRequest,
        providerName: String,
        latencyMs: Long
    ): TranslationResult {
        val cleaned = extractJsonObject(rawText)
        val parsed = runCatching {
            json.decodeFromString<StructuredAiTranslationPayload>(cleaned)
        }.getOrNull()

        if (parsed != null && parsed.translation.isNotBlank()) {
            val confidenceWarning = when {
                parsed.uncertain_meaning && request.ocrHasLowConfidence ->
                    "OCR มีความมั่นใจต่ำและบริบทอาจไม่ครบถ้วน กรุณาตรวจสอบคำแปล"
                parsed.uncertain_meaning ->
                    "บริบทของข้อความอาจยังไม่เพียงพอ คำแปลนี้อิงตามความหมายที่เป็นไปได้มากที่สุด"
                request.ocrHasLowConfidence ->
                    "ข้อความต้นฉบับจาก OCR มีบางส่วนที่ไม่ชัดเจน กรุณาตรวจสอบ"
                else -> null
            }

            return TranslationResult(
                originalText = request.text,
                translatedText = parsed.translation.trim(),
                alternatives = parsed.alternatives.map { it.trim() }.filter { it.isNotEmpty() && it != parsed.translation.trim() }.distinct().take(3),
                detectedLanguage = SourceLanguage.fromCode(parsed.detected_language).let {
                    if (it == SourceLanguage.AUTO) request.sourceLanguageHint else it
                },
                style = request.style,
                toneNote = parsed.tone_note.trim().ifEmpty { null },
                preservedTerms = parsed.preserved_terms.map { it.trim() }.filter { it.isNotEmpty() },
                confidenceWarning = confidenceWarning,
                usedContextCount = request.contextTurns.size,
                providerName = providerName,
                latencyMs = latencyMs,
                isDemoResult = false
            )
        }

        // Fallback: model returned plain text instead of strict JSON
        val fallbackText = rawText.trim().removeSurrounding("```").trim()
        return TranslationResult(
            originalText = request.text,
            translatedText = fallbackText,
            alternatives = emptyList(),
            detectedLanguage = request.sourceLanguageHint,
            style = request.style,
            confidenceWarning = if (request.ocrHasLowConfidence) "ข้อความจาก OCR มีความมั่นใจต่ำ กรุณาตรวจสอบ" else null,
            usedContextCount = request.contextTurns.size,
            providerName = providerName,
            latencyMs = latencyMs,
            isDemoResult = false
        )
    }

    fun redactSecrets(input: String, apiKey: String): String {
        var result = input
        if (apiKey.length >= 6) {
            result = result.replace(apiKey, "[REDACTED]")
        }
        // Also strip common query parameter or bearer key patterns
        result = result.replace(Regex("(key=)[^&\\s\"']+"), "\$1[REDACTED]")
        result = result.replace(Regex("(Bearer\\s+)[A-Za-z0-9._\\-]+"), "\$1[REDACTED]")
        return result
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            trimmed
        }
    }
}
