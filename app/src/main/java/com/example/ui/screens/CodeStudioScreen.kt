package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.export.NovaExportManager
import com.example.model.EditorSettings
import com.example.model.NovaSection
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaCyan
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaRose
import com.example.ui.theme.NovaViolet
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodeStudioScreen(
    ui: StudioUiState,
    settings: EditorSettings,
    onSelectFile: (String) -> Unit,
    onBufferChange: (String) -> Unit,
    onSaveChanges: () -> Unit,
    onResetFile: () -> Unit,
    onFindReplace: (String, String, Boolean) -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onFixWithAi: () -> Unit,
    onApplyPatch: () -> Unit,
    onRejectPatch: () -> Unit,
    onRestoreBackup: () -> Unit,
    onNavigate: (NovaSection) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val project = ui.activeProject
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var highlightView by remember { mutableStateOf(false) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var newFilePath by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf("") }

    val singleFileSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            val content = NovaExportManager.redactSecrets(ui.editorBuffer)
            NovaExportManager.writeBytesToUri(context, uri, content.toByteArray(Charsets.UTF_8))
                .onSuccess { onMessage("Saved ${ui.selectedFilePath ?: "file"} to device.") }
                .onFailure { onMessage("Download failed: ${it.message}") }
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
            title = "Code Studio",
            subtitle = "Inspect, edit, validate, search & repair source files",
            icon = Icons.Filled.Code
        )

        if (project == null || project.files.isEmpty()) {
            NovaGlassCard {
                Text(
                    text = "No Active Project Open",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Generate an app or load a template in App Builder to open files in Code Studio.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onNavigate(NovaSection.APP_BUILDER) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Open App Builder")
                }
            }
            return
        }

        // File Tabs
        NovaGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (ui.isEditorDirty) {
                    NovaStatusPill(text = "Unsaved Changes", color = NovaAmber)
                } else {
                    NovaStatusPill(text = "Synced", color = NovaEmerald)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                project.files.forEach { file ->
                    FilterChip(
                        selected = file.path == ui.selectedFilePath,
                        onClick = { onSelectFile(file.path) },
                        label = { Text(file.path, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = { showCreateDialog = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New File")
                }
                OutlinedButton(
                    onClick = {
                        renameTarget = ui.selectedFilePath.orEmpty()
                        showRenameDialog = true
                    },
                    enabled = ui.selectedFilePath != null,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rename")
                }
                OutlinedButton(
                    onClick = { ui.selectedFilePath?.let(onDeleteFile) },
                    enabled = project.files.size > 1 && ui.selectedFilePath != null,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
                OutlinedButton(onClick = { showFindReplace = !showFindReplace }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.FindReplace, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Find/Replace")
                }
                OutlinedButton(onClick = { highlightView = !highlightView }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (highlightView) "Edit Mode" else "Syntax View")
                }
            }
        }

        // Find & Replace Panel
        if (showFindReplace) {
            NovaGlassCard(accentBorder = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
                Text("Search & Replace", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = findQuery,
                    onValueChange = { findQuery = it },
                    label = { Text("Find text") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = replaceQuery,
                    onValueChange = { replaceQuery = it },
                    label = { Text("Replace with") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                val matchCount = if (findQuery.isNotEmpty()) {
                    ui.editorBuffer.windowed(findQuery.length).count { it == findQuery }
                } else 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$matchCount match(es)", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onFindReplace(findQuery, replaceQuery, false) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Replace 1") }
                        Button(
                            onClick = { onFindReplace(findQuery, replaceQuery, true) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Replace All") }
                    }
                }
            }
        }

        // Pending AI Patch Review Card
        val patch = ui.pendingPatch
        if (patch != null) {
            NovaGlassCard(accentBorder = MaterialTheme.colorScheme.secondary) {
                Text(
                    text = "AI Patch Ready: ${patch.title}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Target: ${patch.targetFilePath}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = patch.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Preview (first 24 lines):\n" + patch.patchedContent.lines().take(24).joinToString("\n"),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .padding(10.dp)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApplyPatch,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("apply_ai_patch_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Apply Fix")
                    }
                    OutlinedButton(
                        onClick = onRejectPatch,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("reject_ai_patch_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject")
                    }
                }
            }
        }

        // Main Code Editor / Syntax Highlight View
        NovaGlassCard {
            val lineCount = ui.editorBuffer.lines().size
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${ui.selectedFilePath ?: "—"} ($lineCount lines, ${ui.editorBuffer.toByteArray().size} B)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (ui.previousFilesBackup != null) {
                    TextButton(onClick = onRestoreBackup) {
                        Text("Restore Previous Version")
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (highlightView) {
                val highlighted = remember(ui.editorBuffer, ui.selectedFilePath) {
                    buildSyntaxHighlightedCode(ui.editorBuffer)
                }
                val horizontalModifier = if (settings.wordWrap) Modifier else Modifier.horizontalScroll(rememberScrollState())
                Text(
                    text = highlighted,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = settings.editorFontSizeSp.sp,
                        lineHeight = (settings.editorFontSizeSp + 6).sp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .padding(12.dp)
                        .then(horizontalModifier)
                )
            } else {
                OutlinedTextField(
                    value = ui.editorBuffer,
                    onValueChange = onBufferChange,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = settings.editorFontSizeSp.sp,
                        lineHeight = (settings.editorFontSizeSp + 6).sp
                    ),
                    minLines = 14,
                    maxLines = 24,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("code_studio_editor_input")
                )
            }

            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSaveChanges,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("save_code_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Save Changes")
                }
                OutlinedButton(
                    onClick = onFixWithAi,
                    enabled = !ui.isAssistantThinking,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("fix_with_ai_button")
                ) {
                    if (ui.isAssistantThinking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Fix with AI")
                }
                OutlinedButton(
                    onClick = {
                        copyToClipboard(context, ui.selectedFilePath ?: "code", ui.editorBuffer, onMessage)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Code")
                }
                OutlinedButton(
                    onClick = {
                        val name = ui.selectedFilePath?.substringAfterLast('/') ?: "source.txt"
                        singleFileSaveLauncher.launch(name)
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download")
                }
                OutlinedButton(onClick = onResetFile, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset File")
                }
            }
        }

        // Validation Issues Card
        NovaGlassCard(
            accentBorder = if (ui.validationIssues.any { it.severity == "ERROR" }) {
                NovaRose.copy(alpha = 0.6f)
            } else {
                NovaEmerald.copy(alpha = 0.45f)
            }
        ) {
            Text(
                text = "Code Validation (${ui.validationIssues.size} issue(s))",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(6.dp))
            if (ui.validationIssues.isEmpty()) {
                Text(
                    text = "All basic HTML/CSS/JS syntax, path safety, and secret checks passed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NovaEmerald
                )
            } else {
                ui.validationIssues.forEach { issue ->
                    Text(
                        text = "[${issue.severity}] ${issue.filePath}: ${issue.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (issue.severity == "ERROR") NovaRose else NovaAmber,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = newFilePath,
                    onValueChange = { newFilePath = it },
                    label = { Text("Relative path (e.g. scripts/utils.js)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateFile(newFilePath)
                    newFilePath = ""
                    showCreateDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renameTarget,
                    onValueChange = { renameTarget = it },
                    label = { Text("New path") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    ui.selectedFilePath?.let { onRenameFile(it, renameTarget) }
                    showRenameDialog = false
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun buildSyntaxHighlightedCode(source: String): AnnotatedString = buildAnnotatedString {
    append(source)
    val commentRegex = Regex("""(//[^\n]*|/\*[\s\S]*?\*/|<!--[\s\S]*?-->)""")
    val stringRegex = Regex("""("[^"\n]*"|'[^'\n]*'|`[^`\n]*`)""")
    val keywordRegex = Regex("""\b(const|let|var|function|return|if|else|for|while|import|export|class|async|await|try|catch|document|window|localStorage)\b""")
    val tagRegex = Regex("""</?[a-zA-Z0-9\-]+>?""")

    tagRegex.findAll(source).forEach { m ->
        addStyle(SpanStyle(color = NovaCyan, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
    }
    keywordRegex.findAll(source).forEach { m ->
        addStyle(SpanStyle(color = NovaViolet, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
    }
    stringRegex.findAll(source).forEach { m ->
        addStyle(SpanStyle(color = NovaEmerald), m.range.first, m.range.last + 1)
    }
    commentRegex.findAll(source).forEach { m ->
        addStyle(SpanStyle(color = Color(0xFF64748B)), m.range.first, m.range.last + 1)
    }
}
