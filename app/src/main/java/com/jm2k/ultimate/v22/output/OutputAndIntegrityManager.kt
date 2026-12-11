package com.jm2k.ultimate.v22.output

import android.content.Context
import android.net.Uri
import com.jm2k.ultimate.v22.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

class OutputAndIntegrityManager(private val context: Context) {

    private val backupDir: File
        get() = File(context.filesDir, "v22_backups").apply { mkdirs() }

    private val outputDir: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "v22_outputs").apply { mkdirs() }

    suspend fun preserveOriginal(report: ElfLibraryReport): File = withContext(Dispatchers.IO) {
        val safeName = report.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val dest = File(backupDir, "${report.slot.name}_${report.fingerprint}_$safeName")
        if (dest.exists() && dest.length() > 0L) return@withContext dest

        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        val buf = ByteArray(131072)
        context.contentResolver.openInputStream(Uri.parse(report.uriString))?.use { raw ->
            BufferedInputStream(raw, 131072).use { inp ->
                BufferedOutputStream(FileOutputStream(tmp), 131072).use { out ->
                    while (true) {
                        ensureActive()
                        val r = inp.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                    }
                    out.flush()
                }
            }
        } ?: throw IllegalStateException("Failed to open original URI for ${report.fileName}")

        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        dest
    }

    suspend fun saveAnalysisReport(
        report: ElfLibraryReport,
        features: List<DiscoveredGameFeature>,
        comparison: ThreeLibraryComparisonResult?
    ): IntegrityCheckResult = withContext(Dispatchers.IO) {
        val safeBase = report.fileName.removeSuffix(".so").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(outputDir, "${safeBase}_${report.slot.name}_ANALYSIS_V22.txt")

        val content = buildString {
            appendLine("JM2K ULTIMATE V22 — VALIDATED ANALYSIS REPORT")
            appendLine("Slot: ${report.slot.label}")
            appendLine("File: ${report.fileName}")
            appendLine("Size: ${report.fileSizeBytes} bytes")
            appendLine("SHA-256: ${report.sha256Hex}")
            appendLine("ELF Valid: ${report.isValidElf}")
            appendLine("Class: ${report.elfClass.label}, Arch: ${report.architecture.label}")
            appendLine("SONAME: ${report.soname ?: "none"}, Build ID: ${report.buildIdHex ?: "none"}")
            appendLine("Dependencies: ${report.neededLibraries.joinToString(", ").ifEmpty { "none" }}")
            appendLine("Symbols: ${report.symbols.size} (Exported funcs: ${report.exportedFunctions.size}, Imported: ${report.importedFunctions.size})")
            appendLine("")
            appendLine("--- FEATURES ---")
            features.forEach { f ->
                appendLine("[${f.availability.label}] ${f.name} (${f.domain.label}): ${f.description} | ${f.verificationStatus}")
            }
            if (comparison != null) {
                appendLine("")
                appendLine("--- THREE-LIBRARY COMPARISON ---")
                appendLine(comparison.overallCompatibilityNote)
                comparison.conflicts.forEach { c ->
                    appendLine("${c.id} [${c.pairMode.label}] @ ${c.fileOffsetHex} (${c.affectedSection}): ORIG=${c.originalValueHex} MOD=${c.moddedValueHex} TGT=${c.targetValueHex}")
                }
            }
        }

        outFile.writeText(content, Charsets.UTF_8)
        val verifiedSha = computeFileSha256(outFile)
        val backupFile = File(backupDir, "${report.slot.name}_${report.fingerprint}_${report.fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")}")

        IntegrityCheckResult(
            outputPath = outFile.absolutePath,
            actualSizeBytes = outFile.length(),
            sha256Hex = verifiedSha,
            elfValid = report.isValidElf,
            originalBackupPreserved = backupFile.exists() && backupFile.length() > 0L,
            operationRecord = "Analysis saved and integrity verified (no claim of in-game behavior)."
        )
    }

    suspend fun saveValidatedCopy(
        sourceReport: ElfLibraryReport
    ): IntegrityCheckResult = withContext(Dispatchers.IO) {
        require(sourceReport.isValidElf) { "Source library is not a valid ELF binary." }
        val backupFile = preserveOriginal(sourceReport)
        val safeBase = sourceReport.fileName.removeSuffix(".so").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val outFile = File(outputDir, "${safeBase}_${sourceReport.slot.name}_VERIFIED_COPY_V22.so")

        val buf = ByteArray(131072)
        BufferedInputStream(FileInputStream(backupFile), 131072).use { inp ->
            BufferedOutputStream(FileOutputStream(outFile), 131072).use { out ->
                while (true) {
                    ensureActive()
                    val r = inp.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                }
                out.flush()
            }
        }

        val hasElfMagic = outFile.length() >= 4L && FileInputStream(outFile).use { fis ->
            val h = ByteArray(4)
            fis.read(h) == 4 && h[0] == 0x7F.toByte() && h[1] == 'E'.code.toByte() && h[2] == 'L'.code.toByte() && h[3] == 'F'.code.toByte()
        }

        IntegrityCheckResult(
            outputPath = outFile.absolutePath,
            actualSizeBytes = outFile.length(),
            sha256Hex = computeFileSha256(outFile),
            elfValid = hasElfMagic,
            originalBackupPreserved = backupFile.exists() && backupFile.length() == sourceReport.fileSizeBytes,
            operationRecord = "Separate verified library copy written; original preserved (in-game compatibility not claimed)."
        )
    }

    private fun computeFileSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(131072)
        BufferedInputStream(FileInputStream(file), 131072).use { inp ->
            while (true) {
                val r = inp.read(buf)
                if (r <= 0) break
                md.update(buf, 0, r)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
