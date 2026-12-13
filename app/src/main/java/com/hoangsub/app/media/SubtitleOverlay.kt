package com.hoangsub.app.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlaySettings
import com.hoangsub.core.model.Cue
import com.hoangsub.core.util.TextUtils
import kotlin.math.max

/**
 * Vẽ phụ đề theo từng khung hình lên video bằng Media3 (không cần FFmpeg).
 * Bitmap được tạo đúng kích thước khung hình nên chữ sắc nét, không bị méo.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class SubtitleOverlay(
    private val cues: List<Cue>,
    fontSizeAt1080: Int,
    colorHex: String,
    private val position: String,
    private val marginFraction: Float = 0.07f,
) : BitmapOverlay() {

    private val baseFontSize = fontSizeAt1080.coerceIn(16, 160)
    private val fillColor = parseColor(colorHex)
    private val emptyBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

    private var videoSize: Size? = null
    private var lastText: String? = null
    private var lastBitmap: Bitmap? = null

    override fun configure(videoSize: Size) {
        this.videoSize = videoSize
    }

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        val size = videoSize ?: return emptyBitmap
        val timeMs = presentationTimeUs / 1000
        val cue = cues.firstOrNull { timeMs >= it.startMs && timeMs < it.endMs }
            ?: return emptyBitmap
        val fontPx = max(12f, baseFontSize * size.height / 1080f)
        val horizontalPadding = (size.width * marginFraction).toInt()
        val maxChars = maxCharsFor(cue.text, size.width.toFloat() - horizontalPadding * 2f, fontPx)
        val wrapped = TextUtils.wrapForOverlay(cue.text, maxChars)
        if (wrapped.isBlank()) return emptyBitmap

        val key = "$wrapped|${size.width}|$fontPx"
        if (key == lastText && lastBitmap != null) return lastBitmap!!

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = fontPx
            color = fillColor
            isAntiAlias = true
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val strokePaint = TextPaint(textPaint).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = max(2f, fontPx * 0.10f)
            strokeJoin = Paint.Join.ROUND
        }
        strokePaint.setShadowLayer(max(2f, fontPx * 0.06f), 0f, max(1f, fontPx * 0.04f), 0xCC000000)

        val width = size.width
        val textWidth = (width - horizontalPadding * 2).coerceAtLeast(64)
        val strokeLayout = buildLayout(wrapped, strokePaint, textWidth)
        val fillLayout = buildLayout(wrapped, textPaint, textWidth)
        val verticalPadding = (fontPx * 0.35f).toInt()
        val height = max(strokeLayout.height, fillLayout.height) + verticalPadding * 2

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.TRANSPARENT)
        canvas.save()
        canvas.translate(horizontalPadding.toFloat(), verticalPadding.toFloat())
        strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()

        val previous = lastBitmap
        lastBitmap = bitmap
        lastText = key
        if (previous !== bitmap && previous != emptyBitmap && previous?.isRecycled == false) {
            previous.recycle()
        }
        return bitmap
    }

    private fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.08f)
            .setIncludePad(false)
            .build()

    private fun maxCharsFor(text: String, availableWidth: Float, fontPx: Float): Int {
        val perChar = if (TextUtils.isMostlyCjk(text)) fontPx else fontPx * 0.52f
        return (availableWidth / perChar).toInt().coerceIn(8, 80)
    }

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val anchorBackground = when (position) {
            "top" -> 1f - marginFraction
            "middle" -> 0f
            else -> -1f + marginFraction
        }
        val anchorOverlay = when (position) {
            "top" -> 1f
            "middle" -> 0f
            else -> -1f
        }
        return OverlaySettings.Builder()
            .setBackgroundFrameAnchor(0f, anchorBackground)
            .setOverlayFrameAnchor(0f, anchorOverlay)
            .setScale(1f, 1f)
            .build()
    }

    override fun release() {
        lastBitmap?.takeIf { it !== emptyBitmap && !it.isRecycled }?.recycle()
        lastBitmap = null
        if (!emptyBitmap.isRecycled) emptyBitmap.recycle()
    }

    private fun parseColor(value: String): Int = try {
        Color.parseColor(if (value.startsWith("#")) value else "#$value")
    } catch (e: IllegalArgumentException) {
        Color.WHITE
    }
}
