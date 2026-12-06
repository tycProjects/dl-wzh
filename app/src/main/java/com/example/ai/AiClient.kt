package com.example.ai

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Klien AI tanpa SDK: Gemini, Anthropic (Claude), dan API kompatibel OpenAI.
 * API key hanya dikirim lewat header ke host provider yang dipilih pengguna.
 */
class AiClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .callTimeout(330, TimeUnit.SECONDS)
        .build()
) {

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun complete(
        settings: AiSettings,
        system: String,
        messages: List<AiMessage>,
        maxTokens: Int = 16000
    ): AiReply {
        if (!settings.isReady) throw AiException("API key / model belum diisi.")
        return when (settings.provider) {
            AiProvider.GEMINI -> callGemini(settings, system, messages, maxTokens)
            AiProvider.ANTHROPIC -> callAnthropic(settings, system, messages, maxTokens)
            AiProvider.OPENAI_COMPATIBLE -> callOpenAi(settings, system, messages, maxTokens)
        }
    }

    // ---------------------------------------------------------------- Gemini
    private suspend fun callGemini(s: AiSettings, system: String, msgs: List<AiMessage>, maxTokens: Int): AiReply {
        val contents = JSONArray()
        for (m in msgs) {
            val parts = JSONArray()
            for (img in m.images) {
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject().put("mime_type", img.mimeType).put("data", img.base64)
                    )
                )
            }
            parts.put(JSONObject().put("text", m.text))
            contents.put(
                JSONObject()
                    .put("role", if (m.role == AiMessage.Role.USER) "user" else "model")
                    .put("parts", parts)
            )
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject().put("maxOutputTokens", maxOutputFor(maxTokens * 2)).put("temperature", 0.4)
            )
        val model = s.model.trim().removePrefix("models/")
        val url = "${s.baseUrl.trim().trimEnd('/')}/models/$model:generateContent"
        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", s.apiKey.trim())
            .post(body.toString().toRequestBody(jsonType))
            .build()

        val root = execute(req)
        val cand = root.optJSONArray("candidates")?.optJSONObject(0)
            ?: throw AiException(
                "Gemini tidak mengembalikan jawaban" +
                    (root.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotBlank() }
                        ?.let { " (diblokir: $it)" } ?: ".")
            )
        val parts = cand.optJSONObject("content")?.optJSONArray("parts")
        val text = buildString {
            if (parts != null) for (i in 0 until parts.length()) {
                val p = parts.optJSONObject(i) ?: continue
                if (p.optBoolean("thought", false)) continue
                append(p.optString("text", ""))
            }
        }
        if (text.isBlank()) throw AiException("Gemini mengembalikan jawaban kosong (finishReason=${cand.optString("finishReason")}).")
        return AiReply(text, truncated = cand.optString("finishReason") == "MAX_TOKENS")
    }

    private fun maxOutputFor(n: Int) = n.coerceIn(1024, 60000)

    // ------------------------------------------------------------- Anthropic
    private suspend fun callAnthropic(s: AiSettings, system: String, msgs: List<AiMessage>, maxTokens: Int): AiReply {
        val arr = JSONArray()
        for (m in msgs) {
            val role = if (m.role == AiMessage.Role.USER) "user" else "assistant"
            if (m.images.isEmpty()) {
                arr.put(JSONObject().put("role", role).put("content", m.text))
            } else {
                val content = JSONArray()
                for (img in m.images) {
                    content.put(
                        JSONObject().put("type", "image").put(
                            "source",
                            JSONObject().put("type", "base64").put("media_type", img.mimeType).put("data", img.base64)
                        )
                    )
                }
                content.put(JSONObject().put("type", "text").put("text", m.text))
                arr.put(JSONObject().put("role", role).put("content", content))
            }
        }
        val body = JSONObject()
            .put("model", s.model.trim())
            .put("max_tokens", maxTokens)
            .put("system", system)
            .put("messages", arr)
        val req = Request.Builder()
            .url("${s.baseUrl.trim().trimEnd('/')}/messages")
            .header("x-api-key", s.apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(jsonType))
            .build()

        val root = execute(req)
        val content = root.optJSONArray("content")
        val text = buildString {
            if (content != null) for (i in 0 until content.length()) {
                val b = content.optJSONObject(i) ?: continue
                if (b.optString("type") == "text") append(b.optString("text", ""))
            }
        }
        if (text.isBlank()) throw AiException("Claude mengembalikan jawaban kosong.")
        return AiReply(text, truncated = root.optString("stop_reason") == "max_tokens")
    }

    // ---------------------------------------------------------------- OpenAI
    private suspend fun callOpenAi(s: AiSettings, system: String, msgs: List<AiMessage>, maxTokens: Int): AiReply {
        val arr = JSONArray()
        arr.put(JSONObject().put("role", "system").put("content", system))
        for (m in msgs) {
            val role = if (m.role == AiMessage.Role.USER) "user" else "assistant"
            if (m.images.isEmpty()) {
                arr.put(JSONObject().put("role", role).put("content", m.text))
            } else {
                val content = JSONArray()
                content.put(JSONObject().put("type", "text").put("text", m.text))
                for (img in m.images) {
                    content.put(
                        JSONObject().put("type", "image_url").put(
                            "image_url",
                            JSONObject().put("url", "data:${img.mimeType};base64,${img.base64}")
                        )
                    )
                }
                arr.put(JSONObject().put("role", role).put("content", content))
            }
        }
        val isOfficialOpenAi = s.baseUrl.contains("api.openai.com")
        val body = JSONObject()
            .put("model", s.model.trim())
            .put("messages", arr)
            .put(if (isOfficialOpenAi) "max_completion_tokens" else "max_tokens", maxTokens)
        val req = Request.Builder()
            .url("${s.baseUrl.trim().trimEnd('/')}/chat/completions")
            .header("Authorization", "Bearer ${s.apiKey.trim()}")
            .post(body.toString().toRequestBody(jsonType))
            .build()

        val root = execute(req)
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
            ?: throw AiException("Provider tidak mengembalikan pilihan jawaban.")
        val text = choice.optJSONObject("message")?.optString("content", "").orEmpty()
        if (text.isBlank()) throw AiException("Provider mengembalikan jawaban kosong.")
        return AiReply(text, truncated = choice.optString("finish_reason") == "length")
    }

    // ---------------------------------------------------------------- umum
    private suspend fun execute(req: Request): JSONObject {
        val response = http.newCall(req).await()
        response.use { r ->
            val raw = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw AiException(friendlyHttpError(r.code, raw), r.code)
            return try {
                JSONObject(raw)
            } catch (e: Exception) {
                throw AiException("Respons provider bukan JSON valid.")
            }
        }
    }

    private fun friendlyHttpError(code: Int, raw: String): String {
        val detail = runCatching {
            val o = JSONObject(raw)
            val err = o.opt("error")
            when (err) {
                is JSONObject -> err.optString("message")
                is String -> err
                else -> ""
            }
        }.getOrNull().orEmpty().ifBlank { raw.take(240) }
        val hint = when (code) {
            400 -> "Permintaan ditolak (cek nama model / ukuran gambar)."
            401, 403 -> "API key ditolak. Periksa kunci dan provider yang dipilih."
            404 -> "Model atau endpoint tidak ditemukan. Periksa nama model & Base URL."
            413 -> "Permintaan terlalu besar. Kecilkan proyek atau lepas gambar referensi."
            429 -> "Kuota / batas laju terlampaui. Tunggu sebentar atau cek tagihan akun."
            in 500..599 -> "Server provider bermasalah. Coba lagi nanti."
            else -> "Permintaan gagal."
        }
        return "HTTP $code — $hint${if (detail.isNotBlank()) "\n$detail" else ""}"
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) {
                    cont.resumeWithException(AiException("Koneksi gagal: ${e.message ?: e.javaClass.simpleName}"))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (cont.isActive) cont.resume(response) else response.close()
            }
        })
    }
}
