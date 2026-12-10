package com.jm2k.ultimate.v21.analysis

import com.jm2k.ultimate.v21.catalog.FeatureCatalog
import com.jm2k.ultimate.v21.model.*

class FeatureEvidenceEngine {

    fun discoverFeatures(
        report: ElfAnalysisReport,
        unlockedPatchIds: Set<String> = emptySet(),
        savedPatchIds: Set<String> = emptySet()
    ): List<DiscoveredFeature> {
        if (!report.isValidElf || !report.analysisComplete) {
            return FeatureCatalog.allBlueprints.map { bp ->
                DiscoveredFeature(
                    id = bp.id,
                    name = bp.name,
                    category = bp.category,
                    description = bp.description,
                    howItWorks = bp.howItWorks,
                    evidenceFound = emptyList(),
                    relatedSymbols = emptyList(),
                    requiredDependencies = bp.dependencyIndicators,
                    availability = AvailabilityStatus.UNAVAILABLE,
                    modificationStatus = ModificationStatus.BLOCKED_ARCH_OR_FORMAT,
                    limitations = "Library is not a valid analyzed ELF binary. ${bp.defaultLimitations}",
                    isUnlockSupported = false,
                    patchRule = null
                )
            }
        }

        val symbolNames = report.symbols.map { it.name }
        val neededSet = report.neededLibraries.map { it.lowercase() }.toSet()
        val stringList = report.extractedStrings

        return FeatureCatalog.allBlueprints.map { bp ->
            val matchedStrings = bp.stringIndicators.filter { token ->
                stringList.any { s -> s.contains(token, ignoreCase = true) }
            }
            val matchedSymbols = symbolNames.filter { sym ->
                bp.symbolIndicators.any { token -> sym.contains(token, ignoreCase = true) }
            }.distinct().take(12)
            val matchedDeps = bp.dependencyIndicators.filter { dep ->
                neededSet.contains(dep.lowercase())
            }

            val evidence = ArrayList<String>()
            if (matchedStrings.isNotEmpty()) {
                evidence.add("Matched string evidence: ${matchedStrings.joinToString(", ")}")
            }
            if (matchedSymbols.isNotEmpty()) {
                evidence.add("Matched ELF symbols: ${matchedSymbols.size} symbol(s) found")
            }
            if (matchedDeps.isNotEmpty()) {
                evidence.add("Matched DT_NEEDED libraries: ${matchedDeps.joinToString(", ")}")
            }
            if (report.isStripped && evidence.isNotEmpty()) {
                evidence.add("Note: Binary is stripped; hidden/unused behavior note: ${bp.potentialHiddenHint}")
            }

            val hasEvidence = matchedStrings.isNotEmpty() || matchedSymbols.isNotEmpty() || matchedDeps.isNotEmpty()
            val archSupported = report.architecture == TargetArch.ARM64_V8A && report.elfClass == ElfClass.ELF64

            val rule = bp.patchRule
            val ruleCompatible = rule != null &&
                (!rule.requiresArm64 || report.architecture == TargetArch.ARM64_V8A) &&
                (!rule.requiresElf64 || report.elfClass == ElfClass.ELF64) &&
                rule.expectedOriginalBytes.size == rule.replacementBytes.size

            val isUnlocked = rule != null && unlockedPatchIds.contains(rule.patchId)
            val isSaved = rule != null && savedPatchIds.contains(rule.patchId)

            val availability: AvailabilityStatus
            val modStatus: ModificationStatus
            val unlockSupported: Boolean
            val limitationText: String

            when {
                !hasEvidence -> {
                    availability = AvailabilityStatus.UNAVAILABLE
                    modStatus = ModificationStatus.BLOCKED_MISSING_EVIDENCE
                    unlockSupported = false
                    limitationText = "No matching strings, symbols, or dependencies were found in this library. ${bp.defaultLimitations}"
                }
                !archSupported -> {
                    availability = AvailabilityStatus.UNSUPPORTED
                    modStatus = ModificationStatus.BLOCKED_ARCH_OR_FORMAT
                    unlockSupported = false
                    limitationText = "Detected ${report.architecture.label} / ${report.elfClass.label}; primary V21 modification target is ARM64-v8a ELF64. ${bp.defaultLimitations}"
                }
                ruleCompatible && rule != null -> {
                    availability = AvailabilityStatus.AVAILABLE
                    unlockSupported = true
                    modStatus = when {
                        isSaved -> ModificationStatus.SAVED_TO_OUTPUT
                        isUnlocked -> ModificationStatus.APPLIED_IN_SESSION
                        else -> ModificationStatus.SUPPORTED_READY
                    }
                    limitationText = "Verified patch rule (${rule.patchId}) is present. Requires in-game testing to confirm runtime effect. ${bp.defaultLimitations}"
                }
                else -> {
                    availability = AvailabilityStatus.DETECTED
                    modStatus = ModificationStatus.BLOCKED_NO_IMPLEMENTATION
                    unlockSupported = false
                    limitationText = "Feature evidence was detected, but no verified modification implementation exists for this binary. ${bp.defaultLimitations}"
                }
            }

            DiscoveredFeature(
                id = bp.id,
                name = bp.name,
                category = bp.category,
                description = bp.description,
                howItWorks = bp.howItWorks,
                evidenceFound = evidence,
                relatedSymbols = matchedSymbols,
                requiredDependencies = if (bp.dependencyIndicators.isEmpty()) listOf("None explicit (core engine)") else bp.dependencyIndicators,
                availability = availability,
                modificationStatus = modStatus,
                limitations = limitationText,
                isUnlockSupported = unlockSupported,
                patchRule = if (unlockSupported) rule else null,
                isUnlockedInSession = isUnlocked
            )
        }
    }
}
