package com.jm2k.ultimate.v21.storage

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.security.MessageDigest

data class PickedLibraryDescriptor(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long
)

class StorageAccessManager(private val context: Context) {

    fun queryDescriptor(uri: Uri): PickedLibraryDescriptor {
        val resolver: ContentResolver = context.contentResolver
        var name = "unknown.so"
        var size = -1L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        name = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }

        if (size < 0L) {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length >= 0L) size = afd.length
            }
        }
        if (size < 0L) {
            size = streamCountBytes(uri)
        }

        return PickedLibraryDescriptor(uri = uri, displayName = name, sizeBytes = size)
    }

    private fun streamCountBytes(uri: Uri): Long {
        val buffer = ByteArray(65536)
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
            }
        }
        return total
    }

    fun openStream(uri: Uri): InputStream? {
        return context.contentResolver.openInputStream(uri)
    }

    suspend fun computeFingerprint(uri: Uri, fileSizeBytes: Long): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(fileSizeBytes.toString().toByteArray(Charsets.UTF_8))

        val buffer = ByteArray(65536)
        var bytesReadTotal = 0L
        var chunksHashed = 0

        context.contentResolver.openInputStream(uri)?.use { stream ->
            while (chunksHashed < 16) {
                ensureActive()
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                bytesReadTotal += read
                chunksHashed++
            }
        } ?: throw CancellationException("Unable to open stream for fingerprint")

        digest.update(bytesReadTotal.toString().toByteArray(Charsets.UTF_8))
        digest.digest().joinToString("") { "%02x".format(it) }.take(24)
    }
}
