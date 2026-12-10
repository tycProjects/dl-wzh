package com.jm2k.ultimate.v21.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jm2k.ultimate.v21.model.*

private val GoldAccent = Color(0xFFD4AF37)
private val ObsidianDark = Color(0xFF0E0F12)
private val CardDark = Color(0xFF181A20)
private val CardLight = Color(0xFFFFFFFF)
private val BgLight = Color(0xFFF4F5F7)

enum class NavTab(val label: String) {
    LIBRARY("Library"),
    FEATURES("Features"),
    UNLOCK("Unlock"),
    SEARCH("Search"),
    SAVE("Save")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Jm2kUltimateScreen(
    session: ImportedLibrarySession?,
    isAnalyzing: Boolean,
    statusBanner: String,
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onImportClicked: () -> Unit,
    onCancelAnalysis: () -> Unit,
    onAttemptUnlock: (DiscoveredFeature) -> Unit,
    onSaveModifiedLibrary: () -> Unit,
    onRestoreBackup: () -> Unit,
    onMarkRuntimeTestResult: (Boolean) -> Unit
) {
    var darkTheme by remember { mutableStateOf(true) }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = GoldAccent,
            onPrimary = Color.Black,
            background = ObsidianDark,
            surface = CardDark,
            onBackground = Color(0xFFF2F3F5),
            onSurface = Color(0xFFF2F3F5)
        )
    } else {
        lightColorScheme(
            primary = GoldAccent,
            onPrimary = Color.Black,
            background = BgLight,
            surface = CardLight,
            onBackground = Color(0xFF141518),
            onSurface = Color(0xFF141518)
        )
    }

    MaterialTheme(colorScheme = colorScheme) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "JM2K ULTIMATE V21",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent
                            )
                            Text(
                                text = "NBA 2K20 v98.0.2 • ARM64-v8a ELF64",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { darkTheme = !darkTheme }) {
                            Icon(
                                imageVector = if (darkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = "Toggle theme",
                                tint = GoldAccent
                            )
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    NavTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            NavTab.LIBRARY -> Icons.Default.FolderOpen
                            NavTab.FEATURES -> Icons.Default.Dashboard
                            NavTab.UNLOCK -> Icons.Default.LockOpen
                            NavTab.SEARCH -> Icons.Default.Search
                            NavTab.SAVE -> Icons.Default.Save
                        }
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                StatusStripCard(
                    statusText = statusBanner,
                    isAnalyzing = isAnalyzing,
                    onCancel = onCancelAnalysis
                )

                Spacer(modifier = Modifier.height(10.dp))

                when (selectedTab) {
                    NavTab.LIBRARY -> LibraryTabContent(
                        session = session,
                        onImportClicked = onImportClicked
                    )
                    NavTab.FEATURES -> FeaturesTabContent(
                        session = session,
                        onImportClicked = onImportClicked
                    )
                    NavTab.UNLOCK -> UnlockTabContent(
                        session = session,
                        onAttemptUnlock = onAttemptUnlock
                    )
                    NavTab.SEARCH -> SearchTabContent(session = session)
                    NavTab.SAVE -> SaveTabContent(
                        session = session,
                        onSaveModifiedLibrary = onSaveModifiedLibrary,
                        onRestoreBackup = onRestoreBackup,
                        onMarkRuntimeTestResult = onMarkRuntimeTestResult
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusStripCard(
    statusText: String,
    isAnalyzing: Boolean,
    onCancel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isAnalyzing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = GoldAccent
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            if (isAnalyzing) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = GoldAccent)
                }
            }
        }
    }
}

@Composable
private fun LibraryTabContent(
    session: ImportedLibrarySession?,
    onImportClicked: () -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(
                onClick = onImportClicked,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("IMPORT LIBRARY", fontWeight = FontWeight.SemiBold)
            }
        }

        if (session == null) {
            item {
                InfoCard(
                    title = "No Library Imported Yet",
                    body = "Tap IMPORT LIBRARY to select an NBA 2K20 .so shared library via Android Storage Access Framework. Files of any size are streamed safely."
                )
            }
        } else {
            val r = session.report
            val sizeMb = "%.2f MB".format(session.actualSizeBytes / (1024.0 * 1024.0))
            item {
                InfoCard(
                    title = session.displayName,
                    body = buildString {
                        appendLine("Actual Size: $sizeMb (${session.actualSizeBytes} bytes)")
                        appendLine("Architecture: ${r.architecture.label}")
                        appendLine("ELF Class: ${r.elfClass.label} • ${r.endianness.label}")
                        appendLine("Status: ${r.statusMessage}")
                        appendLine("SONAME: ${r.soname ?: "Not declared"}")
                        appendLine("GNU Build ID: ${r.gnuBuildId ?: "Not present"}")
                        appendLine("Debug Info: ${r.debugInfoSummary}")
                        appendLine("PT_LOAD Segments: ${r.loadableSegments.size} • Symbols: ${r.symbols.size} • Dependencies: ${r.neededLibraries.size}")
                    }.trim()
                )
            }

            if (r.missingInfoExplanations.isNotEmpty()) {
                item {
                    InfoCard(
                        title = "Unrecoverable / Stripped Information",
                        body = r.missingInfoExplanations.joinToString("\n• ", prefix = "• ")
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturesTabContent(
    session: ImportedLibrarySession?,
    onImportClicked: () -> Unit
) {
    if (session == null) {
        EmptyImportPrompt(onImportClicked)
        return
    }

    var selectedCategory by remember { mutableStateOf<FeatureCategory?>(null) }
    val filtered = remember(session.features, selectedCategory) {
        selectedCategory?.let { cat -> session.features.filter { it.category == cat } } ?: session.features
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            ScrollableCategoryRow(
                selected = selectedCategory,
                onSelect = { selectedCategory = it }
            )
        }
        items(filtered, key = { it.id }) { feature ->
            FeatureDetailCard(feature = feature)
        }
    }
}

@Composable
private fun ScrollableCategoryRow(
    selected: FeatureCategory?,
    onSelect: (FeatureCategory?) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("All") }
            )
        }
        items(FeatureCategory.entries) { cat ->
            FilterChip(
                selected = selected == cat,
                onClick = { onSelect(if (selected == cat) null else cat) },
                label = { Text(cat.displayName, maxLines = 1, softWrap = false) }
            )
        }
    }
}

@Composable
private fun FeatureDetailCard(feature: DiscoveredFeature) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = feature.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = feature.availability.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = GoldAccent
                )
            }

            Text(
                text = "Category: ${feature.category.displayName} • ${feature.modificationStatus.label}",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 2.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(text = feature.description, style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "How it works: ${feature.howItWorks}",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (feature.evidenceFound.isEmpty()) {
                    "Evidence: None found in library."
                } else {
                    "Evidence:\n• " + feature.evidenceFound.joinToString("\n• ")
                },
                style = MaterialTheme.typography.bodySmall
            )

            if (feature.relatedSymbols.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Related Symbols: ${feature.relatedSymbols.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Dependencies: ${feature.requiredDependencies.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Limitations: ${feature.limitations}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun UnlockTabContent(
    session: ImportedLibrarySession?,
    onAttemptUnlock: (DiscoveredFeature) -> Unit
) {
    if (session == null) {
        InfoCard(
            title = "Import a Library First",
            body = "Unlock availability is determined strictly by real binary evidence, target compatibility, and verified patch implementations."
        )
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            InfoCard(
                title = "Unlock Gatekeeping Policy",
                body = "Unlock is enabled ONLY when a real, verified modification implementation exists for this library and architecture. Fake unlocks and label-only edits are disabled."
            )
        }
        items(session.features, key = { "unlock_${it.id}" }) { feature ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = feature.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Status: ${feature.availability.label} • ${feature.modificationStatus.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = feature.limitations,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (feature.isUnlockSupported) {
                        Button(
                            onClick = { onAttemptUnlock(feature) },
                            enabled = !feature.isUnlockedInSession,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (feature.isUnlockedInSession) "Unlocked in Session" else "Unlock Feature")
                        }
                    } else {
                        Text(
                            text = "Cannot Unlock: No verified modification implementation available.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTabContent(session: ImportedLibrarySession?) {
    if (session == null) {
        InfoCard(
            title = "Nothing to Search Yet",
            body = "Import a library to search across actual discovered features, symbols, categories, descriptions, and dependencies."
        )
        return
    }

    var query by remember { mutableStateOf("") }
    val matches = remember(query, session.features) {
        val q = query.trim()
        if (q.isEmpty()) session.features
        else session.features.filter { f ->
            f.name.contains(q, ignoreCase = true) ||
                f.category.displayName.contains(q, ignoreCase = true) ||
                f.description.contains(q, ignoreCase = true) ||
                f.relatedSymbols.any { it.contains(q, ignoreCase = true) } ||
                f.requiredDependencies.any { it.contains(q, ignoreCase = true) } ||
                f.evidenceFound.any { it.contains(q, ignoreCase = true) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search feature, symbol, category, dependency") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(matches, key = { "search_${it.id}" }) { feature ->
                FeatureDetailCard(feature = feature)
            }
        }
    }
}

@Composable
private fun SaveTabContent(
    session: ImportedLibrarySession?,
    onSaveModifiedLibrary: () -> Unit,
    onRestoreBackup: () -> Unit,
    onMarkRuntimeTestResult: (Boolean) -> Unit
) {
    if (session == null) {
        InfoCard(
            title = "No Library Loaded",
            body = "Import a library first to create a backup and save a separate modified output file."
        )
        return
    }

    val outSizeMb = session.lastSavedOutputSizeBytes?.let { "%.2f MB".format(it / (1024.0 * 1024.0)) } ?: "Not saved yet"

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Button(
                onClick = onSaveModifiedLibrary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("SAVE MODIFIED LIBRARY", fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            OutlinedButton(
                onClick = onRestoreBackup,
                enabled = session.backupFilePath != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Restore, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Restore Original Backup")
            }
        }

        item {
            InfoCard(
                title = "Output & Backup Summary",
                body = buildString {
                    appendLine("Original File Preserved: ${session.backupFilePath != null}")
                    appendLine("Last Saved Output: ${session.lastSavedOutputPath ?: "None"}")
                    appendLine("Output Size: $outSizeMb")
                    appendLine("Applied Patch IDs: ${if (session.appliedPatchIds.isEmpty()) "None" else session.appliedPatchIds.joinToString(", ")}")
                    appendLine("Note: Saving a file never claims in-game success without an actual in-game test.")
                }.trim()
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Verification Stages",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    session.verificationStages.forEach { st ->
                        Text(
                            text = "[${st.state.name}] ${st.stage.title}: ${st.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onMarkRuntimeTestResult(true) }) {
                            Text("In-Game Test Passed")
                        }
                        OutlinedButton(onClick = { onMarkRuntimeTestResult(false) }) {
                            Text("In-Game Test Failed")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = GoldAccent
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = body, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun EmptyImportPrompt(onImportClicked: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("No library analyzed yet.", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onImportClicked) {
            Text("IMPORT LIBRARY")
        }
    }
}
