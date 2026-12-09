package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiCreditUiState
import com.example.data.BuildRecordEntity
import com.example.engine.RawZipKind
import com.example.ui.ZipBuildStudioMode
import com.example.ui.ZipBuilderUiState
import com.example.ui.components.AttachmentToolbarRow
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.CodeAuditGlassCard
import com.example.ui.components.CollapsibleAdvancedConfigCard
import com.example.ui.components.GlassCard
import com.example.ui.components.InlinePhonePreviewStudioCard
import com.example.ui.components.MinimalScreenHeader
import com.example.ui.components.MinimalSegmentedSwitch
import com.example.ui.components.MultimodalChatSection
import com.example.ui.components.RealTimeCreditStrip
import com.example.ui.components.SegmentedTabOption
import com.example.ui.components.WorkspaceCodeEditorPane
import com.example.ui.components.formatBytes
import com.example.ui.components.rememberMultimodalAttachmentHandlers
import com.example.ui.theme.MonoFontFamily
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZipBuilderScreen(
    state: ZipBuilderUiState,
    creditState: AiCreditUiState,
    onOpenCreditMonitor: () -> Unit,
    onSetMode: (ZipBuildStudioMode) -> Unit,
    onZipUriPicked: (Uri) -> Unit,
    onSourceFilePicked: (Uri) -> Unit,
    onCreateSampleZip: () -> Unit,
    onSelectFile: (String) -> Unit,
    onUpdateFileContent: (String) -> Unit,
    onAiInstructionChange: (String) -> Unit,
    onApplyAiEdit: () -> Unit,
    onReferencePromptChange: (String) -> Unit,
    onGenerateAndBuildAi: () -> Unit,
    onChatInputChange: (String) -> Unit,
    onSendChatMessage: () -> Unit,
    onClearChatHistory: () -> Unit,
    onPromoteChatToReference: (String) -> Unit,
    onAddAttachments: (List<Uri>) -> Unit,
    onAddCameraPhoto: (File) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onClearAttachments: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    onRefreshLivePreview: () -> Unit,
    onPreviewApkClick: () -> Unit,
    onAuditZip: () -> Unit,
    onAutoFixZip: () -> Unit,
    onExportWorkspaceZip: () -> Unit,
    onUpdateFields: (
        appName: String?,
        packageName: String?,
        versionName: String?,
        versionCode: String?,
        iconUri: Uri?,
        clearIcon: Boolean,
        accentColorArgb: Int?,
        jsEnabled: Boolean?,
        domEnabled: Boolean?,
        zoomEnabled: Boolean?
    ) -> Unit,
    onBuildApk: (exportGradleOnly: Boolean) -> Unit,
    onSaveRecord: (BuildRecordEntity) -> Unit,
    onShareRecord: (BuildRecordEntity) -> Unit,
    onInspectRecord: (BuildRecordEntity) -> Unit,
    onOpenApk: (BuildRecordEntity) -> Unit,
    onPreviewRecord: (BuildRecordEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val handlers = rememberMultimodalAttachmentHandlers(
        onAddAttachments = onAddAttachments,
        onAddCameraPhoto = onAddCameraPhoto,
        onNotifyMessage = onNotifyMessage
    )

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onZipUriPicked(uri)
    }

    val codeFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSourceFilePicked(uri)
    }

    var showFileList by remember { mutableStateOf(false) }
    val busy = state.isBuilding || state.isAnalyzing || state.isAiGenerating || state.isStagingAttachments
    val hasProject = state.analyzedZip != null || state.hasWorkspaceFiles

    val builderFormPane: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MinimalScreenHeader(
                title = stringResource(R.string.zip_hero_title),
                subtitle = stringResource(R.string.zip_hero_desc)
            )

            RealTimeCreditStrip(
                state = creditState,
                onClick = onOpenCreditMonitor
            )

            MinimalSegmentedSwitch(
                options = listOf(
                    SegmentedTabOption(ZipBuildStudioMode.ZIP_AND_AI_EDIT, stringResource(R.string.zip_tab_edit), Icons.Default.FolderZip, "chip_zip_edit"),
                    SegmentedTabOption(ZipBuildStudioMode.AI_GENERATE_APK, stringResource(R.string.zip_tab_ai_build), Icons.Default.AutoAwesome, "chip_zip_ai_build"),
                    SegmentedTabOption(ZipBuildStudioMode.AI_CHAT, stringResource(R.string.zip_tab_chat), Icons.Default.ChatBubbleOutline, "chip_zip_chat")
                ),
                selected = state.builderMode,
                onSelect = onSetMode
            )

            when (state.builderMode) {
                ZipBuildStudioMode.ZIP_AND_AI_EDIT -> {
                    GlassCard(elevated = true) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    zipPickerLauncher.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/x-zip-compressed",
                                            "application/octet-stream",
                                            "*/*"
                                        )
                                    )
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pick_zip_button")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_pick_zip))
                            }

                            OutlinedButton(
                                onClick = {
                                    codeFilePickerLauncher.launch(arrayOf("text/*", "application/json", "application/xml", "*/*"))
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pick_zip_source_file_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_upload_source_file))
                            }

                            OutlinedButton(
                                onClick = onCreateSampleZip,
                                enabled = !busy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("create_sample_zip_button")
                            ) {
                                Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_create_sample_web_zip))
                            }
                        }

                        state.analyzedZip?.let { analyzed ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            analyzed.sourceName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                analyzed.kind.labelId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        "${analyzed.totalFiles} file • ${formatBytes(analyzed.totalUncompressedBytes)}" +
                                            (analyzed.entryHtmlPath?.let { " • $it" } ?: ""),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    TextButton(
                                        onClick = { showFileList = !showFileList },
                                        modifier = Modifier.testTag("toggle_zip_entries")
                                    ) {
                                        Icon(
                                            if (showFileList) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (showFileList) "Tutup Struktur" else "Lihat Struktur (${analyzed.entriesPreview.size})")
                                    }

                                    AnimatedVisibility(visible = showFileList) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            analyzed.entriesPreview.take(18).forEach { e ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        e.path,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        formatBytes(e.sizeBytes),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.editableFiles.isNotEmpty()) {
                            OutlinedTextField(
                                value = state.aiInstruction,
                                onValueChange = onAiInstructionChange,
                                label = { Text("Edit / Perbaiki ZIP dengan AI") },
                                placeholder = { Text("Contoh: Ubah warna tombol, tambah fitur, atau lampirkan screenshot error...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("zip_ai_instruction_input")
                            )

                            AttachmentToolbarRow(
                                attachments = state.attachments,
                                isStaging = state.isStagingAttachments,
                                busy = busy,
                                handlers = handlers,
                                onRemoveAttachment = onRemoveAttachment,
                                onClearAttachments = onClearAttachments,
                                testTag = "zip_edit_attach_plus_button"
                            )

                            Button(
                                onClick = onApplyAiEdit,
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("zip_apply_ai_edit_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (state.isAiGenerating) "AI Sedang Mengedit..."
                                    else stringResource(R.string.btn_ai_modify_files)
                                )
                            }
                        }
                    }
                }

                ZipBuildStudioMode.AI_GENERATE_APK -> {
                    GlassCard(elevated = true) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "Kasir UMKM" to "Aplikasi kasir UMKM lengkap dengan daftar produk, keranjang belanja, hitung total & kembalian otomatis, serta struk digital.",
                                "Catatan & To-Do" to "Aplikasi catatan harian dan to-do list modern tema gelap dengan kategori, pencarian, dan simpan otomatis di localStorage.",
                                "Kuis Interaktif" to "Game kuis pengetahuan umum dengan skor, timer per soal, efek umpan balik warna, dan papan ringkasan hasil."
                            ).forEach { (label, prompt) ->
                                AssistChip(
                                    onClick = { onReferencePromptChange(prompt) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = state.aiReferencePrompt,
                            onValueChange = onReferencePromptChange,
                            label = { Text("Referensi aplikasi yang mau dibuat di Build") },
                            placeholder = { Text("Tulis deskripsi atau lampirkan screenshot UI, video, PDF, atau ZIP...") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("zip_ai_reference_input")
                        )

                        AttachmentToolbarRow(
                            attachments = state.attachments,
                            isStaging = state.isStagingAttachments,
                            busy = busy,
                            handlers = handlers,
                            onRemoveAttachment = onRemoveAttachment,
                            onClearAttachments = onClearAttachments,
                            testTag = "zip_ref_attach_plus_button"
                        )

                        Button(
                            onClick = onGenerateAndBuildAi,
                            enabled = !busy,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("zip_ai_generate_apk_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isAiGenerating) "AI Sedang Merancang Kode..."
                                else if (state.isBuilding) "Membangun APK..."
                                else stringResource(R.string.btn_ai_generate_apk),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                ZipBuildStudioMode.AI_CHAT -> {
                    MultimodalChatSection(
                        chatInput = state.chatInput,
                        chatMessages = state.chatMessages,
                        streamingReply = state.streamingChatReply,
                        attachments = state.attachments,
                        isGenerating = state.isAiGenerating,
                        isStagingAttachments = state.isStagingAttachments,
                        busy = busy,
                        onChatInputChange = onChatInputChange,
                        onSendChat = onSendChatMessage,
                        onClearChat = onClearChatHistory,
                        onCopyText = { txt ->
                            clipboard.setText(AnnotatedString(txt))
                            onNotifyMessage("Teks AI disalin.")
                        },
                        onPromoteToApk = onPromoteChatToReference,
                        handlers = handlers,
                        onRemoveAttachment = onRemoveAttachment,
                        onClearAttachments = onClearAttachments,
                        tagPrefix = "zip"
                    )
                }
            }

            if (hasProject) {
                CodeAuditGlassCard(
                    auditState = state.auditState,
                    onRunScan = onAuditZip,
                    onAutoFixWithAi = if (state.analyzedZip?.kind != RawZipKind.RAW_APK_BUNDLE && state.editableFiles.isNotEmpty()) onAutoFixZip else null,
                    isBusy = busy,
                    scanButtonTag = "scan_zip_ai_button",
                    fixButtonTag = "fix_zip_ai_button"
                )

                if (state.analyzedZip?.kind != RawZipKind.RAW_APK_BUNDLE) {
                    CollapsibleAdvancedConfigCard(
                        appName = state.appName,
                        packageName = state.packageName,
                        versionName = state.versionName,
                        versionCode = state.versionCode,
                        iconUri = state.iconUri,
                        accentColorArgb = state.accentColorArgb,
                        jsEnabled = state.javaScriptEnabled,
                        domStorageEnabled = state.domStorageEnabled,
                        zoomEnabled = state.zoomEnabled,
                        onAppNameChange = { onUpdateFields(it, null, null, null, state.iconUri, false, null, null, null, null) },
                        onPackageNameChange = { onUpdateFields(null, it, null, null, state.iconUri, false, null, null, null, null) },
                        onVersionNameChange = { onUpdateFields(null, null, it, null, state.iconUri, false, null, null, null, null) },
                        onVersionCodeChange = { onUpdateFields(null, null, null, it, state.iconUri, false, null, null, null, null) },
                        onIconSelected = { uri ->
                            onUpdateFields(null, null, null, null, uri, uri == null, null, null, null, null)
                        },
                        onAccentSelected = { color ->
                            onUpdateFields(null, null, null, null, null, true, color, null, null, null)
                        },
                        onJsChange = { onUpdateFields(null, null, null, null, state.iconUri, false, null, it, null, null) },
                        onDomChange = { onUpdateFields(null, null, null, null, state.iconUri, false, null, null, it, null) },
                        onZoomChange = { onUpdateFields(null, null, null, null, state.iconUri, false, null, null, null, it) }
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { onBuildApk(false) },
                        enabled = !busy,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("build_zip_apk_button")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.btn_build_apk), fontWeight = FontWeight.Bold)
                    }

                    if (state.hasWorkspaceFiles) {
                        OutlinedButton(
                            onClick = onExportWorkspaceZip,
                            enabled = !busy,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("zip_export_workspace_button")
                        ) {
                            Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_export_workspace_zip))
                        }
                    }

                    if (state.analyzedZip?.kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
                        FilledTonalButton(
                            onClick = { onBuildApk(true) },
                            enabled = !busy,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("export_gradle_zip_button")
                        ) {
                            Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.btn_export_gradle_zip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            BuildConsoleCard(
                logs = state.logs,
                isBuilding = state.isBuilding || state.isAnalyzing || (state.builderMode != ZipBuildStudioMode.AI_CHAT && state.isAiGenerating),
                errorMessage = state.errorMessage
            )

            state.lastBuiltRecord?.let { rec ->
                BuildSuccessResultCard(
                    record = rec,
                    onSaveAs = onSaveRecord,
                    onShare = onShareRecord,
                    onInspect = onInspectRecord,
                    onOpenApk = onOpenApk,
                    onPreviewApk = onPreviewRecord
                )
            }
        }
    }

    val previewPane: @Composable (Boolean) -> Unit = { fillHeight ->
        val actionLabel = when {
            state.lastBuiltRecord != null -> "Pasang"
            hasProject -> "Build"
            else -> null
        }
        InlinePhonePreviewStudioCard(
            appName = state.appName,
            packageName = state.packageName,
            versionName = state.versionName,
            iconUri = state.iconUri,
            accentColorArgb = state.accentColorArgb,
            previewUrl = state.livePreviewUrl,
            previewRevision = state.livePreviewRevision,
            jsEnabled = state.javaScriptEnabled,
            domStorageEnabled = state.domStorageEnabled,
            zoomEnabled = state.zoomEnabled,
            isBuiltApkReady = state.lastBuiltRecord != null,
            codeTabLabel = "Kode",
            actionButtonLabel = actionLabel,
            onActionButtonClick = {
                val built = state.lastBuiltRecord
                if (built != null) {
                    onOpenApk(built)
                } else if (hasProject) {
                    onBuildApk(false)
                }
            },
            onRefreshStage = onRefreshLivePreview,
            onExpandFullscreen = onPreviewApkClick,
            fillPaneHeight = fillHeight,
            phoneViewportHeight = 380.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkspaceCodeEditorPane(
                    editableFiles = state.editableFiles,
                    selectedFilePath = state.selectedFilePath,
                    auditState = state.auditState,
                    aiSummary = state.aiSummary,
                    busy = busy,
                    onSelectFile = onSelectFile,
                    onUpdateFileContent = onUpdateFileContent,
                    onRunAudit = onAuditZip,
                    onAutoFix = if (state.analyzedZip?.kind != RawZipKind.RAW_APK_BUNDLE && state.editableFiles.isNotEmpty()) onAutoFixZip else null,
                    emptyHint = "Pilih file ZIP, template Web ZIP, atau gunakan Buat AI di Build untuk mengedit kode dan melihat pratinjau langsung di sini.",
                    scanTag = "zip_inline_audit_btn",
                    fixTag = "zip_inline_autofix_btn",
                    editorTag = "zip_code_editor_input"
                )
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplitWide = maxWidth >= 700.dp

        if (isSplitWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    builderFormPane()
                    Spacer(Modifier.height(96.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(0.52f)
                        .fillMaxHeight()
                        .padding(bottom = 90.dp)
                ) {
                    previewPane(true)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    builderFormPane()
                    previewPane(false)
                    Spacer(Modifier.height(104.dp))
                }
            }
        }
    }
}
