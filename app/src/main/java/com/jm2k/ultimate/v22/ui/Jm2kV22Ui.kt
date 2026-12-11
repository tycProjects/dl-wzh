package com.jm2k.ultimate.v22.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.jm2k.ultimate.v22.model.*
import com.jm2k.ultimate.v22.search.SearchHit

private val DarkNavyBg = Color(0xFF090D16)
private val NavySurface = Color(0xFF111827)
private val GoldAccent = Color(0xFFE5B84B)
private val TextLight = Color(0xFFF3F4F6)
private val TextMuted = Color(0xFF9CA3AF)

enum class V22Nav(val label: String) {
    LIBRARY("LIBRARY"),
    FEATURES("FEATURES"),
    COMPARE("COMPARE"),
    SEARCH("SEARCH"),
    DETAILS("DETAILS")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Jm2kV22Screen(
    reports: Map<LibSlot, ElfLibraryReport>,
    activeSlot: LibSlot,
    features: List<DiscoveredGameFeature>,
    selectedFeatureId: String?,
    comparison: ThreeLibraryComparisonResult?,
    lastIntegrity: IntegrityCheckResult?,
    isBusy: Boolean,
    progressText: String,
    nav: V22Nav,
    onNav: (V22Nav) -> Unit,
    onSelectSlot: (LibSlot) -> Unit,
    onImportSlot: (LibSlot) -> Unit,
    onCancel: () -> Unit,
    onSelectFeature: (String) -> Unit,
    onSaveAnalysis: () -> Unit,
    onSaveValidatedCopy: () -> Unit,
    onSearchQuery: (String) -> List<SearchHit>
) {
    val scheme = darkColorScheme(
        primary = GoldAccent,
        onPrimary = Color.Black,
        background = DarkNavyBg,
        surface = NavySurface,
        onBackground = TextLight,
        onSurface = TextLight
    )

    MaterialTheme(colorScheme = scheme) {
        Scaffold(
            containerColor = DarkNavyBg,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = DarkNavyBg),
                    title = {
                        Column {
                            Text(
                                text = "JM2K ULTIMATE V22",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent
                            )
                            Text(
                                text = "NBA 2K20 v98.0.2 • 3-LIB ANALYZER",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = NavySurface) {
                    V22Nav.entries.forEach { item ->
                        val icon = when (item) {
                            V22Nav.LIBRARY -> Icons.Default.Folder
                            V22Nav.FEATURES -> Icons.Default.GridView
                            V22Nav.COMPARE -> Icons.Default.CompareArrows
                            V22Nav.SEARCH -> Icons.Default.Search
                            V22Nav.DETAILS -> Icons.Default.Info
                        }
                        NavigationBarItem(
                            selected = nav == item,
                            onClick = { onNav(item) },
                            icon = { Icon(icon, contentDescription = item.label) },
                            label = { Text(item.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                ProgressBanner(text = progressText, isBusy = isBusy, onCancel = onCancel)
                Spacer(modifier = Modifier.height(10.dp))

                when (nav) {
                    V22Nav.LIBRARY -> LibraryScreen(
                        reports = reports,
                        activeSlot = activeSlot,
                        lastIntegrity = lastIntegrity,
                        onSelectSlot = onSelectSlot,
                        onImportSlot = onImportSlot,
                        onSaveAnalysis = onSaveAnalysis,
                        onSaveValidatedCopy = onSaveValidatedCopy
                    )
                    V22Nav.FEATURES -> FeaturesScreen(
                        features = features,
                        onOpenFeature = { id ->
                            onSelectFeature(id)
                            onNav(V22Nav.DETAILS)
                        }
                    )
                    V22Nav.COMPARE -> CompareScreen(comparison = comparison)
                    V22Nav.SEARCH -> SearchScreen(onSearch = onSearchQuery)
                    V22Nav.DETAILS -> DetailsScreen(
                        activeReport = reports[activeSlot],
                        feature = features.firstOrNull { it.id == selectedFeatureId } ?: features.firstOrNull()
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressBanner(text: String, isBusy: Boolean, onCancel: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NavySurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = GoldAccent
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = TextLight,
                modifier = Modifier.weight(1f)
            )
            if (isBusy) {
                TextButton(onClick = onCancel) {
                    Text("Cancel", color = GoldAccent)
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    reports: Map<LibSlot, ElfLibraryReport>,
    activeSlot: LibSlot,
    lastIntegrity: IntegrityCheckResult?,
    onSelectSlot: (LibSlot) -> Unit,
    onImportSlot: (LibSlot) -> Unit,
    onSaveAnalysis: () -> Unit,
    onSaveValidatedCopy: () -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(LibSlot.entries) { slot ->
            val rep = reports[slot]
            val isSelected = slot == activeSlot
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NavySurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectSlot(slot) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = slot.label + if (isSelected) " (Active)" else "",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = GoldAccent
                            )
                            Text(
                                text = slot.roleDescription,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Button(
                            onClick = { onImportSlot(slot) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Import")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    if (rep == null) {
                        Text(
                            text = "Not imported yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        val mb = "%.2f MB".format(rep.fileSizeBytes / (1024.0 * 1024.0))
                        Text(
                            text = "File: ${rep.fileName} ($mb)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextLight
                        )
                        Text(
                            text = "${rep.elfClass.label} • ${rep.architecture.label} • ${rep.statusSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        Text(
                            text = "SONAME: ${rep.soname ?: "none"} • Build ID: ${rep.buildIdHex?.take(16) ?: "none"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }
        }

        if (reports[activeSlot] != null) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onSaveAnalysis,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("SAVE ANALYSIS", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onSaveValidatedCopy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("SAVE COPY", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (lastIntegrity != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NavySurface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Output & Integrity Verification",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldAccent
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Path: ${lastIntegrity.outputPath}", style = MaterialTheme.typography.bodySmall)
                        Text("Size: ${lastIntegrity.actualSizeBytes} bytes", style = MaterialTheme.typography.bodySmall)
                        Text("SHA-256: ${lastIntegrity.sha256Hex}", style = MaterialTheme.typography.bodySmall)
                        Text("ELF Valid: ${lastIntegrity.elfValid} • Original Preserved: ${lastIntegrity.originalBackupPreserved}", style = MaterialTheme.typography.bodySmall)
                        Text(lastIntegrity.operationRecord, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun FeaturesScreen(
    features: List<DiscoveredGameFeature>,
    onOpenFeature: (String) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(features, key = { it.id }) { f ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = NavySurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenFeature(f.id) }
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = f.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = GoldAccent,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = f.availability.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextLight
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = f.description, style = MaterialTheme.typography.bodySmall)
                    Text(text = "Compatibility: ${f.compatibility}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text(text = "Status: ${f.verificationStatus}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun CompareScreen(comparison: ThreeLibraryComparisonResult?) {
    if (comparison == null) {
        Surface(shape = RoundedCornerShape(16.dp), color = NavySurface, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Import two or three libraries in LIBRARY tab to view differences and conflicts.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(14.dp)
            )
        }
        return
    }

    var filterMode by remember { mutableStateOf<PairComparisonMode?>(null) }
    val visibleConflicts = remember(comparison.conflicts, filterMode) {
        filterMode?.let { m -> comparison.conflicts.filter { it.pairMode == m } } ?: comparison.conflicts
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = NavySurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Three-Library Summary", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(comparison.overallCompatibilityNote, style = MaterialTheme.typography.bodySmall)
                    if (comparison.metadataDifferences.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Metadata:\n• " + comparison.metadataDifferences.joinToString("\n• "), style = MaterialTheme.typography.bodySmall)
                    }
                    if (comparison.structuralDifferences.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Structure:\n• " + comparison.structuralDifferences.joinToString("\n• "), style = MaterialTheme.typography.bodySmall)
                    }
                    if (comparison.changedSections.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Sections:\n• " + comparison.changedSections.take(10).joinToString("\n• "), style = MaterialTheme.typography.bodySmall)
                    }
                    if (comparison.symbolDifferences.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Symbols:\n• " + comparison.symbolDifferences.joinToString("\n• "), style = MaterialTheme.typography.bodySmall)
                    }
                    if (comparison.dependencyDifferences.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Dependencies:\n• " + comparison.dependencyDifferences.joinToString("\n• "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterMode == null,
                        onClick = { filterMode = null },
                        label = { Text("All Pairs") }
                    )
                }
                items(PairComparisonMode.entries) { mode ->
                    FilterChip(
                        selected = filterMode == mode,
                        onClick = { filterMode = if (filterMode == mode) null else mode },
                        label = { Text(mode.label, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        items(visibleConflicts, key = { it.id }) { c ->
            Surface(shape = RoundedCornerShape(16.dp), color = NavySurface, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "${c.id} • ${c.pairMode.label} • Offset ${c.fileOffsetHex}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = GoldAccent
                    )
                    Text(
                        text = "ORIG: ${c.originalValueHex} | MODDED: ${c.moddedValueHex} | TARGET: ${c.targetValueHex}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Section: ${c.affectedSection} • Symbol: ${c.relatedSymbol}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    Text("Warning: ${c.compatibilityWarning}", style = MaterialTheme.typography.labelSmall, color = TextLight)
                    Text(c.explanation, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun SearchScreen(onSearch: (String) -> List<SearchHit>) {
    var query by remember { mutableStateOf("") }
    val hits = remember(query) { onSearch(query) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search features, symbols, dependencies, sections, conflicts") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(hits.indices.toList()) { idx ->
                val h = hits[idx]
                Surface(shape = RoundedCornerShape(14.dp), color = NavySurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(h.category, style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                        Text(h.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(h.detail, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailsScreen(
    activeReport: ElfLibraryReport?,
    feature: DiscoveredGameFeature?
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (feature != null) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = NavySurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("FEATURE: ${feature.name}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = GoldAccent)
                        Text("CATEGORY: ${feature.domain.label}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("DESCRIPTION:\n${feature.description}", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("HOW IT WORKS:\n${feature.howItWorks}", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "EVIDENCE:\n" + if (feature.evidence.isEmpty()) "None detected in imported library." else feature.evidence.joinToString("\n• ", prefix = "• "),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (feature.relatedFunctions.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("RELATED FUNCTIONS:\n${feature.relatedFunctions.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("DEPENDENCIES:\n${feature.dependencies.joinToString(", ")}", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("STATUS:\nAvailability: ${feature.availability.label} | ${feature.compatibility} | ${feature.verificationStatus}", style = MaterialTheme.typography.bodySmall)
                        feature.hiddenEvidenceNote?.let {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(it, style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                        }
                    }
                }
            }
        }

        if (activeReport != null) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = NavySurface, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("ELF METADATA — ${activeReport.fileName}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = GoldAccent)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Class: ${activeReport.elfClass.label} • Endianness: ${activeReport.endianness.label}", style = MaterialTheme.typography.bodySmall)
                        Text("Architecture: ${activeReport.architecture.label} • Entry: 0x${activeReport.entryPoint.toString(16)}", style = MaterialTheme.typography.bodySmall)
                        Text("Program Headers: ${activeReport.programHeaderCount} • Sections: ${activeReport.sectionHeaderCount}", style = MaterialTheme.typography.bodySmall)
                        Text("Exported Functions: ${activeReport.exportedFunctions.size} • Imported: ${activeReport.importedFunctions.size} • Relocations: ${activeReport.relocations.size}", style = MaterialTheme.typography.bodySmall)
                        Text("Debug Info: ${activeReport.debugInfoSummary} • Stripped: ${activeReport.isStripped}", style = MaterialTheme.typography.bodySmall)
                        if (activeReport.unrecoverableNotes.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("Unrecoverable Information:\n• " + activeReport.unrecoverableNotes.joinToString("\n• "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
