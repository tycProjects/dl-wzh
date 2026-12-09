package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.example.ui.AiStudioMode
import com.example.ui.AiStudioUiState
import com.example.ui.components.AttachmentToolbarRow
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.GlassCard
import com.example.ui.components.InlinePhonePreviewStudioCard
import com.example.ui.components.MinimalScreenHeader
import com.example.ui.components.MinimalSegmentedSwitch
import com.example.ui.components.MultimodalChatSection
import com.example.ui.components.RealTimeCreditStrip
import com.example.ui.components.SegmentedTabOption
import com.example.ui.components.WorkspaceCodeEditorPane
import com.example.ui.components.rememberMultimodalAttachmentHandlers
import com.example.ui.theme.MonoFontFamily
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    state: AiStudioUiState,
    creditState: AiCreditUiState,
    onOpenCreditMonitor: () -> Unit,
    availableZipUri: Uri?,
    availableZipName: String?,
    onSetMode: (AiStudioMode) -> Unit,
    onChatInputChange: (String) -> Unit,
    onSendChatMessage: () -> Unit,
    onClearChatHistory: () -> Unit,
    onPromoteToApkBuilder: (String) -> Unit,
    onAddAttachments: (List<Uri>) -> Unit,
    onAddCameraPhoto: (File) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onClearAttachments: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    onReferencePromptChange: (String) -> Unit,
    onEditInstructionChange: (String) -> Unit,
    onUpdateAppMeta: (appName: String?, packageName: String?, versionName: String?, versionCode: String?) -> Unit,
    onGenerateAndBuildFromReference: () -> Unit,
    onZipPickedForAi: (Uri) -> Unit,
    onSourceFilePickedForAi: (Uri) -> Unit,
    onSelectFile: (String) -> Unit,
    onUpdateFileContent: (String) -> Unit,
    onApplyAiModification: () -> Unit,
    onAuditWorkspace: () -> Unit,
    onAutoFixWorkspace: () -> Unit,
    onRefreshLivePreview: () -> Unit,
    onPreviewWorkspaceClick: () -> Unit,
    onBuildWorkspaceApk: () -> Unit,
    onExportWorkspaceZip: () -> Unit,
    onSaveRecord: (BuildRecordEntity) -> Unit,
    onShareRecord: (BuildRecordEntity) -> Unit,
    onOpenApk: (BuildRecordEntity) -> Unit,
    onInspectRecord: (BuildRecordEntity) -> Unit,
    onPreviewRecord: (BuildRecordEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val handlers = rememberMultimodalAttachmentHandlers(
        onAddAttachments = onAddAttachments,
        onAddCameraPhoto = onAddCameraPhoto,
        onNotifyMessage = onNotifyMessage
    )

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onZipPickedForAi(uri)
    }

    val codeFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onSourceFilePickedForAi(uri)
    }

    val busy = state.isGenerating || state.isBuilding || state.isStagingAttachments
    var showMetaFields by remember { mutableStateOf(false) }

    val primaryLeftPaneContent: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MinimalScreenHeader(
                title = stringResource(R.string.ai_hero_title),
                subtitle = stringResource(R.string.ai_hero_desc)
            )

            RealTimeCreditStrip(
                state = creditState,
                onClick = onOpenCreditMonitor
            )

            MinimalSegmentedSwitch(
                options = listOf(
                    SegmentedTabOption(AiStudioMode.CHAT_MULTIMODAL, stringResource(R.string.ai_tab_chat), Icons.Default.ChatBubbleOutline, "chip_ai_chat"),
                    SegmentedTabOption(AiStudioMode.REFERENCE_TO_APK, stringResource(R.string.ai_tab_ref), Icons.Default.AutoAwesome, "chip_ai_ref_to_apk"),
                    SegmentedTabOption(AiStudioMode.EDIT_ZIP_OR_CODE, stringResource(R.string.ai_tab_edit), Icons.Default.Code, "chip_ai_edit_zip")
                ),
                selected = state.mode,
                onSelect = onSetMode
            )

            when (state.mode) {
                AiStudioMode.CHAT_MULTIMODAL -> {
                    MultimodalChatSection(
                        chatInput = state.chatInput,
                        chatMessages = state.chatMessages,
                        streamingReply = state.streamingChatReply,
                        attachments = state.attachments,
                        isGenerating = state.isGenerating,
                        isStagingAttachments = state.isStagingAttachments,
                        busy = busy,
                        onChatInputChange = onChatInputChange,
                        onSendChat = onSendChatMessage,
                        onClearChat = onClearChatHistory,
                        onCopyText = { txt ->
                            clipboard.setText(AnnotatedString(txt))
                            onNotifyMessage("Teks AI disalin.")
                        },
                        onPromoteToApk = onPromoteToApkBuilder,
                        handlers = handlers,
                        onRemoveAttachment = onRemoveAttachment,
                        onClearAttachments = onClearAttachments,
                        tagPrefix = "ai"
                    )
                }

                AiStudioMode.REFERENCE_TO_APK -> {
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
                            value = state.referencePrompt,
                            onValueChange = onReferencePromptChange,
                            label = { Text("Referensi aplikasi yang mau dibuat") },
                            placeholder = { Text("Tulis deskripsi atau lampirkan screenshot UI, video, PDF, atau ZIP...") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_reference_input")
                        )

                        AttachmentToolbarRow(
                            attachments = state.attachments,
                            isStaging = state.isStagingAttachments,
                            busy = busy,
                            handlers = handlers,
                            onRemoveAttachment = onRemoveAttachment,
                            onClearAttachments = onClearAttachments,
                            testTag = "ai_ref_attach_plus_button"
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showMetaFields = !showMetaFields }
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                Text(
                                    "${state.appName} • ${state.packageName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                if (showMetaFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = showMetaFields) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.appName,
                                    onValueChange = { onUpdateAppMeta(it, null, null, null) },
                                    label = { Text(stringResource(R.string.label_app_name)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ai_app_name_input")
                                )
                                OutlinedTextField(
                                    value = state.packageName,
                                    onValueChange = { onUpdateAppMeta(null, it, null, null) },
                                    label = { Text(stringResource(R.string.label_package_name)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("ai_package_input")
                                )
                            }
                        }

                        Button(
                            onClick = onGenerateAndBuildFromReference,
                            enabled = !busy,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("ai_generate_apk_button")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (state.isGenerating) "AI Sedang Merancang Kode..."
                                else if (state.isBuilding) "Membangun APK..."
                                else stringResource(R.string.btn_ai_generate_apk),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                AiStudioMode.EDIT_ZIP_OR_CODE -> {
                    GlassCard(elevated = true) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    zipPicker.launch(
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
                                    .testTag("ai_upload_zip_button")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Unggah ZIP")
                            }

                            OutlinedButton(
                                onClick = {
                                    codeFilePicker.launch(arrayOf("text/*", "application/json", "application/xml", "*/*"))
                                },
                                enabled = !busy,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("ai_upload_file_button")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.btn_upload_source_file))
                            }

                            if (availableZipUri != null && availableZipName != null) {
                                TextButton(
                                    onClick = { onZipPickedForAi(availableZipUri) },
                                    enabled = !busy,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Pakai: $availableZipName", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        if (state.workspaceLabel != null) {
                            Text(
                                text = "Workspace: ${state.workspaceLabel} (${state.editableFiles.size} file)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (state.editableFiles.isNotEmpty()) {
                            OutlinedTextField(
                                value = state.editInstruction,
                                onValueChange = onEditInstructionChange,
                                label = { Text("Perintah Edit / Perbaikan AI") },
                                placeholder = { Text("Contoh: Perbaiki bug tombol atau lampirkan screenshot error...") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_edit_instruction_input")
                            )

                            AttachmentToolbarRow(
                                attachments = state.attachments,
                                isStaging = state.isStagingAttachments,
                                busy = busy,
                                handlers = handlers,
                                onRemoveAttachment = onRemoveAttachment,
                                onClearAttachments = onClearAttachments,
                                testTag = "ai_edit_attach_plus_button"
                            )

                            Button(
                                onClick = onApplyAiModification,
                                enabled = !busy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ai_apply_patch_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (state.isGenerating) "AI Sedang Mengedit..."
                                    else stringResource(R.string.btn_ai_modify_files)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onBuildWorkspaceApk,
                                    enabled = !busy,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("ai_build_workspace_apk_button")
                                ) {
                                    Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_rebuild_workspace_apk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onExportWorkspaceZip,
                                    enabled = !busy,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("ai_export_workspace_zip_button")
                                ) {
                                    Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.btn_export_workspace_zip), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            BuildConsoleCard(
                logs = state.logs,
                isBuilding = state.isBuilding || (state.mode != AiStudioMode.CHAT_MULTIMODAL && state.isGenerating),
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

    val previewAndCodePaneContent: @Composable (Boolean) -> Unit = { fillHeight ->
        val actionLabel = if (state.hasWorkspaceFiles) {
            if (state.lastBuiltRecord != null) "Pasang" else "Build"
        } else null

        InlinePhonePreviewStudioCard(
            appName = state.appName,
            packageName = state.packageName,
            versionName = state.versionName,
            iconUri = null,
            accentColorArgb = state.accentColorArgb,
            previewUrl = state.livePreviewUrl,
            previewRevision = state.livePreviewRevision,
            isBuiltApkReady = state.lastBuiltRecord != null,
            codeTabLabel = "Kode",
            actionButtonLabel = actionLabel,
            onActionButtonClick = {
                val built = state.lastBuiltRecord
                if (built != null) {
                    onOpenApk(built)
                } else if (state.hasWorkspaceFiles) {
                    onBuildWorkspaceApk()
                }
            },
            onRefreshStage = onRefreshLivePreview,
            onExpandFullscreen = onPreviewWorkspaceClick,
            fillPaneHeight = fillHeight,
            phoneViewportHeight = 390.dp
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
                    onRunAudit = onAuditWorkspace,
                    onAutoFix = onAutoFixWorkspace,
                    emptyHint = "Buat aplikasi dari tab Buat APK atau unggah ZIP di tab Edit ZIP untuk melihat & mengedit kode langsung di sini.",
                    scanTag = "audit_ai_workspace_button",
                    fixTag = "autofix_ai_workspace_button",
                    editorTag = "ai_code_editor_input"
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
                        .weight(0.47f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                ) {
                    primaryLeftPaneContent()
                    Spacer(Modifier.height(96.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(0.53f)
                        .fillMaxHeight()
                        .padding(bottom = 90.dp)
                ) {
                    previewAndCodePaneContent(true)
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
                    primaryLeftPaneContent()
                    previewAndCodePaneContent(false)
                    Spacer(Modifier.height(104.dp))
                }
            }
        }
    }
}
