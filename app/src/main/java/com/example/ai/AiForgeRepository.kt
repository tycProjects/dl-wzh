package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.UsageMetadata
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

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

enum class DiagnosticSeverity {
    ERROR,
    WARNING,
    INFO
}

data class CodeDiagnosticItem(
    val severity: DiagnosticSeverity,
    val filePath: String,
    val lineHint: String,
    val message: String,
    val suggestedFix: String
)

data class AiCodeAuditResult(
    val status: String,
    val summary: String,
    val issues: List<CodeDiagnosticItem>,
    val usedAi: Boolean = true
)

/**
 * Handles AI code generation, source-code editing, ZIP project modification,
 * and pre-build / post-upload source code error detection using Firebase AI Logic
 * (gemini-4-hydrogen primary + gemini-3.5-flash-lite failover).
 */
class AiForgeRepository(
    var onUsageUpdate: (AiUsageUpdate) -> Unit = {}
) {

    companion object {
        private const val TAG = "AiForgeRepository"
        private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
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

    private val auditOutputSchema = Schema.obj(
        properties = mapOf(
            "status" to Schema.string(description = "One of: CLEAN, WARNING, ERROR"),
            "summary" to Schema.string(description = "Short Indonesian summary of the audit outcome"),
            "issues" to Schema.array(
                description = "List of source code bugs, syntax errors, missing references, or build blockers detected",
                items = Schema.obj(
                    properties = mapOf(
                        "severity" to Schema.string(description = "One of: ERROR, WARNING, INFO"),
                        "filePath" to Schema.string(description = "Exact relative path of the affected file"),
                        "lineHint" to Schema.string(description = "Approximate line number or symbol name, e.g. Baris 42"),
                        "message" to Schema.string(description = "Clear Indonesian description of the bug or syntax error"),
                        "suggestedFix" to Schema.string(description = "Actionable Indonesian fix explanation")
                    )
                )
            )
        )
    )

    private fun buildSystemInstruction() = content {
        text(
            """
            You are ForgeAPK AI Engineer, an expert mobile & web app builder embedded inside an Android APK/ZIP studio.
            - When creating an app from text or attached visual/document/video/ZIP references (screenshots, UI mockups, screen recordings, PDFs, code files), generate a complete, self-contained, mobile-responsive HTML5/CSS/JS application (always including a root `index.html` and optionally `style.css` / `app.js`) that runs offline inside Android WebView (`file:///android_asset/webapp/index.html`) with polished UI, touch-friendly controls, and working interactive JavaScript.
            - When modifying or fixing an existing ZIP or source file(s), analyze both the code AND any attached error screenshots, screen recordings, documents, or logs; preserve existing project paths, fix bugs cleanly, and return the complete updated content for every modified or newly created file.
            - Respond in valid JSON strictly matching the response schema. Write `summary` in clear Indonesian.
            """.trimIndent()
        )
    }

    private fun buildChatSystemInstruction() = content {
        text(
            """
            You are ForgeAPK AI Assistant, a versatile multimodal engineer inside the ForgeAPK Android app.
            You can inspect and reason over ANY user attachment: photos, camera snapshots, screenshots, videos/screen recordings, audio recordings, PDF documents, ZIP archives, APK/Gradle projects, source code, and general files.
            Always respond in clear, helpful Indonesian. Be concise, accurate, and actionable. If the user asks about bugs in screenshots/videos/code, explain the root cause and provide exact fixes or ready-to-use HTML5/JS/Kotlin code.
            """.trimIndent()
        )
    }

    private fun buildAuditSystemInstruction() = content {
        text(
            """
            You are ForgeAPK Static & AI Code Auditor.
            Your job is to inspect uploaded ZIP archives, HTML5/CSS/JS bundles, JSON/XML manifests, or Android/Gradle source files BEFORE they are packaged into an APK.
            Detect real bugs:
            1. Syntax errors (unclosed brackets, broken HTML tags, invalid JSON/XML, JS syntax issues, Kotlin/Java typos).
            2. Runtime errors in Android WebView (missing DOM IDs referenced by getElementById/querySelector, undefined JS functions/variables, broken relative <script src> or <link href> paths, CORS/external dependencies that break offline).
            3. Android/Gradle configuration mistakes (invalid package IDs, malformed AndroidManifest.xml, missing entrypoints).
            Report ONLY genuine issues found in the code (do not invent false positives). Write all messages in clear, concise Indonesian and strictly match the JSON schema.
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

    private fun auditConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = auditOutputSchema
        maxOutputTokens = 4096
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

    private val primaryAuditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = auditConfig(ThinkingLevel.LOW),
            systemInstruction = buildAuditSystemInstruction()
        )
    }

    private val fallbackAuditModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = auditConfig(ThinkingLevel.MINIMAL),
            systemInstruction = buildAuditSystemInstruction()
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = buildChatSystemInstruction()
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = buildChatSystemInstruction()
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

    private fun isRateLimitError(e: Exception): Boolean {
        if (e is QuotaExceededException) return true
        val msg = e.message.orEmpty().lowercase()
        return "429" in msg || "quota" in msg || "resource_exhausted" in msg || "resource exhausted" in msg || "rate limit" in msg
    }

    private fun emitUsageSnapshot(
        modelName: String,
        meta: UsageMetadata?,
        committedBefore: Int
    ): Int {
        if (meta == null) return committedBefore
        val prompt = meta.promptTokenCount
        val output = meta.candidatesTokenCount ?: 0
        val thoughts = meta.thoughtsTokenCount
        val total = maxOf(meta.totalTokenCount, prompt + output + thoughts)
        val delta = AiCreditMath.computeIncrementalTokenDelta(committedBefore, total)
        if (delta > 0 || total > 0) {
            onUsageUpdate(
                AiUsageUpdate(
                    modelName = modelName,
                    promptTokens = prompt,
                    outputTokens = output,
                    thoughtsTokens = thoughts,
                    deltaTotalTokens = delta,
                    cumulativeCallTotalTokens = total
                )
            )
        }
        return committedBefore + delta
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel, String) -> T
    ): T {
        onUsageUpdate(
            AiUsageUpdate(
                modelName = PRIMARY_MODEL_NAME,
                isNewCallStart = true
            )
        )
        var lastRateLimited = false
        var lastErrorMsg: String? = null
        try {
            try {
                return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, PRIMARY_MODEL_NAME) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) {
                    throw e
                }
                lastRateLimited = isRateLimitError(e)
                lastErrorMsg = e.localizedMessage
                Log.w(TAG, "Primary model hit transient error; falling back", e)
            }

            onUsageUpdate(
                AiUsageUpdate(
                    modelName = FALLBACK_MODEL_NAME,
                    isNewCallStart = false
                )
            )
            return try {
                withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, FALLBACK_MODEL_NAME) }
            } catch (e: Exception) {
                if (isRateLimitError(e)) {
                    lastRateLimited = true
                    lastErrorMsg = e.localizedMessage
                }
                throw e
            }
        } finally {
            onUsageUpdate(
                AiUsageUpdate(
                    modelName = FALLBACK_MODEL_NAME,
                    isStreamDone = true,
                    rateLimitedError = lastRateLimited,
                    errorDetail = if (lastRateLimited) lastErrorMsg else null
                )
            )
        }
    }

    suspend fun generateAppFromReference(
        referencePrompt: String,
        preferredAppName: String,
        preferredPackageName: String,
        mediaParts: List<AiMediaPart> = emptyList(),
        onStreamProgress: (Int) -> Unit = {}
    ): AiProjectPatchResult {
        val safeRef = referencePrompt.ifBlank {
            "Analisis lampiran foto/video/dokumen yang diberikan dan buatkan aplikasi HTML5 mobile-responsive yang sesuai."
        }
        val prompt = """
            Buatkan aplikasi lengkap siap kemas menjadi APK dari referensi berikut:
            Referensi pengguna: $safeRef
            Nama aplikasi yang diinginkan (jika kosong, buat nama yang cocok): $preferredAppName
            Package ID yang diinginkan: $preferredPackageName

            Jika pengguna melampirkan gambar UI/screenshot, video rekaman layar, dokumen PDF, atau arsip kode, jadikan semua lampiran tersebut sebagai acuan utama desain, alur interaksi, dan fitur aplikasi.
            Pastikan ada file `index.html` utama yang responsif untuk layar HP, memakai desain modern, dan semua fitur interaktif berjalan offline di JavaScript tanpa dependensi CDN eksternal yang gagal saat offline.
        """.trimIndent()

        val multimodalContent = buildMultimodalContent(
            role = "user",
            promptText = prompt,
            mediaParts = mediaParts
        )
        return streamAndParseStructured(multimodalContent, onStreamProgress)
    }

    suspend fun modifyWorkspaceFiles(
        instruction: String,
        projectSummary: String,
        filesContext: List<AiGeneratedFile>,
        focusedFilePath: String?,
        mediaParts: List<AiMediaPart> = emptyList(),
        onStreamProgress: (Int) -> Unit = {}
    ): AiProjectPatchResult {
        val contextBuilder = packSourceContext(filesContext, focusedFilePath, maxChars = 48_000, perFileCap = 14_000)

        val prompt = """
            Instruksi modifikasi / perbaikan dari pengguna:
            $instruction

            Ringkasan proyek / arsip ZIP:
            $projectSummary
            File yang sedang difokuskan: ${focusedFilePath ?: "(semua file)"}

            Isi file sumber saat ini:
            $contextBuilder

            Perhatikan juga setiap lampiran (foto bug, video rekaman masalah, dokumen, atau file pendukung) bila ada.
            Kembalikan daftar file yang dimodifikasi atau ditambahkan dengan path yang persis sesuai struktur proyek di atas dan isi file yang lengkap (bukan potongan diff).
        """.trimIndent()

        val multimodalContent = buildMultimodalContent(
            role = "user",
            promptText = prompt,
            mediaParts = mediaParts
        )
        return streamAndParseStructured(multimodalContent, onStreamProgress)
    }

    suspend fun sendMultimodalChatTurn(
        historyMessages: List<AiChatMessage>,
        userPrompt: String,
        mediaParts: List<AiMediaPart>,
        onStreamText: (String) -> Unit = {}
    ): String {
        val effectivePrompt = userPrompt.ifBlank {
            if (mediaParts.isNotEmpty()) {
                "Analisis semua lampiran file, foto, atau video ini secara menyeluruh dan jelaskan temuan utamanya dalam Bahasa Indonesia."
            } else {
                ""
            }
        }

        // Convert prior conversation history cleanly into lightweight text turns so prior large media
        // blobs do not accumulate beyond Gemini's 20 MB inline limit.
        val sdkHistory: List<Content> = historyMessages
            .filter { !it.isError && (it.text.isNotBlank() || it.attachments.isNotEmpty()) }
            .takeLast(12)
            .map { msg ->
                val attachNote = if (msg.attachments.isNotEmpty()) {
                    "\n[Lampiran: ${msg.attachments.joinToString(", ") { "${it.name} (${it.kind.badge}, ${it.sizeLabel})" }}]"
                } else {
                    ""
                }
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text + attachNote)
                }
            }

        val currentTurnContent = buildMultimodalContent(
            role = "user",
            promptText = effectivePrompt,
            mediaParts = mediaParts
        )

        return runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel
        ) { model, modelName ->
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            var committedTokens = 0
            chat.sendMessageStream(currentTurnContent).collect { chunk ->
                committedTokens = emitUsageSnapshot(modelName, chunk.usageMetadata, committedTokens)
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamText(buffer.toString())
                }
            }
            buffer.toString().ifBlank {
                throw IllegalStateException("AI tidak mengirimkan teks balasan.")
            }
        }
    }

    private fun buildMultimodalContent(
        role: String,
        promptText: String,
        mediaParts: List<AiMediaPart>
    ): Content = content(role = role) {
        if (promptText.isNotBlank()) {
            text(promptText)
        }
        for (part in mediaParts) {
            when (part) {
                is AiMediaPart.TextBlock -> text(part.text)
                is AiMediaPart.ImageBitmapPart -> {
                    text("[Lampiran Foto/Gambar: ${part.label}]")
                    image(part.bitmap)
                }
                is AiMediaPart.InlineBinaryPart -> {
                    text("[Lampiran Media/Dokumen (${part.mimeType}): ${part.label}]")
                    inlineData(part.bytes, part.mimeType)
                }
            }
        }
    }

    /**
     * Runs deterministic offline static checks first, then asks Gemini AI to inspect
     * semantic/runtime errors in the source files. If AI fails transiently or offline,
     * still returns local static results cleanly.
     */
    suspend fun auditSourceCode(
        projectSummary: String,
        filesContext: List<AiGeneratedFile>,
        allWorkspacePaths: Set<String> = filesContext.map { it.path }.toSet(),
        onStreamProgress: (Int) -> Unit = {}
    ): AiCodeAuditResult {
        val localIssues = runLocalStaticAudit(filesContext, allWorkspacePaths)
        if (filesContext.isEmpty()) {
            return AiCodeAuditResult(
                status = if (localIssues.any { it.severity == DiagnosticSeverity.ERROR }) "ERROR" else "WARNING",
                summary = "Tidak ada file teks sumber yang ditemukan untuk dipindai.",
                issues = localIssues,
                usedAi = false
            )
        }

        val packedContext = packSourceContext(filesContext, focusedFilePath = null, maxChars = 42_000, perFileCap = 12_000)
        val localFindingsText = if (localIssues.isEmpty()) {
            "Tidak ada error sintaks dasar dari pemindaian lokal."
        } else {
            localIssues.joinToString("\n") { "- [${it.severity}] ${it.filePath} (${it.lineHint}): ${it.message}" }
        }

        val prompt = """
            Periksa kode sumber proyek berikut SEBELUM di-build menjadi APK:
            Proyek: $projectSummary
            Total file di arsip: ${allWorkspacePaths.size} (${filesContext.size} file teks)

            Temuan pemeriksaan statis lokal awal:
            $localFindingsText

            Kode sumber:
            $packedContext

            Cari bug nyata seperti error JavaScript, tag HTML/XML rusak, JSON tidak valid, referensi aset lokal hilang, ID DOM tidak cocok, atau masalah konfigurasi Gradle/Manifest yang bisa menyebabkan APK gagal jalan/layar kosong.
        """.trimIndent()

        return try {
            val jsonString = runWithFallback(
                primary = primaryAuditModel,
                fallback = fallbackAuditModel
            ) { model, modelName ->
                val buffer = StringBuilder()
                var committedTokens = 0
                model.generateContentStream(prompt).collect { chunk ->
                    committedTokens = emitUsageSnapshot(modelName, chunk.usageMetadata, committedTokens)
                    val text = chunk.text
                    if (!text.isNullOrEmpty()) {
                        buffer.append(text)
                        onStreamProgress(buffer.length)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return buildOfflineFallbackAudit(localIssues, "AI mengembalikan respons kosong.")
            }

            val root = JSONObject(jsonString)
            val summary = root.optString("summary", "Pemindaian kode selesai.").trim()
            val issuesArr = root.optJSONArray("issues")
            val aiIssues = mutableListOf<CodeDiagnosticItem>()
            if (issuesArr != null) {
                for (i in 0 until issuesArr.length()) {
                    val obj = issuesArr.optJSONObject(i) ?: continue
                    val sev = when (obj.optString("severity").uppercase()) {
                        "ERROR" -> DiagnosticSeverity.ERROR
                        "INFO" -> DiagnosticSeverity.INFO
                        else -> DiagnosticSeverity.WARNING
                    }
                    val filePath = obj.optString("filePath").trim().ifBlank { "Proyek" }
                    val lineHint = obj.optString("lineHint").trim().ifBlank { "Umum" }
                    val message = obj.optString("message").trim()
                    val fix = obj.optString("suggestedFix").trim()
                    if (message.isNotEmpty()) {
                        aiIssues.add(
                            CodeDiagnosticItem(
                                severity = sev,
                                filePath = filePath,
                                lineHint = lineHint,
                                message = message,
                                suggestedFix = fix
                            )
                        )
                    }
                }
            }

            val merged = mergeDiagnostics(localIssues, aiIssues)
            val computedStatus = when {
                merged.any { it.severity == DiagnosticSeverity.ERROR } -> "ERROR"
                merged.any { it.severity == DiagnosticSeverity.WARNING } -> "WARNING"
                else -> "CLEAN"
            }

            AiCodeAuditResult(
                status = computedStatus,
                summary = summary.ifBlank {
                    if (merged.isEmpty()) "Tidak ditemukan error. Kode siap di-build menjadi APK."
                    else "Ditemukan ${merged.size} catatan kode sebelum build."
                },
                issues = merged,
                usedAi = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI code audit fell back to offline static checks", e)
            buildOfflineFallbackAudit(localIssues, e.localizedMessage)
        }
    }

    fun runLocalStaticAudit(
        files: List<AiGeneratedFile>,
        allWorkspacePaths: Set<String> = files.map { it.path }.toSet()
    ): List<CodeDiagnosticItem> {
        val issues = mutableListOf<CodeDiagnosticItem>()
        val normalizedPaths = allWorkspacePaths.map { it.trimStart('/').lowercase() }.toSet()

        val hasHtmlEntry = normalizedPaths.any { it.endsWith("index.html") || it.endsWith("index.htm") || it.endsWith(".html") }
        val hasGradle = normalizedPaths.any { it.endsWith("build.gradle") || it.endsWith("build.gradle.kts") }
        if (!hasHtmlEntry && !hasGradle && files.isNotEmpty()) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.WARNING,
                    filePath = "Struktur Proyek",
                    lineHint = "Root",
                    message = "Tidak ditemukan index.html atau file HTML utama di arsip.",
                    suggestedFix = "Tambahkan index.html agar WebView APK memiliki halaman awal yang dapat dirender."
                )
            )
        }

        for (file in files) {
            val lower = file.path.lowercase()
            when {
                lower.endsWith(".json") -> checkJsonFile(file, issues)
                lower.endsWith(".xml") -> checkXmlFile(file, issues)
                lower.endsWith(".html") || lower.endsWith(".htm") -> {
                    checkHtmlFile(file, normalizedPaths, issues)
                }
                lower.endsWith(".js") || lower.endsWith(".mjs") || lower.endsWith(".css") ||
                    lower.endsWith(".kt") || lower.endsWith(".kts") || lower.endsWith(".java") -> {
                    checkBracketBalance(file.path, file.content, lineOffset = 1, issues = issues)
                }
            }
        }
        return issues
    }

    private fun checkJsonFile(file: AiGeneratedFile, issues: MutableList<CodeDiagnosticItem>) {
        val trimmed = file.content.trim()
        if (trimmed.isEmpty()) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = file.path,
                    lineHint = "Baris 1",
                    message = "File JSON kosong.",
                    suggestedFix = "Isi objek JSON yang valid atau hapus file jika tidak digunakan."
                )
            )
            return
        }
        try {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
        } catch (e: JSONException) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = file.path,
                    lineHint = "Sintaks JSON",
                    message = "Format JSON tidak valid: ${e.message ?: "kesalahan parsing"}",
                    suggestedFix = "Periksa koma berlebih, tanda kutip ganda, atau kurung kurawal yang belum ditutup."
                )
            )
        }
    }

    private fun checkXmlFile(file: AiGeneratedFile, issues: MutableList<CodeDiagnosticItem>) {
        if (file.content.isBlank()) return
        try {
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(file.content))
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                // parse through entire XML document
            }
        } catch (e: XmlPullParserException) {
            val line = if (e.lineNumber > 0) "Baris ${e.lineNumber}" else "XML"
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = file.path,
                    lineHint = line,
                    message = "XML tidak valid: ${e.message?.lineSequence()?.firstOrNull() ?: "tag tidak cocok"}",
                    suggestedFix = "Pastikan setiap tag pembuka XML memiliki tag penutup yang sesuai dan atribut dikutip dengan benar."
                )
            )
        } catch (_: Exception) {
            // Ignore unexpected parser quirks on exotic XML flavors
        }
    }

    private fun checkHtmlFile(
        file: AiGeneratedFile,
        normalizedWorkspacePaths: Set<String>,
        issues: MutableList<CodeDiagnosticItem>
    ) {
        val content = file.content
        val lower = content.lowercase()

        val openScripts = Regex("<script\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(content).count()
        val closeScripts = Regex("</script>", RegexOption.IGNORE_CASE).findAll(content).count()
        if (openScripts != closeScripts) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = file.path,
                    lineHint = "Tag <script>",
                    message = "Jumlah tag pembuka <script> ($openScripts) tidak sama dengan penutup </script> ($closeScripts).",
                    suggestedFix = "Tutup semua tag <script> dengan </script> agar JavaScript dapat dieksekusi di WebView."
                )
            )
        }

        val openStyles = Regex("<style\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(content).count()
        val closeStyles = Regex("</style>", RegexOption.IGNORE_CASE).findAll(content).count()
        if (openStyles != closeStyles) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = file.path,
                    lineHint = "Tag <style>",
                    message = "Tag <style> ($openStyles) dan </style> ($closeStyles) tidak seimbang.",
                    suggestedFix = "Lengkapi pasangan penutup </style>."
                )
            )
        }

        // Inspect inline <script> blocks for unmatched braces/parens
        val scriptBlockRegex = Regex("<script\\b[^>]*>(.*?)</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        for (match in scriptBlockRegex.findAll(content)) {
            val attrs = match.value.substringBefore('>')
            if (attrs.contains("src=", ignoreCase = true)) continue
            val inlineCode = match.groupValues.getOrNull(1).orEmpty()
            val startLine = content.substring(0, match.range.first).count { it == '\n' } + 1
            checkBracketBalance("${file.path} (inline JS)", inlineCode, lineOffset = startLine, issues = issues)
        }

        // Check local relative script src and stylesheet href
        val parentDir = file.path.substringBeforeLast('/', "")
        val refRegex = Regex("""<(?:script|link)\b[^>]*(?:src|href)=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        for (m in refRegex.findAll(content)) {
            val rawRef = m.groupValues.getOrNull(1)?.trim().orEmpty()
            if (rawRef.isEmpty() ||
                rawRef.startsWith("http://", true) ||
                rawRef.startsWith("https://", true) ||
                rawRef.startsWith("//") ||
                rawRef.startsWith("data:", true) ||
                rawRef.startsWith("#") ||
                rawRef.startsWith("javascript:", true)
            ) {
                continue
            }
            val cleaned = rawRef.substringBefore('?').substringBefore('#').removePrefix("./").trimStart('/')
            val resolved = if (parentDir.isNotEmpty() && !rawRef.startsWith("/")) {
                "$parentDir/$cleaned".lowercase()
            } else {
                cleaned.lowercase()
            }
            if (resolved !in normalizedWorkspacePaths && cleaned.lowercase() !in normalizedWorkspacePaths) {
                val lineNum = content.substring(0, m.range.first).count { it == '\n' } + 1
                issues.add(
                    CodeDiagnosticItem(
                        severity = DiagnosticSeverity.WARNING,
                        filePath = file.path,
                        lineHint = "Baris $lineNum",
                        message = "Referensi file lokal '$rawRef' tidak ditemukan di dalam arsip.",
                        suggestedFix = "Perbaiki path '$rawRef' atau tambahkan file yang hilang ke proyek."
                    )
                )
            }
        }

        if ("<html" !in lower && "<body" !in lower && "<div" !in lower && content.length > 20) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.INFO,
                    filePath = file.path,
                    lineHint = "Struktur HTML",
                    message = "Dokumen HTML tidak memiliki kerangka standar <html>/<body>.",
                    suggestedFix = "Bungkus konten dengan <!DOCTYPE html><html><head>...</head><body>...</body></html>."
                )
            )
        }
    }

    private fun checkBracketBalance(
        filePath: String,
        code: String,
        lineOffset: Int,
        issues: MutableList<CodeDiagnosticItem>
    ) {
        var curly = 0
        var paren = 0
        var line = lineOffset
        var inSingle = false
        var inDouble = false
        var inTemplate = false
        var inLineComment = false
        var inBlockComment = false
        var escaped = false

        var i = 0
        while (i < code.length) {
            val c = code[i]
            val next = if (i + 1 < code.length) code[i + 1] else '\u0000'

            if (c == '\n') {
                line++
                inLineComment = false
                escaped = false
                i++
                continue
            }
            if (inLineComment) {
                i++
                continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                } else {
                    i++
                }
                continue
            }
            if (inSingle || inDouble || inTemplate) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if ((inSingle && c == '\'') || (inDouble && c == '"') || (inTemplate && c == '`')) {
                    inSingle = false
                    inDouble = false
                    inTemplate = false
                }
                i++
                continue
            }

            if (c == '/' && next == '/') {
                inLineComment = true
                i += 2
                continue
            }
            if (c == '/' && next == '*') {
                inBlockComment = true
                i += 2
                continue
            }

            when (c) {
                '\'' -> inSingle = true
                '"' -> inDouble = true
                '`' -> inTemplate = true
                '{' -> curly++
                '}' -> {
                    curly--
                    if (curly < 0) {
                        issues.add(
                            CodeDiagnosticItem(
                                severity = DiagnosticSeverity.ERROR,
                                filePath = filePath,
                                lineHint = "Baris $line",
                                message = "Ditemukan kurung kurawal tutup '}' berlebih.",
                                suggestedFix = "Hapus '}' berlebih atau periksa blok fungsi yang belum dibuka."
                            )
                        )
                        return
                    }
                }
                '(' -> paren++
                ')' -> {
                    paren--
                    if (paren < 0) {
                        issues.add(
                            CodeDiagnosticItem(
                                severity = DiagnosticSeverity.ERROR,
                                filePath = filePath,
                                lineHint = "Baris $line",
                                message = "Ditemukan tanda kurung tutup ')' berlebih.",
                                suggestedFix = "Periksa tanda kurung pemanggilan fungsi atau kondisi if pada baris $line."
                            )
                        )
                        return
                    }
                }
            }
            i++
        }

        if (curly > 0) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = filePath,
                    lineHint = "Akhir file",
                    message = "Ada $curly blok kurung kurawal '{' yang belum ditutup.",
                    suggestedFix = "Tambahkan '}' yang hilang untuk menutup fungsi atau aturan CSS."
                )
            )
        } else if (paren > 0) {
            issues.add(
                CodeDiagnosticItem(
                    severity = DiagnosticSeverity.ERROR,
                    filePath = filePath,
                    lineHint = "Akhir file",
                    message = "Ada $paren tanda kurung '(' yang belum ditutup.",
                    suggestedFix = "Lengkapi pasangan ')' pada ekspresi atau parameter fungsi."
                )
            )
        }
    }

    private fun mergeDiagnostics(
        localIssues: List<CodeDiagnosticItem>,
        aiIssues: List<CodeDiagnosticItem>
    ): List<CodeDiagnosticItem> {
        val combined = LinkedHashMap<String, CodeDiagnosticItem>()
        for (item in localIssues + aiIssues) {
            val key = "${item.filePath.lowercase()}|${item.message.take(36).lowercase()}"
            combined.putIfAbsent(key, item)
        }
        return combined.values.sortedBy {
            when (it.severity) {
                DiagnosticSeverity.ERROR -> 0
                DiagnosticSeverity.WARNING -> 1
                DiagnosticSeverity.INFO -> 2
            }
        }
    }

    private fun buildOfflineFallbackAudit(
        localIssues: List<CodeDiagnosticItem>,
        reason: String?
    ): AiCodeAuditResult {
        val status = when {
            localIssues.any { it.severity == DiagnosticSeverity.ERROR } -> "ERROR"
            localIssues.isNotEmpty() -> "WARNING"
            else -> "CLEAN"
        }
        val summary = if (localIssues.isEmpty()) {
            "Pemeriksaan statis lokal lolos tanpa error" + (if (!reason.isNullOrBlank()) " (AI offline)." else ".")
        } else {
            "Terdeteksi ${localIssues.size} masalah dari pemeriksaan statis lokal."
        }
        return AiCodeAuditResult(
            status = status,
            summary = summary,
            issues = localIssues,
            usedAi = false
        )
    }

    private fun packSourceContext(
        filesContext: List<AiGeneratedFile>,
        focusedFilePath: String?,
        maxChars: Int,
        perFileCap: Int
    ): String {
        val ordered = filesContext.sortedWith(
            compareByDescending<AiGeneratedFile> { it.path == focusedFilePath }
                .thenByDescending {
                    it.path.endsWith("index.html", true) ||
                        it.path.endsWith("MainActivity.kt", true) ||
                        it.path.endsWith("build.gradle.kts", true)
                }
                .thenBy { it.path.length }
        )

        val contextBuilder = StringBuilder()
        var budget = maxChars
        for (f in ordered) {
            val snippet = if (f.content.length > perFileCap) {
                f.content.take(perFileCap) + "\n/* ...truncated... */"
            } else {
                f.content
            }
            val block = "\n--- FILE: ${f.path} ---\n$snippet\n"
            if (budget - block.length < 0 && contextBuilder.isNotEmpty()) break
            contextBuilder.append(block)
            budget -= block.length
        }
        return contextBuilder.toString()
    }

    private suspend fun streamAndParseStructured(
        promptContent: Content,
        onStreamProgress: (Int) -> Unit
    ): AiProjectPatchResult {
        val jsonString = runWithFallback(
            primary = primaryStructuredModel,
            fallback = fallbackStructuredModel
        ) { model, modelName ->
            val buffer = StringBuilder()
            var committedTokens = 0
            model.generateContentStream(promptContent).collect { chunk ->
                committedTokens = emitUsageSnapshot(modelName, chunk.usageMetadata, committedTokens)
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
