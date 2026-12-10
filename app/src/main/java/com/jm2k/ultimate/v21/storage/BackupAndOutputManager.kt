package com.jm2k.ultimate.v21.storage

import android.content.Context
import android.net.Uri
import com.jm2k.ultimate.v21.model.BinaryPatchRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class BackupAndOutputManager(private val context: Context) {

    private val backupsRoot: File
        get() = File(context.filesDir, "jm2k_backups").apply { mkdirs() }

    private val outputsRoot: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "jm2k_outputs").apply { mkdirs() }

    suspend fun createImmutableBackup(
        sourceUri: Uri,
        fingerprint: String,
        originalFileName: String
    ): File = withContext(Dispatchers.IO) {
        val dir = File(backupsRoot, fingerprint).apply { mkdirs() }
        val safeName = originalFileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val backupFile = File(dir, "ORIGINAL_$safeName")
        if (backupFile.exists() && backupFile.length() > 0L) {
            return@withContext backupFile
        }

        val tempFile = File(dir, "ORIGINAL_$safeName.tmp")
        val buffer = ByteArray(131072)
        context.contentResolver.openInputStream(sourceUri)?.use { rawIn ->
            BufferedInputStream(rawIn, 131072).use { input ->
                BufferedOutputStream(FileOutputStream(tempFile), 131072).use { output ->
                    while (true) {
                        ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
        } ?: throw IllegalStateException("Could not open source URI for backup")

        if (!tempFile.renameTo(backupFile)) {
            tempFile.copyTo(backupFile, overwrite = true)
            tempFile.delete()
        }
        backupFile
    }

    fun restoreBackupToOutput(backupFile: File, targetFileName: String): File {
        require(backupFile.exists()) { "Original backup file does not exist" }
        val stem = targetFileName.removeSuffix(".so")
        val restoredFile = File(outputsRoot, "${stem}_RESTORED_ORIGINAL.so")
        backupFile.copyTo(restoredFile, overwrite = true)
        return restoredFile
    }

    suspend fun saveModifiedLibrary(
        backupFile: File,
        originalFileName: String,
        patchesToApply: List<BinaryPatchRule>
    ): Pair<File, List<String>> = withContext(Dispatchers.IO) {
        require(backupFile.exists()) { "Backup file missing; cannot generate output safely." }

        val stem = originalFileName.removeSuffix(".so")
        val outFile = File(outputsRoot, "${stem}_JM2K_V21_MOD.so")
        val appliedIds = mutableListOf<String>()

        val buffer = ByteArray(131072)
        BufferedInputStream(FileInputStream(backupFile), 131072).use { input ->
            BufferedOutputStream(FileOutputStream(outFile), 131072).use { output ->
                while (true) {
                    ensureActive()
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }

        if (patchesToApply.isNotEmpty()) {
            java.io.RandomAccessFile(outFile, "rw").use { raf ->
                for (patch in patchesToApply) {
                    ensureActive()
                    if (patch.expectedOriginalBytes.size != patch.replacementBytes.size) continue
                    val anchorPos = findAsciiAnchor(raf, patch.searchAnchor)
                    if (anchorPos >= 0L) {
                        val targetOffset = anchorPos + patch.relativeOffsetFromAnchor
                        if (targetOffset >= 0L && targetOffset + patch.expectedOriginalBytes.size <= raf.length()) {
                            raf.seek(targetOffset)
                            val actual = ByteArray(patch.expectedOriginalBytes.size)
                            raf.readFully(actual)
                            if (actual.contentEquals(patch.expectedOriginalBytes)) {
                                raf.seek(targetOffset)
                                raf.write(patch.replacementBytes)
                                appliedIds.add(patch.patchId)
                            }
                        }
                    }
                }
            }
        }

        Pair(outFile, appliedIds)
    }

    private fun findAsciiAnchor(raf: java.io.RandomAccessFile, needle: String): Long {
        if (needle.isEmpty()) return -1L
        val needleBytes = needle.toByteArray(Charsets.US_ASCII)
        val chunk = ByteArray(65536)
        raf.seek(0L)
        var filePos = 0L
        var carry = ByteArray(0)

        while (true) {
            val read = raf.read(chunk)
            if (read <= 0) break
            val combined = carry + chunk.copyOf(read)
            val idx = indexOfSubarray(combined, needleBytes)
            if (idx >= 0) {
                return filePos - carry.size + idx
            }
            val keep = minOf(combined.size, needleBytes.size - 1)
            carry = if (keep > 0) combined.copyOfRange(combined.size - keep, combined.size) else ByteArray(0)
            filePos += read
        }
        return -1L
    }

    private fun indexOfSubarray(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        for (i in 0..(haystack.size - needle.size)) {
            var matched = true
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return i
        }
        return -1L
    }
}
