package com.shadowtrader.ai.ai

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    suspend fun analyze(apiKey: String, model: String, marketContext: String): Result<String> {
        return runCatching {
            require(apiKey.isNotBlank()) { "Enter a Gemini API key in Settings." }
            val safeModel = model.trim().ifBlank { "gemini-2.5-flash" }
            val prompt = """
                You are an educational market-data explainer.
                Analyze only the supplied market observations and indicator values.
                Do not invent missing data, prices, events, support/resistance levels,
                or certainty. State limitations and distinguish observation from inference.
                Do not provide personalized financial advice or guaranteed outcomes.
                Explain trend context, indicator caveats, volatility and risks.

                MARKET DATA:
                $marketContext
            """.trimIndent()

            val parts = JSONArray().put(JSONObject().put("text", prompt))
            val contents = JSONArray().put(
                JSONObject().put("parts", parts)
            )
            val body = JSONObject().put("contents", contents)
                .toString().toRequestBody("application/json".toMediaType())

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"
            val request = Request.Builder()
                .url(url)
                .addHeader("x-goog-api-key", apiKey)
                .post(body)
                .build()

            client.newCall(request).execute().use { response ->
                val responseText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gemini HTTP ${response.code}: ${responseText.take(300)}")
                }
                val json = JSONObject(responseText)
                json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Gemini returned no analysis text.")
            }
        }
    }
}
