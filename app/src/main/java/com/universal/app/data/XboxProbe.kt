package com.universal.app.data

import android.content.ContentResolver
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/** Lecture d'une plage d'octets à un offset donné (les disques Xbox ont leurs repères très loin dans le fichier). */
fun interface RangeReader {
    fun read(offset: Long, length: Int): ByteArray?
}

class FileRangeReader(private val file: File) : RangeReader {
    override fun read(offset: Long, length: Int): ByteArray? {
        return try {
            RandomAccessFile(file, "r").use { raf ->
                if (offset < 0 || offset >= raf.length()) return null
                raf.seek(offset)
                val buf = ByteArray(length)
                var n = 0
                while (n < length) {
                    val r = raf.read(buf, n, length - n)
                    if (r < 0) break
                    n += r
                }
                buf.copyOf(n)
            }
        } catch (e: Exception) {
            null
        }
    }
}

class UriRangeReader(private val resolver: ContentResolver, private val uri: Uri) : RangeReader {
    override fun read(offset: Long, length: Int): ByteArray? = viaChannel(offset, length) ?: viaStream(offset, length)

    private fun viaChannel(offset: Long, length: Int): ByteArray? {
        return try {
            resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    val ch = input.channel
                    if (offset < 0 || offset >= ch.size()) return null
                    ch.position(offset)
                    val bb = ByteBuffer.allocate(length)
                    while (bb.hasRemaining()) {
                        if (ch.read(bb) < 0) break
                    }
                    bb.array().copyOf(bb.position())
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    /** Repli pour les fichiers non « seekables » (certains fournisseurs cloud). */
    private fun viaStream(offset: Long, length: Int): ByteArray? {
        return try {
            resolver.openInputStream(uri)?.use { s ->
                var left = offset
                while (left > 0) {
                    val k = s.skip(left)
                    if (k > 0) {
                        left -= k
                    } else {
                        if (s.read() < 0) return null
                        left--
                    }
                }
                val buf = ByteArray(length)
                var n = 0
                while (n < length) {
                    val r = s.read(buf, n, length - n)
                    if (r < 0) break
                    n += r
                }
                buf.copyOf(n)
            }
        } catch (e: Exception) {
            null
        }
    }
}

/**
 * Reconnaît les disques Xbox / Xbox 360 (système de fichiers XDVDFS).
 * Le descripteur de volume (« MICROSOFT*XBOX*MEDIA ») est 0x10000 octets après le début de la
 * partition de données, dont la position dépend du format : image réduite (0), Xbox d'origine
 * « redump » (0x18300000), Xbox 360 XGD2 (0xFD90000) et XGD3 (0x2090000).
 * La console est déduite de l'exécutable racine : default.xbe (Xbox) ou default.xex (Xbox 360).
 */
object XboxProbe {
    private const val MAGIC = "MICROSOFT*XBOX*MEDIA"
    private const val SECTOR = 2048L
    private val PARTITIONS = longArrayOf(0L, 0x18300000L, 0xFD90000L, 0x2090000L)

    fun probe(reader: RangeReader, size: Long): Detection? {
        for (base in PARTITIONS) {
            val vd = base + 0x10000L
            if (size in 1L until vd + 0x20) continue
            val head = reader.read(vd, 0x20) ?: continue
            if (head.size < 0x1C || !head.hasAscii(0, MAGIC)) continue

            val rootSector = le32(head, 0x14)
            val rootSize = le32(head, 0x18).coerceIn(0L, 64L * 1024L)
            val exe = rootExecutable(reader, base, rootSector, rootSize)
            val console = exe ?: when (base) {
                0x18300000L -> GameConsole.XBOX
                0xFD90000L, 0x2090000L -> GameConsole.X360
                else -> null
            }
            return if (console != null) {
                Detection(console, Confidence.CERTAIN, listOf(console), "Disque ${console.label} (XDVDFS).")
            } else {
                Detection(
                    null, Confidence.AMBIGUOUS, listOf(GameConsole.XBOX, GameConsole.X360),
                    "Disque Xbox reconnu, génération à confirmer.",
                )
            }
        }
        return null
    }

    private fun rootExecutable(reader: RangeReader, base: Long, sector: Long, length: Long): GameConsole? {
        if (sector <= 0L || length <= 0L) return null
        val dir = reader.read(base + sector * SECTOR, length.toInt()) ?: return null
        val text = String(dir, Charsets.ISO_8859_1).lowercase()
        return when {
            text.contains("default.xex") -> GameConsole.X360
            text.contains("default.xbe") -> GameConsole.XBOX
            else -> null
        }
    }

    private fun le32(b: ByteArray, o: Int): Long =
        (b[o].toLong() and 0xFF) or ((b[o + 1].toLong() and 0xFF) shl 8) or
            ((b[o + 2].toLong() and 0xFF) shl 16) or ((b[o + 3].toLong() and 0xFF) shl 24)

    private fun ByteArray.hasAscii(off: Int, s: String): Boolean {
        if (off + s.length > size) return false
        for (i in s.indices) if ((this[off + i].toInt() and 0xFF) != s[i].code) return false
        return true
    }
}

/** Affine la détection des images de disque quand les premiers octets ne suffisent pas. */
object DiscProbe {
    private val DISC_EXT = setOf("iso", "bin", "img", "xiso", "mdf", "nrg", "")

    fun refine(fileName: String, det: Detection, size: Long, reader: RangeReader): Detection {
        if (det.rejection != null || det.confidence == Confidence.CERTAIN) return det
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext !in DISC_EXT) return det
        return XboxProbe.probe(reader, size) ?: det
    }
}
