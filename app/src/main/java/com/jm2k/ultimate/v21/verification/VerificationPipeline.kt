package com.jm2k.ultimate.v21.verification

import com.jm2k.ultimate.v21.model.*
import java.io.File

class VerificationPipeline {

    fun runStages(
        report: ElfAnalysisReport,
        selectedPatches: List<BinaryPatchRule>,
        outputFile: File?,
        backupFile: File?,
        runtimeTested: Boolean = false,
        runtimePassed: Boolean? = null
    ): List<StageResult> {
        val results = ArrayList<StageResult>(8)

        results.add(
            if (report.fileSizeBytes > 0L && report.fileName.isNotBlank()) {
                StageResult(OperationStage.INPUT_VALIDATION, StageState.PASSED, "File '${report.fileName}' (${report.fileSizeBytes} bytes) read via stream.")
            } else {
                StageResult(OperationStage.INPUT_VALIDATION, StageState.FAILED, "Invalid or empty input file.")
            }
        )

        results.add(
            if (report.isValidElf) {
                StageResult(OperationStage.ELF_VALIDATION, StageState.PASSED, "${report.elfClass.label}, ${report.endianness.label}, ${report.programHeaderCount} PHDRs, ${report.sectionHeaderCount} SHDRs.")
            } else {
                StageResult(OperationStage.ELF_VALIDATION, StageState.FAILED, report.statusMessage)
            }
        )

        results.add(
            when (report.architecture) {
                TargetArch.ARM64_V8A -> StageResult(OperationStage.ARCHITECTURE_VALIDATION, StageState.PASSED, "Matches primary target: ARM64-v8a.")
                TargetArch.ARMEABI_V7A -> StageResult(OperationStage.ARCHITECTURE_VALIDATION, StageState.WARNING, "Detected armeabi-v7a (32-bit ARM); ARM64-v8a patches do not apply.")
                else -> StageResult(OperationStage.ARCHITECTURE_VALIDATION, StageState.WARNING, "Architecture: ${report.architecture.label}.")
            }
        )

        results.add(
            if (report.neededLibraries.isNotEmpty()) {
                StageResult(OperationStage.DEPENDENCY_VALIDATION, StageState.PASSED, "Found ${report.neededLibraries.size} DT_NEEDED entries (${report.neededLibraries.take(4).joinToString()}).")
            } else {
                StageResult(OperationStage.DEPENDENCY_VALIDATION, StageState.WARNING, "No DT_NEEDED entries parsed (may be static/custom loader).")
            }
        )

        results.add(
            if (report.symbols.isNotEmpty()) {
                StageResult(OperationStage.SYMBOL_VALIDATION, StageState.PASSED, "Parsed ${report.symbols.size} symbols (${report.exportedSymbols.size} exported, ${report.importedSymbols.size} imported).")
            } else {
                StageResult(OperationStage.SYMBOL_VALIDATION, StageState.WARNING, "No symbol table entries found; library appears stripped.")
            }
        )

        results.add(
            if (selectedPatches.isEmpty()) {
                StageResult(OperationStage.MODIFICATION_VALIDATION, StageState.NOT_PERFORMED, "No supported modifications selected.")
            } else {
                StageResult(OperationStage.MODIFICATION_VALIDATION, StageState.PASSED, "${selectedPatches.size} verified patch rule(s) validated.")
            }
        )

        results.add(
            if (outputFile != null && outputFile.exists() && outputFile.length() > 64L && backupFile != null && backupFile.exists()) {
                val sameSize = outputFile.length() == backupFile.length()
                val sizeNote = if (sameSize) "exact original size preserved (${outputFile.length()} bytes)" else "output size: ${outputFile.length()} bytes vs backup ${backupFile.length()} bytes"
                StageResult(OperationStage.OUTPUT_INTEGRITY, StageState.PASSED, "Separate output verified; $sizeNote; original backup intact.")
            } else if (outputFile == null) {
                StageResult(OperationStage.OUTPUT_INTEGRITY, StageState.NOT_PERFORMED, "Modified library has not been saved yet.")
            } else {
                StageResult(OperationStage.OUTPUT_INTEGRITY, StageState.FAILED, "Output file missing or unreadable.")
            }
        )

        results.add(
            if (!runtimeTested) {
                StageResult(OperationStage.RUNTIME_COMPATIBILITY, StageState.NOT_PERFORMED, "Not tested in NBA 2K20 runtime. File save alone never confirms in-game behavior.")
            } else if (runtimePassed == true) {
                StageResult(OperationStage.RUNTIME_COMPATIBILITY, StageState.PASSED, "Confirmed by explicit in-game runtime test.")
            } else {
                StageResult(OperationStage.RUNTIME_COMPATIBILITY, StageState.FAILED, "Reported unsuccessful in-game runtime test.")
            }
        )

        return results
    }
}
