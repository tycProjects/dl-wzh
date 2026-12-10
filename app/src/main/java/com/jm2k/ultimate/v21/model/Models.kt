package com.jm2k.ultimate.v21.model

enum class ElfClass(val label: String) {
    ELF32("ELF32 (32-bit)"),
    ELF64("ELF64 (64-bit)"),
    UNKNOWN("Unknown Class")
}

enum class ElfEndianness(val label: String) {
    LITTLE_ENDIAN("Little Endian (ELFDATA2LSB)"),
    BIG_ENDIAN("Big Endian (ELFDATA2MSB)"),
    UNKNOWN("Unknown Endianness")
}

enum class TargetArch(val label: String) {
    ARM64_V8A("ARM64-v8a (AArch64 / EM_AARCH64)"),
    ARMEABI_V7A("armeabi-v7a (ARM / EM_ARM)"),
    X86_64("x86_64 (EM_X86_64)"),
    X86("x86 (EM_386)"),
    UNKNOWN("Unknown Architecture")
}

enum class FeatureCategory(val displayName: String) {
    GRAPHICS("Graphics"),
    PLAYER_CUSTOMIZATION("Player Customization"),
    PLAYER_ATTRIBUTES("Player Attributes"),
    ANIMATIONS("Animations"),
    GAMEPLAY("Gameplay"),
    GAME_SETTINGS("Game Settings"),
    CAMERA("Camera"),
    SCOREBOARD("Scoreboard"),
    SHOT_METER("Shot Meter"),
    AUDIO("Audio"),
    UI_AND_MENU("UI and Menu"),
    ROSTER("Roster"),
    PERFORMANCE("Performance")
}

enum class AvailabilityStatus(val label: String, val summary: String) {
    AVAILABLE(
        "AVAILABLE",
        "Sufficient binary evidence and a verified, supported implementation exist."
    ),
    DETECTED(
        "DETECTED",
        "Feature evidence exists in the binary, but modification support has not been verified."
    ),
    LOCKED(
        "LOCKED",
        "Feature is identified but cannot currently be modified safely."
    ),
    UNAVAILABLE(
        "UNAVAILABLE",
        "Insufficient evidence or no implementation exists in this library."
    ),
    UNSUPPORTED(
        "UNSUPPORTED",
        "Architecture, dependency, or ELF format prevents safe modification."
    ),
    UNVERIFIED(
        "UNVERIFIED",
        "Modification path exists in code, but has not been tested on this build."
    )
}

enum class ModificationStatus(val label: String) {
    SUPPORTED_READY("Supported — Ready to Unlock"),
    BLOCKED_NO_IMPLEMENTATION("Blocked — No Valid Implementation"),
    BLOCKED_ARCH_OR_FORMAT("Blocked — Incompatible ELF / Architecture"),
    BLOCKED_MISSING_EVIDENCE("Blocked — Insufficient Binary Evidence"),
    APPLIED_IN_SESSION("Applied — Pending Save"),
    SAVED_TO_OUTPUT("Saved to Output File (Unverified In-Game)")
}

enum class OperationStage(val title: String) {
    INPUT_VALIDATION("1. Input Validation"),
    ELF_VALIDATION("2. ELF Validation"),
    ARCHITECTURE_VALIDATION("3. Architecture Validation"),
    DEPENDENCY_VALIDATION("4. Dependency Validation"),
    SYMBOL_VALIDATION("5. Symbol Validation"),
    MODIFICATION_VALIDATION("6. Modification Validation"),
    OUTPUT_INTEGRITY("7. Output Integrity Validation"),
    RUNTIME_COMPATIBILITY("8. Runtime Compatibility Testing")
}

enum class StageState {
    PENDING,
    PASSED,
    WARNING,
    FAILED,
    NOT_PERFORMED
}

data class StageResult(
    val stage: OperationStage,
    val state: StageState,
    val detail: String
)

data class ProgramHeaderInfo(
    val index: Int,
    val type: Long,
    val typeName: String,
    val flags: Long,
    val offset: Long,
    val vaddr: Long,
    val paddr: Long,
    val filesz: Long,
    val memsz: Long,
    val align: Long
)

data class SectionHeaderInfo(
    val index: Int,
    val name: String,
    val type: Long,
    val flags: Long,
    val addr: Long,
    val offset: Long,
    val size: Long,
    val link: Long,
    val info: Long,
    val addralign: Long,
    val entsize: Long
)

data class ElfSymbolEntry(
    val name: String,
    val value: Long,
    val size: Long,
    val bind: Int,
    val type: Int,
    val sectionIndex: Int,
    val isExported: Boolean,
    val isImported: Boolean,
    val tableSource: String
)

data class ElfAnalysisReport(
    val fileFingerprint: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val isValidElf: Boolean,
    val elfClass: ElfClass,
    val endianness: ElfEndianness,
    val architecture: TargetArch,
    val entryPoint: Long,
    val programHeaderOffset: Long,
    val sectionHeaderOffset: Long,
    val programHeaderCount: Int,
    val sectionHeaderCount: Int,
    val isStripped: Boolean,
    val missingInfoExplanations: List<String>,
    val gnuBuildId: String?,
    val debugInfoSummary: String,
    val soname: String?,
    val neededLibraries: List<String>,
    val programHeaders: List<ProgramHeaderInfo>,
    val loadableSegments: List<ProgramHeaderInfo>,
    val sectionHeaders: List<SectionHeaderInfo>,
    val symbols: List<ElfSymbolEntry>,
    val exportedSymbols: List<ElfSymbolEntry>,
    val importedSymbols: List<ElfSymbolEntry>,
    val extractedStrings: Set<String>,
    val analysisComplete: Boolean,
    val statusMessage: String
)

data class BinaryPatchRule(
    val patchId: String,
    val description: String,
    val searchAnchor: String,
    val relativeOffsetFromAnchor: Long,
    val expectedOriginalBytes: ByteArray,
    val replacementBytes: ByteArray,
    val requiresArm64: Boolean = true,
    val requiresElf64: Boolean = true
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as BinaryPatchRule
        return patchId == other.patchId
    }

    override fun hashCode(): Int = patchId.hashCode()
}

data class DiscoveredFeature(
    val id: String,
    val name: String,
    val category: FeatureCategory,
    val description: String,
    val howItWorks: String,
    val evidenceFound: List<String>,
    val relatedSymbols: List<String>,
    val requiredDependencies: List<String>,
    val availability: AvailabilityStatus,
    val modificationStatus: ModificationStatus,
    val limitations: String,
    val isUnlockSupported: Boolean,
    val patchRule: BinaryPatchRule? = null,
    val isUnlockedInSession: Boolean = false
)

data class ImportedLibrarySession(
    val uriString: String,
    val displayName: String,
    val actualSizeBytes: Long,
    val fingerprint: String,
    val backupFilePath: String?,
    val report: ElfAnalysisReport,
    val features: List<DiscoveredFeature>,
    val verificationStages: List<StageResult>,
    val lastSavedOutputPath: String? = null,
    val lastSavedOutputSizeBytes: Long? = null,
    val appliedPatchIds: List<String> = emptyList()
)
