package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.model.NovaSection
import com.example.model.ProjectVersion
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaRose
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FileExplorerScreen(
    ui: StudioUiState,
    onOpenInStudio: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDuplicateFile: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onToggleExportSelection: (String) -> Unit,
    onSaveAll: () -> Unit,
    onNavigate: (NovaSection) -> Unit
) {
    val project = ui.activeProject
    var search by remember { mutableStateOf("") }
    var showCreateFile by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var inputPath by remember { mutableStateOf("") }
    var renameSource by remember { mutableStateOf<String?>(null) }
    var renameDest by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Project File Explorer",
            subtitle = "Manage folders, files, sizes & export selection",
            icon = Icons.Filled.FolderOpen
        )

        if (project == null) {
            NovaGlassCard {
                Text("No active project loaded.", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onNavigate(NovaSection.APP_BUILDER) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open App Builder")
                }
            }
            return
        }

        NovaGlassCard {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("Search project files") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = { inputPath = ""; showCreateFile = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New File")
                }
                OutlinedButton(onClick = { inputPath = "assets/"; showCreateFolder = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Folder")
                }
                OutlinedButton(onClick = onSaveAll, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Project")
                }
                OutlinedButton(onClick = { onNavigate(NovaSection.EXPORT_CENTER) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Export Selected (${ui.selectedExportPaths.size})")
                }
            }
        }

        val filtered = project.files.filter {
            search.isBlank() || it.path.contains(search, ignoreCase = true)
        }
        val grouped = filtered.groupBy { it.folderPath.ifBlank { "/" } }

        grouped.forEach { (folder, files) ->
            NovaGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = folder,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(Modifier.height(8.dp))
                files.forEach { file ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenInStudio(file.path) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = file.path in ui.selectedExportPaths,
                            onCheckedChange = { onToggleExportSelection(file.path) }
                        )
                        Icon(Icons.Filled.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${file.language.uppercase()} • ${file.sizeBytes} bytes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDuplicateFile(file.path) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate ${file.fileName}")
                        }
                        IconButton(onClick = {
                            renameSource = file.path
                            renameDest = file.path
                        }) {
                            Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename ${file.fileName}")
                        }
                        IconButton(
                            onClick = { onDeleteFile(file.path) },
                            enabled = project.files.size > 1
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${file.fileName}")
                        }
                    }
                }
            }
        }
    }

    if (showCreateFile || showCreateFolder) {
        AlertDialog(
            onDismissRequest = { showCreateFile = false; showCreateFolder = false },
            title = { Text(if (showCreateFolder) "Create Folder (with .gitkeep)" else "Create New File") },
            text = {
                OutlinedTextField(
                    value = inputPath,
                    onValueChange = { inputPath = it },
                    label = { Text(if (showCreateFolder) "Folder path e.g. components/" else "File path e.g. scripts/api.js") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val target = if (showCreateFolder) {
                        val trimmed = inputPath.trim().trimEnd('/')
                        if (trimmed.isBlank()) "" else "$trimmed/README.txt"
                    } else inputPath
                    if (target.isNotBlank()) onCreateFile(target)
                    showCreateFile = false
                    showCreateFolder = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFile = false; showCreateFolder = false }) { Text("Cancel") }
            }
        )
    }

    if (renameSource != null) {
        AlertDialog(
            onDismissRequest = { renameSource = null },
            title = { Text("Rename ${renameSource}") },
            text = {
                OutlinedTextField(
                    value = renameDest,
                    onValueChange = { renameDest = it },
                    label = { Text("New relative path") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    renameSource?.let { onRenameFile(it, renameDest) }
                    renameSource = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameSource = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ProjectHistoryScreen(
    ui: StudioUiState,
    onSaveSnapshot: (String) -> Unit,
    onRestoreVersion: (ProjectVersion) -> Unit,
    onNavigate: (NovaSection) -> Unit
) {
    val project = ui.activeProject
    var snapshotLabel by remember { mutableStateOf("") }
    var compareTarget by remember { mutableStateOf<ProjectVersion?>(null) }
    var confirmRestoreTarget by remember { mutableStateOf<ProjectVersion?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Project Version History",
            subtitle = "Save snapshots, compare file changes & restore earlier states",
            icon = Icons.Filled.History
        )

        if (project == null) {
            NovaGlassCard {
                Text("Open or generate a project to manage version snapshots.")
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onNavigate(NovaSection.APP_BUILDER) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Go to App Builder")
                }
            }
            return
        }

        NovaGlassCard {
            Text("Create Snapshot", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = snapshotLabel,
                    onValueChange = { snapshotLabel = it },
                    placeholder = { Text("e.g. Before adding auth modal") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onSaveSnapshot(snapshotLabel)
                        snapshotLabel = ""
                    },
                    modifier = Modifier.heightIn(min = 50.dp)
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save")
                }
            }
        }

        if (compareTarget != null) {
            val target = compareTarget!!
            val currentMap = project.files.associateBy { it.path }
            val targetMap = target.files.associateBy { it.path }
            val allPaths = (currentMap.keys + targetMap.keys).sorted()
            NovaGlassCard(accentBorder = MaterialTheme.colorScheme.secondary) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Comparing Current vs ${target.label}", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { compareTarget = null }) { Text("Close") }
                }
                Spacer(Modifier.height(6.dp))
                allPaths.forEach { path ->
                    val cur = currentMap[path]
                    val old = targetMap[path]
                    val status = when {
                        cur == null -> "DELETED since snapshot"
                        old == null -> "ADDED since snapshot"
                        cur.content != old.content -> "MODIFIED (${old.sizeBytes}B -> ${cur.sizeBytes}B)"
                        else -> "UNCHANGED"
                    }
                    val color = when {
                        status.startsWith("DELETED") -> NovaRose
                        status.startsWith("ADDED") -> NovaEmerald
                        status.startsWith("MODIFIED") -> NovaAmber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = "$path — $status",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = color,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        if (project.versions.isEmpty()) {
            NovaGlassCard {
                Text("No snapshots saved yet.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            project.versions.forEach { ver ->
                NovaGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ver.label, style = MaterialTheme.typography.titleSmall)
                            Text(ver.timestampLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        NovaStatusPill(text = "${ver.files.size} files", color = MaterialTheme.colorScheme.primary)
                    }
                    if (ver.changedFiles.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Files: ${ver.changedFiles.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { compareTarget = ver },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Compare")
                        }
                        Button(
                            onClick = {
                                if (ui.isEditorDirty) confirmRestoreTarget = ver else onRestoreVersion(ver)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }
    }

    if (confirmRestoreTarget != null) {
        AlertDialog(
            onDismissRequest = { confirmRestoreTarget = null },
            title = { Text("Discard Unsaved Editor Changes?") },
            text = { Text("You have unsaved edits in Code Studio. Restoring '${confirmRestoreTarget?.label}' will replace your active working files.") },
            confirmButton = {
                Button(onClick = {
                    confirmRestoreTarget?.let(onRestoreVersion)
                    confirmRestoreTarget = null
                }) { Text("Restore Anyway") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRestoreTarget = null }) { Text("Cancel") }
            }
        )
    }
}
