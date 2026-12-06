package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiGeneratedFile(
    val path: String,
    val content: String
)

data class AiProjectPatchResult(
    val appName: String,
    val packageName: String,
    val summary: String,
    val files: List<AiGeneratedFile>
)

/**
 * Handles AI code generation, source-code editing, and ZIP project modification
 * using Firebase AI Logic (gemini-4-hydrogen primary + gemini-3.5-flash-lite failover).
 */
class AiForgeRepository {

    companion object {
        private const val TAG = "AiForgeRepository"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private val projectOutputSchema = Schema.obj(
        properties = mapOf(
            "appName" to Schema.string(description = "Short app name (max 28 chars)"),
            "packageName" to Schema.string(description = "Valid Android package ID like com.forge.myapp"),
            "summary" to Schema.string(description = "Concise Indonesian summary of what was generated or modified"),
            "files" to Schema.array(
                description = "List of source files created or updated",
                items = Schema.obj(
                    properties = mapOf(
                        "path" to Schema.string(description = "Relative file path inside project, e.g. index.html, style.css, app.js, or src/main/Main.kt"),
                        "content" to Schema.string(description = "Complete file contents ready to save and run")
                    )
                )
            )
        )
    )

    private fun buildSystemInstruction() = content {
        text(
            """
            You are ForgeAPK AI Engineer, an expert mobile & web app builder embedded inside an Android APK/ZIP builder studio.
            - When creating an app from a reference description, generate a complete, self-contained, mobile-responsive HTML5/CSS/JS application (always including a root `index.html` and optionally `style.css` / `app.js`) that works offline inside Android WebView (`file:///android_asset/webapp/index.html`) with polished UI, touch-friendly controls, and working interactive JavaScript.
            - When modifying or fixing an existing ZIP or source file(s), preserve existing project paths, fix bugs or implement requested changes cleanly, and return the complete updated content for every modified or newly created file.
            - Respond in valid JSON strictly matching the response schema. Write `summary` in clear Indonesian.
            """.trimIndent()
        )
    }

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = projectOutputSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW),
            systemInstruction = buildSystemInstruction()
        )
    }

    private val fallbackStructuredModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL),
            systemInstruction = buildSystemInstruction()
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateAppFromReference(
        referencePrompt: String,
        preferredAppName: String,
        preferredPackageName: String,
        onStreamProgress: (Int) -> Unit = {}
    ): AiProjectPatchResult {
        val prompt = """
            Buatkan aplikasi lengkap siap kemas menjadi APK dari referensi berikut:
            Referensi pengguna: $referencePrompt
            Nama aplikasi yang diinginkan (jika kosong, buat nama yang cocok): $preferredAppName
            Package ID yang diinginkan: $preferredPackageName

            Pastikan ada file `index.html` utama yang responsif untuk layar HP, memakai desain modern, dan semua fitur interaktif berjalan offline di JavaScript tanpa dependensi CDN eksternal yang gagal saat offline.
        """.trimIndent()

        return streamAndParseStructured(prompt, onStreamProgress)
    }

    suspend fun modifyWorkspaceFiles(
        instruction: String,
        projectSummary: String,
        filesContext: List<AiGeneratedFile>,
        focusedFilePath: String?,
        onStreamProgress: (Int) -> Unit = {}
    ): AiProjectPatchResult {
        // Pack up to ~48 KB of text context prioritizing focused file and key source files
        val ordered = filesContext.sortedWith(
            compareByDescending<AiGeneratedFile> { it.path == focusedFilePath }
                .thenByDescending { it.path.endsWith("index.html", true) || it.path.endsWith("MainActivity.kt", true) || it.path.endsWith("build.gradle.kts", true) }
                .thenBy { it.path.length }
        )

        val contextBuilder = StringBuilder()
        var budget = 48_000
        for (f in ordered) {
            val snippet = if (f.content.length > 14_000) f.content.take(14_000) + "\n/* ...truncated... */" else f.content
            val block = "\n--- FILE: ${f.path} ---\n$snippet\n"
            if (budget - block.length < 0 && contextBuilder.isNotEmpty()) break
            contextBuilder.append(block)
            budget -= block.length
        }

        val prompt = """
            Instruksi modifikasi / perbaikan dari pengguna:
            $instruction

            Ringkasan proyek / arsip ZIP:
            $projectSummary
            File yang sedang difokuskan: ${focusedFilePath ?: "(semua file)"}

            Isi file sumber saat ini:
            $contextBuilder

            Kembalikan daftar file yang dimodifikasi atau ditambahkan dengan path yang persis sesuai struktur proyek di atas dan isi file yang lengkap (bukan potongan diff).
        """.trimIndent()

        return streamAndParseStructured(prompt, onStreamProgress)
    }

    private suspend fun streamAndParseStructured(
        prompt: String,
        onStreamProgress: (Int) -> Unit
    ): AiProjectPatchResult {
        val jsonString = runWithFallback(
            primary = primaryStructuredModel,
            fallback = fallbackStructuredModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                    onStreamProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons kosong.")
        }

        val root = JSONObject(jsonString)
        val appName = root.optString("appName", "AI App").trim().ifBlank { "AI App" }.take(28)
        val packageName = root.optString("packageName", "com.forge.aiapp").trim().ifBlank { "com.forge.aiapp" }
        val summary = root.optString("summary", "Kode berhasil diperbarui oleh AI.").trim()
        val filesArr = root.optJSONArray("files")
            ?: throw IllegalStateException("Respons AI tidak menyertakan daftar file.")

        val parsedFiles = mutableListOf<AiGeneratedFile>()
        for (i in 0 until filesArr.length()) {
            val obj = filesArr.getJSONObject(i)
            val path = obj.optString("path").trim().trimStart('/')
            val content = obj.optString("content")
            if (path.isNotEmpty()) {
                parsedFiles.add(AiGeneratedFile(path = path, content = content))
            }
        }
        if (parsedFiles.isEmpty()) {
            throw IllegalStateException("AI tidak menghasilkan file sumber apa pun.")
        }

        return AiProjectPatchResult(
            appName = appName,
            packageName = packageName,
            summary = summary,
            files = parsedFiles
        )
    }
}
