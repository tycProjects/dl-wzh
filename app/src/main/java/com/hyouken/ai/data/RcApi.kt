package com.hyouken.ai.data

import android.util.Base64
import com.hyouken.ai.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ApiMsg(val role: String, val text: String, val imageB64: String? = null)

/** Klien untuk https://api.runcomputer.id/v1 (format OpenAI-compatible). */
object RcApi {
    /** Model gratis di katalog Runcomputer; dipakai saat mode "Auto". */
    const val FREE_MODEL = "deepseek-v4.1-flash-1017"

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
    private val JSON = "application/json; charset=utf-8".toMediaType()

    private fun req(path: String) = Request.Builder()
        .url(BuildConfig.RC_BASE_URL + path)
        .header("Authorization", "Bearer " + BuildConfig.RC_API_KEY)

    private fun toJson(msgs: List<ApiMsg>): JSONArray {
        val arr = JSONArray()
        for (m in msgs) {
            val o = JSONObject().put("role", m.role)
            if (m.imageB64 != null) {
                val parts = JSONArray()
                parts.put(JSONObject().put("type", "text").put("text", m.text))
                parts.put(
                    JSONObject().put("type", "image_url").put(
                        "image_url",
                        JSONObject().put("url", "data:image/jpeg;base64," + m.imageB64)
                    )
                )
                o.put("content", parts)
            } else {
                o.put("content", m.text)
            }
            arr.put(o)
        }
        return arr
    }

    fun streamChat(model: String, msgs: List<ApiMsg>): Flow<String> = flow {
        val body = JSONObject()
            .put("model", model)
            .put("stream", true)
            .put("messages", toJson(msgs))
            .toString()
            .toRequestBody(JSON)
        http.newCall(req("/chat/completions").post(body).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("API ${r.code}: ${r.body?.string()?.take(300)}")
            val src = r.body!!.source()
            while (true) {
                currentCoroutineContext().ensureActive()
                val line = src.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val d = line.removePrefix("data:").trim()
                if (d.isEmpty()) continue
                if (d == "[DONE]") break
                val piece = try {
                    JSONObject(d).getJSONArray("choices").optJSONObject(0)
                        ?.optJSONObject("delta")?.opt("content")
                } catch (e: Exception) {
                    null
                }
                if (piece is String && piece.isNotEmpty()) emit(piece)
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun models(): List<String> = withContext(Dispatchers.IO) {
        http.newCall(req("/models").build()).execute().use { r ->
            if (!r.isSuccessful) return@use emptyList<String>()
            val a = JSONObject(r.body!!.string()).getJSONArray("data")
            List(a.length()) { a.getJSONObject(it).getString("id") }.sorted()
        }
    }

    suspend fun image(prompt: String, model: String, outDir: File): File = withContext(Dispatchers.IO) {
        val body = JSONObject().put("model", model).put("prompt", prompt).put("n", 1)
            .toString().toRequestBody(JSON)
        http.newCall(req("/images/generations").post(body).build()).execute().use { r ->
            val txt = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw IOException("API ${r.code}: ${txt.take(300)}")
            val d = JSONObject(txt).getJSONArray("data").getJSONObject(0)
            outDir.mkdirs()
            val f = File(outDir, "img_${System.currentTimeMillis()}.png")
            if (d.has("b64_json")) {
                f.writeBytes(Base64.decode(d.getString("b64_json"), Base64.DEFAULT))
            } else {
                val rq = Request.Builder().url(d.getString("url")).build()
                http.newCall(rq).execute().use { ir ->
                    ir.body!!.byteStream().use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                }
            }
            f
        }
    }
}
