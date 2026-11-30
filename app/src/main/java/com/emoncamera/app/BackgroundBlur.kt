package com.emoncamera.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.media.ExifInterface
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Blur latar belakang (efek potret): ML Kit memisahkan orang dari latar, latar diburamkan, orang tetap tajam.
 * Bila tidak ada orang, dipakai fokus elips di tengah foto. Kekuatan blur relatif terhadap ukuran foto,
 * jadi pratinjau kecil dan hasil resolusi penuh terlihat sama.
 * Semua fungsi berat: panggil dari thread latar belakang.
 */
object BackgroundBlur {

    /** Masker 8-bit: 255 = subjek (tajam), 0 = latar (diburamkan). */
    class Mask(val w: Int, val h: Int, val alpha: ByteArray, val fallback: Boolean)

    class Result(val bitmap: Bitmap, val fallback: Boolean)

    private const val MASK_SIDE = 640
    private const val MAX_FULL_PIXELS = 16_000_000L

    private val segmenter by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .enableRawSizeMask()
                .build()
        )
    }

    // ------------------------------------------------------------------ decode
    /** Decode tegak (EXIF sudah diterapkan), sRGB, bisa diubah. Sisi terpanjang <= [maxSide], total <= 16 MP. */
    fun decode(source: ImageDecoder.Source, maxSide: Int): Bitmap? = try {
        ImageDecoder.decodeBitmap(source) { d, info, _ ->
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
            d.setMutableRequired(true)
            d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            val w = info.size.width
            val h = info.size.height
            var f = 1f
            if (max(w, h) > maxSide) f = min(f, maxSide / max(w, h).toFloat())
            val px = w.toLong() * h
            if (px * f * f > MAX_FULL_PIXELS) f = min(f, sqrt(MAX_FULL_PIXELS.toDouble() / px).toFloat())
            if (f < 1f) d.setTargetSize(max(1, (w * f).roundToInt()), max(1, (h * f).roundToInt()))
        }
    } catch (e: Throwable) { null }

    fun decodeUri(context: Context, uri: Uri, maxSide: Int): Bitmap? =
        decode(ImageDecoder.createSource(context.contentResolver, uri), maxSide)

    fun decodeFile(file: File, maxSide: Int): Bitmap? =
        decode(ImageDecoder.createSource(file), maxSide)

    // ------------------------------------------------------------------ masker
    private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Hitung masker subjek. null = gagal total (mis. model tidak bisa dimuat). */
    fun computeMask(src: Bitmap): Mask? {
        return try {
            val s = min(1f, MASK_SIDE / max(src.width, src.height).toFloat())
            val w = max(16, (src.width * s).roundToInt())
            val h = max(16, (src.height * s).roundToInt())
            var small = if (w == src.width && h == src.height) src else Bitmap.createScaledBitmap(src, w, h, true)
            if (small.config != Bitmap.Config.ARGB_8888) {
                val c = small.copy(Bitmap.Config.ARGB_8888, false) ?: return null
                if (small !== src) small.recycle()
                small = c
            }
            val res = Tasks.await(segmenter.process(InputImage.fromBitmap(small, 0)), 20, TimeUnit.SECONDS)
            if (small !== src) small.recycle()

            val mw = res.width
            val mh = res.height
            val conf = FloatArray(mw * mh)
            val bb = res.buffer
            bb.rewind()
            val fb = bb.asFloatBuffer()
            fb.get(conf, 0, min(conf.size, fb.remaining()))

            var fg = 0
            for (v in conf) if (v > 0.5f) fg++
            if (fg / conf.size.toFloat() < 0.015f) ellipseMask(mw, mh) else refine(conf, mw, mh)
        } catch (e: Throwable) { null }
    }

    /** Pertegas tepi dan haluskan (feather) supaya transisi subjek ke latar tidak bergerigi. */
    private fun refine(conf: FloatArray, w: Int, h: Int): Mask {
        val a = FloatArray(w * h) { smoothstep(0.30f, 0.80f, conf[it]) }
        val tmp = FloatArray(w * h)
        repeat(2) { boxBlurFloat(a, tmp, w, h, 2) }
        val bytes = ByteArray(w * h) { (a[it].coerceIn(0f, 1f) * 255f).roundToInt().toByte() }
        return Mask(w, h, bytes, false)
    }

    /** Cadangan tanpa orang: elips tajam di tengah, makin ke pinggir makin buram. */
    private fun ellipseMask(w: Int, h: Int): Mask {
        val bytes = ByteArray(w * h)
        val cx = w / 2f
        val cy = h * 0.48f
        val rx = w * 0.34f
        val ry = h * 0.42f
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (x - cx) / rx
            val dy = (y - cy) / ry
            val d = sqrt(dx * dx + dy * dy)
            bytes[y * w + x] = ((1f - smoothstep(0.75f, 1.25f, d)) * 255f).roundToInt().toByte()
        }
        return Mask(w, h, bytes, true)
    }

    private fun boxBlurFloat(a: FloatArray, tmp: FloatArray, w: Int, h: Int, r: Int) {
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            for (i in -r..r) s += a[y * w + (x + i).coerceIn(0, w - 1)]
            tmp[y * w + x] = s / (2 * r + 1)
        }
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0f
            for (i in -r..r) s += tmp[(y + i).coerceIn(0, h - 1) * w + x]
            a[y * w + x] = s / (2 * r + 1)
        }
    }

    // ------------------------------------------------------------------ blur
    /** Box blur ARGB (separabel, jendela bergeser). [px] diubah di tempat. */
    private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
        val tmp = IntArray(px.size)
        val div = 2 * r + 1
        // horizontal: px -> tmp
        for (y in 0 until h) {
            val row = y * w
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = px[row + i.coerceIn(0, w - 1)]
                sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
            }
            for (x in 0 until w) {
                tmp[row + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = px[row + min(w - 1, x + r + 1)]
                val rem = px[row + max(0, x - r)]
                sr += ((add shr 16) and 255) - ((rem shr 16) and 255)
                sg += ((add shr 8) and 255) - ((rem shr 8) and 255)
                sb += (add and 255) - (rem and 255)
            }
        }
        // vertikal: tmp -> px
        for (x in 0 until w) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val c = tmp[i.coerceIn(0, h - 1) * w + x]
                sr += (c shr 16) and 255; sg += (c shr 8) and 255; sb += c and 255
            }
            for (y in 0 until h) {
                px[y * w + x] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = tmp[min(h - 1, y + r + 1) * w + x]
                val rem = tmp[max(0, y - r) * w + x]
                sr += ((add shr 16) and 255) - ((rem shr 16) and 255)
                sg += ((add shr 8) and 255) - ((rem shr 8) and 255)
                sb += (add and 255) - (rem and 255)
            }
        }
    }

    /**
     * Buat gambar dengan latar buram. [strength] 0..1.
     * PERHATIAN: bila [base] bisa diubah (mutable, ARGB_8888), isinya dipakai sebagai lapisan subjek dan RUSAK.
     * Beri salinan bila gambar asli masih dipakai. Pemanggil bertanggung jawab me-recycle [base] dan hasilnya.
     */
    fun compose(base: Bitmap, mask: Mask, strength: Float): Bitmap {
        val w = base.width
        val h = base.height
        val fg = if (base.isMutable && base.config == Bitmap.Config.ARGB_8888) base
        else base.copy(Bitmap.Config.ARGB_8888, true) ?: throw IllegalStateException("Memori tidak cukup")

        // 1) latar buram dihitung di ukuran kecil (cepat), radius relatif terhadap ukuran foto
        val smallW = min(w, 960)
        val scale = smallW / w.toFloat()
        val smallH = max(2, (h * scale).roundToInt())
        val radiusFull = strength.coerceIn(0f, 1f) * 0.03f * max(w, h)
        val radius = max(1, (radiusFull * scale).roundToInt())
        val small = Bitmap.createScaledBitmap(fg, smallW, smallH, true)
        val px = IntArray(smallW * smallH)
        small.getPixels(px, 0, smallW, 0, 0, smallW, smallH)
        if (small !== fg) small.recycle()
        repeat(3) { boxBlur(px, smallW, smallH, radius) }
        val blurred = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        blurred.setPixels(px, 0, smallW, 0, 0, smallW, smallH)

        // 2) hasil = latar buram diperbesar ke ukuran penuh
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val filter = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(blurred, null, Rect(0, 0, w, h), filter)
        blurred.recycle()

        // 3) subjek tajam: potong foto asli dengan masker (DST_IN), lalu tempel di atas latar buram
        val maskBmp = Bitmap.createBitmap(mask.w, mask.h, Bitmap.Config.ALPHA_8)
        maskBmp.copyPixelsFromBuffer(ByteBuffer.wrap(mask.alpha))
        val cut = Paint(Paint.FILTER_BITMAP_FLAG)
        cut.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        Canvas(fg).drawBitmap(maskBmp, null, Rect(0, 0, w, h), cut)
        maskBmp.recycle()
        canvas.drawBitmap(fg, 0f, 0f, null)
        if (fg !== base) fg.recycle()
        return out
    }

    /** Potret dari sebuah foto: masker + blur. [base] bisa rusak (lihat [compose]). */
    fun portrait(base: Bitmap, strength: Float): Result? {
        val mask = computeMask(base) ?: return null
        return Result(compose(base, mask, strength), mask.fallback)
    }

    // ------------------------------------------------------------------ simpan
    /** Tulis JPEG (q95) ke [dest]; tag EXIF penting (waktu, kamera, eksposur) disalin, orientasi tidak (piksel sudah tegak). */
    fun writeJpeg(context: Context, bmp: Bitmap, dest: File, exifUri: Uri? = null, exifFile: File? = null) {
        dest.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
        try {
            val src: ExifInterface? = when {
                exifFile != null -> ExifInterface(exifFile.path)
                exifUri != null -> context.contentResolver.openInputStream(exifUri)?.use { ExifInterface(it) }
                else -> null
            }
            if (src != null) {
                val dst = ExifInterface(dest.path)
                for (t in Enhancer.EXIF_TAGS) {
                    if (t == ExifInterface.TAG_ORIENTATION) continue
                    src.getAttribute(t)?.let { dst.setAttribute(t, it) }
                }
                dst.saveAttributes()
            }
        } catch (e: Exception) { /* EXIF opsional */ }
    }
}
