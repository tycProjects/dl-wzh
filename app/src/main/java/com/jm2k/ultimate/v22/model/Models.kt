package com.jm2k.ultimate.v22.model

enum class LibSlot(val label: String, val roleDescription: String) {
    ORIGINAL("ORIGINAL LIB", "Baseline library used for comparison"),
    MODDED("MODDED LIB", "Source library being examined"),
    TARGET("TARGET LIB", "Other library being examined")
}

enum class ElfClass(val label: String) {
    ELF32("ELF32 (32-bit)"),
    ELF64("ELF64 (64-bit)"),
    UNKNOWN("Unknown ELF Class")
}

enum class ElfEndianness(val label: String) {
    LITTLE_ENDIAN("Little Endian"),
    BIG_ENDIAN("Big Endian"),
    UNKNOWN("Unknown Endianness")
}

enum class TargetArch(val label: String) {
    ARM64_V8A("ARM64-v8a (AArch64)"),
    ARMEABI_V7A("armeabi-v7a (ARM)"),
    X86_64("x86_64"),
    X86("x86"),
    UNKNOWN("Unknown Architecture")
}

enum class FeatureDomain(val label: String) {
    GRAPHICS("GRAPHICS"),
    RENDERING("RENDERING"),
    GAMEPLAY("GAMEPLAY"),
    PLAYER_SYSTEM("PLAYER SYSTEM"),
    PLAYER_CUSTOMIZATION("PLAYER CUSTOMIZATION"),
    ANIMATION("ANIMATION"),
    CAMERA("CAMERA"),
    SCOREBOARD("SCOREBOARD"),
    SHOT_METER("SHOT METER"),
    HUD("HUD"),
    MENU_SYSTEM("MENU SYSTEM"),
    AUDIO("AUDIO"),
    ROSTER("ROSTER"),
    PERFORMANCE("PERFORMANCE")
}

enum class FeatureAvailability(val label: String) {
    DETECTED("DETECTED"),
    AVAILABLE("AVAILABLE"),
    LOCKED("LOCKED"),
    UNSUPPORTED("UNSUPPORTED"),
    UNKNOWN("UNKNOWN"),
    UNVERIFIED("UNVERIFIED"),
    UNLOCKED("UNLOCKED")
}

enum class PairComparisonMode(val label: String) {
    ORIG_VS_MODDED("ORIGINAL vs MODDED"),
    ORIG_VS_TARGET("ORIGINAL vs TARGET"),
    MODDED_VS_TARGET("MODDED vs TARGET")
}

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

data class RelocationInfo(
    val offset: Long,
    val info: Long,
    val type: Long,
    val symIndex: Long,
    val addend: Long?,
    val sourceSection: String
)

data class ElfSymbolInfo(
    val name: String,
    val value: Long,
    val size: Long,
    val bind: Int,
    val type: Int,
    val sectionIndex: Int,
    val isExported: Boolean,
    val isImported: Boolean,
    val table: String
)

data class ElfLibraryReport(
    val slot: LibSlot,
    val uriString: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val sha256Hex: String,
    val fingerprint: String,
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
    val debugInfoSummary: String,
    val buildIdHex: String?,
    val soname: String?,
    val neededLibraries: List<String>,
    val programHeaders: List<ProgramHeaderInfo>,
    val loadableSegments: List<ProgramHeaderInfo>,
    val sectionHeaders: List<SectionHeaderInfo>,
    val symbols: List<ElfSymbolInfo>,
    val exportedFunctions: List<ElfSymbolInfo>,
    val importedFunctions: List<ElfSymbolInfo>,
    val relocations: List<RelocationInfo>,
    val stringTableEntries: Set<String>,
    val unrecoverableNotes: List<String>,
    val statusSummary: String
)

data class DiscoveredGameFeature(
    val id: String,
    val name: String,
    val domain: FeatureDomain,
    val description: String,
    val howItWorks: String,
    val evidence: List<String>,
    val relatedFunctions: List<String>,
    val dependencies: List<String>,
    val availability: FeatureAvailability,
    val compatibility: String,
    val verificationStatus: String,
    val hiddenEvidenceNote: String?
)

data class LibraryConflict(
    val id: String,
    val pairMode: PairComparisonMode,
    val fileOffsetHex: String,
    val originalValueHex: String,
    val moddedValueHex: String,
    val targetValueHex: String,
    val affectedSection: String,
    val relatedSymbol: String,
    val compatibilityWarning: String,
    val explanation: String
)

data class ThreeLibraryComparisonResult(
    val metadataDifferences: List<String>,
    val structuralDifferences: List<String>,
    val changedSections: List<String>,
    val symbolDifferences: List<String>,
    val dependencyDifferences: List<String>,
    val conflicts: List<LibraryConflict>,
    val overallCompatibilityNote: String
)

data class IntegrityCheckResult(
    val outputPath: String,
    val actualSizeBytes: Long,
    val sha256Hex: String,
    val elfValid: Boolean,
    val originalBackupPreserved: Boolean,
    val operationRecord: String
)
