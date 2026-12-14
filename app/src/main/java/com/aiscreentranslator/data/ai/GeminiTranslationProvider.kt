package com.aiscreentranslator.data.ai

import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.translation.PromptBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Google Gemini REST API provider.
 * Sends API key via `x-goog-api-key` HTTP header (never in URL query logs!)
 * and requests structured JSON output with context-aware system instructions.
 */
class GeminiTranslationProvider(
    private val baseClient: OkHttpClient
) : AiTranslationProvider {

    override val providerName: String = "Google Gemini"

    override suspend fun translate(
        request: TranslationRequest,
        config: AiConfig,
        apiKey: String
    ): TranslationOutcome = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() && !config.useBackendProxy) {
            return@withContext TranslationOutcome.Failure(TranslationError.ApiKeyMissing)
        }

        val client = AiProviderSupport.buildHttpClient(baseClient, config.timeoutSeconds)
        val systemPrompt = PromptBuilder.buildSystemPrompt(request)
        val userPrompt = PromptBuilder.buildUserPrompt(request)

        val baseEndpoint = config.endpoint.trim().trimEnd('/')
        val url = if (baseEndpoint.contains(":generateContent")) {
            baseEndpoint
        } else {
            "$baseEndpoint/models/${config.modelName.trim()}:generateContent"
        }

        val payload = buildJsonObject {
            put("systemInstruction", buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", systemPrompt) })
                })
            })
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", userPrompt) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", config.temperature.toDouble())
                put("maxOutputTokens", config.maxTokens)
                put("responseMimeType", "application/json")
            })
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val startMs = System.currentTimeMillis()

        AiProviderSupport.executeWithRetry(apiKeyToRedact = apiKey) {
            val reqBuilder = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody(mediaType))
                .header("Content-Type", "application/json")

            if (apiKey.isNotBlank()) {
                reqBuilder.header("x-goog-api-key", apiKey.trim())
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@executeWithRetry TranslationOutcome.Failure(
                        AiProviderSupport.mapHttpError(
                            code = response.code,
                            rawBody = bodyStr,
                            retryAfterHeader = response.header("Retry-After"),
                            apiKeyToRedact = apiKey
                        )
                    )
                }

                val extractedText = extractGeminiText(bodyStr)
                if (extractedText.isNullOrBlank()) {
                    return@executeWithRetry TranslationOutcome.Failure(
                        TranslationError.ProviderFailure(
                            code = response.code,
                            detail = "Gemini returned an empty candidate response"
                        )
                    )
                }

                val latency = System.currentTimeMillis() - startMs
                TranslationOutcome.Success(
                    AiProviderSupport.parseStructuredResponse(
                        rawText = extractedText,
                        request = request,
                        providerName = "$providerName (${config.modelName})",
                        latencyMs = latency
                    )
                )
            }
        }
    }

    private fun extractGeminiText(responseBody: String): String? {
        val root = runCatching { AiProviderSupport.json.parseToJsonElement(responseBody).jsonObject }.getOrNull()
            ?: return null
        val candidates = root["candidates"]?.jsonArray ?: return null
        val firstCandidate = candidates.firstOrNull()?.jsonObject ?: return null
        val content = firstCandidate["content"]?.jsonObject ?: return null
        val parts = content["parts"]?.jsonArray ?: return null
        return parts.mapNotNull { part ->
            (part as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull
        }.joinToString("\n")
    }
}
