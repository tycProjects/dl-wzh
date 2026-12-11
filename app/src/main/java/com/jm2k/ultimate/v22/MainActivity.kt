package com.jm2k.ultimate.v22

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.jm2k.ultimate.v22.analysis.FeatureExplanationEngine
import com.jm2k.ultimate.v22.analysis.SymbolAndDependencyAnalyzer
import com.jm2k.ultimate.v22.comparison.ThreeLibraryComparator
import com.jm2k.ultimate.v22.elf.ElfParser
import com.jm2k.ultimate.v22.error.AppErrorHandler
import com.jm2k.ultimate.v22.importer.LibraryImporter
import com.jm2k.ultimate.v22.model.*
import com.jm2k.ultimate.v22.output.OutputAndIntegrityManager
import com.jm2k.ultimate.v22.search.UniversalSearchEngine
import com.jm2k.ultimate.v22.ui.Jm2kV22Screen
import com.jm2k.ultimate.v22.ui.V22Nav
import com.jm2k.ultimate.v22.worker.LibraryAnalysisWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var worker: LibraryAnalysisWorker
    private lateinit var importer: LibraryImporter
    private lateinit var elfParser: ElfParser
    private lateinit var symAnalyzer: SymbolAndDependencyAnalyzer
    private lateinit var featureEngine: FeatureExplanationEngine
    private lateinit var comparator: ThreeLibraryComparator
    private lateinit var searchEngine: UniversalSearchEngine
    private lateinit var outputManager: OutputAndIntegrityManager

    private val reportCache = HashMap<String, ElfLibraryReport>()
    private var currentJob: Job? = null

    private var pendingImportSlot: LibSlot = LibSlot.ORIGINAL
    private var reportsState by mutableStateOf<Map<LibSlot, ElfLibraryReport>>(emptyMap())
    private var activeSlotState by mutableStateOf(LibSlot.ORIGINAL)
    private var featuresState by mutableStateOf<List<DiscoveredGameFeature>>(emptyList())
    private var selectedFeatureIdState by mutableStateOf<String?>(null)
    private var comparisonState by mutableStateOf<ThreeLibraryComparisonResult?>(null)
    private var integrityState by mutableStateOf<IntegrityCheckResult?>(null)
    private var isBusyState by mutableStateOf(false)
    private var progressTextState by mutableStateOf("Ready. Import ORIGINAL, MODDED, or TARGET .so libraries.")
    private var navState by mutableStateOf(V22Nav.LIBRARY)

    private val pickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                runImportAndAnalysis(pendingImportSlot, uri)
            } else {
                progressTextState = "Import cancelled."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        worker = LibraryAnalysisWorker()
        importer = LibraryImporter(this)
        elfParser = ElfParser(this)
        symAnalyzer = SymbolAndDependencyAnalyzer(elfParser)
        featureEngine = FeatureExplanationEngine()
        comparator = ThreeLibraryComparator(elfParser)
        searchEngine = UniversalSearchEngine()
        outputManager = OutputAndIntegrityManager(this)

        featuresState = featureEngine.detectAndExplain(
            ElfLibraryReport(
                slot = LibSlot.ORIGINAL,
                uriString = "",
                fileName = "none.so",
                fileSizeBytes = 0L,
                sha256Hex = "",
                fingerprint = "",
                isValidElf = false,
                elfClass = ElfClass.UNKNOWN,
                endianness = ElfEndianness.UNKNOWN,
                architecture = TargetArch.UNKNOWN,
                entryPoint = 0L,
                programHeaderOffset = 0L,
                sectionHeaderOffset = 0L,
                programHeaderCount = 0,
                sectionHeaderCount = 0,
                isStripped = true,
                debugInfoSummary = "None",
                buildIdHex = null,
                soname = null,
                neededLibraries = emptyList(),
                programHeaders = emptyList(),
                loadableSegments = emptyList(),
                sectionHeaders = emptyList(),
                symbols = emptyList(),
                exportedFunctions = emptyList(),
                importedFunctions = emptyList(),
                relocations = emptyList(),
                stringTableEntries = emptySet(),
                unrecoverableNotes = emptyList(),
                statusSummary = "Awaiting import"
            )
        )

        setContent {
            Jm2kV22Screen(
                reports = reportsState,
                activeSlot = activeSlotState,
                features = featuresState,
                selectedFeatureId = selectedFeatureIdState,
                comparison = comparisonState,
                lastIntegrity = integrityState,
                isBusy = isBusyState,
                progressText = progressTextState,
                nav = navState,
                onNav = { navState = it },
                onSelectSlot = { slot ->
                    activeSlotState = slot
                    reportsState[slot]?.let { rep ->
                        featuresState = featureEngine.detectAndExplain(rep)
                    }
                },
                onImportSlot = { slot ->
                    pendingImportSlot = slot
                    pickerLauncher.launch(arrayOf("*/*"))
                },
                onCancel = {
                    currentJob?.cancel()
                    isBusyState = false
                    progressTextState = "Operation cancelled."
                },
                onSelectFeature = { id -> selectedFeatureIdState = id },
                onSaveAnalysis = { saveAnalysis() },
                onSaveValidatedCopy = { saveValidatedCopy() },
                onSearchQuery = { q -> searchEngine.search(q, reportsState, featuresState, comparisonState) }
            )
        }
    }

    private fun runImportAndAnalysis(slot: LibSlot, uri: Uri) {
        currentJob?.cancel()
        currentJob = lifecycleScope.launch {
            isBusyState = true
            activeSlotState = slot
            progressTextState = "Streaming ${slot.label} and computing SHA-256..."
            try {
                val info = worker.runBounded { importer.inspectAndFingerprint(slot, uri) }
                progressTextState = "Parsing ELF structure for ${info.displayName}..."

                val fullReport = worker.runBounded {
                    val cached = reportCache[info.fingerprint]
                    if (cached != null) cached.copy(slot = slot, uriString = uri.toString(), fileName = info.displayName)
                    else {
                        val base = elfParser.parseBaseElf(info)
                        val enriched = symAnalyzer.analyzeSymbolsDependenciesAndRelocations(base)
                        if (enriched.isValidElf) reportCache[info.fingerprint] = enriched
                        enriched
                    }
                }

                outputManager.preserveOriginal(fullReport)

                val updatedMap = reportsState.toMutableMap().apply { put(slot, fullReport) }
                val updatedFeatures = worker.runBounded { featureEngine.detectAndExplain(fullReport) }
                val updatedComparison = worker.runBounded {
                    comparator.compare(
                        original = updatedMap[LibSlot.ORIGINAL],
                        modded = updatedMap[LibSlot.MODDED],
                        target = updatedMap[LibSlot.TARGET]
                    )
                }

                reportsState = updatedMap
                featuresState = updatedFeatures
                comparisonState = updatedComparison
                progressTextState = "Completed analysis for ${slot.label}: ${info.displayName}"
            } catch (t: Throwable) {
                progressTextState = AppErrorHandler.formatThrowable("Analysis (${slot.label})", t)
            } finally {
                isBusyState = false
            }
        }
    }

    private fun saveAnalysis() {
        val rep = reportsState[activeSlotState] ?: return
        currentJob?.cancel()
        currentJob = lifecycleScope.launch {
            isBusyState = true
            progressTextState = "Saving validated analysis report..."
            try {
                val res = outputManager.saveAnalysisReport(rep, featuresState, comparisonState)
                integrityState = res
                progressTextState = "Saved analysis report (${res.actualSizeBytes} bytes)."
            } catch (t: Throwable) {
                progressTextState = AppErrorHandler.formatThrowable("Save analysis", t)
            } finally {
                isBusyState = false
            }
        }
    }

    private fun saveValidatedCopy() {
        val rep = reportsState[activeSlotState] ?: return
        currentJob?.cancel()
        currentJob = lifecycleScope.launch {
            isBusyState = true
            progressTextState = "Saving separate verified library copy..."
            try {
                val res = outputManager.saveValidatedCopy(rep)
                integrityState = res
                progressTextState = "Saved verified copy (${res.actualSizeBytes} bytes); original preserved."
            } catch (t: Throwable) {
                progressTextState = AppErrorHandler.formatThrowable("Save copy", t)
            } finally {
                isBusyState = false
            }
        }
    }
}
