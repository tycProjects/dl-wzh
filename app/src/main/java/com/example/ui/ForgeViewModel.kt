package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiForgeRepository
import com.example.ai.AiGeneratedFile
import com.example.data.BuildRecordEntity
import com.example.data.ForgeDatabase
import com.example.data.ForgePreferences
import com.example.data.ForgeThemeStyle
import com.example.engine.AnalyzedZip
import com.example.engine.ApkPackager
import com.example.engine.AppBuildSpec
import com.example.engine.BuildArtifactType
import com.example.engine.DeviceOptimizer
import com.example.engine.DeviceProfile
import com.example.engine.ForgeBuildEngine
import com.example.engine.KeystoreManager
import com.example.engine.RawZipKind
import com.example.engine.ZipAnalyzer
import com.example.engine.ZipEntryPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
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

enum class AiStudioMode {
    REFERENCE_TO_APK,
    EDIT_ZIP_OR_CODE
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

data class AiStudioUiState(
    val mode: AiStudioMode = AiStudioMode.REFERENCE_TO_APK,
    val referencePrompt: String = "",
    val editInstruction: String = "",
    val appName: String = "AI App",
    val packageName: String = "com.forge.aiapp",
    val versionName: String = "1.0.0",
    val versionCode: String = "1",
    val accentColorArgb: Int = 0xFF00B884.toInt(),
    val workspaceLabel: String? = null,
    val workspaceBinaryFiles: Map<String, ByteArray> = emptyMap(),
    val editableFiles: List<AiGeneratedFile> = emptyList(),
    val selectedFilePath: String? = null,
    val aiSummary: String? = null,
    val isGenerating: Boolean = false,
    val isBuilding: Boolean = false,
    val logs: List<String> = emptyList(),
    val lastBuiltRecord: BuildRecordEntity? = null,
    val errorMessage: String? = null
)

data class ArtifactInspection(
    val record: BuildRecordEntity,
    val entries: List<ZipEntryPreview>
)

class ForgeViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        private const val TAG = "ForgeViewModel"
    }

    private val appContext = application.applicationContext
    private val dao = ForgeDatabase.getInstance(appContext).buildRecordDao()
    private val prefs = ForgePreferences(appContext)
    private val keystoreManager = KeystoreManager(appContext)
    private val buildEngine = ForgeBuildEngine(appContext, keystoreManager)
    private val aiRepository = AiForgeRepository()

    val buildRecords: StateFlow<List<BuildRecordEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeStyle: StateFlow<ForgeThemeStyle> = prefs.themeStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ForgeThemeStyle.LIQUID_GLASS)

    val isDarkTheme: StateFlow<Boolean> = prefs.isDarkTheme
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _deviceProfile = MutableStateFlow(DeviceOptimizer.inspect(appContext))
    val deviceProfile: StateFlow<DeviceProfile> = _deviceProfile.asStateFlow()

    private val _zipState = MutableStateFlow(ZipBuilderUiState())
    val zipState: StateFlow<ZipBuilderUiState> = _zipState.asStateFlow()

    private val _webState = MutableStateFlow(WebBuilderUiState())
    val webState: StateFlow<WebBuilderUiState> = _webState.asStateFlow()

    private val _aiState = MutableStateFlow(AiStudioUiState())
    val aiState: StateFlow<AiStudioUiState> = _aiState.asStateFlow()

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

    fun setThemeStyle(style: ForgeThemeStyle) {
        viewModelScope.launch {
            prefs.setThemeStyle(style)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            val next = if (themeStyle.value == ForgeThemeStyle.AURORA_LIGHT) {
                ForgeThemeStyle.LIQUID_GLASS
            } else {
                ForgeThemeStyle.AURORA_LIGHT
            }
            prefs.setThemeStyle(next)
        }
    }

    fun refreshDeviceProfile(optimizeMemory: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (optimizeMemory) {
                System.gc()
            }
            val updated = DeviceOptimizer.inspect(appContext)
            _deviceProfile.value = updated
            if (optimizeMemory) {
                _snackbarMessage.value = "Sistem dioptimalkan (${updated.tier.label} • ${updated.availRamMb} MB RAM bebas)."
            }
        }
    }

    private fun inspectAndUpdateDevice(): DeviceProfile {
        return DeviceOptimizer.inspect(appContext).also { _deviceProfile.value = it }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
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
            val profile = inspectAndUpdateDevice()
            _zipState.update {
                it.copy(
                    isAnalyzing = true,
                    errorMessage = null,
                    logs = listOf("Menganalisis isi ZIP (mode ${profile.tier.label})..."),
                    lastBuiltRecord = null
                )
            }
            try {
                val analyzed = withContext(Dispatchers.IO) {
                    ZipAnalyzer.analyze(
                        context = appContext,
                        uri = uri,
                        maxSingleEntryBytes = profile.maxSingleEntryBytes,
                        maxTotalBytes = profile.maxZipTotalBytes,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _zipState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Memori perangkat tidak cukup untuk membuka arsip ini. Cache dibersihkan agar tidak force close.",
                        logs = it.logs + "OOM Guard: Arsip terlalu besar untuk RAM saat ini."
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
            val profile = inspectAndUpdateDevice()
            _zipState.update { it.copy(isBuilding = true, errorMessage = null, logs = listOf("Menyiapkan pipeline build (${profile.tier.label})..."), lastBuiltRecord = null) }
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
                        buildEngine.exportNormalizedGradleProjectZip(analyzed, spec, profile) { log ->
                            _zipState.update { it.copy(logs = it.logs + log) }
                        }
                    } else {
                        buildEngine.buildRawZipToApk(analyzed, spec, profile) { log ->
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _zipState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = "Memori perangkat penuh saat mengemas APK. Memori sudah dibersihkan.",
                        logs = it.logs + "OOM Guard: Build dihentikan aman sebelum force close."
                    )
                }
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _webState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = "Memori perangkat penuh saat memproses halaman web.",
                        logs = it.logs + "OOM Guard: Proses dihentikan aman."
                    )
                }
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

    // --- AI Studio (Reference -> APK, ZIP/Code Editor & AI Patch) ---
    fun setAiMode(mode: AiStudioMode) {
        _aiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun updateAiReferencePrompt(text: String) {
        _aiState.update { it.copy(referencePrompt = text) }
    }

    fun updateAiEditInstruction(text: String) {
        _aiState.update { it.copy(editInstruction = text) }
    }

    fun updateAiAppMeta(
        appName: String? = null,
        packageName: String? = null,
        versionName: String? = null,
        versionCode: String? = null
    ) {
        _aiState.update {
            it.copy(
                appName = appName ?: it.appName,
                packageName = packageName ?: it.packageName,
                versionName = versionName ?: it.versionName,
                versionCode = versionCode ?: it.versionCode
            )
        }
    }

    fun selectAiFile(path: String) {
        _aiState.update { it.copy(selectedFilePath = path) }
    }

    fun updateSelectedFileContent(newContent: String) {
        val currentPath = _aiState.value.selectedFilePath ?: return
        _aiState.update { s ->
            val updatedFiles = s.editableFiles.map { f ->
                if (f.path == currentPath) f.copy(content = newContent) else f
            }
            val updatedBin = s.workspaceBinaryFiles.toMutableMap().apply {
                put(currentPath, newContent.toByteArray(Charsets.UTF_8))
            }
            s.copy(editableFiles = updatedFiles, workspaceBinaryFiles = updatedBin)
        }
    }

    fun loadZipIntoAiWorkspace(uri: Uri) {
        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _aiState.update {
                it.copy(
                    mode = AiStudioMode.EDIT_ZIP_OR_CODE,
                    errorMessage = null,
                    logs = listOf("Membaca arsip ZIP ke workspace AI (${profile.tier.label})...")
                )
            }
            try {
                val analyzed = withContext(Dispatchers.IO) {
                    ZipAnalyzer.analyze(
                        context = appContext,
                        uri = uri,
                        maxSingleEntryBytes = profile.maxSingleEntryBytes,
                        maxTotalBytes = profile.maxZipTotalBytes,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val entries = withContext(Dispatchers.IO) {
                    ZipAnalyzer.readAllZipEntries(
                        context = appContext,
                        uri = uri,
                        maxSingleEntryBytes = profile.maxSingleEntryBytes,
                        maxTotalBytes = profile.maxZipTotalBytes,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val prefix = analyzed.commonRootPrefix
                val binMap = LinkedHashMap<String, ByteArray>()
                val textFiles = mutableListOf<AiGeneratedFile>()
                var skippedLargeTextCount = 0

                for (e in entries) {
                    val clean = e.name.removePrefix(prefix).trimStart('/')
                    if (clean.isEmpty()) continue
                    binMap[clean] = e.data
                    if (ZipAnalyzer.isTextSourcePath(clean)) {
                        val contentStr = e.data.toString(Charsets.UTF_8)
                        if (contentStr.length <= profile.maxEditorChars) {
                            textFiles.add(AiGeneratedFile(clean, contentStr))
                        } else {
                            skippedLargeTextCount++
                        }
                    }
                }

                val firstFile = textFiles.firstOrNull {
                    it.path.endsWith("index.html", true) || it.path.endsWith("MainActivity.kt", true)
                }?.path ?: textFiles.firstOrNull()?.path

                val skippedNote = if (skippedLargeTextCount > 0) " • $skippedLargeTextCount file besar tetap utuh sebagai aset" else ""
                _aiState.update {
                    it.copy(
                        workspaceLabel = analyzed.sourceName,
                        appName = analyzed.detectedAppName ?: it.appName,
                        packageName = analyzed.detectedPackageName ?: it.packageName,
                        versionName = analyzed.detectedVersionName ?: it.versionName,
                        workspaceBinaryFiles = binMap,
                        editableFiles = textFiles,
                        selectedFilePath = firstFile,
                        aiSummary = "ZIP dimuat: ${binMap.size} total file (${textFiles.size} file kode dapat diedit$skippedNote).",
                        logs = listOf("Workspace siap: ${analyzed.sourceName} (${textFiles.size} file teks$skippedNote)")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update {
                    it.copy(
                        errorMessage = "Memori tidak cukup untuk memuat seluruh ZIP ke editor AI.",
                        logs = it.logs + "OOM Guard: Operasi dibatalkan aman."
                    )
                }
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        errorMessage = e.message ?: "Gagal memuat ZIP ke AI.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    fun loadSingleSourceFileIntoAi(uri: Uri) {
        viewModelScope.launch {
            try {
                val profile = inspectAndUpdateDevice()
                val fileName = withContext(Dispatchers.IO) { ZipAnalyzer.resolveFileName(appContext, uri) }
                val bytes = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Gagal membaca file.")
                }
                if (bytes.size > profile.maxEditorChars * 2) {
                    val kbCap = (profile.maxEditorChars * 2) / 1024
                    throw IllegalStateException("File terlalu besar untuk editor perangkat saat ini (>${kbCap} KB) agar tidak lag.")
                }
                val content = bytes.toString(Charsets.UTF_8)
                _aiState.update { s ->
                    val newBin = s.workspaceBinaryFiles.toMutableMap().apply { put(fileName, bytes) }
                    val newList = s.editableFiles.filterNot { it.path == fileName } + AiGeneratedFile(fileName, content)
                    s.copy(
                        mode = AiStudioMode.EDIT_ZIP_OR_CODE,
                        workspaceLabel = s.workspaceLabel ?: fileName,
                        workspaceBinaryFiles = newBin,
                        editableFiles = newList,
                        selectedFilePath = fileName,
                        errorMessage = null,
                        logs = s.logs + "File sumber ditambahkan: $fileName (${bytes.size} byte)"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update { it.copy(errorMessage = "Memori penuh saat membaca file.") }
            } catch (e: Exception) {
                _aiState.update { it.copy(errorMessage = e.message ?: "Gagal membuka file sumber.") }
            }
        }
    }

    fun generateAndBuildApkFromReference() {
        val state = _aiState.value
        if (state.isGenerating || state.isBuilding) return
        if (state.referencePrompt.isBlank()) {
            _aiState.update { it.copy(errorMessage = "Tuliskan referensi aplikasi yang ingin dibuat AI.") }
            return
        }

        viewModelScope.launch {
            _aiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    aiSummary = null,
                    lastBuiltRecord = null,
                    logs = listOf("Menghubungi Gemini AI (Firebase AI Logic) untuk merancang aplikasi...")
                )
            }
            try {
                val aiResult = aiRepository.generateAppFromReference(
                    referencePrompt = state.referencePrompt.trim(),
                    preferredAppName = state.appName.trim(),
                    preferredPackageName = state.packageName.trim(),
                    onStreamProgress = { chars ->
                        _aiState.update { s ->
                            val base = s.logs.filterNot { l -> l.startsWith("Streaming kode:") }
                            s.copy(logs = base + "Streaming kode: $chars karakter...")
                        }
                    }
                )

                val binMap = LinkedHashMap<String, ByteArray>()
                for (f in aiResult.files) {
                    binMap[f.path] = f.content.toByteArray(Charsets.UTF_8)
                }
                val finalAppName = if (state.appName.isNotBlank() && state.appName != "AI App") state.appName else aiResult.appName
                val finalPkg = if (state.packageName.isNotBlank() && state.packageName != "com.forge.aiapp") state.packageName else aiResult.packageName

                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        isBuilding = true,
                        appName = finalAppName,
                        packageName = finalPkg,
                        workspaceLabel = "AI: $finalAppName",
                        workspaceBinaryFiles = binMap,
                        editableFiles = aiResult.files,
                        selectedFilePath = aiResult.files.firstOrNull { f -> f.path.endsWith("index.html", true) }?.path ?: aiResult.files.first().path,
                        aiSummary = aiResult.summary,
                        logs = it.logs + "AI menghasilkan ${aiResult.files.size} file. Membuild APK siap instal..."
                    )
                }

                buildCurrentAiWorkspaceInternal(BuildArtifactType.AI_TO_APK, "AI: ${state.referencePrompt.take(40)}")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        isBuilding = false,
                        errorMessage = "Permintaan AI melebihi batas waktu. Coba ringkas referensi Anda."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        isBuilding = false,
                        errorMessage = "Memori perangkat penuh saat merancang APK AI. Cache dibersihkan.",
                        logs = it.logs + "OOM Guard: Operasi AI dihentikan aman."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        isBuilding = false,
                        errorMessage = e.localizedMessage ?: "Gagal menghasilkan aplikasi dengan AI.",
                        logs = it.logs + "ERROR: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun applyAiModificationToWorkspace() {
        val state = _aiState.value
        if (state.isGenerating || state.isBuilding) return
        if (state.editableFiles.isEmpty()) {
            _aiState.update { it.copy(errorMessage = "Unggah ZIP atau file kode terlebih dahulu sebelum meminta edit AI.") }
            return
        }
        if (state.editInstruction.isBlank()) {
            _aiState.update { it.copy(errorMessage = "Masukkan instruksi perbaikan atau modifikasi untuk AI.") }
            return
        }

        viewModelScope.launch {
            _aiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    logs = it.logs + "Mengirim ${state.editableFiles.size} file ke AI untuk dimodifikasi..."
                )
            }
            try {
                val aiPatch = aiRepository.modifyWorkspaceFiles(
                    instruction = state.editInstruction.trim(),
                    projectSummary = state.workspaceLabel ?: "Workspace Kode",
                    filesContext = state.editableFiles,
                    focusedFilePath = state.selectedFilePath,
                    onStreamProgress = { chars ->
                        _aiState.update { s ->
                            val base = s.logs.filterNot { l -> l.startsWith("Streaming patch:") }
                            s.copy(logs = base + "Streaming patch: $chars karakter...")
                        }
                    }
                )

                val mergedBin = state.workspaceBinaryFiles.toMutableMap()
                val mergedTextMap = state.editableFiles.associateBy { it.path }.toMutableMap()
                for (patched in aiPatch.files) {
                    mergedBin[patched.path] = patched.content.toByteArray(Charsets.UTF_8)
                    mergedTextMap[patched.path] = patched
                }
                val newTextList = mergedTextMap.values.toList()

                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        workspaceBinaryFiles = mergedBin,
                        editableFiles = newTextList,
                        selectedFilePath = aiPatch.files.firstOrNull()?.path ?: it.selectedFilePath,
                        aiSummary = aiPatch.summary,
                        logs = it.logs + "AI memodifikasi ${aiPatch.files.size} file: ${aiPatch.summary}"
                    )
                }
                _snackbarMessage.value = "${aiPatch.files.size} file diperbarui oleh AI."
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI modification timed out", e)
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Permintaan AI timeout. Coba fokus pada satu bagian perubahan."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Memori perangkat penuh saat memodifikasi workspace. Cache dibersihkan.",
                        logs = it.logs + "OOM Guard: Modifikasi dihentikan aman."
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "AI modification failed", e)
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "AI gagal memodifikasi file.",
                        logs = it.logs + "ERROR: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun buildAiWorkspaceToApk() {
        val state = _aiState.value
        if (state.isBuilding || state.isGenerating || state.workspaceBinaryFiles.isEmpty()) return
        viewModelScope.launch {
            inspectAndUpdateDevice()
            _aiState.update { it.copy(isBuilding = true, errorMessage = null, lastBuiltRecord = null) }
            try {
                buildCurrentAiWorkspaceInternal(
                    BuildArtifactType.AI_TO_APK,
                    state.workspaceLabel ?: "AI Workspace"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = "Memori perangkat penuh saat membuild APK workspace.",
                        logs = it.logs + "OOM Guard: Build dihentikan aman."
                    )
                }
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = e.message ?: "Gagal build APK dari workspace.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    fun exportAiWorkspaceToZip() {
        val state = _aiState.value
        if (state.isBuilding || state.isGenerating || state.workspaceBinaryFiles.isEmpty()) return
        viewModelScope.launch {
            inspectAndUpdateDevice()
            _aiState.update { it.copy(isBuilding = true, errorMessage = null, lastBuiltRecord = null) }
            try {
                val res = withContext(Dispatchers.IO) {
                    buildEngine.exportWorkspaceToZip(state.workspaceBinaryFiles, state.appName) { log ->
                        _aiState.update { it.copy(logs = it.logs + log) }
                    }
                }
                val record = BuildRecordEntity(
                    appName = state.appName.trim().ifBlank { "AI Workspace" },
                    packageName = buildEngine.sanitizePackageName(state.packageName),
                    versionName = state.versionName.trim().ifBlank { "1.0.0" },
                    versionCode = state.versionCode.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    buildType = BuildArtifactType.AI_MODIFIED_ZIP.badge,
                    sourceLabel = state.workspaceLabel ?: "AI Editor",
                    filePath = res.outputFile.absolutePath,
                    fileName = res.outputFile.name,
                    sizeBytes = res.sizeBytes,
                    entryCount = res.entryCount,
                    sha256Hex = res.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                val id = withContext(Dispatchers.IO) { dao.insert(record) }
                val saved = record.copy(id = id)
                _aiState.update {
                    it.copy(
                        isBuilding = false,
                        lastBuiltRecord = saved,
                        logs = it.logs + "SUKSES: ${res.outputFile.name}"
                    )
                }
                _snackbarMessage.value = "ZIP diekspor: ${res.outputFile.name}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = "Memori perangkat penuh saat mengekspor ZIP.",
                        logs = it.logs + "OOM Guard: Ekspor dihentikan aman."
                    )
                }
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = e.message ?: "Gagal mengekspor ZIP.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    private suspend fun buildCurrentAiWorkspaceInternal(
        type: BuildArtifactType,
        sourceLabel: String
    ) {
        val state = _aiState.value
        val spec = AppBuildSpec(
            appName = state.appName.trim().ifBlank { "AI App" },
            packageName = state.packageName.trim(),
            versionName = state.versionName.trim().ifBlank { "1.0.0" },
            versionCode = state.versionCode.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            targetUrl = "",
            iconUri = null,
            accentColorArgb = state.accentColorArgb,
            javaScriptEnabled = true,
            domStorageEnabled = true,
            zoomEnabled = true,
            usesCleartextTraffic = true,
            darkTheme = isDarkTheme.value
        )

        val result = withContext(Dispatchers.IO) {
            buildEngine.buildWorkspaceToApk(state.workspaceBinaryFiles, spec) { log ->
                _aiState.update { it.copy(logs = it.logs + log) }
            }
        }
        val record = BuildRecordEntity(
            appName = spec.appName,
            packageName = buildEngine.sanitizePackageName(spec.packageName),
            versionName = spec.versionName,
            versionCode = spec.versionCode,
            buildType = type.badge,
            sourceLabel = sourceLabel,
            filePath = result.outputFile.absolutePath,
            fileName = result.outputFile.name,
            sizeBytes = result.sizeBytes,
            entryCount = result.entryCount,
            sha256Hex = result.sha256Hex,
            createdAtMillis = System.currentTimeMillis()
        )
        val id = withContext(Dispatchers.IO) { dao.insert(record) }
        val saved = record.copy(id = id)

        _aiState.update {
            it.copy(
                isBuilding = false,
                lastBuiltRecord = saved,
                logs = it.logs + "SUKSES: ${result.outputFile.name} siap dipasang!"
            )
        }
        _snackbarMessage.value = "APK siap: ${result.outputFile.name}"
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
