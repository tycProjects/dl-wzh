package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.AiAttachmentItem
import com.example.ai.AiAttachmentProcessor
import com.example.ai.AiChatMessage
import com.example.ai.AiGeneratedFile
import com.example.ai.AttachmentKind
import com.example.ui.CodeAuditUiState
import com.example.ui.theme.LocalForgeGlassTokens
import com.example.ui.theme.MonoFontFamily
import java.io.File

data class MultimodalAttachmentHandlers(
    val pickAllFiles: () -> Unit,
    val pickMedia: () -> Unit,
    val pickCamera: () -> Unit
)

@Composable
fun rememberMultimodalAttachmentHandlers(
    onAddAttachments: (List<Uri>) -> Unit,
    onAddCameraPhoto: (File) -> Unit,
    onNotifyMessage: (String) -> Unit
): MultimodalAttachmentHandlers {
    val context = LocalContext.current
    val cameraDeniedText = stringResource(R.string.ai_camera_permission_denied)
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val allFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onAddAttachments(uris)
    }

    val mediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onAddAttachments(uris)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraFile
        pendingCameraFile = null
        if (success && captured != null && captured.exists() && captured.length() > 0L) {
            onAddCameraPhoto(captured)
        } else {
            captured?.delete()
        }
    }

    val launchCameraCapture: () -> Unit = {
        runCatching {
            val (file, uri) = AiAttachmentProcessor.createCameraOutputTarget(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            pendingCameraFile?.delete()
            pendingCameraFile = null
            onNotifyMessage(err.localizedMessage ?: "Kamera tidak tersedia di perangkat ini.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onNotifyMessage(cameraDeniedText)
        }
    }

    return MultimodalAttachmentHandlers(
        pickAllFiles = { allFilesLauncher.launch(arrayOf("*/*")) },
        pickMedia = {
            mediaLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        },
        pickCamera = {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    )
}

@Composable
fun MultimodalChatSection(
    chatInput: String,
    chatMessages: List<AiChatMessage>,
    streamingReply: String,
    attachments: List<AiAttachmentItem>,
    isGenerating: Boolean,
    isStagingAttachments: Boolean,
    busy: Boolean,
    onChatInputChange: (String) -> Unit,
    onSendChat: () -> Unit,
    onClearChat: () -> Unit,
    onCopyText: (String) -> Unit,
    onPromoteToApk: (String) -> Unit,
    handlers: MultimodalAttachmentHandlers,
    onRemoveAttachment: (String) -> Unit,
    onClearAttachments: () -> Unit,
    tagPrefix: String = "ai"
) {
    val tokens = LocalForgeGlassTokens.current

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (chatMessages.isEmpty() && streamingReply.isBlank()) {
            GlassCard(elevated = false) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Asisten Multimodal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Foto • Video • PDF • ZIP • File",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    "Ketuk tombol + di kolom bawah untuk mengirim foto kamera, foto/video galeri, PDF, arsip ZIP, atau dokumen/kode apa pun agar AI menganalisis, memperbaiki, atau mengubahnya jadi aplikasi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Analisis UI Foto" to "Analisis desain UI pada foto/screenshot ini dan buatkan kode HTML/CSS/JS yang siap dijadikan APK.",
                        "Cek Video Error" to "Tonton video rekaman layar ini dan jelaskan penyebab error serta cara memperbaikinya.",
                        "Rangkum File" to "Baca lampiran file/PDF/ZIP ini, jelaskan isinya, lalu beri saran perbaikan."
                    ).forEach { (chipLabel, chipPrompt) ->
                        AssistChip(
                            onClick = { onChatInputChange(chipPrompt) },
                            label = { Text(chipLabel) }
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Percakapan (${chatMessages.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onClearChat,
                    enabled = !busy,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Bersihkan")
                }
            }

            chatMessages.forEach { msg ->
                ChatBubbleCard(
                    message = msg,
                    onCopyText = onCopyText,
                    onPromoteToApk = onPromoteToApk
                )
            }

            if (isGenerating) {
                GlassCard(elevated = true, contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            if (streamingReply.isBlank()) "Gemini sedang membaca lampiran & mengetik..." else "Gemini AI",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (streamingReply.isBlank()) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else {
                        Text(
                            text = streamingReply,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = tokens.glassFillElevated,
            border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.48f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isStagingAttachments) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (attachments.isNotEmpty()) {
                    AttachmentPreviewStrip(
                        attachments = attachments,
                        onRemove = onRemoveAttachment,
                        onClearAll = onClearAttachments
                    )
                }

                OutlinedTextField(
                    value = chatInput,
                    onValueChange = onChatInputChange,
                    placeholder = { Text(stringResource(R.string.ai_chat_placeholder)) },
                    minLines = 1,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_chat_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlusAttachmentMenuButton(
                            enabled = !busy,
                            onPickAllFiles = handlers.pickAllFiles,
                            onPickMedia = handlers.pickMedia,
                            onPickCamera = handlers.pickCamera,
                            testTag = "${tagPrefix}_attach_plus_button"
                        )
                        val count = attachments.size
                        Text(
                            text = if (count > 0) "$count lampiran siap (tanpa batas)" else "Semua file, foto, video (tanpa batas)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val canSend = !busy && (chatInput.isNotBlank() || attachments.isNotEmpty())
                    Surface(
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(enabled = canSend) { onSendChat() }
                            .minimumInteractiveComponentSize()
                            .testTag("${tagPrefix}_send_chat_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.ArrowUpward,
                                contentDescription = stringResource(R.string.ai_send_cd),
                                tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlusAttachmentMenuButton(
    enabled: Boolean,
    onPickAllFiles: () -> Unit,
    onPickMedia: () -> Unit,
    onPickCamera: () -> Unit,
    testTag: String
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val tokens = LocalForgeGlassTokens.current

    Box {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
            border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.45f)),
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled) { menuExpanded = true }
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.ai_attach_cd),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Default.UploadFile, contentDescription = null) },
                text = { Text(stringResource(R.string.ai_attach_menu_upload)) },
                onClick = {
                    menuExpanded = false
                    onPickAllFiles()
                },
                modifier = Modifier.testTag("menu_attach_upload_files")
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                text = { Text(stringResource(R.string.ai_attach_menu_media)) },
                onClick = {
                    menuExpanded = false
                    onPickMedia()
                },
                modifier = Modifier.testTag("menu_attach_photo_video")
            )
            DropdownMenuItem(
                leadingIcon = { Icon(Icons.Default.PhotoCamera, contentDescription = null) },
                text = { Text(stringResource(R.string.ai_attach_menu_camera)) },
                onClick = {
                    menuExpanded = false
                    onPickCamera()
                },
                modifier = Modifier.testTag("menu_attach_camera")
            )
        }
    }
}

@Composable
fun AttachmentToolbarRow(
    attachments: List<AiAttachmentItem>,
    isStaging: Boolean,
    busy: Boolean,
    handlers: MultimodalAttachmentHandlers,
    onRemoveAttachment: (String) -> Unit,
    onClearAttachments: () -> Unit,
    testTag: String = "ai_ref_attach_plus_button"
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PlusAttachmentMenuButton(
                enabled = !busy,
                onPickAllFiles = handlers.pickAllFiles,
                onPickMedia = handlers.pickMedia,
                onPickCamera = handlers.pickCamera,
                testTag = testTag
            )
            Text(
                text = if (attachments.isEmpty()) "Lampirkan foto, kamera, video, PDF, atau file (tanpa batas)"
                else "${attachments.size} lampiran aktif",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        if (isStaging) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (attachments.isNotEmpty()) {
            AttachmentPreviewStrip(
                attachments = attachments,
                onRemove = onRemoveAttachment,
                onClearAll = onClearAttachments
            )
        }
    }
}

@Composable
fun AttachmentPreviewStrip(
    attachments: List<AiAttachmentItem>,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            attachments.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (item.kind == AttachmentKind.IMAGE) {
                            AsyncImage(
                                model = item.displayUri,
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconForAttachmentKind(item.kind),
                                    contentDescription = item.kind.badge,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.widthIn(max = 132.dp)) {
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.kind.badge} • ${item.formattedSize}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        IconButton(
                            onClick = { onRemove(item.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Hapus ${item.displayName}",
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        if (attachments.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val totalBytes = attachments.sumOf { it.sizeBytes }
                Text(
                    text = "Total: ${AiAttachmentProcessor.formatAttachmentSize(totalBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Hapus semua",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onClearAll() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun WorkspaceCodeEditorPane(
    editableFiles: List<AiGeneratedFile>,
    selectedFilePath: String?,
    auditState: CodeAuditUiState,
    aiSummary: String?,
    busy: Boolean,
    onSelectFile: (String) -> Unit,
    onUpdateFileContent: (String) -> Unit,
    onRunAudit: () -> Unit,
    onAutoFix: (() -> Unit)?,
    emptyHint: String,
    scanTag: String = "audit_workspace_btn",
    fixTag: String = "autofix_workspace_btn",
    editorTag: String = "workspace_code_editor"
) {
    val selectedFile = editableFiles.firstOrNull { it.path == selectedFilePath }
    if (editableFiles.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Belum Ada File Kode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    emptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        CodeAuditGlassCard(
            auditState = auditState,
            onRunScan = onRunAudit,
            onAutoFixWithAi = onAutoFix,
            isBusy = busy,
            scanButtonTag = scanTag,
            fixButtonTag = fixTag
        )

        if (aiSummary != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = aiSummary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            editableFiles.forEach { file ->
                FilterChip(
                    selected = file.path == selectedFilePath,
                    onClick = { onSelectFile(file.path) },
                    label = {
                        Text(
                            file.path,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (selectedFile != null) {
            OutlinedTextField(
                value = selectedFile.content,
                onValueChange = onUpdateFileContent,
                label = { Text(selectedFile.path) },
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 300.dp)
                    .testTag(editorTag)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatBubbleCard(
    message: AiChatMessage,
    onCopyText: (String) -> Unit,
    onPromoteToApk: (String) -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (message.attachments.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            message.attachments.forEach { badge ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    border = BorderStroke(0.75.dp, tokens.borderTop.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (badge.thumbnailUri != null) {
                                            AsyncImage(
                                                model = badge.thumbnailUri,
                                                contentDescription = badge.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                            )
                                        } else {
                                            Icon(
                                                iconForAttachmentKind(badge.kind),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = "${badge.name} (${badge.sizeLabel})",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 180.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (message.text.isNotBlank()) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    } else {
        GlassCard(
            elevated = false,
            contentPadding = 14.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (message.isError) "Kendala AI" else "Gemini AI",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )

            if (!message.isError && message.text.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onCopyText(message.text) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Salin")
                    }
                    TextButton(
                        onClick = { onPromoteToApk(message.text) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Jadikan APK")
                    }
                }
            }
        }
    }
}

private fun iconForAttachmentKind(kind: AttachmentKind): ImageVector = when (kind) {
    AttachmentKind.IMAGE -> Icons.Default.PhotoLibrary
    AttachmentKind.VIDEO -> Icons.Default.Videocam
    AttachmentKind.AUDIO -> Icons.Default.AudioFile
    AttachmentKind.PDF -> Icons.Default.PictureAsPdf
    AttachmentKind.ZIP_ARCHIVE -> Icons.Default.FolderZip
    AttachmentKind.TEXT_CODE -> Icons.Default.Code
    AttachmentKind.OTHER_FILE -> Icons.Default.InsertDriveFile
}
