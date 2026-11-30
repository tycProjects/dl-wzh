package com.mayaai.assistant.gemini

import com.mayaai.assistant.network.ApiErrorClassifier
import com.mayaai.assistant.network.ApiResult
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.NetworkMonitor
import com.mayaai.assistant.security.CredentialsRepository
import com.mayaai.assistant.settings.AppSettings
import java.util.Base64
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay

/**
 * All Gemini communication. UI-independent: takes plain data, returns [ApiResult].
 * Every call is a real HTTP request; nothing is mocked or faked.
 */
class GeminiRepository(
    private val api: GeminiApiService,
    private val credentials: CredentialsRepository,
    private val settings: AppSettings,
    private val network: NetworkMonitor,
) {
    /** Conversation turn using the supplied in-session [history] as context. */
    suspend fun chat(history: List<Content>, userText: String, memoryFacts: List<String>): ApiResult<String> {
        val key = credentials.geminiKey() ?: return ApiResult.Failure(MayaError.GeminiMissingKey())
        val request = GeminiRequest(
            contents = history + Content(role = "user", parts = listOf(Part(text = userText))),
            systemInstruction = Content(parts = listOf(Part(text = PromptBuilder.systemPrompt(memoryFacts)))),
            generationConfig = GenerationConfig(temperature = 0.7f),
        )
        return generate(request, key, currentModel())
    }

    /** Vision request: one JPEG plus an instruction. */
    suspend fun analyzeImage(jpeg: ByteArray, prompt: String, memoryFacts: List<String>): ApiResult<String> {
        val key = credentials.geminiKey() ?: return ApiResult.Failure(MayaError.GeminiMissingKey())
        val encoded = Base64.getEncoder().encodeToString(jpeg)
        val request = GeminiRequest(
            contents = listOf(
                Content(
                    role = "user",
                    parts = listOf(
                        Part(text = prompt.ifBlank { PromptBuilder.IMAGE_DEFAULT_PROMPT }),
                        Part(inlineData = InlineData(mimeType = "image/jpeg", data = encoded)),
                    ),
                ),
            ),
            systemInstruction = Content(parts = listOf(Part(text = PromptBuilder.systemPrompt(memoryFacts)))),
            generationConfig = GenerationConfig(temperature = 0.4f),
        )
        return generate(request, key, currentModel())
    }

    /**
     * Real connectivity + credential check. Uses [apiKeyOverride]/[modelOverride] when given
     * (so the user can test before saving), otherwise the stored key and selected model.
     */
    suspend fun testConnection(apiKeyOverride: String?, modelOverride: String?): ApiResult<String> {
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: credentials.geminiKey()
            ?: return ApiResult.Failure(MayaError.GeminiMissingKey())
        val model = modelOverride?.trim()?.removePrefix("models/")?.takeIf { it.isNotEmpty() } ?: currentModel()
        val request = GeminiRequest(
            contents = listOf(Content(role = "user", parts = listOf(Part(text = "Reply with the single word: OK")))),
            generationConfig = GenerationConfig(temperature = 0f),
        )
        return when (val r = generate(request, key, model)) {
            is ApiResult.Success -> ApiResult.Success("Connected. Model \"$model\" replied: ${r.value.take(40)}")
            is ApiResult.Failure -> r
        }
    }

    /** Lists model ids that support generateContent for this key (first page, up to 100). */
    suspend fun listModels(apiKeyOverride: String?): ApiResult<List<String>> {
        val key = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: credentials.geminiKey()
            ?: return ApiResult.Failure(MayaError.GeminiMissingKey())
        if (!network.isOnline()) return ApiResult.Failure(MayaError.Offline())
        return try {
            val resp = api.listModels(key, 100)
            if (resp.isSuccessful) {
                val ids = resp.body()?.generationModelIds().orEmpty()
                if (ids.isEmpty()) {
                    ApiResult.Failure(MayaError.GeminiBadResponse("no text-generation models listed"))
                } else {
                    ApiResult.Success(ids)
                }
            } else {
                ApiResult.Failure(ApiErrorClassifier.gemini(resp.code(), resp.errorBody()?.string(), currentModel()))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            ApiResult.Failure(ApiErrorClassifier.fromThrowable(t, ApiErrorClassifier.Service.GEMINI))
        }
    }

    private fun currentModel(): String =
        settings.value.geminiModel.removePrefix("models/").ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }

    private suspend fun generate(request: GeminiRequest, key: String, model: String): ApiResult<String> {
        if (!network.isOnline()) return ApiResult.Failure(MayaError.Offline())
        var attempt = 0
        while (true) {
            attempt++
            val outcome: ApiResult<String> = try {
                val resp = api.generateContent(model, key, request)
                if (resp.isSuccessful) {
                    parseSuccess(resp.body())
                } else {
                    ApiResult.Failure(ApiErrorClassifier.gemini(resp.code(), resp.errorBody()?.string(), model))
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                ApiResult.Failure(ApiErrorClassifier.fromThrowable(t, ApiErrorClassifier.Service.GEMINI))
            }
            val retry = outcome is ApiResult.Failure && outcome.error.retryable && attempt <= MAX_RETRIES
            if (!retry) return outcome
            delay(RETRY_BASE_DELAY_MS * attempt)
        }
    }

    private fun parseSuccess(body: GeminiResponse?): ApiResult<String> {
        if (body == null) return ApiResult.Failure(MayaError.GeminiBadResponse("empty body"))
        val text = body.extractText()
        if (text != null) return ApiResult.Success(text)
        val blocked = body.promptFeedback?.blockReason
        if (blocked != null) return ApiResult.Failure(MayaError.GeminiBlocked(blocked))
        val finish = body.candidates.firstOrNull()?.finishReason
        return ApiResult.Failure(MayaError.GeminiBadResponse("no text" + if (finish != null) ", finishReason=$finish" else ""))
    }

    private companion object {
        const val MAX_RETRIES = 2
        const val RETRY_BASE_DELAY_MS = 700L
    }
}
