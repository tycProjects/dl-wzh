package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.example.model.CutoutBgMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object CharacterCutoutProcessor {

    suspend fun processImageCutoutAndChroma(
        context: Context,
        sourcePath: String,
        chromaKeyEnabled: Boolean,
        chromaKeyColorArgb: Long,
        chromaSimilarity: Float,
        chromaSmoothness: Float,
        cutoutEnabled: Boolean,
        cutoutSensitivity: Float,
        bgMode: CutoutBgMode,
        bgColor1Argb: Long,
        bgColor2Argb: Long,
        bgImagePath: String?
    ): String? = withContext(Dispatchers.IO) {
        if (!chromaKeyEnabled && !cutoutEnabled) return@withContext null
        val srcFile = File(sourcePath)
        if (!srcFile.exists()) return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourcePath, bounds)
        val maxDim = max(bounds.outWidth, bounds.outHeight)
        val sample = if (maxDim > 1080) max(1, maxDim / 1080) else 1

        val src = BitmapFactory.decodeFile(
            sourcePath,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
        ) ?: return@withContext null

        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val alphaMask = FloatArray(w * h) { 1f }

        if (chromaKeyEnabled) {
            val keyInt = chromaKeyColorArgb.toInt()
            val kr = Color.red(keyInt) / 255f
            val kg = Color.green(keyInt) / 255f
            val kb = Color.blue(keyInt) / 255f
            val keyCb = -0.168736f * kr - 0.331264f * kg + 0.5f * kb
            val keyCr = 0.5f * kr - 0.418688f * kg - 0.081312f * kb
            val sim = chromaSimilarity.coerceIn(0.05f, 0.75f)
            val smooth = chromaSmoothness.coerceIn(0.02f, 0.45f)

            for (i in pixels.indices) {
                val p = pixels[i]
                val r = Color.red(p) / 255f
                val g = Color.green(p) / 255f
                val b = Color.blue(p) / 255f
                val cb = -0.168736f * r - 0.331264f * g + 0.5f * b
                val cr = 0.5f * r - 0.418688f * g - 0.081312f * b
                val cDist = sqrt((cb - keyCb) * (cb - keyCb) + (cr - keyCr) * (cr - keyCr))
                val rgbDist = sqrt((r - kr) * (r - kr) + (g - kg) * (g - kg) + (b - kb) * (b - kb))
                val fullDist = rgbDist * 0.45f + cDist * 0.95f
                val m = smoothStep(sim, sim + smooth, fullDist)
                alphaMask[i] = min(alphaMask[i], m)
            }
        }

        if (cutoutEnabled) {
            val borderSamples = sampleBorderColors(pixels, w, h)
            val thresh = 0.16f + cutoutSensitivity.coerceIn(0.1f, 0.9f) * 0.28f
            val feather = 0.14f

            // 1. Border-seeded soft probability + center-subject prior
            val rawFg = FloatArray(w * h)
            for (y in 0 until h) {
                val ny = y / h.toFloat() - 0.52f
                for (x in 0 until w) {
                    val idx = y * w + x
                    val p = pixels[idx]
                    val r = Color.red(p) / 255f
                    val g = Color.green(p) / 255f
                    val b = Color.blue(p) / 255f

                    var minBgDist = Float.MAX_VALUE
                    for (s in borderSamples) {
                        val dr = r - s[0]
                        val dg = g - s[1]
                        val db = b - s[2]
                        val d = sqrt(dr * dr + dg * dg + db * db)
                        if (d < minBgDist) minBgDist = d
                    }
                    val nx = x / w.toFloat() - 0.5f
                    val centerDist = sqrt(nx * nx * 1.2f + ny * ny * 0.85f)
                    val centerPrior = (1f - smoothStep(0.24f, 0.64f, centerDist)) * 0.24f
                    val score = minBgDist + centerPrior * (1.1f - cutoutSensitivity * 0.6f)
                    rawFg[idx] = smoothStep(thresh, thresh + feather, score)
                }
            }

            // 2. Fast 3x3 box-blur feather pass for smooth character edges
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    var sum = 0f
                    for (dy in -1..1) {
                        val rowOff = (y + dy) * w
                        for (dx in -1..1) {
                            sum += rawFg[rowOff + x + dx]
                        }
                    }
                    val smoothed = sum / 9f
                    alphaMask[idx] = min(alphaMask[idx], smoothed)
                }
            }
        }

        // Apply alpha mask to foreground pixels
        val fgPixels = IntArray(w * h)
        for (i in pixels.indices) {
            val p = pixels[i]
            val origA = Color.alpha(p)
            val newA = (origA * alphaMask[i].coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
            fgPixels[i] = Color.argb(newA, Color.red(p), Color.green(p), Color.blue(p))
        }

        val fgBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        fgBmp.setPixels(fgPixels, 0, w, 0, 0, w, h)

        val outBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outBmp)

        when (bgMode) {
            CutoutBgMode.TRANSPARENT -> {
                // Keep alpha transparency (ideal for PIP overlays)
            }
            CutoutBgMode.SOLID -> {
                canvas.drawColor(bgColor1Argb.toInt())
            }
            CutoutBgMode.GRADIENT -> {
                val p = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w.toFloat(), h.toFloat(),
                        bgColor1Argb.toInt(), bgColor2Argb.toInt(),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            }
            CutoutBgMode.BLUR -> {
                val tiny = Bitmap.createScaledBitmap(src, max(16, w / 16), max(16, h / 16), true)
                val blurred = Bitmap.createScaledBitmap(tiny, w, h, true)
                canvas.drawBitmap(blurred, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                if (tiny != blurred) tiny.recycle()
                blurred.recycle()
            }
            CutoutBgMode.IMAGE -> {
                val bgBmp = bgImagePath?.let { path ->
                    runCatching { BitmapFactory.decodeFile(path) }.getOrNull()
                }
                if (bgBmp != null) {
                    val scaledBg = Bitmap.createScaledBitmap(bgBmp, w, h, true)
                    canvas.drawBitmap(scaledBg, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
                    if (scaledBg != bgBmp) bgBmp.recycle()
                    scaledBg.recycle()
                } else {
                    canvas.drawColor(bgColor1Argb.toInt())
                }
            }
        }

        canvas.drawBitmap(fgBmp, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))
        fgBmp.recycle()
        src.recycle()

        val outDir = File(context.filesDir, "media").apply { mkdirs() }
        val outFile = File(outDir, "cutout_${UUID.randomUUID()}.png")
        FileOutputStream(outFile).use { fos ->
            outBmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        outBmp.recycle()
        outFile.absolutePath
    }

    private fun sampleBorderColors(pixels: IntArray, w: Int, h: Int): List<FloatArray> {
        val pts = listOf(
            (w * 0.04f).toInt() to (h * 0.04f).toInt(),
            (w * 0.50f).toInt() to (h * 0.04f).toInt(),
            (w * 0.96f).toInt() to (h * 0.04f).toInt(),
            (w * 0.04f).toInt() to (h * 0.35f).toInt(),
            (w * 0.96f).toInt() to (h * 0.35f).toInt(),
            (w * 0.04f).toInt() to (h * 0.70f).toInt(),
            (w * 0.96f).toInt() to (h * 0.70f).toInt(),
            (w * 0.12f).toInt() to (h * 0.96f).toInt(),
            (w * 0.88f).toInt() to (h * 0.96f).toInt()
        )
        return pts.map { (px, py) ->
            val x = px.coerceIn(0, w - 1)
            val y = py.coerceIn(0, h - 1)
            val c = pixels[y * w + x]
            floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)
        }
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val span = max(0.0001f, edge1 - edge0)
        val t = ((x - edge0) / span).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
