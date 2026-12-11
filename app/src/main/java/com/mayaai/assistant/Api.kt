package com.mayaai.assistant

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

object Api {
    private val client = OkHttpClient.Builder().callTimeout(45, TimeUnit.SECONDS).build()

    private suspend fun post(service: String, request: Request): ByteArray = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { r ->
                if (!r.isSuccessful) throw ApiException("$service: " + when (r.code) {
                    400, 401, 403 -> "check the API key and settings"
                    404 -> "model or Voice ID not found"
                    429 -> "quota or rate limit reached"
                    else -> "server error"
                } + " (HTTP ${r.code})")
                r.body!!.bytes()
            }
        } catch (e: IOException) {
            throw ApiException("Internet connection check kijiye.")
        }
    }

    private fun body(json: JSONObject) = json.toString().toRequestBody("application/json".toMediaType())

    private fun part(text: String) = JSONArray().put(JSONObject().put("text", text))

    suspend fun gemini(key: String, model: String, turns: List<Pair<String, String>>): String {
        val contents = JSONArray()
        turns.forEach { (role, text) -> contents.put(JSONObject().put("role", role).put("parts", part(text))) }
        val system = "You are MAYA AI, a voice assistant. Reply briefly in the user's language. " +
            "You cannot perform phone actions, so never claim that you did."
        val json = JSONObject().put("contents", contents)
            .put("systemInstruction", JSONObject().put("parts", part(system)))
        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", key).post(body(json)).build()
        val bytes = post("Gemini", request)
        return runCatching {
            val parts = JSONObject(String(bytes)).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts")
            (0 until parts.length()).joinToString("") { parts.getJSONObject(it).optString("text") }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: throw ApiException("Sir, Gemini se response nahi aa raha.")
    }

    suspend fun speech(key: String, voiceId: String, text: String): ByteArray {
        val url = "https://api.elevenlabs.io/v1/text-to-speech".toHttpUrl().newBuilder()
            .addPathSegment(voiceId).build()
        val json = JSONObject().put("text", text).put("model_id", "eleven_multilingual_v2")
        return post("ElevenLabs", Request.Builder().url(url).header("xi-api-key", key).post(body(json)).build())
    }
}
