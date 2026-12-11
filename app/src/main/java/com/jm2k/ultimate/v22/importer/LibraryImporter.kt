package com.jm2k.ultimate.v22.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.jm2k.ultimate.v22.model.LibSlot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.security.MessageDigest

data class ImportedFileInfo(
    val slot: LibSlot,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val sha256Hex: String,
    val fingerprint: String
)

class LibraryImporter(private val context: Context) {

    suspend fun inspectAndFingerprint(slot: LibSlot, uri: Uri): ImportedFileInfo =
        withContext(Dispatchers.IO) {
            var displayName = "${slot.name.lowercase()}.so"
            var reportedSize = -1L

            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nIdx >= 0 && !cursor.isNull(nIdx)) {
                        displayName = cursor.getString(nIdx)
                    }
                    if (sIdx >= 0 && !cursor.isNull(sIdx)) {
                        reportedSize = cursor.getLong(sIdx)
                    }
                }
            }

            if (reportedSize < 0L) {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length >= 0L) reportedSize = afd.length
                }
            }

            // Stream file once to get exact byte length and SHA-256 without loading entire file into RAM
            val shaDigest = MessageDigest.getInstance("SHA-256")
            val fpDigest = MessageDigest.getInstance("SHA-256")
            var exactSize = 0L
            var chunksForFp = 0
            val buffer = ByteArray(131072)

            context.contentResolver.openInputStream(uri)?.use { raw ->
                BufferedInputStream(raw, 131072).use { stream ->
                    while (true) {
                        ensureActive()
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        shaDigest.update(buffer, 0, read)
                        exactSize += read.toLong()
                        if (chunksForFp < 24) {
                            fpDigest.update(buffer, 0, read)
                            chunksForFp++
                        }
                    }
                }
            } ?: throw IllegalStateException("Cannot open input stream for $displayName")

            val finalSize = if (exactSize > 0L) exactSize else maxOf(0L, reportedSize)
            val shaHex = shaDigest.digest().joinToString("") { "%02x".format(it) }
            fpDigest.update(finalSize.toString().toByteArray(Charsets.UTF_8))
            val fpHex = fpDigest.digest().joinToString("") { "%02x".format(it) }.take(24)

            ImportedFileInfo(
                slot = slot,
                uri = uri,
                displayName = displayName,
                sizeBytes = finalSize,
                sha256Hex = shaHex,
                fingerprint = fpHex
            )
        }
}
