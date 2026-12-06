package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuildRecordEntity
import com.example.ui.AiStudioMode
import com.example.ui.AiStudioUiState
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.CompactStudioHeaderBanner
import com.example.ui.components.GlassCard
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    state: AiStudioUiState,
    availableZipUri: Uri?,
    availableZipName: String?,
    onSetMode: (AiStudioMode) -> Unit,
    onReferencePromptChange: (String) -> Unit,
    onEditInstructionChange: (String) -> Unit,
    onUpdateAppMeta: (appName: String?, packageName: String?, versionName: String?, versionCode: String?) -> Unit,
    onGenerateAndBuildFromReference: () -> Unit,
    onZipPickedForAi: (Uri) -> Unit,
    onSourceFilePickedForAi: (Uri) -> Unit,
    onSelectFile: (String) -> Unit,
    onUpdateFileContent: (String) -> Unit,
    onApplyAiModification: () -> Unit,
    onBuildWorkspaceApk: () -> Unit,
    onExportWorkspaceZip: () -> Unit,
    onSaveRecord: (BuildRecordEntity) -> Unit,
    onShareRecord: (BuildRecordEntity) -> Unit,
    onOpenApk: (BuildRecordEntity) -> Unit,
    onInspectRecord: (BuildRecordEntity) -> Unit,
    modifier: Modifier = Modifier
) {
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

    val selectedFile = state.editableFiles.firstOrNull { it.path == state.selectedFilePath }
    val busy = state.isGenerating || state.isBuilding
    var showMetaFields by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CompactStudioHeaderBanner(
                badge = "FIREBASE AI LOGIC • GEMINI STUDIO",
                title = stringResource(R.string.ai_hero_title),
                subtitle = stringResource(R.string.ai_hero_desc)
            )

            // Mode Selection Glass Card
            GlassCard {
                Text("Mode AI Builder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = state.mode == AiStudioMode.REFERENCE_TO_APK,
                        onClick = { onSetMode(AiStudioMode.REFERENCE_TO_APK) },
                        label = { Text("Referensi → APK Jadi") },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("chip_ai_ref_to_apk")
                    )
                    FilterChip(
                        selected = state.mode == AiStudioMode.EDIT_ZIP_OR_CODE,
                        onClick = { onSetMode(AiStudioMode.EDIT_ZIP_OR_CODE) },
                        label = { Text("Baca & Edit ZIP / Kode") },
                        leadingIcon = { Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("chip_ai_edit_zip")
                    )
                }
                Text(
                    text = if (state.mode == AiStudioMode.REFERENCE_TO_APK) {
                        "Tulis referensi aplikasi yang ingin dibuat. AI menyusun kode dan langsung membangun APK siap instal."
                    } else {
                        "Unggah .zip atau file kode (.html, .js, .kt, .xml). AI membaca, memperbaiki, dan membuild ulang ke APK / ZIP."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.mode == AiStudioMode.REFERENCE_TO_APK) {
                GlassCard(elevated = true) {
                    Text("Referensi Aplikasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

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
                        label = { Text("Jelaskan aplikasi yang mau dibuat") },
                        placeholder = { Text("Contoh: Buatkan aplikasi kalkulator cicilan & catatan keuangan pribadi...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_reference_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { showMetaFields = !showMetaFields }
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                "Identitas APK (${state.appName} • ${state.packageName})",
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
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_app_name_input")
                            )
                            OutlinedTextField(
                                value = state.packageName,
                                onValueChange = { onUpdateAppMeta(null, it, null, null) },
                                label = { Text(stringResource(R.string.label_package_name)) },
                                singleLine = true,
                                shape = MaterialTheme.shapes.small,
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
                        shape = MaterialTheme.shapes.medium,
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
            } else {
                // Upload ZIP / Source File Glass Card
                GlassCard(elevated = true) {
                    Text("Muat File ZIP atau Source Code", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                            shape = MaterialTheme.shapes.small,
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
                            shape = MaterialTheme.shapes.small,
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
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Workspace aktif: ${state.workspaceLabel} (${state.editableFiles.size} file teks)",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Shared Workspace Code Editor & AI Patch Glass Card
            if (state.editableFiles.isNotEmpty()) {
                GlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Editor & Modifikasi AI", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${state.editableFiles.size} file",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (state.aiSummary != null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Ringkasan AI: ${state.aiSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.editableFiles.forEach { file ->
                            FilterChip(
                                selected = file.path == state.selectedFilePath,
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
                            label = { Text("Isi File: ${selectedFile.path}") },
                            shape = MaterialTheme.shapes.small,
                            textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 300.dp)
                                .testTag("ai_code_editor_input")
                        )
                    }

                    OutlinedTextField(
                        value = state.editInstruction,
                        onValueChange = onEditInstructionChange,
                        label = { Text("Perintah Edit / Perbaikan ke AI") },
                        placeholder = { Text("Contoh: Perbaiki bug pada tombol hitung atau rapikan tampilan mobile") },
                        minLines = 2,
                        maxLines = 4,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_edit_instruction_input")
                    )

                    Button(
                        onClick = onApplyAiModification,
                        enabled = !busy,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("ai_apply_patch_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (state.isGenerating) "AI Sedang Mengedit Kode..."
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
                            shape = MaterialTheme.shapes.medium,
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
                            shape = MaterialTheme.shapes.medium,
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

            BuildConsoleCard(
                logs = state.logs,
                isBuilding = busy,
                errorMessage = state.errorMessage
            )

            state.lastBuiltRecord?.let { rec ->
                BuildSuccessResultCard(
                    record = rec,
                    onSaveAs = onSaveRecord,
                    onShare = onShareRecord,
                    onInspect = onInspectRecord,
                    onOpenApk = onOpenApk
                )
            }

            Spacer(Modifier.height(104.dp))
        }
    }
}
