package com.jm2k.ultimate.v22

import com.jm2k.ultimate.v22.analysis.FeatureExplanationEngine
import com.jm2k.ultimate.v22.model.*
import com.jm2k.ultimate.v22.search.UniversalSearchEngine
import org.junit.Assert.*
import org.junit.Test

class Jm2kV22TestSuite {

    private fun sampleReport(
        slot: LibSlot = LibSlot.ORIGINAL,
        arch: TargetArch = TargetArch.ARM64_V8A,
        elfClass: ElfClass = ElfClass.ELF64,
        strings: Set<String> = setOf("Scoreboard", "ShotMeter", "CameraAngle")
    ): ElfLibraryReport = ElfLibraryReport(
        slot = slot,
        uriString = "file:///test.so",
        fileName = "lib2k20.so",
        fileSizeBytes = 180L * 1024L * 1024L,
        sha256Hex = "0".repeat(64),
        fingerprint = "fp_${slot.name}",
        isValidElf = true,
        elfClass = elfClass,
        endianness = ElfEndianness.LITTLE_ENDIAN,
        architecture = arch,
        entryPoint = 0x1000L,
        programHeaderOffset = 64L,
        sectionHeaderOffset = 0L,
        programHeaderCount = 3,
        sectionHeaderCount = 0,
        isStripped = true,
        debugInfoSummary = "None",
        buildIdHex = null,
        soname = "lib2k20.so",
        neededLibraries = listOf("libGLESv2.so"),
        programHeaders = emptyList(),
        loadableSegments = emptyList(),
        sectionHeaders = emptyList(),
        symbols = listOf(
            ElfSymbolInfo("updateScoreboardUI", 0x2000L, 64L, 1, 2, 1, isExported = true, isImported = false, table = ".dynsym")
        ),
        exportedFunctions = emptyList(),
        importedFunctions = emptyList(),
        relocations = emptyList(),
        stringTableEntries = strings,
        unrecoverableNotes = listOf("Section headers stripped"),
        statusSummary = "Valid ELF"
    )

    @Test
    fun featureEngineDetectsEvidenceWithoutFalselyMarkingAvailableOrUnlocked() {
        val engine = FeatureExplanationEngine()
        val list = engine.detectAndExplain(sampleReport())
        assertEquals(FeatureDomain.entries.size, list.size)

        val scoreboard = list.first { it.domain == FeatureDomain.SCOREBOARD }
        assertEquals(FeatureAvailability.DETECTED, scoreboard.availability)
        assertTrue(scoreboard.evidence.isNotEmpty())
        assertTrue(scoreboard.relatedFunctions.contains("updateScoreboardUI"))

        val roster = list.first { it.domain == FeatureDomain.ROSTER }
        assertEquals(FeatureAvailability.UNKNOWN, roster.availability)
    }

    @Test
    fun featureEngineMarksNonArm64AsUnsupportedWhenEvidenceExists() {
        val engine = FeatureExplanationEngine()
        val list = engine.detectAndExplain(sampleReport(arch = TargetArch.ARMEABI_V7A, elfClass = ElfClass.ELF32))
        val cam = list.first { it.domain == FeatureDomain.CAMERA }
        assertEquals(FeatureAvailability.UNSUPPORTED, cam.availability)
    }

    @Test
    fun searchEngineFindsMatchingFeaturesAndSymbols() {
        val engine = FeatureExplanationEngine()
        val rep = sampleReport()
        val feats = engine.detectAndExplain(rep)
        val hits = UniversalSearchEngine().search(
            query = "Scoreboard",
            reports = mapOf(LibSlot.ORIGINAL to rep),
            features = feats,
            comparison = null
        )
        assertTrue(hits.isNotEmpty())
    }
}
