package com.faris.island.media

import android.graphics.Bitmap
import kotlin.math.roundToInt

/**
 * Warna dominan artwork untuk accent (gradasi kapsul dan equalizer).
 *
 * Artwork diperkecil ke 16x16 dulu, sehingga analisis hanya 256 piksel. Piksel gelap dan piksel nyaris
 * abu-abu tidak dihitung sebagai warna. Warna yang paling sering muncul (per bin rona, berbobot
 * saturasi x kecerahan) menjadi accent. Bila artwork didominasi abu-abu, hasilnya rata-rata abu-abu.
 * Dipanggil dari Dispatchers.Default. Bitmap sementara selalu di-recycle di sini.
 */
internal object DominantColor {
    private const val SAMPLE_SIDE = 16
    private const val HUE_BINS = 12
    private const val MIN_VALUE = 0.18
    private const val MIN_SATURATION = 0.20
    /** Warna berwarna dipakai bila bobotnya minimal sepersepuluh dari seluruh bobot piksel. */
    private const val MIN_COLOR_SHARE = 0.10

    /** Sama seperti [fromBitmap], tetapi mengembalikan hingga [count] warna berbeda. */
    fun topFromBitmap(source: Bitmap, count: Int): List<Int> {
        if (source.isRecycled || source.config == Bitmap.Config.HARDWARE) return emptyList()
        val small = if (source.width == SAMPLE_SIDE && source.height == SAMPLE_SIDE) source
        else Bitmap.createScaledBitmap(source, SAMPLE_SIDE, SAMPLE_SIDE, true)
        return try {
            val pixels = IntArray(small.width * small.height)
            small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
            topFromArgb(pixels, count)
        } finally {
            if (small !== source && !small.isRecycled) small.recycle()
        }
    }

    fun fromBitmap(source: Bitmap): Int? {
        if (source.isRecycled || source.config == Bitmap.Config.HARDWARE) return null
        val small = if (source.width == SAMPLE_SIDE && source.height == SAMPLE_SIDE) source
        else Bitmap.createScaledBitmap(source, SAMPLE_SIDE, SAMPLE_SIDE, true)
        return try {
            val pixels = IntArray(small.width * small.height)
            small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
            fromArgb(pixels)
        } finally {
            if (small !== source && !small.isRecycled) small.recycle()
        }
    }

    /**
     * Hingga [count] warna berbeda dari artwork, diurut dari yang paling dominan. Dua bin rona yang
     * berdekatan (jarak kurang dari 2 bin) tidak diambil bersamaan, sehingga hasilnya benar-benar
     * berbeda warna. Tidak ada padding: artwork monokrom mengembalikan daftar yang lebih pendek.
     */
    fun topFromArgb(pixels: IntArray, count: Int): List<Int> {
        val hueWeight = DoubleArray(HUE_BINS)
        val hueR = DoubleArray(HUE_BINS)
        val hueG = DoubleArray(HUE_BINS)
        val hueB = DoubleArray(HUE_BINS)
        var neutralW = 0.0; var neutralR = 0.0; var neutralG = 0.0; var neutralB = 0.0
        for (p in pixels) {
            if ((p ushr 24) < 128) continue
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val max = maxOf(r, maxOf(g, b))
            val min = minOf(r, minOf(g, b))
            val v = max / 255.0
            if (v < MIN_VALUE) continue
            val s = (max - min).toDouble() / max
            if (s < MIN_SATURATION) {
                neutralW += v; neutralR += r * v; neutralG += g * v; neutralB += b * v
                continue
            }
            val delta = (max - min).toDouble()
            var hue = when (max) {
                r -> 60.0 * (((g - b) / delta) % 6.0)
                g -> 60.0 * ((b - r) / delta + 2.0)
                else -> 60.0 * ((r - g) / delta + 4.0)
            }
            if (hue < 0.0) hue += 360.0
            val bin = (hue / (360.0 / HUE_BINS)).toInt().coerceIn(0, HUE_BINS - 1)
            val w = s * v
            hueWeight[bin] += w; hueR[bin] += r * w; hueG[bin] += g * w; hueB[bin] += b * w
        }
        var colorTotal = 0.0
        for (i in 0 until HUE_BINS) colorTotal += hueWeight[i]
        val totalW = colorTotal + neutralW
        if (totalW <= 0.0) return emptyList()
        val order = (0 until HUE_BINS).filter { hueWeight[it] > 0.0 }.sortedByDescending { hueWeight[it] }
        val chosen = ArrayList<Int>(count)
        for (bin in order) {
            if (chosen.size >= count) break
            if (hueWeight[bin] / totalW < MIN_COLOR_SHARE / 3.0) break
            val far = chosen.all { c -> val d = kotlin.math.abs(c - bin); minOf(d, HUE_BINS - d) >= 2 }
            if (!far) continue
            chosen += bin
        }
        val out = chosen.map { bin ->
            argb(hueR[bin] / hueWeight[bin], hueG[bin] / hueWeight[bin], hueB[bin] / hueWeight[bin])
        }.toMutableList()
        if (out.isEmpty() && neutralW > 0.0) out += argb(neutralR / neutralW, neutralG / neutralW, neutralB / neutralW)
        return out
    }

    /** Menerima piksel ARGB_8888 dan mengembalikan warna ARGB, atau null bila tidak ada piksel yang layak. */
    fun fromArgb(pixels: IntArray): Int? {
        val hueWeight = DoubleArray(HUE_BINS)
        val hueR = DoubleArray(HUE_BINS)
        val hueG = DoubleArray(HUE_BINS)
        val hueB = DoubleArray(HUE_BINS)
        var neutralW = 0.0
        var neutralR = 0.0
        var neutralG = 0.0
        var neutralB = 0.0
        for (p in pixels) {
            if ((p ushr 24) < 128) continue
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val max = maxOf(r, maxOf(g, b))
            val min = minOf(r, minOf(g, b))
            val v = max / 255.0
            if (v < MIN_VALUE) continue
            val s = (max - min).toDouble() / max
            if (s < MIN_SATURATION) {
                neutralW += v
                neutralR += r * v
                neutralG += g * v
                neutralB += b * v
                continue
            }
            val delta = (max - min).toDouble()
            var hue = when (max) {
                r -> 60.0 * (((g - b) / delta) % 6.0)
                g -> 60.0 * ((b - r) / delta + 2.0)
                else -> 60.0 * ((r - g) / delta + 4.0)
            }
            if (hue < 0.0) hue += 360.0
            val bin = (hue / (360.0 / HUE_BINS)).toInt().coerceIn(0, HUE_BINS - 1)
            val w = s * v
            hueWeight[bin] += w
            hueR[bin] += r * w
            hueG[bin] += g * w
            hueB[bin] += b * w
        }
        var colorTotal = 0.0
        var best = -1
        var bestW = 0.0
        for (i in 0 until HUE_BINS) {
            colorTotal += hueWeight[i]
            if (hueWeight[i] > bestW) {
                bestW = hueWeight[i]
                best = i
            }
        }
        val totalW = colorTotal + neutralW
        if (best >= 0 && totalW > 0.0 && colorTotal / totalW >= MIN_COLOR_SHARE) {
            return argb(hueR[best] / bestW, hueG[best] / bestW, hueB[best] / bestW)
        }
        if (neutralW > 0.0) return argb(neutralR / neutralW, neutralG / neutralW, neutralB / neutralW)
        return null
    }

    private fun argb(r: Double, g: Double, b: Double): Int {
        val ri = r.roundToInt().coerceIn(0, 255)
        val gi = g.roundToInt().coerceIn(0, 255)
        val bi = b.roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
    }
}
