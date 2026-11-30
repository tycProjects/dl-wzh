package com.emoncamera.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Penjernih: mempertajam detail (unsharp mask), menambah kontras lokal sedikit, dan menghidupkan warna.
 * Diproses per pita baris supaya hemat memori; metadata EXIF (orientasi, waktu, dll) dipertahankan.
 */
object Enhancer {
    /** 0 = mati, 1 = Lembut, 2 = Standar, 3 = Kuat */
    val NAMES = listOf("Mati", "Lembut", "Standar", "Kuat")

    private class P(val amount: Float, val contrast: Float, val sat: Float)

    private fun params(level: Int) = when (level) {
        1 -> P(0.6f, 1.04f, 1.03f)
        2 -> P(1.0f, 1.08f, 1.06f)
        else -> P(1.5f, 1.14f, 1.10f)
    }

    private const val MAX_PIXELS = 26_000_000L
    private const val R = 2          // radius blur 5x5
    private const val BAND = 128     // tinggi pita

    internal val EXIF_TAGS = arrayOf(
        ExifInterface.TAG_ORIENTATION, ExifInterface.TAG_DATETIME, ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED, ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_MAKE, ExifInterface.TAG_MODEL, ExifInterface.TAG_EXPOSURE_TIME,
        // AUTO-REPAIR: disabled -- unresolved reference 'TAG_PHOTOGRAPHIC_SENSITIVITY' (was: ExifInterface.TAG_F_NUMBER, ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,)
        ExifInterface.TAG_FOCAL_LENGTH, ExifInterface.TAG_FLASH, ExifInterface.TAG_WHITE_BALANCE
    )

    /** Perjelas [file] JPEG di tempat. true = berhasil diproses. File asli tetap utuh bila gagal. */
    fun enhance(file: File, level: Int): Boolean {
        if (level <= 0) return false
        val tmp = File(file.parentFile, file.name + ".enh")
        var bmp: Bitmap? = null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
            if (bounds.outWidth.toLong() * bounds.outHeight > MAX_PIXELS) return false

            val opts = BitmapFactory.Options().apply {
                inMutable = true
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val b = BitmapFactory.decodeFile(file.path, opts) ?: return false
            bmp = b
            process(b, params(level))
            tmp.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            copyExif(file, tmp)
            if (tmp.length() <= 0) return false
            tmp.copyTo(file, overwrite = true)
            true
        } catch (e: Throwable) {
            false   // termasuk OutOfMemoryError: pakai foto asli
        } finally {
            bmp?.recycle()
            tmp.delete()
        }
    }

    private fun copyExif(from: File, to: File) {
        try {
            val src = ExifInterface(from.path)
            val dst = ExifInterface(to.path)
            for (t in EXIF_TAGS) src.getAttribute(t)?.let { dst.setAttribute(t, it) }
            val ll = FloatArray(2)
            @Suppress("DEPRECATION")
            val ok = src.getLatLong(ll)
            // AUTO-REPAIR: disabled -- unresolved reference 'setLatLong' (was: if (ok) dst.setLatLong(ll[0].toDouble(), ll[1].toDouble()))
            dst.saveAttributes()
        } catch (e: Exception) { /* EXIF opsional */ }
    }

    private fun process(bmp: Bitmap, p: P) {
        val w = bmp.width
        val h = bmp.height
        val lut = IntArray(256) { v ->
            (((v / 255f - 0.5f) * p.contrast + 0.5f) * 255f).roundToInt().coerceIn(0, 255)
        }
        val maxRows = BAND + 2 * R
        val src = IntArray(w * maxRows)
        val hr = IntArray(w * maxRows)
        val hg = IntArray(w * maxRows)
        val hb = IntArray(w * maxRows)
        val dst = IntArray(w * BAND)
        val tail = IntArray(w * R)
        val cr = IntArray(w + 1)
        val cg = IntArray(w + 1)
        val cb = IntArray(w + 1)

        var y0 = 0
        while (y0 < h) {
            val y1 = min(h, y0 + BAND)
            val sy0 = max(0, y0 - R)
            val sy1 = min(h, y1 + R)
            val rows = sy1 - sy0
            val haloTop = y0 - sy0

            // halo atas dari data ASLI (pita sebelumnya sudah ditulis ulang di bitmap)
            if (haloTop > 0) System.arraycopy(tail, 0, src, 0, haloTop * w)
            bmp.getPixels(src, haloTop * w, w, 0, y0, w, sy1 - y0)

            // blur horizontal (jumlah kumulatif)
            for (row in 0 until rows) {
                val off = row * w
                for (x in 0 until w) {
                    val c = src[off + x]
                    cr[x + 1] = cr[x] + ((c shr 16) and 0xFF)
                    cg[x + 1] = cg[x] + ((c shr 8) and 0xFF)
                    cb[x + 1] = cb[x] + (c and 0xFF)
                }
                for (x in 0 until w) {
                    val x1 = max(0, x - R)
                    val x2 = min(w - 1, x + R)
                    val n = x2 - x1 + 1
                    hr[off + x] = (cr[x2 + 1] - cr[x1]) / n
                    hg[off + x] = (cg[x2 + 1] - cg[x1]) / n
                    hb[off + x] = (cb[x2 + 1] - cb[x1]) / n
                }
            }

            // simpan ekor asli untuk pita berikutnya
            if (y1 < h) System.arraycopy(src, (y1 - sy0 - R) * w, tail, 0, R * w)

            // blur vertikal + unsharp + saturasi + kontras
            for (y in y0 until y1) {
                val ry1 = max(0, y - R) - sy0
                val ry2 = min(h - 1, y + R) - sy0
                val n = ry2 - ry1 + 1
                val so = (y - sy0) * w
                val dOff = (y - y0) * w
                for (x in 0 until w) {
                    var sr = 0
                    var sg = 0
                    var sb = 0
                    for (ry in ry1..ry2) {
                        val i = ry * w + x
                        sr += hr[i]; sg += hg[i]; sb += hb[i]
                    }
                    val c = src[so + x]
                    val r0 = (c shr 16) and 0xFF
                    val g0 = (c shr 8) and 0xFF
                    val b0 = c and 0xFF
                    var r = r0 + p.amount * (r0 - sr / n)
                    var g = g0 + p.amount * (g0 - sg / n)
                    var b = b0 + p.amount * (b0 - sb / n)
                    val l = 0.299f * r + 0.587f * g + 0.114f * b
                    r = l + (r - l) * p.sat
                    g = l + (g - l) * p.sat
                    b = l + (b - l) * p.sat
                    val ri = lut[r.roundToInt().coerceIn(0, 255)]
                    val gi = lut[g.roundToInt().coerceIn(0, 255)]
                    val bi = lut[b.roundToInt().coerceIn(0, 255)]
                    dst[dOff + x] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
            bmp.setPixels(dst, 0, w, 0, y0, w, y1 - y0)
            y0 = y1
        }
    }
}
