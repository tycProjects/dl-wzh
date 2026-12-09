package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiAttachmentItem
import com.example.ai.AiAttachmentProcessor
import com.example.ai.AiChatAttachmentBadge
import com.example.ai.AiChatMessage
import com.example.ai.AiCodeAuditResult
import com.example.ai.AiCreditUiState
import com.example.ai.AiForgeRepository
import com.example.ai.AiGeneratedFile
import com.example.ai.AiMediaPart
import com.example.ai.AiQuotaPlanMode
import com.example.ai.AiUsageUpdate
import com.example.ai.DiagnosticSeverity
import com.example.data.BuildRecordEntity
import com.example.data.ForgeDatabase
import com.example.data.ForgePreferences
import com.example.data.ForgeThemeStyle
import com.example.data.PersistedAiCreditStats
import com.example.engine.AnalyzedZip
import com.example.engine.ApkPackager
import com.example.engine.AppBuildSpec
import com.example.engine.AppRuntimePreviewSynthesizer
import com.example.engine.BuildArtifactType
import com.example.engine.DeviceOptimizer
import com.example.engine.DeviceProfile
import com.example.engine.ForgeBuildEngine
import com.example.engine.KeystoreManager
import com.example.engine.RawZipKind
import com.example.engine.ZipAnalyzer
import com.example.engine.ZipEntryPreview
import com.example.store.StoreAppItem
import com.example.store.StoreCategory
import com.example.store.StoreChannel
import com.example.store.StoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    CHAT_MULTIMODAL,
    REFERENCE_TO_APK,
    EDIT_ZIP_OR_CODE
}

enum class ZipBuildStudioMode {
    ZIP_AND_AI_EDIT,
    AI_GENERATE_APK,
    AI_CHAT
}

data class CodeAuditUiState(
    val isScanning: Boolean = false,
    val result: AiCodeAuditResult? = null,
    val errorMessage: String? = null
)

data class ZipBuilderUiState(
    val builderMode: ZipBuildStudioMode = ZipBuildStudioMode.ZIP_AND_AI_EDIT,
    val analyzedZip: AnalyzedZip? = null,
    val isAnalyzing: Boolean = false,
    val isBuilding: Boolean = false,
    val isAiGenerating: Boolean = false,
    val appName: String = "My Zip App",
    val packageName: String = "com.forge.zipapp",
    val versionName: String = "1.0.0",
    val versionCode: String = "1",
    val iconUri: Uri? = null,
    val accentColorArgb: Int = 0xFF00B884.toInt(),
    val javaScriptEnabled: Boolean = true,
    val domStorageEnabled: Boolean = true,
    val zoomEnabled: Boolean = true,
    val workspaceLabel: String? = null,
    val stagedWorkspaceDirPath: String? = null,
    val workspaceAllPaths: List<String> = emptyList(),
    val workspaceTotalBytes: Long = 0L,
    val workspaceBinaryFiles: Map<String, ByteArray> = emptyMap(),
    val editableFiles: List<AiGeneratedFile> = emptyList(),
    val selectedFilePath: String? = null,
    val aiInstruction: String = "",
    val aiReferencePrompt: String = "",
    val aiSummary: String? = null,
    val attachments: List<AiAttachmentItem> = emptyList(),
    val isStagingAttachments: Boolean = false,
    val chatInput: String = "",
    val chatMessages: List<AiChatMessage> = emptyList(),
    val streamingChatReply: String = "",
    val logs: List<String> = emptyList(),
    val lastBuiltRecord: BuildRecordEntity? = null,
    val errorMessage: String? = null,
    val auditState: CodeAuditUiState = CodeAuditUiState(),
    val livePreviewUrl: String? = null,
    val livePreviewRevision: Int = 0
) {
    val hasWorkspaceFiles: Boolean
        get() = workspaceBinaryFiles.isNotEmpty() || !stagedWorkspaceDirPath.isNullOrBlank()
}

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
    val mode: AiStudioMode = AiStudioMode.CHAT_MULTIMODAL,
    val chatInput: String = "",
    val chatMessages: List<AiChatMessage> = emptyList(),
    val streamingChatReply: String = "",
    val attachments: List<AiAttachmentItem> = emptyList(),
    val isStagingAttachments: Boolean = false,
    val referencePrompt: String = "",
    val editInstruction: String = "",
    val appName: String = "AI App",
    val packageName: String = "com.forge.aiapp",
    val versionName: String = "1.0.0",
    val versionCode: String = "1",
    val accentColorArgb: Int = 0xFF00B884.toInt(),
    val workspaceLabel: String? = null,
    val stagedWorkspaceDirPath: String? = null,
    val workspaceAllPaths: List<String> = emptyList(),
    val workspaceTotalBytes: Long = 0L,
    val workspaceBinaryFiles: Map<String, ByteArray> = emptyMap(),
    val editableFiles: List<AiGeneratedFile> = emptyList(),
    val selectedFilePath: String? = null,
    val aiSummary: String? = null,
    val isGenerating: Boolean = false,
    val isBuilding: Boolean = false,
    val logs: List<String> = emptyList(),
    val lastBuiltRecord: BuildRecordEntity? = null,
    val errorMessage: String? = null,
    val auditState: CodeAuditUiState = CodeAuditUiState(),
    val livePreviewUrl: String? = null,
    val livePreviewRevision: Int = 0
) {
    val hasWorkspaceFiles: Boolean
        get() = workspaceBinaryFiles.isNotEmpty() || !stagedWorkspaceDirPath.isNullOrBlank()
}

data class StoreUiState(
    val items: List<StoreAppItem> = emptyList(),
    val searchResults: List<StoreAppItem> = emptyList(),
    val selectedChannel: StoreChannel? = null,
    val selectedCategory: StoreCategory? = null,
    val searchQuery: String = "",
    val isSyncing: Boolean = false,
    val isSearchingGithub: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val downloadingAppId: String? = null,
    val downloadProgress: Float = 0f,
    val statusNote: String? = null
)

data class ArtifactInspection(
    val record: BuildRecordEntity,
    val entries: List<ZipEntryPreview>
)

data class PreBuildPreviewData(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: String,
    val iconUri: Uri?,
    val accentColorArgb: Int,
    val modeLabel: String,
    val previewUrl: String?,
    val jsEnabled: Boolean,
    val domStorageEnabled: Boolean,
    val zoomEnabled: Boolean,
    val projectedEntries: List<String>,
    val totalProjectedBytes: Long = 0L,
    val note: String? = null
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
    private val storeRepository = StoreRepository(appContext)

    val buildRecords: StateFlow<List<BuildRecordEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeStyle: StateFlow<ForgeThemeStyle> = prefs.themeStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ForgeThemeStyle.OBSIDIAN_PRO)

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

    private val _storeState = MutableStateFlow(StoreUiState())
    val storeState: StateFlow<StoreUiState> = _storeState.asStateFlow()

    private val _keystoreFingerprint = MutableStateFlow("")
    val keystoreFingerprint: StateFlow<String> = _keystoreFingerprint.asStateFlow()

    private val _inspection = MutableStateFlow<ArtifactInspection?>(null)
    val inspection: StateFlow<ArtifactInspection?> = _inspection.asStateFlow()

    private val _preBuildPreview = MutableStateFlow<PreBuildPreviewData?>(null)
    val preBuildPreview: StateFlow<PreBuildPreviewData?> = _preBuildPreview.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private data class LiveCreditTelemetry(
        val sessionTokens: Long = 0L,
        val sessionRequests: Int = 0,
        val livePromptTokens: Int = 0,
        val liveOutputTokens: Int = 0,
        val liveThoughtsTokens: Int = 0,
        val liveTotalTokens: Int = 0,
        val liveModel: String = "",
        val isStreamingNow: Boolean = false,
        val isRateLimited: Boolean = false,
        val lastQuotaErrorNote: String? = null
    )

    private val _liveCreditTelemetry = MutableStateFlow(LiveCreditTelemetry())
    val aiCreditState: StateFlow<AiCreditUiState> = kotlinx.coroutines.flow.combine(
        prefs.aiCreditStats,
        _liveCreditTelemetry
    ) { persisted: PersistedAiCreditStats, live: LiveCreditTelemetry ->
        AiCreditUiState(
            planMode = persisted.planMode,
            dailyCreditLimit = persisted.dailyCreditLimit,
            todayDateKey = persisted.todayDateKey,
            todayTokens = persisted.todayTokens,
            todayRequests = persisted.todayRequests,
            allTimeTokens = persisted.allTimeTokens,
            allTimeRequests = persisted.allTimeRequests,
            sessionTokens = live.sessionTokens,
            sessionRequests = live.sessionRequests,
            livePromptTokens = live.livePromptTokens,
            liveOutputTokens = live.liveOutputTokens,
            liveThoughtsTokens = live.liveThoughtsTokens,
            liveTotalTokens = live.liveTotalTokens,
            liveModel = live.liveModel,
            isStreamingNow = live.isStreamingNow,
            isRateLimited = live.isRateLimited,
            lastQuotaErrorNote = live.lastQuotaErrorNote
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AiCreditUiState())

    private var zipAuditJob: Job? = null
    private var aiAuditJob: Job? = null
    private var aiPreviewStageJob: Job? = null
    private var zipPreviewStageJob: Job? = null
    private var storeSyncJob: Job? = null

    init {
        aiRepository.onUsageUpdate = ::handleAiUsageUpdate
        viewModelScope.launch(Dispatchers.IO) {
            val id = keystoreManager.getOrCreateIdentity()
            _keystoreFingerprint.value = id.sha256Fingerprint
        }
        viewModelScope.launch {
            val cached = withContext(Dispatchers.IO) { storeRepository.loadCachedOrDefaultCatalog() }
            val lastSync = prefs.getStoreLastSyncMillisOnce()
            _storeState.update {
                it.copy(items = cached, lastSyncedAtMillis = lastSync)
            }
            val now = System.currentTimeMillis()
            if (lastSync == 0L || (now - lastSync) >= StoreRepository.DAILY_REFRESH_INTERVAL_MS) {
                syncStoreCatalog(force = false)
            }
        }
    }

    private fun handleAiUsageUpdate(update: AiUsageUpdate) {
        if (update.isStreamDone) {
            _liveCreditTelemetry.update {
                it.copy(
                    isStreamingNow = false,
                    isRateLimited = if (update.rateLimitedError) true else it.isRateLimited,
                    lastQuotaErrorNote = update.errorDetail ?: if (update.rateLimitedError) it.lastQuotaErrorNote else null
                )
            }
            return
        }

        if (update.isNewCallStart) {
            _liveCreditTelemetry.update {
                it.copy(
                    sessionRequests = it.sessionRequests + 1,
                    livePromptTokens = 0,
                    liveOutputTokens = 0,
                    liveThoughtsTokens = 0,
                    liveTotalTokens = 0,
                    liveModel = update.modelName,
                    isStreamingNow = true,
                    isRateLimited = false,
                    lastQuotaErrorNote = null
                )
            }
            viewModelScope.launch(Dispatchers.IO) {
                prefs.recordAiTokensIncrement(deltaTokens = 0L, isNewRequestStart = true)
            }
            return
        }

        val delta = update.deltaTotalTokens.toLong().coerceAtLeast(0L)
        _liveCreditTelemetry.update {
            it.copy(
                sessionTokens = it.sessionTokens + delta,
                livePromptTokens = update.promptTokens,
                liveOutputTokens = update.outputTokens,
                liveThoughtsTokens = update.thoughtsTokens,
                liveTotalTokens = update.cumulativeCallTotalTokens,
                liveModel = update.modelName
            )
        }
        if (delta > 0L) {
            viewModelScope.launch(Dispatchers.IO) {
                prefs.recordAiTokensIncrement(deltaTokens = delta, isNewRequestStart = false)
            }
        }
    }

    fun setAiQuotaPlan(mode: AiQuotaPlanMode, dailyCreditLimit: Double) {
        viewModelScope.launch {
            prefs.setAiQuotaPlan(mode, dailyCreditLimit)
            _snackbarMessage.value = if (mode == AiQuotaPlanMode.UNLIMITED) {
                "Mode kredit AI: Unlimited aktif."
            } else {
                "Kuota harian AI diatur ke ${dailyCreditLimit.toInt()} kredit."
            }
        }
    }

    fun resetTodayAiCredits() {
        viewModelScope.launch {
            prefs.resetTodayAiCredits()
            _liveCreditTelemetry.update {
                it.copy(
                    sessionTokens = 0L,
                    sessionRequests = 0,
                    livePromptTokens = 0,
                    liveOutputTokens = 0,
                    liveThoughtsTokens = 0,
                    liveTotalTokens = 0,
                    isRateLimited = false,
                    lastQuotaErrorNote = null
                )
            }
            _snackbarMessage.value = "Penghitung kredit AI hari ini di-reset."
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
                    logs = listOf("Menganalisis isi ZIP via disk streaming (${profile.tier.label})..."),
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
                val stagedDir = File(appContext.cacheDir, "ws_zip_staged")
                val staged = withContext(Dispatchers.IO) {
                    ZipAnalyzer.extractArchiveToDirectory(
                        context = appContext,
                        uri = uri,
                        destDir = stagedDir,
                        commonRootPrefix = analyzed.commonRootPrefix,
                        maxEditorChars = profile.maxEditorChars,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val firstEditable = staged.editableFiles.firstOrNull {
                    it.path.endsWith("index.html", true) || it.path.endsWith("MainActivity.kt", true)
                }?.path ?: staged.editableFiles.firstOrNull()?.path

                val suggestedName = analyzed.detectedAppName
                    ?: analyzed.sourceName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').take(24).ifBlank { "Zip App" }
                val suggestedPkg = analyzed.detectedPackageName
                    ?: buildEngine.sanitizePackageName("com.forge.${suggestedName.replace(" ", "")}")
                val suggestedVer = analyzed.detectedVersionName ?: "1.0.0"

                val skippedNote = if (staged.skippedLargeTextCount > 0) " (${staged.skippedLargeTextCount} file besar tetap utuh di disk)" else ""
                _zipState.update {
                    it.copy(
                        analyzedZip = analyzed,
                        isAnalyzing = false,
                        appName = suggestedName,
                        packageName = suggestedPkg,
                        versionName = suggestedVer,
                        workspaceLabel = analyzed.sourceName,
                        stagedWorkspaceDirPath = staged.rootDir.absolutePath,
                        workspaceAllPaths = staged.allRelativePaths,
                        workspaceTotalBytes = staged.totalBytes,
                        workspaceBinaryFiles = emptyMap(),
                        editableFiles = staged.editableFiles,
                        selectedFilePath = firstEditable,
                        aiSummary = if (staged.editableFiles.isNotEmpty()) "${staged.editableFiles.size} file kode siap diedit$skippedNote." else null,
                        auditState = CodeAuditUiState(isScanning = true),
                        logs = listOf(
                            "Arsip: ${analyzed.sourceName} (${analyzed.totalFiles} file • streaming disk)",
                            "Tipe terdeteksi: ${analyzed.kind.labelId}",
                            analyzed.entryHtmlPath?.let { h -> "Entry HTML: $h" } ?: "Struktur siap diproses.",
                            "Memindai source code dengan AI untuk mendeteksi kesalahan..."
                        )
                    )
                }
                launchZipAudit(analyzed, profile)
                stageZipInlinePreview(analyzed, profile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _zipState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "Memori perangkat tidak cukup saat membuka arsip. Cache dibersihkan.",
                        logs = it.logs + "OOM Guard: Operasi dihentikan aman."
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
                val devProfile = inspectAndUpdateDevice()
                val stagedDir = File(appContext.cacheDir, "ws_zip_staged")
                val staged = withContext(Dispatchers.IO) {
                    ZipAnalyzer.extractArchiveToDirectory(
                        context = appContext,
                        uri = uri,
                        destDir = stagedDir,
                        commonRootPrefix = analyzed.commonRootPrefix,
                        maxEditorChars = devProfile.maxEditorChars,
                        bufferSizeBytes = devProfile.ioBufferBytes
                    )
                }
                val firstEditable = staged.editableFiles.firstOrNull {
                    it.path.endsWith("index.html", true) || it.path.endsWith("MainActivity.kt", true)
                }?.path ?: staged.editableFiles.firstOrNull()?.path
                _zipState.update {
                    it.copy(
                        analyzedZip = analyzed,
                        isAnalyzing = false,
                        appName = "Starter Web App",
                        packageName = "com.forge.starterweb",
                        versionName = "1.0.0",
                        workspaceLabel = analyzed.sourceName,
                        stagedWorkspaceDirPath = staged.rootDir.absolutePath,
                        workspaceAllPaths = staged.allRelativePaths,
                        workspaceTotalBytes = staged.totalBytes,
                        workspaceBinaryFiles = emptyMap(),
                        editableFiles = staged.editableFiles,
                        selectedFilePath = firstEditable,
                        aiSummary = "Template HTML5 siap diedit & di-build.",
                        auditState = CodeAuditUiState(isScanning = true),
                        logs = listOf(
                            "Template HTML5 ZIP dibuat (${res.sizeBytes} byte).",
                            "Memeriksa source code sebelum build..."
                        )
                    )
                }
                launchZipAudit(analyzed, devProfile)
                stageZipInlinePreview(analyzed, devProfile)
            } catch (e: Exception) {
                _zipState.update { it.copy(isAnalyzing = false, errorMessage = e.message) }
            }
        }
    }

    fun loadSingleSourceFileIntoZipBuilder(uri: Uri) {
        viewModelScope.launch {
            try {
                val profile = inspectAndUpdateDevice()
                val currentStaged = _zipState.value.stagedWorkspaceDirPath?.let { File(it) }
                    ?: File(appContext.cacheDir, "ws_zip_staged").apply { if (exists()) deleteRecursively(); mkdirs() }
                val (fileName, diskFile, editorFile) = withContext(Dispatchers.IO) {
                    ZipAnalyzer.stageSingleDocumentToDirectory(
                        context = appContext,
                        uri = uri,
                        destDir = currentStaged,
                        maxEditorChars = profile.maxEditorChars,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val fileSize = diskFile.length()
                _zipState.update { s ->
                    val newPaths = (s.workspaceAllPaths + fileName).distinct()
                    val newList = if (editorFile != null) {
                        s.editableFiles.filterNot { it.path == fileName } + editorFile
                    } else s.editableFiles
                    val newBin = if (editorFile != null) {
                        s.workspaceBinaryFiles.toMutableMap().apply { put(fileName, editorFile.content.toByteArray(Charsets.UTF_8)) }
                    } else s.workspaceBinaryFiles
                    s.copy(
                        builderMode = ZipBuildStudioMode.ZIP_AND_AI_EDIT,
                        workspaceLabel = s.workspaceLabel ?: fileName,
                        stagedWorkspaceDirPath = currentStaged.absolutePath,
                        workspaceAllPaths = newPaths,
                        workspaceTotalBytes = s.workspaceTotalBytes + fileSize,
                        workspaceBinaryFiles = newBin,
                        editableFiles = newList,
                        selectedFilePath = editorFile?.path ?: s.selectedFilePath,
                        errorMessage = null,
                        auditState = CodeAuditUiState(isScanning = true),
                        logs = s.logs + "File ditambahkan ke Build: $fileName (${fileSize} byte)"
                    )
                }
                auditZipBeforeBuild()
                scheduleZipWorkspacePreview(delayMs = 0L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _zipState.update { it.copy(errorMessage = e.message ?: "Gagal membuka file sumber.") }
            }
        }
    }

    fun auditZipBeforeBuild() {
        val state = _zipState.value
        val analyzed = state.analyzedZip
        if (analyzed != null && state.editableFiles.isEmpty()) {
            launchZipAudit(analyzed, inspectAndUpdateDevice())
            return
        }
        if (state.editableFiles.isEmpty()) return
        zipAuditJob?.cancel()
        zipAuditJob = viewModelScope.launch {
            _zipState.update {
                it.copy(auditState = CodeAuditUiState(isScanning = true, result = it.auditState.result))
            }
            try {
                val res = aiRepository.auditSourceCode(
                    projectSummary = state.workspaceLabel ?: state.appName,
                    filesContext = state.editableFiles,
                    allWorkspacePaths = state.workspaceAllPaths.toSet() + state.workspaceBinaryFiles.keys
                )
                _zipState.update { s ->
                    s.copy(
                        auditState = CodeAuditUiState(isScanning = false, result = res),
                        logs = (s.logs + "Audit Kode: ${res.summary}").takeLast(20)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            errorMessage = e.localizedMessage ?: "Gagal memindai kode Build."
                        )
                    )
                }
            }
        }
    }

    private fun launchZipAudit(analyzed: AnalyzedZip, profile: DeviceProfile) {
        zipAuditJob?.cancel()
        zipAuditJob = viewModelScope.launch {
            _zipState.update {
                it.copy(auditState = CodeAuditUiState(isScanning = true, result = it.auditState.result))
            }
            if (analyzed.kind == RawZipKind.RAW_APK_BUNDLE) {
                _zipState.update {
                    it.copy(
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            result = AiCodeAuditResult(
                                status = "CLEAN",
                                summary = "Raw APK bundle terdeteksi (DEX & AndroidManifest biner siap sign v1+v2).",
                                issues = emptyList(),
                                usedAi = false
                            )
                        )
                    )
                }
                return@launch
            }
            try {
                val currentSnap = _zipState.value
                val (textFiles, allPaths) = if (currentSnap.editableFiles.isNotEmpty() || currentSnap.workspaceAllPaths.isNotEmpty()) {
                    currentSnap.editableFiles to (currentSnap.workspaceAllPaths.toSet() + currentSnap.workspaceBinaryFiles.keys)
                } else {
                    withContext(Dispatchers.IO) {
                        val stagedDir = File(appContext.cacheDir, "ws_zip_staged")
                        val staged = ZipAnalyzer.extractArchiveToDirectory(
                            context = appContext,
                            uri = analyzed.sourceUri,
                            destDir = stagedDir,
                            commonRootPrefix = analyzed.commonRootPrefix,
                            maxEditorChars = profile.maxEditorChars,
                            bufferSizeBytes = profile.ioBufferBytes
                        )
                        staged.editableFiles to staged.allRelativePaths.toSet()
                    }
                }

                val auditResult = aiRepository.auditSourceCode(
                    projectSummary = "${analyzed.sourceName} (${analyzed.kind.labelId})",
                    filesContext = textFiles,
                    allWorkspacePaths = allPaths
                )

                _zipState.update { s ->
                    val statusLog = if (auditResult.issues.isEmpty()) {
                        "Audit Kode AI: Bersih, siap di-build."
                    } else {
                        "Audit Kode AI: Ditemukan ${auditResult.issues.size} temuan (${auditResult.status})."
                    }
                    s.copy(
                        auditState = CodeAuditUiState(isScanning = false, result = auditResult),
                        logs = (s.logs + statusLog).takeLast(20)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                _zipState.update {
                    it.copy(
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            errorMessage = "Memori penuh saat memindai ZIP."
                        )
                    )
                }
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            errorMessage = e.localizedMessage ?: "Gagal memindai source code ZIP."
                        )
                    )
                }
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

    fun setZipBuilderMode(mode: ZipBuildStudioMode) {
        _zipState.update { it.copy(builderMode = mode, errorMessage = null) }
    }

    fun selectZipFile(path: String) {
        _zipState.update { it.copy(selectedFilePath = path) }
    }

    fun updateZipFileContent(newContent: String) {
        val currentPath = _zipState.value.selectedFilePath ?: return
        val bytes = newContent.toByteArray(Charsets.UTF_8)
        val stagedRoot = _zipState.value.stagedWorkspaceDirPath
        _zipState.update { s ->
            val updatedFiles = s.editableFiles.map { f ->
                if (f.path == currentPath) f.copy(content = newContent) else f
            }
            val updatedBin = s.workspaceBinaryFiles.toMutableMap().apply {
                put(currentPath, bytes)
            }
            s.copy(editableFiles = updatedFiles, workspaceBinaryFiles = updatedBin)
        }
        if (stagedRoot != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val out = File(stagedRoot, ZipAnalyzer.sanitizeZipPath(currentPath))
                    out.parentFile?.mkdirs()
                    out.writeBytes(bytes)
                }
            }
        }
        scheduleZipWorkspacePreview(delayMs = 450L)
    }

    fun updateZipAiInstruction(text: String) {
        _zipState.update { it.copy(aiInstruction = text) }
    }

    fun updateZipAiReferencePrompt(text: String) {
        _zipState.update { it.copy(aiReferencePrompt = text) }
    }

    fun updateZipChatInput(text: String) {
        _zipState.update { it.copy(chatInput = text) }
    }

    fun clearZipChatHistory() {
        _zipState.update { it.copy(chatMessages = emptyList(), streamingChatReply = "", errorMessage = null) }
    }

    fun promoteZipChatToReference(text: String) {
        _zipState.update {
            it.copy(
                builderMode = ZipBuildStudioMode.AI_GENERATE_APK,
                aiReferencePrompt = text.take(2500),
                errorMessage = null
            )
        }
    }

    fun addZipAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _zipState.update { it.copy(isStagingAttachments = true, errorMessage = null) }
            try {
                val existing = _zipState.value.attachments
                val staged = withContext(Dispatchers.IO) {
                    uris.map { uri -> AiAttachmentProcessor.stageUriAttachment(appContext, uri) }
                }
                val combined = existing + staged
                _zipState.update {
                    it.copy(
                        isStagingAttachments = false,
                        attachments = combined
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                _zipState.update {
                    it.copy(
                        isStagingAttachments = false,
                        errorMessage = "Memori tidak cukup untuk memproses lampiran tersebut."
                    )
                }
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isStagingAttachments = false,
                        errorMessage = e.localizedMessage ?: "Gagal melampirkan file."
                    )
                }
            }
        }
    }

    fun addZipCameraPhotoFile(file: File) {
        viewModelScope.launch {
            _zipState.update { it.copy(isStagingAttachments = true, errorMessage = null) }
            try {
                val staged = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.stageFileDirectly(file, isFromCamera = true)
                }
                _zipState.update {
                    it.copy(
                        isStagingAttachments = false,
                        attachments = it.attachments + staged
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isStagingAttachments = false,
                        errorMessage = e.localizedMessage ?: "Gagal memproses foto kamera."
                    )
                }
            }
        }
    }

    fun removeZipAttachment(id: String) {
        val target = _zipState.value.attachments.firstOrNull { it.id == id }
        if (target != null) {
            viewModelScope.launch(Dispatchers.IO) { AiAttachmentProcessor.deleteStagedFile(target) }
        }
        _zipState.update { s -> s.copy(attachments = s.attachments.filterNot { it.id == id }) }
    }

    fun clearZipAttachments() {
        val current = _zipState.value.attachments
        if (current.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                current.forEach { AiAttachmentProcessor.deleteStagedFile(it) }
            }
        }
        _zipState.update { it.copy(attachments = emptyList()) }
    }

    fun sendZipMultimodalChatMessage() {
        val state = _zipState.value
        if (state.isAiGenerating || state.isBuilding || state.isStagingAttachments) return
        val prompt = state.chatInput.trim()
        val pendingAttachments = state.attachments
        if (prompt.isBlank() && pendingAttachments.isEmpty()) {
            _zipState.update { it.copy(errorMessage = "Tulis pesan atau lampirkan file, foto, atau video.") }
            return
        }

        val badges = pendingAttachments.map {
            AiChatAttachmentBadge(
                name = it.displayName,
                kind = it.kind,
                sizeLabel = it.formattedSize,
                thumbnailUri = if (it.kind == com.example.ai.AttachmentKind.IMAGE) it.displayUri else null
            )
        }
        val userMsg = AiChatMessage(
            id = "zu_${System.currentTimeMillis()}",
            isUser = true,
            text = prompt.ifBlank { "Analisis ${pendingAttachments.size} lampiran ini" },
            attachments = badges
        )
        val priorHistory = state.chatMessages

        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _zipState.update {
                it.copy(
                    chatInput = "",
                    attachments = emptyList(),
                    chatMessages = it.chatMessages + userMsg,
                    streamingChatReply = "",
                    isAiGenerating = true,
                    errorMessage = null
                )
            }
            try {
                val mediaParts = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.prepareMediaParts(pendingAttachments, profile)
                }
                val reply = aiRepository.sendMultimodalChatTurn(
                    historyMessages = priorHistory,
                    userPrompt = prompt,
                    mediaParts = mediaParts,
                    onStreamText = { partial ->
                        _zipState.update { it.copy(streamingChatReply = partial) }
                    }
                )
                val modelMsg = AiChatMessage(
                    id = "zm_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply
                )
                _zipState.update {
                    it.copy(
                        isAiGenerating = false,
                        streamingChatReply = "",
                        chatMessages = it.chatMessages + modelMsg
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errText = e.localizedMessage ?: "AI gagal memproses pesan."
                _zipState.update {
                    it.copy(
                        isAiGenerating = false,
                        streamingChatReply = "",
                        errorMessage = errText,
                        chatMessages = it.chatMessages + AiChatMessage(
                            id = "ze_${System.currentTimeMillis()}",
                            isUser = false,
                            text = errText,
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun generateAndBuildInZipTab() {
        val state = _zipState.value
        if (state.isAiGenerating || state.isBuilding || state.isStagingAttachments) return
        if (state.aiReferencePrompt.isBlank() && state.attachments.isEmpty()) {
            _zipState.update { it.copy(errorMessage = "Tuliskan referensi aplikasi atau lampirkan foto/video/file untuk dibuat AI.") }
            return
        }
        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _zipState.update {
                it.copy(
                    isAiGenerating = true,
                    errorMessage = null,
                    aiSummary = null,
                    lastBuiltRecord = null,
                    logs = listOf("Menyiapkan referensi AI di Build (${state.attachments.size} lampiran)...")
                )
            }
            try {
                val mediaParts = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.prepareMediaParts(state.attachments, profile)
                }
                val aiResult = aiRepository.generateAppFromReference(
                    referencePrompt = state.aiReferencePrompt.trim(),
                    preferredAppName = state.appName.trim(),
                    preferredPackageName = state.packageName.trim(),
                    mediaParts = mediaParts,
                    onStreamProgress = { chars ->
                        _zipState.update { s ->
                            val base = s.logs.filterNot { l -> l.startsWith("Streaming kode:") }
                            s.copy(logs = base + "Streaming kode: $chars karakter...")
                        }
                    }
                )
                val binMap = LinkedHashMap<String, ByteArray>()
                for (f in aiResult.files) {
                    binMap[f.path] = f.content.toByteArray(Charsets.UTF_8)
                }
                val finalAppName = if (state.appName.isNotBlank() && state.appName != "My Zip App") state.appName else aiResult.appName
                val finalPkg = if (state.packageName.isNotBlank() && state.packageName != "com.forge.zipapp") state.packageName else aiResult.packageName

                val localAudit = aiRepository.runLocalStaticAudit(aiResult.files, binMap.keys)
                val auditStatus = when {
                    localAudit.any { d -> d.severity == DiagnosticSeverity.ERROR } -> "ERROR"
                    localAudit.isNotEmpty() -> "WARNING"
                    else -> "CLEAN"
                }

                _zipState.update {
                    it.copy(
                        isAiGenerating = false,
                        appName = finalAppName,
                        packageName = finalPkg,
                        workspaceLabel = "AI Build: $finalAppName",
                        stagedWorkspaceDirPath = null,
                        workspaceAllPaths = binMap.keys.toList(),
                        workspaceTotalBytes = binMap.values.sumOf { b -> b.size.toLong() },
                        workspaceBinaryFiles = binMap,
                        editableFiles = aiResult.files,
                        selectedFilePath = aiResult.files.firstOrNull { f -> f.path.endsWith("index.html", true) }?.path ?: aiResult.files.first().path,
                        aiSummary = aiResult.summary,
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            result = AiCodeAuditResult(
                                status = auditStatus,
                                summary = if (localAudit.isEmpty()) "Kode AI terverifikasi bebas error sebelum build."
                                else "Terdeteksi ${localAudit.size} catatan kode.",
                                issues = localAudit,
                                usedAi = false
                            )
                        ),
                        logs = it.logs + "AI selesai menghasilkan ${aiResult.files.size} file. Membuild APK..."
                    )
                }
                scheduleZipWorkspacePreview(delayMs = 0L)
                buildZipToApk(exportGradleOnly = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isAiGenerating = false,
                        errorMessage = e.localizedMessage ?: "Gagal membuat aplikasi AI di Build.",
                        logs = it.logs + "ERROR: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun applyAiEditToZipWorkspace() {
        val state = _zipState.value
        if (state.isAiGenerating || state.isBuilding || state.isStagingAttachments) return
        if (state.editableFiles.isEmpty()) {
            _zipState.update { it.copy(errorMessage = "Pilih ZIP, template, atau file kode dulu sebelum meminta edit AI.") }
            return
        }
        if (state.aiInstruction.isBlank() && state.attachments.isEmpty()) {
            _zipState.update { it.copy(errorMessage = "Masukkan instruksi edit atau lampirkan screenshot/video/file.") }
            return
        }
        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _zipState.update {
                it.copy(
                    isAiGenerating = true,
                    errorMessage = null,
                    logs = it.logs + "Mengirim ${state.editableFiles.size} file ke Gemini AI untuk diedit..."
                )
            }
            try {
                val mediaParts = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.prepareMediaParts(state.attachments, profile)
                }
                val aiPatch = aiRepository.modifyWorkspaceFiles(
                    instruction = state.aiInstruction.trim().ifBlank {
                        "Analisis lampiran dan perbaiki kode proyek agar berjalan optimal."
                    },
                    projectSummary = state.workspaceLabel ?: state.analyzedZip?.sourceName ?: "Build Workspace",
                    filesContext = state.editableFiles,
                    focusedFilePath = state.selectedFilePath,
                    mediaParts = mediaParts,
                    onStreamProgress = { chars ->
                        _zipState.update { s ->
                            val base = s.logs.filterNot { l -> l.startsWith("Streaming patch:") }
                            s.copy(logs = base + "Streaming patch: $chars karakter...")
                        }
                    }
                )
                val mergedBin = state.workspaceBinaryFiles.toMutableMap()
                val mergedMap = state.editableFiles.associateBy { it.path }.toMutableMap()
                val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                withContext(Dispatchers.IO) {
                    for (patched in aiPatch.files) {
                        val bytes = patched.content.toByteArray(Charsets.UTF_8)
                        mergedBin[patched.path] = bytes
                        mergedMap[patched.path] = patched
                        if (stagedDir != null && stagedDir.exists()) {
                            val target = File(stagedDir, ZipAnalyzer.sanitizeZipPath(patched.path))
                            target.parentFile?.mkdirs()
                            target.writeBytes(bytes)
                        }
                    }
                }
                _zipState.update {
                    it.copy(
                        isAiGenerating = false,
                        workspaceAllPaths = (it.workspaceAllPaths + mergedBin.keys).distinct(),
                        workspaceBinaryFiles = mergedBin,
                        editableFiles = mergedMap.values.toList(),
                        selectedFilePath = aiPatch.files.firstOrNull()?.path ?: it.selectedFilePath,
                        aiSummary = aiPatch.summary,
                        logs = it.logs + "AI memperbarui ${aiPatch.files.size} file: ${aiPatch.summary}"
                    )
                }
                auditZipBeforeBuild()
                scheduleZipWorkspacePreview(delayMs = 0L)
                _snackbarMessage.value = "${aiPatch.files.size} file diperbarui AI di Build."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isAiGenerating = false,
                        errorMessage = e.localizedMessage ?: "AI gagal mengedit file.",
                        logs = it.logs + "ERROR: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun autoFixZipIssuesInPlace() {
        val issues = _zipState.value.auditState.result?.issues.orEmpty()
        val prompt = if (issues.isNotEmpty()) {
            val details = issues.joinToString("\n") { "- [${it.severity}] ${it.filePath} (${it.lineHint}): ${it.message}. Saran: ${it.suggestedFix}" }
            "Perbaiki semua error kode berikut sebelum build APK:\n$details"
        } else {
            "Periksa dan perbaiki potensi error sintaks, HTML/JS rusak, atau masalah build APK."
        }
        _zipState.update { it.copy(aiInstruction = prompt) }
        applyAiEditToZipWorkspace()
    }

    fun exportZipBuildWorkspace() {
        val state = _zipState.value
        if (state.isBuilding || state.isAiGenerating || !state.hasWorkspaceFiles) return
        viewModelScope.launch {
            inspectAndUpdateDevice()
            _zipState.update { it.copy(isBuilding = true, errorMessage = null, lastBuiltRecord = null) }
            try {
                val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                val res = withContext(Dispatchers.IO) {
                    buildEngine.exportWorkspaceToZip(state.workspaceBinaryFiles, state.appName, stagedDir = stagedDir) { log ->
                        _zipState.update { it.copy(logs = it.logs + log) }
                    }
                }
                val record = BuildRecordEntity(
                    appName = state.appName.trim().ifBlank { "Build Workspace" },
                    packageName = buildEngine.sanitizePackageName(state.packageName),
                    versionName = state.versionName.trim().ifBlank { "1.0.0" },
                    versionCode = state.versionCode.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    buildType = BuildArtifactType.AI_MODIFIED_ZIP.badge,
                    sourceLabel = state.workspaceLabel ?: "Build Editor",
                    filePath = res.outputFile.absolutePath,
                    fileName = res.outputFile.name,
                    sizeBytes = res.sizeBytes,
                    entryCount = res.entryCount,
                    sha256Hex = res.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                val id = withContext(Dispatchers.IO) { dao.insert(record) }
                val saved = record.copy(id = id)
                _zipState.update {
                    it.copy(
                        isBuilding = false,
                        lastBuiltRecord = saved,
                        logs = it.logs + "SUKSES: ${res.outputFile.name}"
                    )
                }
                _snackbarMessage.value = "ZIP diekspor: ${res.outputFile.name}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _zipState.update {
                    it.copy(
                        isBuilding = false,
                        errorMessage = e.message ?: "Gagal mengekspor ZIP.",
                        logs = it.logs + "ERROR: ${e.message}"
                    )
                }
            }
        }
    }

    fun buildZipToApk(exportGradleOnly: Boolean = false) {
        val state = _zipState.value
        val analyzed = state.analyzedZip
        val hasWorkspace = state.hasWorkspaceFiles
        if ((analyzed == null && !hasWorkspace) || state.isBuilding) return

        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _zipState.update { it.copy(isBuilding = true, errorMessage = null, logs = listOf("Menyiapkan pipeline build streaming (${profile.tier.label})..."), lastBuiltRecord = null) }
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

                val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                val result = withContext(Dispatchers.IO) {
                    if (exportGradleOnly && analyzed != null && analyzed.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                        buildEngine.exportNormalizedGradleProjectZip(analyzed, spec, profile) { log ->
                            _zipState.update { it.copy(logs = it.logs + log) }
                        }
                    } else if (hasWorkspace) {
                        buildEngine.buildWorkspaceToApk(state.workspaceBinaryFiles, spec, stagedDir = stagedDir) { log ->
                            _zipState.update { it.copy(logs = it.logs + log) }
                        }
                    } else {
                        buildEngine.buildRawZipToApk(analyzed!!, spec, profile) { log ->
                            _zipState.update { it.copy(logs = it.logs + log) }
                        }
                    }
                }

                val type = when {
                    exportGradleOnly -> BuildArtifactType.ZIP_TO_GRADLE
                    analyzed == null -> BuildArtifactType.AI_TO_APK
                    else -> BuildArtifactType.ZIP_TO_APK
                }
                val record = BuildRecordEntity(
                    appName = spec.appName,
                    packageName = buildEngine.sanitizePackageName(spec.packageName),
                    versionName = spec.versionName,
                    versionCode = spec.versionCode,
                    buildType = type.badge,
                    sourceLabel = analyzed?.sourceName ?: state.workspaceLabel ?: "Build Studio",
                    filePath = result.outputFile.absolutePath,
                    fileName = result.outputFile.name,
                    sizeBytes = result.sizeBytes,
                    entryCount = result.entryCount,
                    sha256Hex = result.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )
                val id = withContext(Dispatchers.IO) { dao.insert(record) }
                val savedRecord = record.copy(id = id)

                val builtPreviewUrl = if (type != BuildArtifactType.ZIP_TO_GRADLE &&
                    result.outputFile.extension.equals("apk", true) &&
                    result.outputFile.exists()
                ) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            AppRuntimePreviewSynthesizer.stageBuiltApkForPreview(
                                context = appContext,
                                apkFile = result.outputFile,
                                fallbackAppName = spec.appName,
                                fallbackPackageName = savedRecord.packageName,
                                fallbackVersionName = spec.versionName,
                                accentColorArgb = spec.accentColorArgb,
                                darkTheme = isDarkTheme.value,
                                destDir = File(appContext.cacheDir, "preview_zip_built")
                            )
                        }.getOrNull()
                    }
                } else null

                _zipState.update {
                    it.copy(
                        isBuilding = false,
                        lastBuiltRecord = savedRecord,
                        livePreviewUrl = builtPreviewUrl ?: it.livePreviewUrl,
                        livePreviewRevision = it.livePreviewRevision + 1,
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

    // --- AI Studio (Multimodal Chat, Reference -> APK, ZIP/Code Editor & AI Patch) ---
    fun setAiMode(mode: AiStudioMode) {
        _aiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun updateAiChatInput(text: String) {
        _aiState.update { it.copy(chatInput = text) }
    }

    fun updateAiReferencePrompt(text: String) {
        _aiState.update { it.copy(referencePrompt = text) }
    }

    fun updateAiEditInstruction(text: String) {
        _aiState.update { it.copy(editInstruction = text) }
    }

    fun addAiAttachments(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _aiState.update { it.copy(isStagingAttachments = true, errorMessage = null) }
            try {
                val existing = _aiState.value.attachments
                val staged = withContext(Dispatchers.IO) {
                    uris.map { uri -> AiAttachmentProcessor.stageUriAttachment(appContext, uri) }
                }
                val combined = existing + staged

                _aiState.update {
                    it.copy(
                        isStagingAttachments = false,
                        attachments = combined,
                        errorMessage = null
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                _aiState.update {
                    it.copy(
                        isStagingAttachments = false,
                        errorMessage = "Memori tidak cukup untuk memproses lampiran tersebut."
                    )
                }
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isStagingAttachments = false,
                        errorMessage = e.localizedMessage ?: "Gagal melampirkan file."
                    )
                }
            }
        }
    }

    fun addCameraPhotoFile(file: File) {
        viewModelScope.launch {
            _aiState.update { it.copy(isStagingAttachments = true, errorMessage = null) }
            try {
                val staged = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.stageFileDirectly(file, isFromCamera = true)
                }
                _aiState.update {
                    it.copy(
                        isStagingAttachments = false,
                        attachments = it.attachments + staged
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isStagingAttachments = false,
                        errorMessage = e.localizedMessage ?: "Gagal memproses foto kamera."
                    )
                }
            }
        }
    }

    fun removeAiAttachment(id: String) {
        val target = _aiState.value.attachments.firstOrNull { it.id == id }
        if (target != null) {
            viewModelScope.launch(Dispatchers.IO) { AiAttachmentProcessor.deleteStagedFile(target) }
        }
        _aiState.update { s -> s.copy(attachments = s.attachments.filterNot { it.id == id }) }
    }

    fun clearAiAttachments() {
        val current = _aiState.value.attachments
        if (current.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                current.forEach { AiAttachmentProcessor.deleteStagedFile(it) }
            }
        }
        _aiState.update { it.copy(attachments = emptyList()) }
    }

    fun clearAiChatHistory() {
        _aiState.update { it.copy(chatMessages = emptyList(), streamingChatReply = "", errorMessage = null) }
    }

    fun promoteTextToApkReference(text: String) {
        _aiState.update {
            it.copy(
                mode = AiStudioMode.REFERENCE_TO_APK,
                referencePrompt = text.take(2500),
                errorMessage = null
            )
        }
    }

    fun sendMultimodalChatMessage() {
        val state = _aiState.value
        if (state.isGenerating || state.isBuilding || state.isStagingAttachments) return
        val prompt = state.chatInput.trim()
        val pendingAttachments = state.attachments
        if (prompt.isBlank() && pendingAttachments.isEmpty()) {
            _aiState.update { it.copy(errorMessage = "Tulis pesan atau lampirkan file, foto, atau video.") }
            return
        }

        val badges = pendingAttachments.map {
            AiChatAttachmentBadge(
                name = it.displayName,
                kind = it.kind,
                sizeLabel = it.formattedSize,
                thumbnailUri = if (it.kind == com.example.ai.AttachmentKind.IMAGE) it.displayUri else null
            )
        }
        val userMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = prompt.ifBlank { "Analisis ${pendingAttachments.size} lampiran ini" },
            attachments = badges
        )

        val priorHistory = state.chatMessages

        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _aiState.update {
                it.copy(
                    chatInput = "",
                    attachments = emptyList(),
                    chatMessages = it.chatMessages + userMsg,
                    streamingChatReply = "",
                    isGenerating = true,
                    errorMessage = null
                )
            }
            try {
                val mediaParts: List<AiMediaPart> = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.prepareMediaParts(pendingAttachments, profile)
                }
                val reply = aiRepository.sendMultimodalChatTurn(
                    historyMessages = priorHistory,
                    userPrompt = prompt,
                    mediaParts = mediaParts,
                    onStreamText = { partial ->
                        _aiState.update { it.copy(streamingChatReply = partial) }
                    }
                )
                val modelMsg = AiChatMessage(
                    id = "m_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply
                )
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingChatReply = "",
                        chatMessages = it.chatMessages + modelMsg
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Multimodal chat timed out", e)
                val errText = "Waktu respons AI habis. Jika mengirim video besar, coba potong durasi atau ulangi."
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingChatReply = "",
                        errorMessage = errText,
                        chatMessages = it.chatMessages + AiChatMessage(
                            id = "e_${System.currentTimeMillis()}",
                            isUser = false,
                            text = errText,
                            isError = true
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                val errText = "Memori tidak cukup untuk memproses lampiran."
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingChatReply = "",
                        errorMessage = errText
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Multimodal chat failed", e)
                val errText = e.localizedMessage ?: "AI gagal memproses pesan atau lampiran."
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        streamingChatReply = "",
                        errorMessage = errText,
                        chatMessages = it.chatMessages + AiChatMessage(
                            id = "e_${System.currentTimeMillis()}",
                            isUser = false,
                            text = errText,
                            isError = true
                        )
                    )
                }
            }
        }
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
        val bytes = newContent.toByteArray(Charsets.UTF_8)
        val stagedRoot = _aiState.value.stagedWorkspaceDirPath
        _aiState.update { s ->
            val updatedFiles = s.editableFiles.map { f ->
                if (f.path == currentPath) f.copy(content = newContent) else f
            }
            val updatedBin = s.workspaceBinaryFiles.toMutableMap().apply {
                put(currentPath, bytes)
            }
            s.copy(editableFiles = updatedFiles, workspaceBinaryFiles = updatedBin)
        }
        if (stagedRoot != null) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val out = File(stagedRoot, ZipAnalyzer.sanitizeZipPath(currentPath))
                    out.parentFile?.mkdirs()
                    out.writeBytes(bytes)
                }
            }
        }
        scheduleAiInlinePreview(delayMs = 450L)
    }

    fun loadZipIntoAiWorkspace(uri: Uri) {
        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _aiState.update {
                it.copy(
                    mode = AiStudioMode.EDIT_ZIP_OR_CODE,
                    errorMessage = null,
                    logs = listOf("Membaca arsip ZIP ke workspace AI via disk streaming (${profile.tier.label})...")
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
                val stagedDir = File(appContext.cacheDir, "ws_ai_staged")
                val staged = withContext(Dispatchers.IO) {
                    ZipAnalyzer.extractArchiveToDirectory(
                        context = appContext,
                        uri = uri,
                        destDir = stagedDir,
                        commonRootPrefix = analyzed.commonRootPrefix,
                        maxEditorChars = profile.maxEditorChars,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val firstFile = staged.editableFiles.firstOrNull {
                    it.path.endsWith("index.html", true) || it.path.endsWith("MainActivity.kt", true)
                }?.path ?: staged.editableFiles.firstOrNull()?.path

                val skippedNote = if (staged.skippedLargeTextCount > 0) " • ${staged.skippedLargeTextCount} file besar tetap utuh di disk" else ""
                _aiState.update {
                    it.copy(
                        workspaceLabel = analyzed.sourceName,
                        appName = analyzed.detectedAppName ?: it.appName,
                        packageName = analyzed.detectedPackageName ?: it.packageName,
                        versionName = analyzed.detectedVersionName ?: it.versionName,
                        stagedWorkspaceDirPath = staged.rootDir.absolutePath,
                        workspaceAllPaths = staged.allRelativePaths,
                        workspaceTotalBytes = staged.totalBytes,
                        workspaceBinaryFiles = emptyMap(),
                        editableFiles = staged.editableFiles,
                        selectedFilePath = firstFile,
                        aiSummary = "ZIP dimuat: ${staged.allRelativePaths.size} total file (${staged.editableFiles.size} file kode dapat diedit$skippedNote).",
                        auditState = CodeAuditUiState(isScanning = true),
                        logs = listOf("Workspace siap: ${analyzed.sourceName} (${staged.editableFiles.size} file teks$skippedNote)")
                    )
                }
                launchAiWorkspaceAudit()
                scheduleAiInlinePreview(delayMs = 0L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _aiState.update {
                    it.copy(
                        errorMessage = "Memori tidak cukup untuk memuat ZIP ke editor AI.",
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
                val currentStaged = _aiState.value.stagedWorkspaceDirPath?.let { File(it) }
                    ?: File(appContext.cacheDir, "ws_ai_staged").apply { if (exists()) deleteRecursively(); mkdirs() }
                val (fileName, diskFile, editorFile) = withContext(Dispatchers.IO) {
                    ZipAnalyzer.stageSingleDocumentToDirectory(
                        context = appContext,
                        uri = uri,
                        destDir = currentStaged,
                        maxEditorChars = profile.maxEditorChars,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val fileSize = diskFile.length()
                _aiState.update { s ->
                    val newPaths = (s.workspaceAllPaths + fileName).distinct()
                    val newList = if (editorFile != null) {
                        s.editableFiles.filterNot { it.path == fileName } + editorFile
                    } else s.editableFiles
                    val newBin = if (editorFile != null) {
                        s.workspaceBinaryFiles.toMutableMap().apply { put(fileName, editorFile.content.toByteArray(Charsets.UTF_8)) }
                    } else s.workspaceBinaryFiles
                    s.copy(
                        mode = AiStudioMode.EDIT_ZIP_OR_CODE,
                        workspaceLabel = s.workspaceLabel ?: fileName,
                        stagedWorkspaceDirPath = currentStaged.absolutePath,
                        workspaceAllPaths = newPaths,
                        workspaceTotalBytes = s.workspaceTotalBytes + fileSize,
                        workspaceBinaryFiles = newBin,
                        editableFiles = newList,
                        selectedFilePath = editorFile?.path ?: s.selectedFilePath,
                        errorMessage = null,
                        auditState = CodeAuditUiState(isScanning = true),
                        logs = s.logs + "File sumber ditambahkan: $fileName (${fileSize} byte)"
                    )
                }
                launchAiWorkspaceAudit()
                scheduleAiInlinePreview(delayMs = 0L)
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
        if (state.isGenerating || state.isBuilding || state.isStagingAttachments) return
        if (state.referencePrompt.isBlank() && state.attachments.isEmpty()) {
            _aiState.update { it.copy(errorMessage = "Tuliskan referensi aplikasi atau lampirkan foto/video/file untuk dibuat AI.") }
            return
        }

        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _aiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    aiSummary = null,
                    lastBuiltRecord = null,
                    logs = listOf("Menyiapkan referensi & lampiran (${state.attachments.size} file) untuk Gemini AI...")
                )
            }
            try {
                val mediaParts = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.prepareMediaParts(state.attachments, profile)
                }
                val aiResult = aiRepository.generateAppFromReference(
                    referencePrompt = state.referencePrompt.trim(),
                    preferredAppName = state.appName.trim(),
                    preferredPackageName = state.packageName.trim(),
                    mediaParts = mediaParts,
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

                val localAudit = aiRepository.runLocalStaticAudit(aiResult.files, binMap.keys)
                val auditStatus = when {
                    localAudit.any { d -> d.severity == DiagnosticSeverity.ERROR } -> "ERROR"
                    localAudit.isNotEmpty() -> "WARNING"
                    else -> "CLEAN"
                }

                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        isBuilding = true,
                        appName = finalAppName,
                        packageName = finalPkg,
                        workspaceLabel = "AI: $finalAppName",
                        stagedWorkspaceDirPath = null,
                        workspaceAllPaths = binMap.keys.toList(),
                        workspaceTotalBytes = binMap.values.sumOf { b -> b.size.toLong() },
                        workspaceBinaryFiles = binMap,
                        editableFiles = aiResult.files,
                        selectedFilePath = aiResult.files.firstOrNull { f -> f.path.endsWith("index.html", true) }?.path ?: aiResult.files.first().path,
                        aiSummary = aiResult.summary,
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            result = AiCodeAuditResult(
                                status = auditStatus,
                                summary = if (localAudit.isEmpty()) "Kode AI terverifikasi bebas error sintaks sebelum build."
                                else "Terdeteksi ${localAudit.size} catatan pada hasil generate AI.",
                                issues = localAudit,
                                usedAi = false
                            )
                        ),
                        logs = it.logs + "AI menghasilkan ${aiResult.files.size} file. Membuild APK siap instal..."
                    )
                }

                scheduleAiInlinePreview(delayMs = 0L)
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
        if (state.isGenerating || state.isBuilding || state.isStagingAttachments) return
        if (state.editableFiles.isEmpty()) {
            _aiState.update { it.copy(errorMessage = "Unggah ZIP atau file kode terlebih dahulu sebelum meminta edit AI.") }
            return
        }
        if (state.editInstruction.isBlank() && state.attachments.isEmpty()) {
            _aiState.update { it.copy(errorMessage = "Masukkan instruksi perbaikan atau lampirkan screenshot/file untuk AI.") }
            return
        }

        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _aiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    logs = it.logs + "Mengirim ${state.editableFiles.size} file (+${state.attachments.size} lampiran) ke AI..."
                )
            }
            try {
                val mediaParts = withContext(Dispatchers.IO) {
                    AiAttachmentProcessor.prepareMediaParts(state.attachments, profile)
                }
                val aiPatch = aiRepository.modifyWorkspaceFiles(
                    instruction = state.editInstruction.trim().ifBlank {
                        "Analisis lampiran screenshot/video/file yang diberikan dan perbaiki proyek agar sesuai."
                    },
                    projectSummary = state.workspaceLabel ?: "Workspace Kode",
                    filesContext = state.editableFiles,
                    focusedFilePath = state.selectedFilePath,
                    mediaParts = mediaParts,
                    onStreamProgress = { chars ->
                        _aiState.update { s ->
                            val base = s.logs.filterNot { l -> l.startsWith("Streaming patch:") }
                            s.copy(logs = base + "Streaming patch: $chars karakter...")
                        }
                    }
                )

                val mergedBin = state.workspaceBinaryFiles.toMutableMap()
                val mergedTextMap = state.editableFiles.associateBy { it.path }.toMutableMap()
                val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                withContext(Dispatchers.IO) {
                    for (patched in aiPatch.files) {
                        val bytes = patched.content.toByteArray(Charsets.UTF_8)
                        mergedBin[patched.path] = bytes
                        mergedTextMap[patched.path] = patched
                        if (stagedDir != null && stagedDir.exists()) {
                            val target = File(stagedDir, ZipAnalyzer.sanitizeZipPath(patched.path))
                            target.parentFile?.mkdirs()
                            target.writeBytes(bytes)
                        }
                    }
                }
                val newTextList = mergedTextMap.values.toList()

                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        workspaceAllPaths = (it.workspaceAllPaths + mergedBin.keys).distinct(),
                        workspaceBinaryFiles = mergedBin,
                        editableFiles = newTextList,
                        selectedFilePath = aiPatch.files.firstOrNull()?.path ?: it.selectedFilePath,
                        aiSummary = aiPatch.summary,
                        logs = it.logs + "AI memodifikasi ${aiPatch.files.size} file: ${aiPatch.summary}"
                    )
                }
                launchAiWorkspaceAudit()
                scheduleAiInlinePreview(delayMs = 0L)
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

    fun auditAiWorkspaceBeforeBuild() {
        launchAiWorkspaceAudit()
    }

    private fun launchAiWorkspaceAudit() {
        val snapshot = _aiState.value
        if (snapshot.editableFiles.isEmpty()) return
        aiAuditJob?.cancel()
        aiAuditJob = viewModelScope.launch {
            _aiState.update {
                it.copy(auditState = CodeAuditUiState(isScanning = true, result = it.auditState.result))
            }
            try {
                val res = aiRepository.auditSourceCode(
                    projectSummary = snapshot.workspaceLabel ?: snapshot.appName,
                    filesContext = snapshot.editableFiles,
                    allWorkspacePaths = snapshot.workspaceAllPaths.toSet() + snapshot.workspaceBinaryFiles.keys
                )
                _aiState.update { s ->
                    s.copy(
                        auditState = CodeAuditUiState(isScanning = false, result = res),
                        logs = (s.logs + "Audit Kode: ${res.summary}").takeLast(20)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        auditState = CodeAuditUiState(
                            isScanning = false,
                            errorMessage = e.localizedMessage ?: "Gagal memeriksa kode workspace."
                        )
                    )
                }
            }
        }
    }

    fun autoFixAiWorkspaceAuditIssues() {
        val issues = _aiState.value.auditState.result?.issues.orEmpty()
        val prompt = if (issues.isNotEmpty()) {
            val issueList = issues.joinToString("\n") { "- [${it.severity}] ${it.filePath} (${it.lineHint}): ${it.message}. Saran: ${it.suggestedFix}" }
            "Perbaiki semua error dan masalah berikut agar aplikasi berjalan lancar saat dikemas menjadi APK:\n$issueList"
        } else {
            "Periksa dan perbaiki seluruh bug sintaks, tag tidak tertutup, atau error runtime yang berpotensi menggagalkan APK."
        }
        _aiState.update { it.copy(editInstruction = prompt) }
        applyAiModificationToWorkspace()
    }

    fun loadZipAndAutoFixInAi() {
        val analyzed = _zipState.value.analyzedZip ?: return
        val zipIssues = _zipState.value.auditState.result?.issues.orEmpty()
        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            _aiState.update {
                it.copy(
                    mode = AiStudioMode.EDIT_ZIP_OR_CODE,
                    errorMessage = null,
                    isGenerating = true,
                    logs = listOf("Memindahkan ${analyzed.sourceName} ke AI Studio untuk perbaikan otomatis...")
                )
            }
            try {
                val stagedDir = File(appContext.cacheDir, "ws_ai_staged")
                val staged = withContext(Dispatchers.IO) {
                    ZipAnalyzer.extractArchiveToDirectory(
                        context = appContext,
                        uri = analyzed.sourceUri,
                        destDir = stagedDir,
                        commonRootPrefix = analyzed.commonRootPrefix,
                        maxEditorChars = profile.maxEditorChars,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                }
                val textFiles = staged.editableFiles
                if (textFiles.isEmpty()) {
                    _aiState.update { it.copy(isGenerating = false, errorMessage = "ZIP tidak memiliki file teks sumber untuk diperbaiki AI.") }
                    return@launch
                }

                val fixPrompt = if (zipIssues.isNotEmpty()) {
                    val details = zipIssues.joinToString("\n") { "- [${it.severity}] ${it.filePath} (${it.lineHint}): ${it.message}. Saran: ${it.suggestedFix}" }
                    "Perbaiki semua error kode berikut sebelum build APK:\n$details"
                } else {
                    "Periksa dan perbaiki potensi error sintaks, HTML/JS rusak, atau masalah build APK pada proyek ini."
                }

                _aiState.update {
                    it.copy(
                        workspaceLabel = analyzed.sourceName,
                        appName = _zipState.value.appName,
                        packageName = _zipState.value.packageName,
                        versionName = _zipState.value.versionName,
                        stagedWorkspaceDirPath = staged.rootDir.absolutePath,
                        workspaceAllPaths = staged.allRelativePaths,
                        workspaceTotalBytes = staged.totalBytes,
                        workspaceBinaryFiles = emptyMap(),
                        editableFiles = textFiles,
                        selectedFilePath = textFiles.firstOrNull { f -> f.path.endsWith("index.html", true) }?.path ?: textFiles.first().path,
                        editInstruction = fixPrompt
                    )
                }

                val aiPatch = aiRepository.modifyWorkspaceFiles(
                    instruction = fixPrompt,
                    projectSummary = analyzed.sourceName,
                    filesContext = textFiles,
                    focusedFilePath = _aiState.value.selectedFilePath,
                    onStreamProgress = { chars ->
                        _aiState.update { s ->
                            val base = s.logs.filterNot { l -> l.startsWith("Streaming patch:") }
                            s.copy(logs = base + "Streaming patch: $chars karakter...")
                        }
                    }
                )

                val mergedBin = LinkedHashMap<String, ByteArray>()
                val mergedMap = textFiles.associateBy { it.path }.toMutableMap()
                withContext(Dispatchers.IO) {
                    for (p in aiPatch.files) {
                        val bytes = p.content.toByteArray(Charsets.UTF_8)
                        mergedBin[p.path] = bytes
                        mergedMap[p.path] = p
                        val target = File(staged.rootDir, ZipAnalyzer.sanitizeZipPath(p.path))
                        target.parentFile?.mkdirs()
                        target.writeBytes(bytes)
                    }
                }
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        workspaceAllPaths = (it.workspaceAllPaths + mergedBin.keys).distinct(),
                        workspaceBinaryFiles = mergedBin,
                        editableFiles = mergedMap.values.toList(),
                        selectedFilePath = aiPatch.files.firstOrNull()?.path ?: it.selectedFilePath,
                        aiSummary = aiPatch.summary,
                        logs = it.logs + "AI memperbaiki ${aiPatch.files.size} file: ${aiPatch.summary}"
                    )
                }
                launchAiWorkspaceAudit()
                scheduleAiInlinePreview(delayMs = 0L)
                _snackbarMessage.value = "${aiPatch.files.size} file selesai diperbaiki AI!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "Gagal memperbaiki ZIP dengan AI."
                    )
                }
            }
        }
    }

    fun buildAiWorkspaceToApk() {
        val state = _aiState.value
        if (state.isBuilding || state.isGenerating || !state.hasWorkspaceFiles) return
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
        if (state.isBuilding || state.isGenerating || !state.hasWorkspaceFiles) return
        viewModelScope.launch {
            inspectAndUpdateDevice()
            _aiState.update { it.copy(isBuilding = true, errorMessage = null, lastBuiltRecord = null) }
            try {
                val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                val res = withContext(Dispatchers.IO) {
                    buildEngine.exportWorkspaceToZip(state.workspaceBinaryFiles, state.appName, stagedDir = stagedDir) { log ->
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

        val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
        val result = withContext(Dispatchers.IO) {
            buildEngine.buildWorkspaceToApk(state.workspaceBinaryFiles, spec, stagedDir = stagedDir) { log ->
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

        val builtPreviewUrl = if (result.outputFile.extension.equals("apk", true) && result.outputFile.exists()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    AppRuntimePreviewSynthesizer.stageBuiltApkForPreview(
                        context = appContext,
                        apkFile = result.outputFile,
                        fallbackAppName = spec.appName,
                        fallbackPackageName = saved.packageName,
                        fallbackVersionName = spec.versionName,
                        accentColorArgb = spec.accentColorArgb,
                        darkTheme = isDarkTheme.value,
                        destDir = File(appContext.cacheDir, "preview_ai_built")
                    )
                }.getOrNull()
            }
        } else null

        _aiState.update {
            it.copy(
                isBuilding = false,
                lastBuiltRecord = saved,
                livePreviewUrl = builtPreviewUrl ?: it.livePreviewUrl,
                livePreviewRevision = it.livePreviewRevision + 1,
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

    // --- Pre-Build & Built APK Runtime Preview ---
    fun dismissPreBuildPreview() {
        _preBuildPreview.value = null
    }

    fun previewBuiltRecord(record: BuildRecordEntity) {
        viewModelScope.launch {
            inspectAndUpdateDevice()
            try {
                val apkFile = File(record.filePath)
                if (!apkFile.exists()) {
                    _snackbarMessage.value = "File ${record.fileName} tidak ditemukan di penyimpanan."
                    return@launch
                }
                if (record.fileName.endsWith(".apk", true)) {
                    val (url, entries) = withContext(Dispatchers.IO) {
                        val stagedUrl = AppRuntimePreviewSynthesizer.stageBuiltApkForPreview(
                            context = appContext,
                            apkFile = apkFile,
                            fallbackAppName = record.appName,
                            fallbackPackageName = record.packageName,
                            fallbackVersionName = record.versionName,
                            accentColorArgb = _zipState.value.accentColorArgb,
                            darkTheme = isDarkTheme.value,
                            destDir = File(appContext.cacheDir, "preview_vault_${record.id}")
                        )
                        val zipEntries = runCatching {
                            ZipFile(apkFile).use { zf ->
                                zf.entries().asSequence().take(60).map { it.name }.toList()
                            }
                        }.getOrDefault(emptyList())
                        stagedUrl to zipEntries
                    }
                    _preBuildPreview.value = PreBuildPreviewData(
                        appName = record.appName,
                        packageName = record.packageName,
                        versionName = record.versionName,
                        versionCode = record.versionCode.toString(),
                        iconUri = null,
                        accentColorArgb = _zipState.value.accentColorArgb,
                        modeLabel = "Pratinjau APK Jadi & Berjalan",
                        previewUrl = url,
                        jsEnabled = true,
                        domStorageEnabled = true,
                        zoomEnabled = true,
                        projectedEntries = entries,
                        totalProjectedBytes = record.sizeBytes,
                        note = "Menjalankan paket APK jadi (${record.fileName})."
                    )
                } else {
                    val (url, entries) = withContext(Dispatchers.IO) {
                        val dest = File(appContext.cacheDir, "preview_vault_zip_${record.id}")
                        if (dest.exists()) dest.deleteRecursively()
                        dest.mkdirs()
                        val entryNames = mutableListOf<String>()
                        ZipFile(apkFile).use { zf ->
                            val e = zf.entries()
                            while (e.hasMoreElements()) {
                                val entry = e.nextElement()
                                if (entry.isDirectory) continue
                                val clean = ZipAnalyzer.sanitizeZipPath(entry.name)
                                if (clean.isEmpty()) continue
                                entryNames.add(clean)
                                if (entry.size in 0..2_000_000L) {
                                    val out = File(dest, clean).canonicalFile
                                    if (out.path.startsWith(dest.canonicalFile.path + File.separator)) {
                                        out.parentFile?.mkdirs()
                                        zf.getInputStream(entry).use { inp ->
                                            out.outputStream().use { fos -> inp.copyTo(fos) }
                                        }
                                    }
                                }
                            }
                        }
                        val stagedUrl = stagePreviewFiles(
                            previewDir = File(appContext.cacheDir, "preview_vault_zip_out_${record.id}"),
                            stagedDir = dest,
                            entries = emptyMap(),
                            appTitle = record.appName,
                            packageName = record.packageName,
                            versionName = record.versionName,
                            accentColorArgb = _zipState.value.accentColorArgb
                        )
                        stagedUrl to entryNames.take(60)
                    }
                    _preBuildPreview.value = PreBuildPreviewData(
                        appName = record.appName,
                        packageName = record.packageName,
                        versionName = record.versionName,
                        versionCode = record.versionCode.toString(),
                        iconUri = null,
                        accentColorArgb = _zipState.value.accentColorArgb,
                        modeLabel = "Pratinjau Output ${record.buildType}",
                        previewUrl = url,
                        jsEnabled = true,
                        domStorageEnabled = true,
                        zoomEnabled = true,
                        projectedEntries = entries,
                        totalProjectedBytes = record.sizeBytes
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbarMessage.value = e.localizedMessage ?: "Gagal membuka preview APK."
            }
        }
    }

    fun openZipPreBuildPreview() {
        val state = _zipState.value
        val built = state.lastBuiltRecord
        if (built != null && built.fileName.endsWith(".apk", true) && File(built.filePath).exists()) {
            previewBuiltRecord(built)
            return
        }
        val analyzed = state.analyzedZip
        val hasWorkspace = state.hasWorkspaceFiles
        if (analyzed == null && !hasWorkspace) return
        viewModelScope.launch {
            val profile = inspectAndUpdateDevice()
            try {
                val (previewUrl, projectedPaths, totalSize) = withContext(Dispatchers.IO) {
                    val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                        ?: if (analyzed != null) {
                            val dir = File(appContext.cacheDir, "ws_zip_staged")
                            ZipAnalyzer.extractArchiveToDirectory(
                                context = appContext,
                                uri = analyzed.sourceUri,
                                destDir = dir,
                                commonRootPrefix = analyzed.commonRootPrefix,
                                maxEditorChars = profile.maxEditorChars,
                                bufferSizeBytes = profile.ioBufferBytes
                            ).rootDir
                        } else null

                    val resolvedAppName = state.appName.ifBlank { analyzed?.sourceName ?: "Zip App" }
                    val resolvedPkg = buildEngine.sanitizePackageName(state.packageName)
                    val url = stagePreviewFiles(
                        previewDir = File(appContext.cacheDir, "preview_zip"),
                        stagedDir = stagedDir,
                        entries = state.workspaceBinaryFiles,
                        appTitle = resolvedAppName,
                        packageName = resolvedPkg,
                        versionName = state.versionName,
                        accentColorArgb = state.accentColorArgb
                    )
                    val pathList = (state.workspaceAllPaths + state.workspaceBinaryFiles.keys)
                        .ifEmpty { analyzed?.entriesPreview?.map { it.path }.orEmpty() }
                        .distinct()
                    val coreApkEntries = if (analyzed?.kind == RawZipKind.RAW_APK_BUNDLE && !hasWorkspace) {
                        pathList.take(50)
                    } else {
                        listOf(
                            "AndroidManifest.xml",
                            "resources.arsc",
                            "classes.dex",
                            "res/drawable/ic_app.png"
                        ) + pathList.take(40).map { "assets/webapp/$it" }
                    }
                    val size = maxOf(state.workspaceTotalBytes, analyzed?.totalUncompressedBytes ?: 0L)
                        .takeIf { it > 0L } ?: state.workspaceBinaryFiles.values.sumOf { it.size.toLong() }
                    Triple(url, coreApkEntries, size)
                }

                _preBuildPreview.value = PreBuildPreviewData(
                    appName = state.appName.ifBlank { "Zip App" },
                    packageName = buildEngine.sanitizePackageName(state.packageName),
                    versionName = state.versionName,
                    versionCode = state.versionCode,
                    iconUri = state.iconUri,
                    accentColorArgb = state.accentColorArgb,
                    modeLabel = "Pratinjau Aplikasi (Siap Build)",
                    previewUrl = previewUrl,
                    jsEnabled = state.javaScriptEnabled,
                    domStorageEnabled = state.domStorageEnabled,
                    zoomEnabled = state.zoomEnabled,
                    projectedEntries = projectedPaths,
                    totalProjectedBytes = totalSize
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _snackbarMessage.value = "Memori penuh saat menyiapkan preview APK."
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal membuka preview APK."
            }
        }
    }

    fun openWebPreBuildPreview() {
        val state = _webState.value
        val normalizedUrl = buildEngine.normalizeUrl(state.targetUrl.ifBlank { "https://example.com" })
        val projected = when (state.mode) {
            WebBuildMode.WEB_TO_APK -> listOf(
                "AndroidManifest.xml",
                "resources.arsc",
                "classes.dex",
                "res/drawable/ic_app.png",
                "META-INF/MANIFEST.MF"
            )
            WebBuildMode.WEB_TO_GRADLE_ZIP -> listOf(
                "settings.gradle.kts",
                "app/build.gradle.kts",
                "app/src/main/AndroidManifest.xml",
                "app/src/main/java/.../MainActivity.kt",
                ".github/workflows/build-apk.yml"
            )
            WebBuildMode.WEB_TO_OFFLINE_ZIP -> listOf(
                "index.html",
                "manifest.json",
                "assets/res_*"
            )
        }
        _preBuildPreview.value = PreBuildPreviewData(
            appName = state.appName.ifBlank { "Web App" },
            packageName = buildEngine.sanitizePackageName(state.packageName),
            versionName = state.versionName,
            versionCode = state.versionCode,
            iconUri = state.iconUri,
            accentColorArgb = state.accentColorArgb,
            modeLabel = when (state.mode) {
                WebBuildMode.WEB_TO_APK -> "Pratinjau Web → APK"
                WebBuildMode.WEB_TO_GRADLE_ZIP -> "Pratinjau Web → Gradle"
                WebBuildMode.WEB_TO_OFFLINE_ZIP -> "Pratinjau Web → Offline"
            },
            previewUrl = normalizedUrl,
            jsEnabled = state.javaScriptEnabled,
            domStorageEnabled = state.domStorageEnabled,
            zoomEnabled = state.zoomEnabled,
            projectedEntries = projected
        )
    }

    fun openAiPreBuildPreview() {
        val state = _aiState.value
        val built = state.lastBuiltRecord
        if (built != null && built.fileName.endsWith(".apk", true) && File(built.filePath).exists()) {
            previewBuiltRecord(built)
            return
        }
        if (!state.hasWorkspaceFiles) return
        viewModelScope.launch {
            inspectAndUpdateDevice()
            try {
                val (previewUrl, projectedPaths, totalSize) = withContext(Dispatchers.IO) {
                    val stagedDir = state.stagedWorkspaceDirPath?.let { File(it) }
                    val resolvedPkg = buildEngine.sanitizePackageName(state.packageName)
                    val url = stagePreviewFiles(
                        previewDir = File(appContext.cacheDir, "preview_ai"),
                        stagedDir = stagedDir,
                        entries = state.workspaceBinaryFiles,
                        appTitle = state.appName.ifBlank { "AI App" },
                        packageName = resolvedPkg,
                        versionName = state.versionName,
                        accentColorArgb = state.accentColorArgb
                    )
                    val pathList = (state.workspaceAllPaths + state.workspaceBinaryFiles.keys).distinct()
                    val entries = listOf(
                        "AndroidManifest.xml",
                        "resources.arsc",
                        "classes.dex",
                        "res/drawable/ic_app.png"
                    ) + pathList.take(40).map { "assets/webapp/$it" }
                    val size = state.workspaceTotalBytes.takeIf { it > 0L }
                        ?: state.workspaceBinaryFiles.values.sumOf { it.size.toLong() }
                    Triple(url, entries, size)
                }
                _preBuildPreview.value = PreBuildPreviewData(
                    appName = state.appName.ifBlank { "AI App" },
                    packageName = buildEngine.sanitizePackageName(state.packageName),
                    versionName = state.versionName,
                    versionCode = state.versionCode,
                    iconUri = null,
                    accentColorArgb = state.accentColorArgb,
                    modeLabel = "Pratinjau Aplikasi AI (Siap Build)",
                    previewUrl = previewUrl,
                    jsEnabled = true,
                    domStorageEnabled = true,
                    zoomEnabled = true,
                    projectedEntries = projectedPaths,
                    totalProjectedBytes = totalSize
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: OutOfMemoryError) {
                System.gc()
                inspectAndUpdateDevice()
                _snackbarMessage.value = "Memori penuh saat menyiapkan preview."
            } catch (e: Exception) {
                _snackbarMessage.value = e.message ?: "Gagal membuka preview workspace."
            }
        }
    }

    fun refreshAiLivePreview() {
        scheduleAiInlinePreview(delayMs = 0L)
    }

    fun refreshZipLivePreview() {
        val state = _zipState.value
        val built = state.lastBuiltRecord
        if (built != null && built.fileName.endsWith(".apk", true) && File(built.filePath).exists()) {
            viewModelScope.launch {
                val url = withContext(Dispatchers.IO) {
                    runCatching {
                        AppRuntimePreviewSynthesizer.stageBuiltApkForPreview(
                            context = appContext,
                            apkFile = File(built.filePath),
                            fallbackAppName = built.appName,
                            fallbackPackageName = built.packageName,
                            fallbackVersionName = built.versionName,
                            accentColorArgb = state.accentColorArgb,
                            darkTheme = isDarkTheme.value,
                            destDir = File(appContext.cacheDir, "preview_zip_built")
                        )
                    }.getOrNull()
                }
                if (url != null) {
                    _zipState.update { it.copy(livePreviewUrl = url, livePreviewRevision = it.livePreviewRevision + 1) }
                }
            }
            return
        }
        if (state.hasWorkspaceFiles) {
            scheduleZipWorkspacePreview(delayMs = 0L)
            return
        }
        val analyzed = state.analyzedZip ?: return
        stageZipInlinePreview(analyzed, inspectAndUpdateDevice())
    }

    private fun scheduleZipWorkspacePreview(delayMs: Long) {
        zipPreviewStageJob?.cancel()
        zipPreviewStageJob = viewModelScope.launch {
            if (delayMs > 0L) kotlinx.coroutines.delay(delayMs)
            val snap = _zipState.value
            if (!snap.hasWorkspaceFiles) return@launch
            try {
                val url = withContext(Dispatchers.IO) {
                    val stagedDir = snap.stagedWorkspaceDirPath?.let { File(it) }
                    stagePreviewFiles(
                        previewDir = File(appContext.cacheDir, "preview_zip_inline"),
                        stagedDir = stagedDir,
                        entries = snap.workspaceBinaryFiles,
                        appTitle = snap.appName.ifBlank { "Zip App" },
                        packageName = buildEngine.sanitizePackageName(snap.packageName),
                        versionName = snap.versionName,
                        accentColorArgb = snap.accentColorArgb
                    )
                }
                _zipState.update {
                    it.copy(
                        livePreviewUrl = url,
                        livePreviewRevision = it.livePreviewRevision + 1
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep prior live preview if staging fails
            }
        }
    }

    private fun scheduleAiInlinePreview(delayMs: Long) {
        aiPreviewStageJob?.cancel()
        aiPreviewStageJob = viewModelScope.launch {
            if (delayMs > 0L) kotlinx.coroutines.delay(delayMs)
            val snap = _aiState.value
            if (!snap.hasWorkspaceFiles) return@launch
            try {
                val url = withContext(Dispatchers.IO) {
                    val stagedDir = snap.stagedWorkspaceDirPath?.let { File(it) }
                    stagePreviewFiles(
                        previewDir = File(appContext.cacheDir, "preview_ai_inline"),
                        stagedDir = stagedDir,
                        entries = snap.workspaceBinaryFiles,
                        appTitle = snap.appName.ifBlank { "AI App" },
                        packageName = buildEngine.sanitizePackageName(snap.packageName),
                        versionName = snap.versionName,
                        accentColorArgb = snap.accentColorArgb
                    )
                }
                _aiState.update {
                    it.copy(
                        livePreviewUrl = url,
                        livePreviewRevision = it.livePreviewRevision + 1
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep previous valid inline preview if transient staging fails
            }
        }
    }

    private fun stageZipInlinePreview(analyzed: AnalyzedZip, profile: DeviceProfile) {
        if (_zipState.value.hasWorkspaceFiles) {
            scheduleZipWorkspacePreview(delayMs = 0L)
            return
        }
        zipPreviewStageJob?.cancel()
        zipPreviewStageJob = viewModelScope.launch {
            try {
                val url = withContext(Dispatchers.IO) {
                    val dir = File(appContext.cacheDir, "ws_zip_staged")
                    val staged = ZipAnalyzer.extractArchiveToDirectory(
                        context = appContext,
                        uri = analyzed.sourceUri,
                        destDir = dir,
                        commonRootPrefix = analyzed.commonRootPrefix,
                        maxEditorChars = profile.maxEditorChars,
                        bufferSizeBytes = profile.ioBufferBytes
                    )
                    val snap = _zipState.value
                    stagePreviewFiles(
                        previewDir = File(appContext.cacheDir, "preview_zip_inline"),
                        stagedDir = staged.rootDir,
                        entries = emptyMap(),
                        appTitle = snap.appName,
                        packageName = buildEngine.sanitizePackageName(snap.packageName),
                        versionName = snap.versionName,
                        accentColorArgb = snap.accentColorArgb
                    )
                }
                _zipState.update {
                    it.copy(
                        livePreviewUrl = url,
                        livePreviewRevision = it.livePreviewRevision + 1
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Silent fallback to modal/placeholder if archive cannot be staged inline
            }
        }
    }

    private fun stagePreviewFiles(
        previewDir: File,
        stagedDir: File?,
        entries: Map<String, ByteArray>,
        appTitle: String,
        packageName: String = "com.forge.app",
        versionName: String = "1.0.0",
        accentColorArgb: Int = 0xFF00B884.toInt()
    ): String {
        val textSamples = LinkedHashMap<String, String>()
        val sampleExts = setOf("kt", "java", "xml", "json", "tsx", "jsx", "ts", "js", "dart", "css", "html", "py")
        for ((rawPath, bytes) in entries) {
            val clean = ZipAnalyzer.sanitizeZipPath(rawPath)
            val ext = clean.substringAfterLast('.', "").lowercase()
            if (ext in sampleExts && bytes.size <= 80_000) {
                textSamples[clean] = bytes.toString(Charsets.UTF_8)
            }
        }

        if (stagedDir != null && stagedDir.exists() && stagedDir.isDirectory) {
            val canonicalStaged = stagedDir.canonicalFile
            for ((rawPath, bytes) in entries) {
                val cleanPath = ZipAnalyzer.sanitizeZipPath(rawPath)
                if (cleanPath.isEmpty()) continue
                val target = File(canonicalStaged, cleanPath).canonicalFile
                if (!target.path.startsWith(canonicalStaged.path + File.separator)) continue
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
            }

            val allDiskRelPaths = canonicalStaged.walkTopDown()
                .filter { it.isFile }
                .map {
                    it.canonicalFile.path
                        .removePrefix(canonicalStaged.path)
                        .trimStart(File.separatorChar)
                        .replace(File.separatorChar, '/')
                }
                .toList()

            val pickedRel = AppRuntimePreviewSynthesizer.findBestRunnableHtml(allDiskRelPaths)
            if (pickedRel != null) {
                val htmlFile = File(canonicalStaged, pickedRel)
                val htmlText = if (htmlFile.exists() && htmlFile.length() <= 256_000L) {
                    runCatching { htmlFile.readText(Charsets.UTF_8) }.getOrDefault("")
                } else ""
                if (htmlText.isBlank() || !AppRuntimePreviewSynthesizer.isUncompiledSpaTemplate(htmlText)) {
                    return "file://${htmlFile.absolutePath}"
                }
            }

            if (previewDir.exists()) previewDir.deleteRecursively()
            previewDir.mkdirs()
            val runtimeHtml = AppRuntimePreviewSynthesizer.synthesizeRunnableHtml(
                appName = appTitle,
                packageName = packageName,
                versionName = versionName,
                accentColorArgb = accentColorArgb,
                darkTheme = isDarkTheme.value,
                inMemoryTexts = textSamples,
                stagedDir = canonicalStaged
            )
            val outFile = File(previewDir, "index.html").apply { writeText(runtimeHtml, Charsets.UTF_8) }
            return "file://${outFile.absolutePath}"
        }

        if (previewDir.exists()) previewDir.deleteRecursively()
        previewDir.mkdirs()
        val canonicalRoot = previewDir.canonicalFile

        for ((rawPath, bytes) in entries) {
            val cleanPath = ZipAnalyzer.sanitizeZipPath(rawPath)
            if (cleanPath.isEmpty()) continue
            val target = File(canonicalRoot, cleanPath).canonicalFile
            if (!target.path.startsWith(canonicalRoot.path + File.separator)) continue
            target.parentFile?.mkdirs()
            target.writeBytes(bytes)
        }

        val entryRel = AppRuntimePreviewSynthesizer.findBestRunnableHtml(
            entries.keys.map { ZipAnalyzer.sanitizeZipPath(it) }
        )
        if (entryRel != null) {
            val htmlFile = File(canonicalRoot, entryRel)
            val htmlText = if (htmlFile.exists() && htmlFile.length() <= 256_000L) {
                runCatching { htmlFile.readText(Charsets.UTF_8) }.getOrDefault("")
            } else ""
            if (htmlText.isBlank() || !AppRuntimePreviewSynthesizer.isUncompiledSpaTemplate(htmlText)) {
                return "file://${htmlFile.absolutePath}"
            }
        }

        val runtimeHtml = AppRuntimePreviewSynthesizer.synthesizeRunnableHtml(
            appName = appTitle,
            packageName = packageName,
            versionName = versionName,
            accentColorArgb = accentColorArgb,
            darkTheme = isDarkTheme.value,
            inMemoryTexts = textSamples,
            stagedDir = null
        )
        val outFile = File(canonicalRoot, "index.html").apply { writeText(runtimeHtml, Charsets.UTF_8) }
        return "file://${outFile.absolutePath}"
    }

    // --- Unified Store (GitHub Terpercaya, Shizuku Store, Play Store, APK Mod) ---
    fun syncStoreCatalog(force: Boolean = true) {
        if (storeSyncJob?.isActive == true) return
        storeSyncJob = viewModelScope.launch {
            _storeState.update { it.copy(isSyncing = true, statusNote = if (force) "Menyinkronkan rilis terbaru..." else null) }
            try {
                val res = storeRepository.syncDailyCatalog(_storeState.value.items)
                prefs.setStoreLastSyncMillis(res.syncedAtMillis)
                _storeState.update {
                    it.copy(
                        items = res.items,
                        isSyncing = false,
                        lastSyncedAtMillis = res.syncedAtMillis,
                        statusNote = res.errorNote ?: "${res.updatedCount} aplikasi diperbarui hari ini"
                    )
                }
                if (force) {
                    _snackbarMessage.value = "Katalog Store diperbarui (${res.updatedCount} rilis terbaru)."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _storeState.update {
                    it.copy(
                        isSyncing = false,
                        statusNote = e.localizedMessage ?: "Gagal menyinkronkan katalog."
                    )
                }
            }
        }
    }

    fun selectStoreChannel(channel: StoreChannel?) {
        _storeState.update { it.copy(selectedChannel = channel) }
    }

    fun selectStoreCategory(category: StoreCategory?) {
        _storeState.update { it.copy(selectedCategory = category) }
    }

    fun updateStoreSearch(query: String) {
        _storeState.update {
            it.copy(
                searchQuery = query,
                searchResults = if (query.isBlank()) emptyList() else it.searchResults
            )
        }
    }

    fun searchGithubLive() {
        val q = _storeState.value.searchQuery.trim()
        if (q.length < 2) return
        viewModelScope.launch {
            _storeState.update { it.copy(isSearchingGithub = true) }
            try {
                val found = storeRepository.searchStoreLive(q)
                _storeState.update {
                    it.copy(
                        isSearchingGithub = false,
                        searchResults = found,
                        statusNote = if (found.isEmpty()) "Tidak ada APK cocok di F-Droid/GitHub untuk \"$q\"." else "Ditemukan ${found.size} APK siap pasang (F-Droid & GitHub)"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _storeState.update {
                    it.copy(
                        isSearchingGithub = false,
                        statusNote = "Pencarian live gagal: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun downloadAndInstallStoreApp(
        item: StoreAppItem,
        onApkReadyToInstall: (BuildRecordEntity) -> Unit
    ) {
        if (_storeState.value.downloadingAppId != null) return
        viewModelScope.launch {
            _storeState.update { it.copy(downloadingAppId = item.id, downloadProgress = 0.04f) }
            try {
                val downloadResult = storeRepository.downloadApkToLocal(item) { prog ->
                    _storeState.update { it.copy(downloadProgress = prog) }
                }
                val downloadedFile = downloadResult.file
                val resolvedItem = downloadResult.resolvedItem
                val size = downloadedFile.length()
                val transientRecord = BuildRecordEntity(
                    appName = resolvedItem.name,
                    packageName = resolvedItem.packageId.ifBlank { "com.store.app" },
                    versionName = resolvedItem.version.removePrefix("v"),
                    versionCode = 1,
                    buildType = resolvedItem.channel.badge,
                    sourceLabel = resolvedItem.githubRepo ?: resolvedItem.fdroidPackageId ?: resolvedItem.channel.title,
                    filePath = downloadedFile.absolutePath,
                    fileName = downloadedFile.name,
                    sizeBytes = size,
                    entryCount = 0,
                    sha256Hex = downloadResult.sha256Hex,
                    createdAtMillis = System.currentTimeMillis()
                )

                _storeState.update { state ->
                    state.copy(
                        items = state.items.map { if (it.id == resolvedItem.id) resolvedItem else it },
                        downloadingAppId = null,
                        downloadProgress = 0f
                    )
                }
                onApkReadyToInstall(transientRecord)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _storeState.update { it.copy(downloadingAppId = null, downloadProgress = 0f) }
                _snackbarMessage.value = e.localizedMessage ?: "Gagal mengunduh APK ${item.name}."
            }
        }
    }

    fun showAiMessage(message: String) {
        _snackbarMessage.value = message
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            File(appContext.cacheDir, "ai_attachments").deleteRecursively()
            File(appContext.cacheDir, "ws_zip_staged").deleteRecursively()
            File(appContext.cacheDir, "ws_ai_staged").deleteRecursively()
            File(appContext.cacheDir, "store_downloads").deleteRecursively()
        }
    }
}
