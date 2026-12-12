package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.export.NovaExportManager
import com.example.model.EditorSettings
import com.example.model.ErrorCategory
import com.example.model.NovaErrorItem
import com.example.model.NovaSection
import com.example.model.PreviewViewport
import com.example.model.QaCheckItem
import com.example.model.QaStatus
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaRose
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportCenterScreen(
    ui: StudioUiState,
    settings: EditorSettings,
    errors: List<NovaErrorItem>,
    onLogExportError: (String, String) -> Unit,
    onSelectAllFiles: () -> Unit,
    onNavigate: (NovaSection) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val project = ui.activeProject
    var pendingSaveBytes by remember { mutableStateOf<ByteArray?>(null) }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val data = pendingSaveBytes
        pendingSaveBytes = null
        if (uri != null && data != null) {
            NovaExportManager.writeBytesToUri(context, uri, data)
                .onSuccess { onMessage("Export saved (${data.size} bytes).") }
                .onFailure { err ->
                    onLogExportError("File Save Failed", err.message ?: "Unable to write export URI")
                    onMessage("Export failed: ${err.message}")
                }
        }
    }

    fun shareBytes(fileName: String, mimeType: String, bytes: ByteArray) {
        runCatching {
            val file = NovaExportManager.createShareableCacheFile(context, fileName, bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export $fileName"))
        }.onFailure { err ->
            onLogExportError("Share Export Failed", err.message ?: "FileProvider error")
            onMessage("Share failed: ${err.message}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Export Center",
            subtitle = "Real ZIP archives, standalone HTML & documentation exports (secrets excluded)",
            icon = Icons.Filled.FolderZip
        )

        if (project == null) {
            NovaGlassCard {
                Text("No Active Project Selected", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text("Generate or load a project before exporting.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onNavigate(NovaSection.APP_BUILDER) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open App Builder")
                }
            }
        } else {
            NovaGlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                Text("${project.name} — ${project.files.size} files", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Selected for partial export: ${ui.selectedExportPaths.size} file(s). Path traversal & API keys are automatically sanitized.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            NovaExportManager.buildZipBytes(
                                project = project,
                                selectedPaths = null,
                                includeReadme = settings.includeReadmeInExport,
                                includeArchitecture = settings.includeArchitectureInExport,
                                errors = errors,
                                includeErrorReport = errors.isNotEmpty()
                            ).onSuccess { bytes ->
                                pendingSaveBytes = bytes
                                saveFileLauncher.launch("${project.name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}.zip")
                            }.onFailure { err ->
                                onLogExportError("Complete ZIP Export Failed", err.message ?: "ZIP build error")
                                onMessage("ZIP export failed: ${err.message}")
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("export_complete_zip_button")
                    ) {
                        Icon(Icons.Filled.FolderZip, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Download Full ZIP")
                    }

                    OutlinedButton(
                        onClick = {
                            NovaExportManager.buildZipBytes(
                                project = project,
                                selectedPaths = null,
                                includeReadme = settings.includeReadmeInExport,
                                includeArchitecture = settings.includeArchitectureInExport
                            ).onSuccess { bytes ->
                                shareBytes("${project.name}.zip", "application/zip", bytes)
                            }.onFailure { err ->
                                onLogExportError("ZIP Share Failed", err.message ?: "ZIP share error")
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share ZIP")
                    }

                    OutlinedButton(
                        onClick = {
                            NovaExportManager.buildZipBytes(
                                project = project,
                                selectedPaths = ui.selectedExportPaths,
                                includeReadme = false,
                                includeArchitecture = false
                            ).onSuccess { bytes ->
                                pendingSaveBytes = bytes
                                saveFileLauncher.launch("${project.name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}-selected.zip")
                            }.onFailure { err ->
                                onLogExportError("Selected Files ZIP Failed", err.message ?: "Select at least 1 file")
                                onMessage("ZIP failed: ${err.message}")
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Selected Files ZIP (${ui.selectedExportPaths.size})")
                    }

                    OutlinedButton(onClick = onSelectAllFiles, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Select All")
                    }
                }
            }

            NovaGlassCard {
                Text("Individual & Standalone Exports", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val html = NovaExportManager.bundleStandaloneHtml(project)
                            pendingSaveBytes = html.toByteArray(Charsets.UTF_8)
                            saveFileLauncher.launch("${project.name.lowercase().replace(Regex("[^a-z0-9]+"), "-")}.html")
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Html, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Standalone HTML")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingSaveBytes = NovaExportManager.buildReadmeMarkdown(project).toByteArray(Charsets.UTF_8)
                            saveFileLauncher.launch("README.md")
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("README.md")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingSaveBytes = NovaExportManager.buildArchitectureMarkdown(project).toByteArray(Charsets.UTF_8)
                            saveFileLauncher.launch("ARCHITECTURE.md")
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Architecture, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Architecture Doc")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingSaveBytes = NovaExportManager.buildProjectConfigJson(project).toByteArray(Charsets.UTF_8)
                            saveFileLauncher.launch("nova.config.json")
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Project Config JSON")
                    }
                    OutlinedButton(
                        onClick = {
                            pendingSaveBytes = NovaExportManager.buildErrorReportText(errors).toByteArray(Charsets.UTF_8)
                            saveFileLauncher.launch("ERROR_REPORT.md")
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Error Report (${errors.size})")
                    }
                }
            }
        }

        // Bundled Standalone Web Studio Companion Export
        NovaGlassCard(accentBorder = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)) {
            Text("NOVA AI BUILDER — Standalone Web Edition", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Export the self-contained single-file HTML5 web edition (NOVA-AI-BUILDER-ULTIMATE.html) to open directly in any mobile or desktop browser.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        NovaExportManager.loadAssetBytes(context, "NOVA-AI-BUILDER-ULTIMATE.html")
                            .onSuccess { bytes ->
                                pendingSaveBytes = bytes
                                saveFileLauncher.launch("NOVA-AI-BUILDER-ULTIMATE.html")
                            }
                            .onFailure { err ->
                                onLogExportError("Asset Export Error", err.message ?: "Missing HTML asset")
                                onMessage("Could not load bundled HTML: ${err.message}")
                            }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Save Web HTML File")
                }
                OutlinedButton(
                    onClick = {
                        NovaExportManager.loadAssetBytes(context, "NOVA-AI-BUILDER-ULTIMATE.html")
                            .onSuccess { bytes ->
                                shareBytes("NOVA-AI-BUILDER-ULTIMATE.html", "text/html", bytes)
                            }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Share HTML")
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: EditorSettings,
    onUpdateSettings: (EditorSettings) -> Unit,
    onClearProjectHistory: () -> Unit,
    onResetSettings: () -> Unit
) {
    var showClearProjectsConfirm by remember { mutableStateOf(false) }
    var showResetSettingsConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Settings",
            subtitle = "Theme, AI defaults, editor preferences, export options & storage",
            icon = Icons.Filled.Settings
        )

        NovaGlassCard {
            Text("Appearance & Workspace", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Dark Navy Studio Theme", style = MaterialTheme.typography.titleSmall)
                    Text("Toggle between Deep Navy Dark and Crisp Light mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = settings.darkTheme,
                    onCheckedChange = { onUpdateSettings(settings.copy(darkTheme = it)) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Save Editor Changes", style = MaterialTheme.typography.titleSmall)
                    Text("Sync edits automatically while typing in Code Studio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = settings.autoSaveEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoSaveEnabled = it)) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Word Wrap in Syntax View", style = MaterialTheme.typography.titleSmall)
                }
                Switch(
                    checked = settings.wordWrap,
                    onCheckedChange = { onUpdateSettings(settings.copy(wordWrap = it)) }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("Editor Font Size: ${settings.editorFontSizeSp} sp", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = settings.editorFontSizeSp.toFloat(),
                onValueChange = { onUpdateSettings(settings.copy(editorFontSizeSp = it.toInt())) },
                valueRange = 11f..18f,
                steps = 6
            )
        }

        NovaGlassCard {
            Text("Preview & Export Defaults", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            PreviewViewport.entries.forEach { vp ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.defaultViewport == vp,
                        onClick = { onUpdateSettings(settings.copy(defaultViewport = vp)) }
                    )
                    Text(vp.label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Include README.md in ZIP", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.includeReadmeInExport,
                    onCheckedChange = { onUpdateSettings(settings.copy(includeReadmeInExport = it)) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Include ARCHITECTURE.md in ZIP", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = settings.includeArchitectureInExport,
                    onCheckedChange = { onUpdateSettings(settings.copy(includeArchitectureInExport = it)) }
                )
            }
        }

        NovaGlassCard(accentBorder = NovaRose.copy(alpha = 0.5f)) {
            Text("Storage & Destructive Actions", style = MaterialTheme.typography.titleMedium, color = NovaRose)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Projects and error logs sync to your private Google-authenticated Firestore space. Editor preferences stay on-device in DataStore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { showClearProjectsConfirm = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Clear Projects")
                }
                OutlinedButton(
                    onClick = { showResetSettingsConfirm = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset Settings")
                }
            }
        }
    }

    if (showClearProjectsConfirm) {
        AlertDialog(
            onDismissRequest = { showClearProjectsConfirm = false },
            title = { Text("Delete All Cloud Projects?") },
            text = { Text("This permanently removes all saved projects in your account. This action cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    onClearProjectHistory()
                    showClearProjectsConfirm = false
                }) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearProjectsConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetSettingsConfirm) {
        AlertDialog(
            onDismissRequest = { showResetSettingsConfirm = false },
            title = { Text("Reset All Studio Settings?") },
            text = { Text("Restores theme, font size, viewport, and export toggles to factory defaults.") },
            confirmButton = {
                Button(onClick = {
                    onResetSettings()
                    showResetSettingsConfirm = false
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetSettingsConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun HelpDocsScreen(
    qaMatrix: List<QaCheckItem>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Help, Guides & QA Report",
            subtitle = "Setup guide, model compatibility, security boundaries & test matrix",
            icon = Icons.Filled.Help
        )

        NovaGlassCard {
            Text("Quick Workflow Guide", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "1. Sign in with Google so your projects & error logs sync safely.\n" +
                    "2. Open API Manager to verify Firebase AI Logic (zero-key) or configure a local-only Gemini REST key.\n" +
                    "3. Enter an app idea in App Builder (or pick one of 12 templates) and run Analyze & Generate.\n" +
                    "4. Inspect AI Analysis & Architecture Planner, edit code in Code Studio, test in Live Preview, and use Fix with AI for patches.\n" +
                    "5. Export a clean ZIP archive or standalone HTML from Export Center.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        NovaGlassCard {
            Text("Model Compatibility Guide", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "• Default: gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL).\n" +
                    "• Also supported: gemini-3.8-flash and gemini-4-argon.\n" +
                    "• Blocked deprecated models: models/gemini-2.5-pro, gemini-2.0-*, gemini-1.5-*.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        NovaGlassCard {
            Text("Honest Limitations & Security Boundaries", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                text = "• Live Preview runs inside a sandboxed Android WebView. Generated apps requiring custom backend servers, OAuth secrets, or external databases display proxy notices rather than faking server authentication.\n" +
                    "• Custom API keys entered in Local-Only REST mode remain in volatile RAM and are never exported.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        NovaGlassCard {
            Text("QA Verification Matrix (A–T)", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            qaMatrix.forEach { item ->
                val color = when (item.status) {
                    QaStatus.PASS -> NovaEmerald
                    QaStatus.FAIL -> NovaRose
                    QaStatus.NOT_TESTED -> NovaAmber
                    QaStatus.NOT_SUPPORTED -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("${item.code}. ${item.title}", style = MaterialTheme.typography.titleSmall)
                        Text(item.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    NovaStatusPill(text = item.status.label, color = color)
                }
            }
        }
    }
}
