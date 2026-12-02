package com.example.floatingcbt

import android.graphics.Bitmap
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object GroqClient {

    private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
    private const val VISION_MODEL = "meta-llama/llama-4-scout-17b-16e-instruct"

    data class Answer(val jawaban: String, val alasan: String, val raw: String)

    fun bitmapToBase64(bitmap: Bitmap, quality: Int = 80): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun askVision(
        apiKey: String,
        bitmap: Bitmap,
        subjectHint: String = ""
    ): Result<Answer> {
        return try {
            val base64 = bitmapToBase64(bitmap)

            val systemPrompt = """
                Kamu adalah asisten ujian yang menjawab soal dari screenshot.
                Balas HANYA JSON valid:
                {"jawaban":"A","alasan":"ringkas maksimal 2 kalimat"}
                Multi-select: {"jawaban":"A,C","alasan":"..."}
                Jika tidak terbaca: {"jawaban":"TIDAK_TERBACA","alasan":""}
            """.trimIndent()

            val userText = buildString {
                append("Jawab soal pada screenshot ini.")
                if (subjectHint.isNotBlank()) append(" Konteks: $subjectHint.")
                append(" Balas JSON saja.")
            }

            val messages = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system"); put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", JSONArray().apply {
                        put(JSONObject().apply {
                            put("type", "text"); put("text", userText)
                        })
                        put(JSONObject().apply {
                            put("type", "image_url")
                            put("image_url", JSONObject().put(
                                "url", "data:image/jpeg;base64,$base64"
                            ))
                        })
                    })
                })
            }

            val body = JSONObject().apply {
                put("model", VISION_MODEL)
                put("messages", messages)
                put("temperature", 0.1)
                put("max_completion_tokens", 512)
                put("response_format", JSONObject().put("type", "json_object"))
            }.toString()

            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 30_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(body) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()

            if (code !in 200..299) {
                return Result.failure(RuntimeException("Groq HTTP $code: $text"))
            }

            val content = JSONObject(text)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")

            Result.success(parseAnswer(content))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseAnswer(content: String): Answer {
        val cleaned = content.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        return try {
            val obj = JSONObject(cleaned)
            Answer(
                obj.optString("jawaban", "?").trim(),
                obj.optString("alasan", "").trim(),
                content
            )
        } catch (_: Exception) {
            Answer(cleaned, "", content)
        }
    }
}
