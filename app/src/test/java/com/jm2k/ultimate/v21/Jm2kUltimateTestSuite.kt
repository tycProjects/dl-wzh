package com.jm2k.ultimate.v21

import com.jm2k.ultimate.v21.analysis.FeatureEvidenceEngine
import com.jm2k.ultimate.v21.model.*
import org.junit.Assert.*
import org.junit.Test

class Jm2kUltimateTestSuite {

    @Test
    fun featureEngineMarksDetectedWithoutFalseAvailableClaim() {
        val report = ElfAnalysisReport(
            fileFingerprint = "fp_test_arm64",
            fileName = "lib2k20.so",
            fileSizeBytes = 200L * 1024L * 1024L,
            isValidElf = true,
            elfClass = ElfClass.ELF64,
            endianness = ElfEndianness.LITTLE_ENDIAN,
            architecture = TargetArch.ARM64_V8A,
            entryPoint = 0x1000L,
            programHeaderOffset = 64L,
            sectionHeaderOffset = 0L,
            programHeaderCount = 4,
            sectionHeaderCount = 0,
            isStripped = true,
            missingInfoExplanations = listOf("Section headers stripped"),
            gnuBuildId = null,
            debugInfoSummary = "None",
            soname = "lib2k20.so",
            neededLibraries = listOf("libEGL.so", "libGLESv2.so"),
            programHeaders = emptyList(),
            loadableSegments = emptyList(),
            sectionHeaders = emptyList(),
            symbols = emptyList(),
            exportedSymbols = emptyList(),
            importedSymbols = emptyList(),
            extractedStrings = setOf("eglSwapBuffers", "ShotMeter", "Camera"),
            analysisComplete = true,
            statusMessage = "OK"
        )

        val engine = FeatureEvidenceEngine()
        val features = engine.discoverFeatures(report)

        assertEquals(FeatureCategory.entries.size, features.size)
        val graphics = features.first { it.category == FeatureCategory.GRAPHICS }
        assertEquals(AvailabilityStatus.DETECTED, graphics.availability)
        assertFalse(graphics.isUnlockSupported)
    }

    @Test
    fun unsupportedArchitectureMarksDetectedFeatureAsUnsupported() {
        val report = ElfAnalysisReport(
            fileFingerprint = "fp_test_arm32",
            fileName = "lib2k20_32.so",
            fileSizeBytes = 1024L,
            isValidElf = true,
            elfClass = ElfClass.ELF32,
            endianness = ElfEndianness.LITTLE_ENDIAN,
            architecture = TargetArch.ARMEABI_V7A,
            entryPoint = 0x1000L,
            programHeaderOffset = 52L,
            sectionHeaderOffset = 0L,
            programHeaderCount = 2,
            sectionHeaderCount = 0,
            isStripped = true,
            missingInfoExplanations = emptyList(),
            gnuBuildId = null,
            debugInfoSummary = "None",
            soname = null,
            neededLibraries = emptyList(),
            programHeaders = emptyList(),
            loadableSegments = emptyList(),
            sectionHeaders = emptyList(),
            symbols = emptyList(),
            exportedSymbols = emptyList(),
            importedSymbols = emptyList(),
            extractedStrings = setOf("CameraAngle"),
            analysisComplete = true,
            statusMessage = "OK"
        )

        val camera = FeatureEvidenceEngine().discoverFeatures(report).first { it.category == FeatureCategory.CAMERA }
        assertEquals(AvailabilityStatus.UNSUPPORTED, camera.availability)
        assertFalse(camera.isUnlockSupported)
    }

    @Test
    fun invalidElfReturnsUnavailableAcrossCategories() {
        val invalid = ElfAnalysisReport(
            fileFingerprint = "bad",
            fileName = "corrupt.so",
            fileSizeBytes = 12L,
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
            missingInfoExplanations = listOf("Bad magic"),
            gnuBuildId = null,
            debugInfoSummary = "Unavailable",
            soname = null,
            neededLibraries = emptyList(),
            programHeaders = emptyList(),
            loadableSegments = emptyList(),
            sectionHeaders = emptyList(),
            symbols = emptyList(),
            exportedSymbols = emptyList(),
            importedSymbols = emptyList(),
            extractedStrings = emptySet(),
            analysisComplete = false,
            statusMessage = "Invalid ELF"
        )

        val features = FeatureEvidenceEngine().discoverFeatures(invalid)
        assertTrue(features.all { it.availability == AvailabilityStatus.UNAVAILABLE && !it.isUnlockSupported })
    }
}
