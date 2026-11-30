package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.KnowledgeDoc
import com.example.data.model.UiState
import com.example.ui.components.MediaUtils
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.NexusViewModel
import kotlinx.coroutines.launch

@Composable
fun MemoryRagScreen(
    viewModel: NexusViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val knowledgeState by viewModel.knowledgeDocsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    // Draft fields for Add/Edit dialog
    var editDocId by remember { mutableStateOf<String?>(null) }
    var draftTitle by remember { mutableStateOf("") }
    var draftCategory by remember { mutableStateOf("Architecture") }
    var draftTags by remember { mutableStateOf("") }
    var draftContent by remember { mutableStateOf("") }

    // Zero-permission SAF text/markdown file importer
    val fileImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = MediaUtils.readTextFromUri(context, uri)
                if (!text.isNullOrBlank()) {
                    editDocId = null
                    draftTitle = uri.lastPathSegment?.substringAfterLast('/')?.take(80)
                        ?: "Imported Knowledge"
                    draftCategory = "Document"
                    draftTags = "imported, rag"
                    draftContent = text
                    showAddDialog = true
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Memory & RAG Base",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Grounded cloud knowledge & persistent AI instructions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(
                    label = if (settings.autoRagEnabled) "RAG ACTIVE" else "RAG PAUSED",
                    containerColor = if (settings.autoRagEnabled) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (settings.autoRagEnabled) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("RAG Knowledge") },
                icon = { Icon(Icons.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Long-Term Profile") },
                icon = { Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        if (selectedTab == 0) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search knowledge chunks...") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rag_search_input")
                        )
                        OutlinedButton(
                            onClick = {
                                fileImporter.launch(arrayOf("text/plain", "text/markdown", "application/json"))
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("rag_import_file_button")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = "Import text document")
                        }
                    }

                    when (val state = knowledgeState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }

                        is UiState.Success -> {
                            val filtered = remember(state.data, searchQuery) {
                                val q = searchQuery.trim().lowercase()
                                if (q.isEmpty()) state.data
                                else state.data.filter { doc ->
                                    doc.title.lowercase().contains(q) ||
                                        doc.content.lowercase().contains(q) ||
                                        doc.category.lowercase().contains(q) ||
                                        doc.tags.any { it.lowercase().contains(q) }
                                }
                            }

                            if (filtered.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(22.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Build Your Enterprise Knowledge Base",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Add architecture docs, business policies, API specs, or import .txt/.md files. Active chunks automatically ground Gemini & your Secondary AI via hybrid RAG retrieval.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(bottom = 84.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(filtered, key = { it.id }) { doc ->
                                        KnowledgeDocCard(
                                            doc = doc,
                                            onToggleActive = { enabled ->
                                                viewModel.toggleKnowledgeDoc(doc.id, enabled)
                                            },
                                            onEdit = {
                                                editDocId = doc.id
                                                draftTitle = doc.title
                                                draftCategory = doc.category
                                                draftTags = doc.tags.joinToString(", ")
                                                draftContent = doc.content
                                                showAddDialog = true
                                            },
                                            onDelete = { viewModel.deleteKnowledgeDoc(doc.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                FloatingActionButton(
                    onClick = {
                        editDocId = null
                        draftTitle = ""
                        draftCategory = "Architecture"
                        draftTags = ""
                        draftContent = ""
                        showAddDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(20.dp)
                        .testTag("rag_add_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Add knowledge document")
                }
            }
        } else {
            LongTermProfileTab(
                profileState = profileState,
                onSaveProfile = { name, role, instructions, lang ->
                    viewModel.saveUserProfile(name, role, instructions, lang)
                }
            )
        }
    }

    if (showAddDialog) {
        val categories = listOf("Architecture", "Policy", "API Spec", "Notes", "Document")
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (editDocId == null) "Add RAG Knowledge" else "Edit RAG Knowledge") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = draftCategory == cat,
                                onClick = { draftCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = draftTags,
                        onValueChange = { draftTags = it },
                        label = { Text("Tags (comma separated)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftContent,
                        onValueChange = { draftContent = it },
                        label = { Text("Knowledge Content") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveKnowledgeDoc(
                            docId = editDocId,
                            title = draftTitle,
                            category = draftCategory,
                            content = draftContent,
                            tagsRaw = draftTags
                        )
                        showAddDialog = false
                    },
                    enabled = draftTitle.isNotBlank() && draftContent.isNotBlank()
                ) {
                    Text("Save to Cloud")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun KnowledgeDocCard(
    doc: KnowledgeDoc,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        label = doc.category.uppercase(),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (doc.tags.isNotEmpty()) {
                        StatusPill(label = doc.tags.take(2).joinToString(" • "))
                    }
                }
                Switch(
                    checked = doc.active,
                    onCheckedChange = onToggleActive
                )
            }
            Text(
                text = doc.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = doc.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Text("Edit")
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Delete knowledge item",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun LongTermProfileTab(
    profileState: UiState<com.example.data.model.UserProfile?>,
    onSaveProfile: (String, String, String, String) -> Unit
) {
    val loadedProfile = (profileState as? UiState.Success)?.data
    var displayName by remember { mutableStateOf("") }
    var roleTitle by remember { mutableStateOf("") }
    var customInstructions by remember { mutableStateOf("") }
    var preferredLanguage by remember { mutableStateOf("Auto") }
    var hydrated by remember { mutableStateOf(false) }

    LaunchedEffect(loadedProfile) {
        if (loadedProfile != null && !hydrated) {
            displayName = loadedProfile.displayName
            roleTitle = loadedProfile.roleTitle
            customInstructions = loadedProfile.customInstructions
            preferredLanguage = loadedProfile.preferredLanguage.ifBlank { "Auto" }
            hydrated = true
        }
    }

    val languages = listOf("Auto", "Amharic", "English", "Bilingual (AM + EN)")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Persistent AI Memory Profile",
            style = MaterialTheme.typography.titleLarge
        )
        Text(
            text = "Automatically injected into every Gemini and Secondary AI conversation so agents remember your role, style, and preferred language.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Your Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_name_input")
        )

        OutlinedTextField(
            value = roleTitle,
            onValueChange = { roleTitle = it },
            label = { Text("Role / Specialization (e.g., AI Founder, Android Architect)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_role_input")
        )

        Text(
            text = "PREFERRED LANGUAGE",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            languages.forEach { lang ->
                FilterChip(
                    selected = preferredLanguage == lang,
                    onClick = { preferredLanguage = lang },
                    label = { Text(lang) }
                )
            }
        }

        OutlinedTextField(
            value = customInstructions,
            onValueChange = { customInstructions = it },
            label = { Text("Global Custom Instructions") },
            placeholder = { Text("e.g., Always provide production-ready architectures, highlight trade-offs, and keep explanations crisp.") },
            minLines = 4,
            maxLines = 8,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_instructions_input")
        )

        Button(
            onClick = {
                onSaveProfile(displayName, roleTitle, customInstructions, preferredLanguage)
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("profile_save_button")
        ) {
            Text("Save Long-Term Profile")
        }
    }
}
