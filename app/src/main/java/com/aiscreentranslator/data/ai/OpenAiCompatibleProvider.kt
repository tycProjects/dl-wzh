package com.aiscreentranslator.data.ai

import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.translation.PromptBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
 * OpenAI-compatible Chat Completions API provider.
 * Compatible with OpenAI, OpenRouter, DeepSeek, Groq, Together, Ollama/vLLM, and backend proxies.
 */
class OpenAiCompatibleProvider(
    private val baseClient: OkHttpClient
) : AiTranslationProvider {

    override val providerName: String = "OpenAI-Compatible"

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
        val url = config.endpoint.trim()

        val payload = buildJsonObject {
            put("model", config.modelName.trim())
            put("temperature", config.temperature.toDouble())
            put("max_tokens", config.maxTokens)
            put("response_format", buildJsonObject { put("type", "json_object") })
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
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
                reqBuilder.header("Authorization", "Bearer ${apiKey.trim()}")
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

                val extracted = extractContent(bodyStr)
                if (extracted.isNullOrBlank()) {
                    return@executeWithRetry TranslationOutcome.Failure(
                        TranslationError.ProviderFailure(
                            code = response.code,
                            detail = "Provider returned empty choices content"
                        )
                    )
                }

                val latency = System.currentTimeMillis() - startMs
                TranslationOutcome.Success(
                    AiProviderSupport.parseStructuredResponse(
                        rawText = extracted,
                        request = request,
                        providerName = "$providerName (${config.modelName})",
                        latencyMs = latency
                    )
                )
            }
        }
    }

    private fun extractContent(responseBody: String): String? {
        val root = runCatching { AiProviderSupport.json.parseToJsonElement(responseBody).jsonObject }.getOrNull()
            ?: return null
        val choices = root["choices"]?.jsonArray ?: return null
        val first = choices.firstOrNull()?.jsonObject ?: return null
        val message = first["message"]?.jsonObject ?: return null
        return message["content"]?.jsonPrimitive?.contentOrNull
    }
}
