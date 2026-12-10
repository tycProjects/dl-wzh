package com.jm2k.ultimate.v21.elf

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ElfReader(private val context: Context) {

    suspend fun readSlice(uri: Uri, offset: Long, length: Int): ByteArray = withContext(Dispatchers.IO) {
        require(offset >= 0L) { "Negative offset: $offset" }
        require(length >= 0) { "Negative length: $length" }
        if (length == 0) return@withContext ByteArray(0)

        val safeLen = minOf(length, 16 * 1024 * 1024)
        val out = ByteArray(safeLen)
        var copied = 0

        context.contentResolver.openInputStream(uri)?.use { raw ->
            BufferedInputStream(raw, 131072).use { stream ->
                var remainingSkip = offset
                val skipBuf = ByteArray(65536)
                while (remainingSkip > 0L) {
                    ensureActive()
                    val skipped = stream.skip(remainingSkip)
                    if (skipped > 0L) {
                        remainingSkip -= skipped
                    } else {
                        val toRead = minOf(remainingSkip, skipBuf.size.toLong()).toInt()
                        val r = stream.read(skipBuf, 0, toRead)
                        if (r <= 0) return@withContext ByteArray(0)
                        remainingSkip -= r.toLong()
                    }
                }

                while (copied < safeLen) {
                    ensureActive()
                    val r = stream.read(out, copied, safeLen - copied)
                    if (r <= 0) break
                    copied += r
                }
            }
        } ?: return@withContext ByteArray(0)

        if (copied == safeLen) out else out.copyOf(copied)
    }

    suspend fun extractReadableStrings(
        uri: Uri,
        fileSizeBytes: Long,
        minLength: Int = 5,
        maxScanBytes: Long = 256L * 1024L * 1024L
    ): Set<String> = withContext(Dispatchers.IO) {
        val results = LinkedHashSet<String>(4096)
        val buffer = ByteArray(131072)
        val current = StringBuilder()
        var scanned = 0L

        context.contentResolver.openInputStream(uri)?.use { raw ->
            BufferedInputStream(raw, 131072).use { stream ->
                while (scanned < fileSizeBytes && scanned < maxScanBytes) {
                    ensureActive()
                    val toRead = minOf(buffer.size.toLong(), maxScanBytes - scanned).toInt()
                    val read = stream.read(buffer, 0, toRead)
                    if (read <= 0) break
                    scanned += read.toLong()

                    for (i in 0 until read) {
                        val b = buffer[i].toInt() and 0xFF
                        if (b in 32..126) {
                            if (current.length < 512) {
                                current.append(b.toChar())
                            }
                        } else {
                            if (current.length >= minLength) {
                                results.add(current.toString())
                                if (results.size >= 50000) return@withContext results
                            }
                            current.setLength(0)
                        }
                    }
                }
            }
        }
        if (current.length >= minLength && results.size < 50000) {
            results.add(current.toString())
        }
        results
    }

    companion object {
        fun u16(buf: ByteBuffer, offset: Int): Int = buf.getShort(offset).toInt() and 0xFFFF
        fun u32(buf: ByteBuffer, offset: Int): Long = buf.getInt(offset).toLong() and 0xFFFFFFFFL
        fun u64(buf: ByteBuffer, offset: Int): Long = buf.getLong(offset)
        fun orderFromIdent(dataByte: Int): ByteOrder =
            if (dataByte == 2) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
    }
}
