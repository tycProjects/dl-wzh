package com.example.ui

import android.app.Application
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiClient
import com.example.ai.AiContext
import com.example.ai.AiContextBuilder
import com.example.ai.AiException
import com.example.ai.AiImage
import com.example.ai.AiMessage
import com.example.ai.AiPatch
import com.example.ai.AiPatchApplier
import com.example.ai.AiPatchParser
import com.example.ai.AiPrompts
import com.example.ai.AiProvider
import com.example.ai.AiSettings
import com.example.ai.AiSettingsStore
import com.example.ai.ApplyReport
import com.example.ai.ReferenceFetcher
import com.example.ai.VirtualProject
import com.example.data.BuildRecordEntity
import com.example.data.ForgeDatabase
import com.example.data.ForgePreferences
import com.example.engine.ApkPackager
import com.example.engine.AppBuildSpec
import com.example.engine.BuildArtifactType
import com.example.engine.ForgeBuildEngine
import com.example.engine.KeystoreManager
import com.example.engine.ZipAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

data class ChatLine(val fromUser: Boolean, val text: String)

data class ProjectSummary(
    val sourceLabel: String,
    val fileCount: Int,
    val totalBytes: Long,
    val kindLabel: String,
    val previewPaths: List<String>,
    val canBuildApk: Boolean
)

data class AiStudioUiState(
    // Pengaturan AI
    val provider: AiProvider = AiProvider.GEMINI,
    val model: String = AiProvider.GEMINI.defaultModel,
    val baseUrl: String = AiProvider.GEMINI.defaultBaseUrl,
    val apiKeyDraft: String = "",
    val hasSavedKey: Boolean = false,
    val settingsMessage: String? = null,
    // Proyek & referensi
    val project: ProjectSummary? = null,
    val chat: List<ChatLine> = emptyList(),
    val referenceUrl: String = "",
    val referenceImageName: String? = null,
    // Identitas APK
    val autoBuildApk: Boolean = true,
    val appName: String = DEFAULT_APP_NAME,
    val packageName: String = DEFAULT_PACKAGE,
    val versionName: String = "1.0.0",
    val accentColorArgb: Int = 0xFF00B884.toInt(),
    // Proses
    val isWorking: Boolean = false,
    val workingLabel: String = "",
    val logs: List<String> = emptyList(),
    val errorMessage: String? = null,
    val lastBuiltRecord: BuildRecordEntity? = null
) {
    companion object {
        const val DEFAULT_APP_NAME = "AI App"
        const val DEFAULT_PACKAGE = "com.forge.aiapp"
    }
}

class AiStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = ForgeDatabase.getInstance(appContext).buildRecordDao()
    private val prefs = ForgePreferences(appContext)
    private val store = AiSettingsStore(appContext)
    private val client = AiClient()
    private val engine = ForgeBuildEngine(appContext, KeystoreManager(appContext))

    private val project = VirtualProject()
    private var projectLabel = ""
    private val history = mutableListOf<AiMessage>()
    private var referenceImage: AiImage? = null
    private var saved = AiSettings()
    private var job: Job? = null

    private val _state = MutableStateFlow(AiStudioUiState())
    val state: StateFlow<AiStudioUiState> = _state.asStateFlow()

    private val _snackbar = MutableStateFlow<String?>(null)
    val snackbar: StateFlow<String?> = _snackbar.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            saved = store.load()
            _state.update {
                it.copy(
                    provider = saved.provider,
                    model = saved.model,
                    baseUrl = saved.baseUrl,
                    hasSavedKey = saved.apiKey.isNotBlank()
                )
            }
        }
    }

    fun clearSnackbar() { _snackbar.value = null }

    // ------------------------------------------------------------ Pengaturan
    fun updateSettings(
        provider: AiProvider? = null,
        model: String? = null,
        baseUrl: String? = null,
        apiKey: String? = null
    ) {
        _state.update { s ->
            if (provider != null && provider != s.provider) {
                s.copy(
                    provider = provider,
                    model = if (saved.provider == provider) saved.model else provider.defaultModel,
                    baseUrl = if (saved.provider == provider) saved.baseUrl else provider.defaultBaseUrl,
                    apiKeyDraft = "",
                    hasSavedKey = saved.provider == provider && saved.apiKey.isNotBlank(),
                    settingsMessage = null
                )
            } else {
                s.copy(
                    model = model ?: s.model,
                    baseUrl = baseUrl ?: s.baseUrl,
                    apiKeyDraft = apiKey ?: s.apiKeyDraft,
                    settingsMessage = null
                )
            }
        }
    }

    private fun effectiveSettings(s: AiStudioUiState): AiSettings {
        val key = s.apiKeyDraft.trim().ifBlank { if (saved.provider == s.provider) saved.apiKey else "" }
        return AiSettings(s.provider, s.model.trim(), s.baseUrl.trim(), key)
    }

    fun saveSettings() {
        val settings = effectiveSettings(_state.value)
        if (settings.apiKey.isBlank()) {
            _state.update { it.copy(settingsMessage = "API key masih kosong.") }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                store.save(settings)
                saved = settings
                _state.update {
                    it.copy(apiKeyDraft = "", hasSavedKey = true, settingsMessage = "Tersimpan terenkripsi di perangkat.")
                }
            } catch (e: AiException) {
                _state.update { it.copy(settingsMessage = e.message) }
            }
        }
    }

    fun testConnection() {
        val settings = effectiveSettings(_state.value)
        if (!settings.isReady) {
            _state.update { it.copy(settingsMessage = "Lengkapi API key, model, dan Base URL dulu.") }
            return
        }
        _state.update { it.copy(settingsMessage = "Menguji koneksi...") }
        viewModelScope.launch {
            val msg = try {
                client.complete(
                    settings,
                    "Balas hanya dengan satu kata: OK",
                    listOf(AiMessage(AiMessage.Role.USER, "ping")),
                    maxTokens = 32
                )
                "Koneksi berhasil ✓ (${settings.provider.label}, ${settings.model})"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "Koneksi gagal."
            }
            _state.update { it.copy(settingsMessage = msg) }
        }
    }

    // --------------------------------------------------------------- Proyek
    fun updateReferenceUrl(url: String) = _state.update { it.copy(referenceUrl = url) }

    fun updateAutoBuild(enabled: Boolean) = _state.update { it.copy(autoBuildApk = enabled) }

    fun updateIdentity(appName: String? = null, packageName: String? = null) {
        _state.update { it.copy(appName = appName ?: it.appName, packageName = packageName ?: it.packageName) }
    }

    fun newProject() {
        if (_state.value.isWorking) return
        project.clear()
        history.clear()
        referenceImage = null
        projectLabel = ""
        _state.update {
            it.copy(
                project = null,
                chat = emptyList(),
                logs = emptyList(),
                errorMessage = null,
                lastBuiltRecord = null,
                referenceUrl = "",
                referenceImageName = null,
                appName = AiStudioUiState.DEFAULT_APP_NAME,
                packageName = AiStudioUiState.DEFAULT_PACKAGE,
                versionName = "1.0.0"
            )
        }
    }

    fun loadZip(uri: Uri) {
        launchWork("Membaca ZIP...") {
            val (analyzed, entries) = withContext(Dispatchers.IO) {
                ZipAnalyzer.analyze(appContext, uri) to ZipAnalyzer.readAllZipEntries(appContext, uri)
            }
            val files = VirtualProject.stripCommonRoot(entries.map { it.name to it.data })
            project.clear()
            files.forEach { (path, data) ->
                VirtualProject.normalizePath(path)?.let { project.write(it, data) }
            }
            history.clear()
            projectLabel = analyzed.sourceName

            val suggestedName = analyzed.detectedAppName
                ?: analyzed.sourceName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').take(24)
                    .ifBlank { "Zip App" }
            val suggestedPkg = analyzed.detectedPackageName
                ?: engine.sanitizePackageName("com.forge.${suggestedName.replace(" ", "")}")

            _state.update {
                it.copy(
                    project = summary(),
                    appName = suggestedName,
                    packageName = engine.sanitizePackageName(suggestedPkg),
                    versionName = analyzed.detectedVersionName ?: "1.0.0",
                    lastBuiltRecord = null,
                    logs = listOf(
                        "ZIP dimuat: ${analyzed.sourceName} (${project.fileCount} file, tipe: ${project.kindLabel()})"
                    ) + if (project.apkMode() == VirtualProject.ApkMode.RAW_APK)
                        listOf("Catatan: APK mentah berisi file biner; AI hanya bisa mengedit file teks di dalamnya.")
                    else emptyList(),
                    chat = listOf(
                        ChatLine(
                            false,
                            "ZIP \"${analyzed.sourceName}\" sudah saya baca (${project.fileCount} file). " +
                                "Tulis apa yang mau diperbaiki/diubah, atau ketik: \"periksa dan perbaiki file yang kurang atau rusak\"."
                        )
                    )
                )
            }
        }
    }

    fun attachImage(uri: Uri?) {
        if (uri == null) {
            referenceImage = null
            _state.update { it.copy(referenceImageName = null) }
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { encodeImage(uri) } }
            result.onSuccess { (img, name) ->
                referenceImage = img
                _state.update { it.copy(referenceImageName = name, errorMessage = null) }
            }.onFailure { e ->
                _state.update { it.copy(errorMessage = "Gambar referensi gagal dibaca: ${e.message}") }
            }
        }
    }

    // -------------------------------------------------------------- AI turn
    fun sendPrompt(prompt: String) {
        val text = prompt.trim()
        if (text.isEmpty()) return
        val st = _state.value
        val settings = effectiveSettings(st)
        if (!settings.isReady) {
            _state.update { it.copy(errorMessage = "Isi API key dan model di bagian Pengaturan AI terlebih dulu.") }
            return
        }

        launchWork("AI sedang bekerja...") {
            val isCreate = project.isEmpty
            _state.update {
                it.copy(chat = it.chat + ChatLine(true, text), logs = emptyList(), lastBuiltRecord = null)
            }

            var refSummary: String? = null
            if (st.referenceUrl.isNotBlank()) {
                log("Mengambil referensi dari ${st.referenceUrl.trim()} ...")
                refSummary = try {
                    ReferenceFetcher.fetchSummary(st.referenceUrl)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log("⚠ Referensi URL dilewati: ${e.message}")
                    null
                }
            }

            val ctx: AiContext? = if (isCreate) null else withContext(Dispatchers.IO) {
                AiContextBuilder.build(project, text)
            }
            val images = referenceImage?.let { listOf(it) } ?: emptyList()
            val userMsg = AiMessage(
                AiMessage.Role.USER,
                buildUserText(isCreate, text, refSummary, ctx, images.isNotEmpty()),
                images
            )
            val messages = history.takeLast(8) + userMsg
            // Referensi sekali pakai: jangan kirim ulang (hemat biaya) pada giliran berikutnya.
            referenceImage = null
            _state.update { it.copy(referenceImageName = null, referenceUrl = "") }

            log("Mengirim ke ${settings.provider.label} (${settings.model}), ${if (isCreate) "membuat aplikasi baru" else "${project.fileCount} file dalam proyek"} ...")
            var reply = client.complete(settings, AiPrompts.system(isCreate), messages)
            var patch = AiPatchParser.parse(reply.text)
            log("Jawaban diterima (${reply.text.length} karakter).")

            var report = applyAndLog(patch, ctx)

            if (isCreate && project.apkMode() == VirtualProject.ApkMode.NONE) {
                log("Hasil belum memuat halaman HTML yang valid; meminta AI mengulang (1x)...")
                project.clear()
                val retryMessages = messages + listOf(
                    AiMessage(AiMessage.Role.ASSISTANT, "(jawaban sebelumnya tidak valid atau terpotong)"),
                    AiMessage(
                        AiMessage.Role.USER,
                        "Jawaban sebelumnya tidak mengikuti protokol atau terpotong. Ulangi dari awal: " +
                            "keluarkan SEMUA file (minimal index.html) sesuai protokol, dibuat lebih ringkas agar muat dalam satu jawaban."
                    )
                )
                reply = client.complete(settings, AiPrompts.system(true), retryMessages)
                patch = AiPatchParser.parse(reply.text)
                report = applyAndLog(patch, null)
                if (project.apkMode() == VirtualProject.ApkMode.NONE) {
                    throw AiException("AI belum menghasilkan aplikasi web yang valid. Coba deskripsi yang lebih ringkas atau model yang lebih besar.")
                }
            }

            if (isCreate) {
                patch.meta?.let { m ->
                    _state.update { s ->
                        s.copy(
                            appName = if (s.appName == AiStudioUiState.DEFAULT_APP_NAME) m.appName ?: s.appName else s.appName,
                            packageName = if (s.packageName == AiStudioUiState.DEFAULT_PACKAGE)
                                m.packageName?.let { engine.sanitizePackageName(it) } ?: s.packageName else s.packageName,
                            versionName = m.versionName ?: s.versionName,
                            accentColorArgb = m.accentColorArgb ?: s.accentColorArgb
                        )
                    }
                }
                projectLabel = "AI: ${_state.value.appName}"
            }

            val answer = patch.plainReply ?: patch.summary
            history += AiMessage(AiMessage.Role.USER, text)
            history += AiMessage(AiMessage.Role.ASSISTANT, answer.ifBlank { "(selesai)" }.take(1500))

            val notes = buildString {
                if (report.skipped.isNotEmpty()) append("\n⚠ ${report.skipped.size} perubahan dilewati (lihat konsol).")
                if (patch.incomplete || reply.truncated) {
                    append("\n⚠ Jawaban AI terpotong karena batas panjang; sebagian perubahan mungkin belum masuk. Minta lanjutan atau pecah permintaan.")
                }
            }
            _state.update {
                it.copy(
                    project = summary(),
                    chat = it.chat + ChatLine(false, answer.ifBlank { "Selesai." } + notes)
                )
            }

            if (st.autoBuildApk && report.applied.isNotEmpty() && project.apkMode() != VirtualProject.ApkMode.NONE) {
                buildApkInternal()
            }
        }
    }

    // ------------------------------------------------------------- Output
    fun buildApk() {
        launchWork("Membangun & menandatangani APK...") { buildApkInternal() }
    }

    fun exportZip() {
        if (project.isEmpty) return
        launchWork("Mengemas ZIP...") {
            val st = _state.value
            val record = withContext(Dispatchers.IO) {
                val out = uniqueBuildFile("${slug(st.appName)}_ai", "zip")
                val res = ApkPackager.packagePlainZip(
                    project.files.map { ApkPackager.ZipEntryInput(it.key, it.value) },
                    out
                )
                val rec = BuildRecordEntity(
                    appName = st.appName,
                    packageName = engine.sanitizePackageName(st.packageName),
                    versionName = st.versionName,
                    versionCode = 1,
                    buildType = BuildArtifactType.AI_TO_ZIP.badge,
                    sourceLabel = projectLabel.ifBlank { "AI Studio" },
                    filePath = res.outputFile.absolutePath,
                    fileName = res.outputFile.name,
                    sizeBytes = res.sizeBytes,
                    entryCount = res.entryCount,
                    sha256Hex = res.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                rec.copy(id = dao.insert(rec))
            }
            log("ZIP disimpan: ${record.fileName}")
            _state.update { it.copy(lastBuiltRecord = record) }
            _snackbar.value = "ZIP hasil edit siap: ${record.fileName}"
        }
    }

    fun cancel() {
        job?.cancel()
    }

    // ------------------------------------------------------------ internal
    private suspend fun buildApkInternal() {
        val st = _state.value
        if (project.apkMode() == VirtualProject.ApkMode.NONE) {
            throw AiException("Proyek ini tidak punya halaman HTML yang bisa dibungkus menjadi APK. Gunakan \"Simpan sebagai ZIP\".")
        }
        _state.update { it.copy(workingLabel = "Membangun & menandatangani APK...") }
        val isDark = prefs.isDarkTheme.first()
        val record = withContext(Dispatchers.IO) {
            val tmpDir = File(appContext.cacheDir, "ai_project").apply { mkdirs() }
            val tmpZip = File(tmpDir, "project_${System.currentTimeMillis()}.zip")
            try {
                ApkPackager.packagePlainZip(
                    project.files.map { ApkPackager.ZipEntryInput(it.key, it.value) },
                    tmpZip
                )
                val analyzed = ZipAnalyzer.analyze(appContext, Uri.fromFile(tmpZip))
                val spec = AppBuildSpec(
                    appName = st.appName.trim().ifBlank { "AI App" },
                    packageName = engine.sanitizePackageName(st.packageName),
                    versionName = st.versionName.trim().ifBlank { "1.0.0" },
                    // Naik otomatis supaya build ulang bisa menimpa (update) versi yang sudah terpasang.
                    versionCode = (System.currentTimeMillis() / 60_000L).toInt().coerceAtLeast(1),
                    targetUrl = "",
                    iconUri = null,
                    accentColorArgb = st.accentColorArgb,
                    javaScriptEnabled = true,
                    domStorageEnabled = true,
                    zoomEnabled = false,
                    usesCleartextTraffic = true,
                    darkTheme = isDark
                )
                val res = engine.buildRawZipToApk(analyzed, spec) { msg -> log(msg) }
                val rec = BuildRecordEntity(
                    appName = spec.appName,
                    packageName = spec.packageName,
                    versionName = spec.versionName,
                    versionCode = spec.versionCode,
                    buildType = BuildArtifactType.AI_TO_APK.badge,
                    sourceLabel = projectLabel.ifBlank { "AI Studio" },
                    filePath = res.outputFile.absolutePath,
                    fileName = res.outputFile.name,
                    sizeBytes = res.sizeBytes,
                    entryCount = res.entryCount,
                    sha256Hex = res.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                rec.copy(id = dao.insert(rec))
            } finally {
                tmpZip.delete()
            }
        }
        log("SUKSES: ${record.fileName} — tekan \"Pasang\" untuk menginstal.")
        _state.update { it.copy(lastBuiltRecord = record) }
        _snackbar.value = "APK siap dipasang: ${record.fileName}"
    }

    private fun applyAndLog(patch: AiPatch, ctx: AiContext?): ApplyReport {
        val report = AiPatchApplier.apply(project, patch, ctx?.truncatedPaths ?: emptySet())
        report.applied.forEach { log("✓ $it") }
        report.skipped.forEach { log("⚠ $it") }
        if (patch.incomplete) log("⚠ Blok file terakhir terpotong dan diabaikan.")
        return report
    }

    private fun buildUserText(
        isCreate: Boolean,
        prompt: String,
        refSummary: String?,
        ctx: AiContext?,
        hasImage: Boolean
    ): String = buildString {
        if (isCreate) {
            appendLine("Buat aplikasi berikut:")
            appendLine(prompt)
        } else {
            appendLine(ctx?.text.orEmpty())
            appendLine()
            appendLine("PERMINTAAN PENGGUNA:")
            appendLine(prompt)
        }
        if (refSummary != null) {
            appendLine()
            appendLine("REFERENSI (ringkasan halaman web):")
            appendLine(refSummary)
        }
        if (hasImage) {
            appendLine()
            appendLine("Gambar terlampir adalah referensi tampilan/desain. Tiru gaya dan tata letaknya.")
        }
    }

    private fun summary(): ProjectSummary? {
        if (project.isEmpty) return null
        return ProjectSummary(
            sourceLabel = projectLabel.ifBlank { "Proyek AI" },
            fileCount = project.fileCount,
            totalBytes = project.totalBytes,
            kindLabel = project.kindLabel(),
            previewPaths = project.paths.take(14),
            canBuildApk = project.apkMode() != VirtualProject.ApkMode.NONE
        )
    }

    private fun launchWork(label: String, block: suspend () -> Unit) {
        if (_state.value.isWorking) return
        _state.update { it.copy(isWorking = true, workingLabel = label, errorMessage = null) }
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                log("Dibatalkan oleh pengguna.")
                throw e
            } catch (e: OutOfMemoryError) {
                fail("Memori perangkat tidak cukup untuk proyek sebesar ini.")
            } catch (e: Exception) {
                fail(e.message ?: e.javaClass.simpleName)
            } finally {
                _state.update { it.copy(isWorking = false, workingLabel = "") }
            }
        }
    }

    private fun fail(message: String) {
        _state.update { it.copy(errorMessage = message, logs = it.logs + "ERROR: $message") }
    }

    private fun log(message: String) {
        _state.update { it.copy(logs = it.logs + message) }
    }

    private fun encodeImage(uri: Uri): Pair<AiImage, String> {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > 1600) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: error("format gambar tidak didukung")
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        bmp.recycle()
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "gambar referensi"
        return AiImage("image/jpeg", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)) to name
    }

    private fun uniqueBuildFile(stem: String, ext: String): File {
        val dir = File(appContext.filesDir, "builds").apply { mkdirs() }
        return File(dir, "${stem}_${System.currentTimeMillis() % 100000}.$ext")
    }

    private fun slug(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "app" }.take(24)
}
