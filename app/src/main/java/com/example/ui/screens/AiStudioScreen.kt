package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiProvider
import com.example.data.BuildRecordEntity
import com.example.ui.AiStudioUiState
import com.example.ui.components.BuildConsoleCard
import com.example.ui.components.BuildSuccessResultCard
import com.example.ui.components.formatBytes
import com.example.ui.theme.MonoFontFamily

class AiStudioActions(
    val onProviderChange: (AiProvider) -> Unit,
    val onModelChange: (String) -> Unit,
    val onBaseUrlChange: (String) -> Unit,
    val onApiKeyChange: (String) -> Unit,
    val onSaveSettings: () -> Unit,
    val onTestConnection: () -> Unit,
    val onPickZip: (Uri) -> Unit,
    val onNewProject: () -> Unit,
    val onAttachImage: (Uri?) -> Unit,
    val onReferenceUrlChange: (String) -> Unit,
    val onAutoBuildChange: (Boolean) -> Unit,
    val onAppNameChange: (String) -> Unit,
    val onPackageChange: (String) -> Unit,
    val onSend: (String) -> Unit,
    val onCancel: () -> Unit,
    val onBuildApk: () -> Unit,
    val onExportZip: () -> Unit,
    val onSaveRecord: (BuildRecordEntity) -> Unit,
    val onShareRecord: (BuildRecordEntity) -> Unit,
    val onInspectRecord: (BuildRecordEntity) -> Unit,
    val onInstallRecord: (BuildRecordEntity) -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    state: AiStudioUiState,
    actions: AiStudioActions,
    modifier: Modifier = Modifier
) {
    var settingsExpanded by rememberSaveable { mutableStateOf(false) }
    var keyVisible by remember { mutableStateOf(false) }
    var prompt by rememberSaveable { mutableStateOf("") }
    val showSettings = settingsExpanded || !state.hasSavedKey
    val keyReady = state.hasSavedKey || state.apiKeyDraft.isNotBlank()
    val project = state.project

    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) actions.onPickZip(uri)
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) actions.onAttachImage(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ---------------------------------------------------------- Judul
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("AI Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Deskripsikan aplikasi → AI menulis kode → APK jadi & siap dipasang. Atau unggah ZIP untuk diperbaiki AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ------------------------------------------------- Pengaturan AI
            StudioCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = state.hasSavedKey) { settingsExpanded = !settingsExpanded }
                        .minimumInteractiveComponentSize()
                        .testTag("ai_settings_header"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Pengaturan AI (API key)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (state.hasSavedKey) "${state.provider.label} • ${state.model} • kunci tersimpan"
                            else "Belum ada API key — isi dulu agar AI bisa dipakai",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.hasSavedKey) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error
                        )
                    }
                    if (state.hasSavedKey) {
                        Icon(
                            if (showSettings) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null
                        )
                    }
                }
                if (showSettings) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AiProvider.values().forEach { p ->
                            FilterChip(
                                selected = state.provider == p,
                                onClick = { actions.onProviderChange(p) },
                                label = { Text(p.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = state.model,
                        onValueChange = actions.onModelChange,
                        label = { Text("Nama model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ai_model_field")
                    )
                    OutlinedTextField(
                        value = state.baseUrl,
                        onValueChange = actions.onBaseUrlChange,
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = state.apiKeyDraft,
                        onValueChange = actions.onApiKeyChange,
                        label = { Text(if (state.hasSavedKey) "API key (kosongkan = pakai yang tersimpan)" else "API key") },
                        placeholder = { Text(state.provider.keyHint) },
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { keyVisible = !keyVisible }) {
                                Icon(
                                    if (keyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Tampilkan / sembunyikan kunci"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ai_key_field")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = actions.onSaveSettings, modifier = Modifier.testTag("ai_save_settings")) { Text("Simpan") }
                        OutlinedButton(onClick = actions.onTestConnection) { Text("Tes koneksi") }
                    }
                    state.settingsMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        "Kunci dienkripsi dengan Android Keystore dan hanya dikirim ke provider yang kamu pilih. " +
                            "Isi proyek (kode) yang kamu minta diproses AI dikirim ke provider tersebut.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ----------------------------------------------------- Proyek
            StudioCard {
                Text("Proyek", style = MaterialTheme.typography.titleMedium)
                if (project == null) {
                    Text(
                        "Belum ada proyek. Ketik deskripsi di bawah untuk membuat aplikasi dari nol, " +
                            "atau unggah file ZIP agar AI bisa membaca, memperbaiki, dan memodifikasinya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "${project.sourceLabel} • ${project.kindLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${project.fileCount} file • ${formatBytes(project.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        project.previewPaths.forEach {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        if (project.fileCount > project.previewPaths.size) {
                            Text(
                                "... +${project.fileCount - project.previewPaths.size} file lain",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = {
                            zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*"))
                        },
                        enabled = !state.isWorking,
                        modifier = Modifier.testTag("ai_pick_zip")
                    ) {
                        Icon(Icons.Default.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (project == null) "Unggah ZIP" else "Ganti ZIP")
                    }
                    if (project != null) {
                        TextButton(onClick = actions.onNewProject, enabled = !state.isWorking) { Text("Proyek baru") }
                    }
                }
            }

            // ----------------------------------------------------- Referensi
            StudioCard {
                Text("Referensi (opsional)", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = state.referenceUrl,
                    onValueChange = actions.onReferenceUrlChange,
                    label = { Text("URL situs yang ingin ditiru gayanya") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !state.isWorking
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Gambar desain")
                    }
                    state.referenceImageName?.let { name ->
                        Text(name, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                        IconButton(onClick = { actions.onAttachImage(null) }) {
                            Icon(Icons.Default.Close, contentDescription = "Lepas gambar")
                        }
                    }
                }
                Text(
                    "URL dan gambar dipakai sekali pada permintaan berikutnya.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // --------------------------------------------------- Identitas APK
            StudioCard {
                Text("Identitas aplikasi", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = state.appName,
                    onValueChange = actions.onAppNameChange,
                    label = { Text("Nama aplikasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.packageName,
                    onValueChange = actions.onPackageChange,
                    label = { Text("Package ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Diisi otomatis oleh AI saat membuat aplikasi baru; boleh kamu ubah.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ------------------------------------------------------- Obrolan
            if (state.chat.isNotEmpty()) {
                state.chat.forEach { line ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (line.fromUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                if (line.fromUser) "Kamu" else "AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(line.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // -------------------------------------------------- Kotak perintah
            StudioCard {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(if (project == null) "Aplikasi apa yang mau dibuat?" else "Apa yang mau diperbaiki / diubah?") },
                    placeholder = {
                        Text(
                            if (project == null) "Contoh: aplikasi catatan harian bertema gelap dengan tombol tambah, hapus, dan pencarian"
                            else "Contoh: ganti warna utama jadi biru, tambah halaman Tentang, atau \"periksa & perbaiki file yang hilang\""
                        )
                    },
                    minLines = 3,
                    maxLines = 8,
                    enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth().testTag("ai_prompt_field")
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = state.autoBuildApk, onCheckedChange = actions.onAutoBuildChange, enabled = !state.isWorking)
                    Spacer(Modifier.width(8.dp))
                    Text("Build APK otomatis setelah AI selesai", style = MaterialTheme.typography.bodySmall)
                }
                if (state.isWorking) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text(state.workingLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = actions.onCancel) { Text("Batal") }
                    }
                } else {
                    Button(
                        onClick = {
                            actions.onSend(prompt)
                            if (keyReady) prompt = ""
                        },
                        enabled = prompt.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().testTag("ai_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (project == null) "Buat dengan AI" else "Kirim ke AI")
                    }
                }
            }

            // -------------------------------------------------- Aksi keluaran
            if (project != null && !state.isWorking) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = actions.onBuildApk,
                        enabled = project.canBuildApk,
                        modifier = Modifier.testTag("ai_build_apk")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Build & Sign APK")
                    }
                    OutlinedButton(onClick = actions.onExportZip, modifier = Modifier.testTag("ai_export_zip")) {
                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan sebagai ZIP")
                    }
                }
                if (!project.canBuildApk) {
                    Text(
                        "Proyek ini tidak punya halaman HTML (mis. proyek Android native), jadi tidak bisa dibuild jadi APK di perangkat. " +
                            "Simpan sebagai ZIP lalu build lewat Android Studio / GitHub Actions.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            BuildConsoleCard(
                logs = state.logs,
                isBuilding = state.isWorking,
                errorMessage = state.errorMessage
            )

            state.lastBuiltRecord?.let { record ->
                BuildSuccessResultCard(
                    record = record,
                    onSaveAs = actions.onSaveRecord,
                    onShare = actions.onShareRecord,
                    onInspect = actions.onInspectRecord,
                    onInstall = actions.onInstallRecord
                )
            }
            Spacer(Modifier.size(24.dp))
        }
    }
}

@Composable
private fun StudioCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}
