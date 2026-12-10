package com.jm2k.ultimate.v21

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.jm2k.ultimate.v21.analysis.FeatureEvidenceEngine
import com.jm2k.ultimate.v21.analysis.SymbolAndDependencyAnalyzer
import com.jm2k.ultimate.v21.elf.ElfMetadataParser
import com.jm2k.ultimate.v21.elf.ElfReader
import com.jm2k.ultimate.v21.model.*
import com.jm2k.ultimate.v21.mod.ModificationValidationEngine
import com.jm2k.ultimate.v21.storage.BackupAndOutputManager
import com.jm2k.ultimate.v21.storage.StorageAccessManager
import com.jm2k.ultimate.v21.ui.Jm2kUltimateScreen
import com.jm2k.ultimate.v21.ui.NavTab
import com.jm2k.ultimate.v21.verification.VerificationPipeline
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var storageManager: StorageAccessManager
    private lateinit var backupOutputManager: BackupAndOutputManager
    private lateinit var elfReader: ElfReader
    private lateinit var elfParser: ElfMetadataParser
    private lateinit var symbolAnalyzer: SymbolAndDependencyAnalyzer
    private lateinit var featureEngine: FeatureEvidenceEngine
    private lateinit var modValidator: ModificationValidationEngine
    private lateinit var verificationPipeline: VerificationPipeline

    private var activeJob: Job? = null
    private val cachedReports = HashMap<String, ElfAnalysisReport>()

    private var sessionState by mutableStateOf<ImportedLibrarySession?>(null)
    private var isAnalyzingState by mutableStateOf(false)
    private var statusBannerState by mutableStateOf("Ready. Import an NBA 2K20 .so library to begin.")
    private var selectedTabState by mutableStateOf(NavTab.LIBRARY)

    private val openDocumentLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                startLibraryAnalysis(uri)
            } else {
                statusBannerState = "Library selection cancelled."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        storageManager = StorageAccessManager(this)
        backupOutputManager = BackupAndOutputManager(this)
        elfReader = ElfReader(this)
        elfParser = ElfMetadataParser(elfReader)
        symbolAnalyzer = SymbolAndDependencyAnalyzer(elfReader)
        featureEngine = FeatureEvidenceEngine()
        modValidator = ModificationValidationEngine(elfReader)
        verificationPipeline = VerificationPipeline()

        setContent {
            Jm2kUltimateScreen(
                session = sessionState,
                isAnalyzing = isAnalyzingState,
                statusBanner = statusBannerState,
                selectedTab = selectedTabState,
                onSelectTab = { selectedTabState = it },
                onImportClicked = {
                    openDocumentLauncher.launch(arrayOf("*/*"))
                },
                onCancelAnalysis = {
                    activeJob?.cancel()
                    isAnalyzingState = false
                    statusBannerState = "Analysis cancelled by user."
                },
                onAttemptUnlock = { feature -> attemptUnlock(feature) },
                onSaveModifiedLibrary = { saveModifiedLibrary() },
                onRestoreBackup = { restoreBackup() },
                onMarkRuntimeTestResult = { passed -> markRuntimeTest(passed) }
            )
        }
    }

    private fun startLibraryAnalysis(uri: Uri) {
        activeJob?.cancel()
        activeJob = lifecycleScope.launch {
            isAnalyzingState = true
            statusBannerState = "Reading file metadata and streaming ELF headers..."
            try {
                val desc = storageManager.queryDescriptor(uri)
                val fingerprint = storageManager.computeFingerprint(uri, desc.sizeBytes)

                val backupFile = backupOutputManager.createImmutableBackup(
                    sourceUri = uri,
                    fingerprint = fingerprint,
                    originalFileName = desc.displayName
                )

                val enrichedReport = cachedReports[fingerprint] ?: run {
                    val base = elfParser.parse(uri, desc.displayName, desc.sizeBytes, fingerprint)
                    val full = symbolAnalyzer.enrichWithDynamicAndSymbols(uri, base)
                    if (full.isValidElf && full.analysisComplete) {
                        cachedReports[fingerprint] = full
                    }
                    full
                }

                val features = featureEngine.discoverFeatures(enrichedReport)
                val stages = verificationPipeline.runStages(
                    report = enrichedReport,
                    selectedPatches = emptyList(),
                    outputFile = null,
                    backupFile = backupFile
                )

                sessionState = ImportedLibrarySession(
                    uriString = uri.toString(),
                    displayName = desc.displayName,
                    actualSizeBytes = desc.sizeBytes,
                    fingerprint = fingerprint,
                    backupFilePath = backupFile.absolutePath,
                    report = enrichedReport,
                    features = features,
                    verificationStages = stages
                )

                statusBannerState = if (enrichedReport.isValidElf) {
                    "Analysis successful for ${desc.displayName}."
                } else {
                    "Analysis completed with warnings: ${enrichedReport.statusMessage}"
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                statusBannerState = "Analysis cancelled."
            } catch (ex: Exception) {
                statusBannerState = "Analysis failed: ${ex.message ?: "Unknown error"}"
            } finally {
                isAnalyzingState = false
            }
        }
    }

    private fun attemptUnlock(feature: DiscoveredFeature) {
        val current = sessionState ?: return
        val uri = Uri.parse(current.uriString)
        lifecycleScope.launch {
            val eligibility = modValidator.validateUnlockEligibility(uri, current.report, feature)
            if (!eligibility.allowed) {
                statusBannerState = "Unlock blocked: ${eligibility.reasons.firstOrNull() ?: "Requirements not met."}"
                return@launch
            }
            val patchId = feature.patchRule?.patchId ?: return@launch
            val updatedUnlocked = current.appliedPatchIds + patchId
            val updatedFeatures = current.features.map {
                if (it.id == feature.id) it.copy(
                    isUnlockedInSession = true,
                    modificationStatus = ModificationStatus.APPLIED_IN_SESSION
                ) else it
            }
            sessionState = current.copy(
                features = updatedFeatures,
                appliedPatchIds = updatedUnlocked
            )
            statusBannerState = "Modification unlocked in session: ${feature.name} (not saved to disk yet)."
        }
    }

    private fun saveModifiedLibrary() {
        val current = sessionState ?: return
        val backupFile = current.backupFilePath?.let { File(it) } ?: return
        lifecycleScope.launch {
            isAnalyzingState = true
            statusBannerState = "Saving separate modified library and verifying integrity..."
            try {
                val activePatches = current.features.mapNotNull { f ->
                    if (f.isUnlockedInSession && f.patchRule != null) f.patchRule else null
                }
                val (outFile, appliedIds) = backupOutputManager.saveModifiedLibrary(
                    backupFile = backupFile,
                    originalFileName = current.displayName,
                    patchesToApply = activePatches
                )

                val updatedFeatures = current.features.map { f ->
                    if (f.patchRule != null && appliedIds.contains(f.patchRule.patchId)) {
                        f.copy(modificationStatus = ModificationStatus.SAVED_TO_OUTPUT)
                    } else f
                }

                val stages = verificationPipeline.runStages(
                    report = current.report,
                    selectedPatches = activePatches,
                    outputFile = outFile,
                    backupFile = backupFile
                )

                sessionState = current.copy(
                    features = updatedFeatures,
                    verificationStages = stages,
                    lastSavedOutputPath = outFile.absolutePath,
                    lastSavedOutputSizeBytes = outFile.length(),
                    appliedPatchIds = appliedIds
                )
                statusBannerState = "File saved successfully: ${outFile.name} (in-game runtime not yet tested)."
            } catch (ex: Exception) {
                statusBannerState = "Save failed: ${ex.message ?: "Error writing output"}"
            } finally {
                isAnalyzingState = false
            }
        }
    }

    private fun restoreBackup() {
        val current = sessionState ?: return
        val backupFile = current.backupFilePath?.let { File(it) } ?: return
        try {
            val restored = backupOutputManager.restoreBackupToOutput(backupFile, current.displayName)
            statusBannerState = "Restored original backup copy to ${restored.name}."
        } catch (ex: Exception) {
            statusBannerState = "Restore failed: ${ex.message}"
        }
    }

    private fun markRuntimeTest(passed: Boolean) {
        val current = sessionState ?: return
        val outFile = current.lastSavedOutputPath?.let { File(it) }
        val backupFile = current.backupFilePath?.let { File(it) }
        val activePatches = current.features.mapNotNull { if (it.isUnlockedInSession) it.patchRule else null }

        val stages = verificationPipeline.runStages(
            report = current.report,
            selectedPatches = activePatches,
            outputFile = outFile,
            backupFile = backupFile,
            runtimeTested = true,
            runtimePassed = passed
        )
        sessionState = current.copy(verificationStages = stages)
        statusBannerState = if (passed) {
            "Runtime test recorded as passed for current session."
        } else {
            "Runtime test recorded as failed for current session."
        }
    }
}
