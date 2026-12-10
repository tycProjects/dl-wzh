package com.jm2k.ultimate.v21.mod

import android.net.Uri
import com.jm2k.ultimate.v21.elf.ElfReader
import com.jm2k.ultimate.v21.model.*

data class UnlockEligibility(
    val allowed: Boolean,
    val reasons: List<String>
)

class ModificationValidationEngine(private val reader: ElfReader) {

    suspend fun validateUnlockEligibility(
        uri: Uri,
        report: ElfAnalysisReport,
        feature: DiscoveredFeature
    ): UnlockEligibility {
        val reasons = ArrayList<String>()

        if (!report.isValidElf || !report.analysisComplete) {
            reasons.add("Library has not passed valid ELF analysis.")
        }
        if (feature.evidenceFound.isEmpty()) {
            reasons.add("No binary evidence found for this feature.")
        }
        if (report.architecture != TargetArch.ARM64_V8A) {
            reasons.add("Target architecture is ${report.architecture.label}; ARM64-v8a is required.")
        }
        if (report.elfClass != ElfClass.ELF64) {
            reasons.add("ELF class is ${report.elfClass.label}; ELF64 is required.")
        }
        if (!feature.isUnlockSupported || feature.patchRule == null) {
            reasons.add("No real, verified modification implementation exists for this feature in JM2K Ultimate V21.")
        } else {
            val rule = feature.patchRule
            if (rule.expectedOriginalBytes.size != rule.replacementBytes.size) {
                reasons.add("Patch byte lengths do not match; altering byte count would corrupt ELF offsets.")
            }
            val anchorSlice = reader.readSlice(uri, 0L, minOf(report.fileSizeBytes, 8L * 1024L * 1024L).toInt())
            val anchorAscii = String(anchorSlice, Charsets.ISO_8859_1)
            val anchorIdx = anchorAscii.indexOf(rule.searchAnchor)
            if (anchorIdx < 0) {
                reasons.add("Required binary anchor '${rule.searchAnchor}' was not found in the scanned window.")
            } else {
                val targetOff = (anchorIdx + rule.relativeOffsetFromAnchor).toInt()
                if (targetOff < 0 || targetOff + rule.expectedOriginalBytes.size > anchorSlice.size) {
                    reasons.add("Target patch offset is outside valid bounds.")
                } else {
                    val actual = anchorSlice.copyOfRange(targetOff, targetOff + rule.expectedOriginalBytes.size)
                    if (!actual.contentEquals(rule.expectedOriginalBytes)) {
                        reasons.add("Bytes at target offset do not match expected original instruction/value bytes.")
                    }
                }
            }
        }

        return UnlockEligibility(allowed = reasons.isEmpty(), reasons = reasons)
    }
}
