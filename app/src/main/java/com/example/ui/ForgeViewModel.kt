package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuildRecordEntity
import com.example.data.ForgeDatabase
import com.example.data.ForgePreferences
import com.example.engine.AnalyzedZip
import com.example.engine.ApkPackager
import com.example.engine.AppBuildSpec
import com.example.engine.BuildArtifactType
import com.example.engine.ForgeBuildEngine
import com.example.engine.KeystoreManager
import com.example.engine.RawZipKind
import com.example.engine.ZipAnalyzer
import com.example.engine.ZipEntryPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

enum class WebBuildMode {
    WEB_TO_APK,
    WEB_TO_GRADLE_ZIP,
    WEB_TO_OFFLINE_ZIP
}

data class ZipBuilderUiState(
    val analyzedZip: AnalyzedZip? = null,
    val isAnalyzing: Boolean = false,
    val isBuilding: Boolean = false,
    val appName: String = "My Zip App",
    val packageName: String = "com.forge.zipapp",
    val versionName: String = "1.0.0",
    val versionCode: String = "1",
    val iconUri: Uri? = null,
    val accentColorArgb: Int = 0xFF00B884.toInt(),
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val zoomEnabled: Boolean = true,
    val logs: List<String> = emptyList(),
    val lastBuiltRecord: BuildRecordEntity? = null,
    val errorMessage: String? = null
)

data class WebBuilderUiState(
    val mode: WebBuildMode = WebBuildMode.WEB_TO_APK,
    val targetUrl: String = "https://example.com",
    val appName: String = "Web App",
    val packageName: String = "com.forge.webapp",
    val versionName: String = "1.0.0",
    val versionCode: String = "1",
    val iconUri: Uri? = null,
    val accentColorArgb: Int = 0xFF00B884.toInt(),
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val zoomEnabled: Boolean = true,
    val usesCleartextTraffic: Boolean = true,
    val isBuilding: Boolean = false,
    val showWebPreview: Boolean = false,
    val logs: List<String> = emptyList(),
    val lastBuiltRecord: BuildRecordEntity? = null,
    val errorMessage: String? = null
)

data class ArtifactInspection(
    val record: BuildRecordEntity,
    val entries: List<ZipEntryPreview>
)

class ForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = ForgeDatabase.getInstance(appContext).buildRecordDao()
    private val prefs = ForgePreferences(appContext)
    private val keystoreManager = KeystoreManager(appContext)
    private val buildEngine = ForgeBuildEngine(appContext, keystoreManager)

    val buildRecords: StateFlow<List<BuildRecordEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isDarkTheme: StateFlow<Boolean> = prefs.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _zipState = MutableStateFlow(ZipBuilderUiState())
    val zipState: StateFlow<ZipBuilderUiState> = _zipState.asStateFlow()

    private val _webState = MutableStateFlow(WebBuilderUiState())
    val webState: StateFlow<WebBuilderUiState> = _webState.asStateFlow()

    private val _keystoreFingerprint = MutableStateFlow("")
    val keystoreFingerprint: StateFlow<String> = _keystoreFingerprint.asStateFlow()

    private val _inspection = MutableStateFlow<ArtifactInspection?>(null)
    val inspection: StateFlow<ArtifactInspection?> = _inspection.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val id = keystoreManager.getOrCreateIdentity()
            _keystoreFingerprint.value = id.sha256Fingerprint
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefs.setDarkTheme(!isDarkTheme.value)
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun postMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun rotateKeystore() {
        viewModelScope.launch(Dispatchers.IO) {
            val fresh = keystoreManager.rotateIdentity()
            _keystoreFingerprint.value = fresh.sha256Fingerprint
            _snackbarMessage.value = "Kunci RSA-2048 baru berhasil dibuat."
        }
    }

    // --- ZIP to APK State Updates ---
    fun onZipSelected(uri: Uri) {
        viewModelScope.launch {
            _zipState.update { it.copy(isAnalyzing = true, errorMessage = null, logs = listOf("Menganalisis isi ZIP..."), lastBuiltRecord = null) }
            try {
                val analyzed = withContext(Dispatchers.IO) {
                    ZipAnalyzer.analyze(appContext, uri)
                }
                val suggestedName = analyzed.detectedAppName
                    ?: analyzed.sourceName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').take(24).ifBlank { "Zip App" }
                val suggestedPkg = analyzed.detectedPackageName
                    ?: buildEngine.sanitizePackageName("com.forge.${suggestedName.replace(" ", "")}")
                val suggestedVer = analyzed.detectedVersionName ?: "1.0.0"

                _zipState.update {
                    it.copy(
                        analyzedZip = analyzed,
                        isAnalyzing = false,
                        appName = suggestedName,
                        packageName = suggestedPkg,
                        versionName = suggestedVer,
                        logs = listOf(
                            "Arsip: ${analyzed.sourceName} (${analyzed.totalFiles} file)",
                            "Tipe terdeteksi: ${analyzed.kind.labelId}",
                            analyzed.entryHtmlPath?.let { h -> "Entry HTML: $h" } ?: "Struktur siap diproses."
                        )
                    )
                }
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = e.message ?: "Gagal membaca file ZIP.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    fun createAndLoadSampleWebZip() {
        viewModelScope.launch {
            _zipState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            try {
                val res = withContext(Dispatchers.IO) {
                    buildEngine.createSampleStarterWebZip()
                }
                val uri = Uri.fromFile(res.outputFile)
                val analyzed = withContext(Dispatchers.IO) {
                    ZipAnalyzer.analyze(appContext, uri)
                }
                _zipState.update {
                    it.copy(
                        analyzedZip = analyzed,
                        isAnalyzing = false,
                        appName = "Starter Web App",
                        packageName = "com.forge.starterweb",
                        versionName = "1.0.0",
                        logs = listOf(
                            "Template HTML5 ZIP dibuat (${res.sizeBytes} byte).",
                            "Siap di-build menjadi APK mandiri!"
                        )
                    )
                }
            } catch (e: Exception) {
                _zipState.update { it.copy(isAnalyzing = false, errorMessage = e.message) }
            }
        }
    }

    fun updateZipFields(
        appName: String? = null,
        packageName: String? = null,
        versionName: String? = null,
        versionCode: String? = null,
        iconUri: Uri? = _zipState.value.iconUri,
        clearIcon: Boolean = false,
        accentColorArgb: Int? = null,
        jsEnabled: Boolean? = null,
        domEnabled: Boolean? = null,
        zoomEnabled: Boolean? = null
    ) {
        _zipState.update { s ->
            s.copy(
                appName = appName ?: s.appName,
                packageName = packageName ?: s.packageName,
                versionName = versionName ?: s.versionName,
                versionCode = versionCode ?: s.versionCode,
                iconUri = if (clearIcon) null else iconUri,
                accentColorArgb = accentColorArgb ?: s.accentColorArgb,
                javaScriptEnabled = jsEnabled ?: s.javaScriptEnabled,
                domStorageEnabled = domEnabled ?: s.domStorageEnabled,
                zoomEnabled = zoomEnabled ?: s.zoomEnabled
            )
        }
    }

    fun buildZipToApk(exportGradleOnly: Boolean = false) {
        val state = _zipState.value
        val analyzed = state.analyzedZip ?: return
        if (state.isBuilding) return

        viewModelScope.launch {
            _zipState.update { it.copy(isBuilding = true, errorMessage = null, logs = listOf("Menyiapkan pipeline build..."), lastBuiltRecord = null) }
            try {
                val spec = AppBuildSpec(
                    appName = state.appName.trim().ifBlank { "Zip App" },
                    packageName = state.packageName.trim(),
                    versionName = state.versionName.trim().ifBlank { "1.0.0" },
                    versionCode = state.versionCode.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    targetUrl = "",
                    iconUri = state.iconUri,
                    accentColorArgb = state.accentColorArgb,
                    javaScriptEnabled = state.javaScriptEnabled,
                    domStorageEnabled = state.domStorageEnabled,
                    zoomEnabled = state.zoomEnabled,
                    usesCleartextTraffic = true,
                    darkTheme = isDarkTheme.value
                )

                val result = withContext(Dispatchers.IO) {
                    if (exportGradleOnly && analyzed.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                        buildEngine.exportNormalizedGradleProjectZip(analyzed, spec) { log ->
                            _zipState.update { it.copy(logs = it.logs + log) }
                        }
                    } else {
                        buildEngine.buildRawZipToApk(analyzed, spec) { log ->
                            _zipState.update { it.copy(logs = it.logs + log) }
                        }
                    }
                }

                val type = if (exportGradleOnly) BuildArtifactType.ZIP_TO_GRADLE else BuildArtifactType.ZIP_TO_APK
                val record = BuildRecordEntity(
                    appName = spec.appName,
                    packageName = buildEngine.sanitizePackageName(spec.packageName),
                    versionName = spec.versionName,
                    versionCode = spec.versionCode,
                    buildType = type.badge,
                    sourceLabel = analyzed.sourceName,
                    filePath = result.outputFile.absolutePath,
                    fileName = result.outputFile.name,
                    sizeBytes = result.sizeBytes,
                    entryCount = result.entryCount,
                    sha256Hex = result.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                val id = withContext(Dispatchers.IO) { dao.insert(record) }
                val savedRecord = record.copy(id = id)

                _zipState.update {
                    it.copy(
                        isBuilding = false,
                        lastBuiltRecord = savedRecord,
                        logs = it.logs + "SUKSES: ${result.outputFile.name}"
                    )
                }
                _snackbarMessage.value = "Build selesai: ${result.outputFile.name}"
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = e.message ?: "Build gagal.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    // --- Web Builder State Updates ---
    fun updateWebFields(
        mode: WebBuildMode? = null,
        targetUrl: String? = null,
        appName: String? = null,
        packageName: String? = null,
        versionName: String? = null,
        versionCode: String? = null,
        iconUri: Uri? = _webState.value.iconUri,
        clearIcon: Boolean = false,
        accentColorArgb: Int? = null,
        jsEnabled: Boolean? = null,
        domEnabled: Boolean? = null,
        zoomEnabled: Boolean? = null,
        cleartext: Boolean? = null,
        showPreview: Boolean? = null
    ) {
        _webState.update { s ->
            s.copy(
                mode = mode ?: s.mode,
                targetUrl = targetUrl ?: s.targetUrl,
                appName = appName ?: s.appName,
                packageName = packageName ?: s.packageName,
                versionName = versionName ?: s.versionName,
                versionCode = versionCode ?: s.versionCode,
                iconUri = if (clearIcon) null else iconUri,
                accentColorArgb = accentColorArgb ?: s.accentColorArgb,
                javaScriptEnabled = jsEnabled ?: s.javaScriptEnabled,
                domStorageEnabled = domEnabled ?: s.domStorageEnabled,
                zoomEnabled = zoomEnabled ?: s.zoomEnabled,
                usesCleartextTraffic = cleartext ?: s.usesCleartextTraffic,
                showWebPreview = showPreview ?: s.showWebPreview
            )
        }
    }

    fun suggestPackageFromUrl(url: String) {
        val host = url.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .substringBefore(':')
            .removePrefix("www.")
        val parts = host.split('.').filter { it.isNotBlank() }.reversed()
        if (parts.size >= 2) {
            val pkg = buildEngine.sanitizePackageName(parts.joinToString("."))
            val suggestedName = parts.last().replaceFirstChar { it.uppercaseChar() }
            _webState.update {
                it.copy(
                    packageName = pkg,
                    appName = if (it.appName == "Web App") suggestedName else it.appName
                )
            }
        }
    }

    fun buildFromWeb() {
        val state = _webState.value
        if (state.isBuilding) return
        if (state.targetUrl.isBlank()) {
            _webState.update { it.copy(errorMessage = "Masukkan URL situs web terlebih dahulu.") }
            return
        }

        viewModelScope.launch {
            _webState.update { it.copy(isBuilding = true, errorMessage = null, logs = listOf("Memulai build dari Web URL..."), lastBuiltRecord = null) }
            try {
                val spec = AppBuildSpec(
                    appName = state.appName.trim().ifBlank { "Web App" },
                    packageName = state.packageName.trim(),
                    versionName = state.versionName.trim().ifBlank { "1.0.0" },
                    versionCode = state.versionCode.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    targetUrl = state.targetUrl.trim(),
                    iconUri = state.iconUri,
                    accentColorArgb = state.accentColorArgb,
                    javaScriptEnabled = state.javaScriptEnabled,
                    domStorageEnabled = state.domStorageEnabled,
                    zoomEnabled = state.zoomEnabled,
                    usesCleartextTraffic = state.usesCleartextTraffic,
                    darkTheme = isDarkTheme.value
                )

                val result: ApkPackager.BuildResult
                val artifactType: BuildArtifactType

                withContext(Dispatchers.IO) {
                    val logger: (String) -> Unit = { msg ->
                        _webState.update { it.copy(logs = it.logs + msg) }
                    }
                    when (state.mode) {
                        WebBuildMode.WEB_TO_APK -> {
                            artifactType = BuildArtifactType.WEB_TO_APK
                            result = buildEngine.buildWebToApk(spec, logger)
                        }
                        WebBuildMode.WEB_TO_GRADLE_ZIP -> {
                            artifactType = BuildArtifactType.WEB_TO_GRADLE_ZIP
                            result = buildEngine.buildWebToGradleZip(spec, logger)
                        }
                        WebBuildMode.WEB_TO_OFFLINE_ZIP -> {
                            artifactType = BuildArtifactType.WEB_TO_OFFLINE_ZIP
                            result = buildEngine.buildWebToOfflineZip(spec, logger)
                        }
                    }
                }

                val record = BuildRecordEntity(
                    appName = spec.appName,
                    packageName = buildEngine.sanitizePackageName(spec.packageName),
                    versionName = spec.versionName,
                    versionCode = spec.versionCode,
                    buildType = artifactType.badge,
                    sourceLabel = buildEngine.normalizeUrl(spec.targetUrl),
                    filePath = result.outputFile.absolutePath,
                    fileName = result.outputFile.name,
                    sizeBytes = result.sizeBytes,
                    entryCount = result.entryCount,
                    sha256Hex = result.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                val id = withContext(Dispatchers.IO) { dao.insert(record) }
                val savedRecord = record.copy(id = id)

                _webState.update {
                    it.copy(
                        isBuilding = false,
                        lastBuiltRecord = savedRecord,
                        logs = it.logs + "SUKSES: ${result.outputFile.name}"
                    )
                }
                _snackbarMessage.value = "Output siap: ${result.outputFile.name}"
            } catch (e: Exception) {
                _webState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = e.message ?: "Proses gagal.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    // --- Vault & Export ---
    fun exportRecordToUri(record: BuildRecordEntity, destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val srcFile = File(record.filePath)
                if (!srcFile.exists()) error("File tidak ditemukan di penyimpanan lokal.")
                appContext.contentResolver.openOutputStream(destUri)?.use { out ->
                    srcFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: error("Gagal membuka lokasi tujuan.")
            }.onSuccess {
                _snackbarMessage.value = "Disimpan: ${record.fileName}"
            }.onFailure { err ->
                _snackbarMessage.value = "Gagal menyimpan: ${err.message}"
            }
        }
    }

    fun inspectArtifact(record: BuildRecordEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val entries = runCatching {
                val file = File(record.filePath)
                if (!file.exists()) return@runCatching emptyList<ZipEntryPreview>()
                ZipFile(file).use { zf ->
                    zf.entries().asSequence()
                        .take(120)
                        .map { ZipEntryPreview(it.name, it.size.coerceAtLeast(0L)) }
                        .toList()
                }
            }.getOrDefault(emptyList())
            _inspection.value = ArtifactInspection(record, entries)
        }
    }

    fun dismissInspection() {
        _inspection.value = null
    }

    fun deleteRecord(record: BuildRecordEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(record.filePath).delete() }
            dao.delete(record)
            _snackbarMessage.value = "${record.fileName} dihapus."
        }
    }
}
