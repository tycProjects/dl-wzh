package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.PipShape
import com.example.model.StickerKind
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object OverlayBitmapRenderer {

    private val stickerThumbCache = LruCache<StickerKind, Bitmap>(32)

    fun renderOverlayBitmap(context: Context, item: OverlayItem): Bitmap {
        val raw = when (item.type) {
            OverlayType.TEXT -> renderTextBitmap(context, item)
            OverlayType.IMAGE -> renderImageBitmap(
                imagePath = item.cutoutProcessedPath ?: item.imagePath,
                pipShape = item.pipShape
            )
            OverlayType.STICKER -> renderStickerBitmap(context, item.stickerKind ?: StickerKind.LIVE_BADGE)
        }
        return applyFlipIfNeeded(raw, item.isFlippedH, item.isFlippedV)
    }

    fun renderStickerThumbnail(context: Context, kind: StickerKind): Bitmap {
        stickerThumbCache.get(kind)?.takeIf { !it.isRecycled }?.let { return it }
        val full = renderStickerBitmap(context, kind)
        val maxSide = max(full.width, full.height).coerceAtLeast(1)
        val thumb = if (maxSide > 128) {
            val scale = 128f / maxSide
            val w = (full.width * scale).toInt().coerceAtLeast(1)
            val h = (full.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(full, w, h, true).also {
                if (it != full) full.recycle()
            }
        } else {
            full
        }
        stickerThumbCache.put(kind, thumb)
        return thumb
    }

    fun renderWatermarkBitmap(context: Context): Bitmap {
        val typeface = ResourcesCompat.getFont(context, R.font.space_grotesk) ?: Typeface.DEFAULT_BOLD
        val w = 310
        val h = 76
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(4f, 4f, w - 4f, h - 4f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 10, 14, 12)
        }
        canvas.drawRoundRect(rect, 38f, 38f, bgPaint)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E676")
        }
        canvas.drawCircle(34f, h / 2f, 10f, dotPaint)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val fm = textPaint.fontMetrics
        val textY = h / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText("Deshi Edit", 58f, textY, textPaint)
        return bmp
    }

    private fun applyFlipIfNeeded(src: Bitmap, flipH: Boolean, flipV: Boolean): Bitmap {
        if (!flipH && !flipV) return src
        val matrix = Matrix().apply {
            postScale(
                if (flipH) -1f else 1f,
                if (flipV) -1f else 1f,
                src.width / 2f,
                src.height / 2f
            )
        }
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        src.recycle()
        return out
    }

    private fun renderTextBitmap(context: Context, item: OverlayItem): Bitmap {
        val text = item.text.ifBlank { "টেক্সট" }
        val baseTypeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT
        val textStyle = when {
            item.isBold && item.isItalic -> Typeface.BOLD_ITALIC
            item.isBold -> Typeface.BOLD
            item.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val textSizePx = (item.fontSizeSp * 2.4f).coerceIn(34f, 190f)
        val tf = Typeface.create(baseTypeface, textStyle)

        val measurePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.textColorArgb.toInt()
            textSize = textSizePx
            typeface = tf
            isUnderlineText = item.isUnderline
        }

        val alignment = when (item.textAlign) {
            0 -> Layout.Alignment.ALIGN_NORMAL
            2 -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }

        val maxWidth = 860
        val measureLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, measurePaint, maxWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .build()

        var actualTextWidth = 0f
        for (line in 0 until measureLayout.lineCount) {
            actualTextWidth = max(actualTextWidth, measureLayout.getLineWidth(line))
        }

        // Generous padding so outer glow, stroke, and drop shadow never clip
        val glowExtra = if (item.hasGlow) item.glowRadius.coerceIn(8f, 40f) else 0f
        val padH = 42f + glowExtra
        val padV = 30f + glowExtra
        val bmpW = (actualTextWidth + padH * 2f).toInt().coerceIn(110, 1020)
        val bmpH = (measureLayout.height + padV * 2f).toInt().coerceIn(84, 820)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = item.backgroundColorArgb.toInt()
        if (Color.alpha(bgColor) > 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgColor
                style = Paint.Style.FILL
            }
            val inset = glowExtra * 0.45f
            val rect = RectF(inset, inset, bmpW - inset, bmpH - inset)
            canvas.drawRoundRect(rect, 28f, 28f, bgPaint)
        }

        val dx = when (item.textAlign) {
            0 -> padH
            2 -> bmpW - padH - maxWidth
            else -> (bmpW - maxWidth) / 2f
        }

        canvas.save()
        canvas.translate(dx, padV)

        // 1. Outer Neon Glow Pass
        if (item.hasGlow) {
            val radius = item.glowRadius.coerceIn(6f, 38f)
            val glowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.glowColorArgb.toInt()
                textSize = textSizePx
                typeface = tf
                isUnderlineText = item.isUnderline
                maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
            }
            val glowLayout = StaticLayout.Builder
                .obtain(text, 0, text.length, glowPaint, maxWidth)
                .setAlignment(alignment)
                .setIncludePad(false)
                .build()
            glowLayout.draw(canvas)
            glowLayout.draw(canvas) // Double pass for vivid outer halo
        }

        // 2. Outline Stroke Pass
        if (item.hasStroke) {
            val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.strokeColorArgb.toInt()
                textSize = textSizePx
                typeface = tf
                isUnderlineText = item.isUnderline
                style = Paint.Style.STROKE
                strokeWidth = (textSizePx * 0.11f).coerceIn(4f, 16f)
                strokeJoin = Paint.Join.ROUND
            }
            StaticLayout.Builder
                .obtain(text, 0, text.length, strokePaint, maxWidth)
                .setAlignment(alignment)
                .setIncludePad(false)
                .build()
                .draw(canvas)
        }

        // 3. Foreground Text + Optional Drop Shadow
        val fgPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.textColorArgb.toInt()
            textSize = textSizePx
            typeface = tf
            isUnderlineText = item.isUnderline
            if (item.hasShadow) {
                setShadowLayer(12f, 4f, 6f, Color.argb(225, 0, 0, 0))
            }
        }
        StaticLayout.Builder
            .obtain(text, 0, text.length, fgPaint, maxWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .build()
            .draw(canvas)

        canvas.restore()
        return bitmap
    }

    private fun renderImageBitmap(imagePath: String?, pipShape: PipShape): Bitmap {
        var sourceBmp: Bitmap? = null
        if (!imagePath.isNullOrBlank()) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(imagePath, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            val sample = if (maxDim > 640) max(1, maxDim / 640) else 1
            val decoded = BitmapFactory.decodeFile(
                imagePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            )
            if (decoded != null) {
                val scale = min(1f, 520f / max(decoded.width, decoded.height).toFloat())
                sourceBmp = if (scale < 1f) {
                    val w = (decoded.width * scale).toInt().coerceAtLeast(1)
                    val h = (decoded.height * scale).toInt().coerceAtLeast(1)
                    val out = Bitmap.createScaledBitmap(decoded, w, h, true)
                    if (out != decoded) decoded.recycle()
                    out
                } else {
                    decoded
                }
            }
        }
        val base = sourceBmp ?: return Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        if (pipShape == PipShape.NONE) return base

        val w = base.width.toFloat()
        val h = base.height.toFloat()
        val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val path = Path()

        when (pipShape) {
            PipShape.NONE -> Unit
            PipShape.ROUNDED -> {
                val radius = min(w, h) * 0.16f
                path.addRoundRect(RectF(0f, 0f, w, h), radius, radius, Path.Direction.CW)
            }
            PipShape.CIRCLE -> {
                val r = min(w, h) / 2f
                path.addCircle(w / 2f, h / 2f, r, Path.Direction.CW)
            }
            PipShape.HEART -> {
                val size = min(w, h)
                val ox = (w - size) / 2f
                val oy = (h - size) / 2f
                path.moveTo(ox + size * 0.5f, oy + size * 0.88f)
                path.cubicTo(ox + size * 0.1f, oy + size * 0.6f, ox + size * 0.02f, oy + size * 0.25f, ox + size * 0.28f, oy + size * 0.14f)
                path.cubicTo(ox + size * 0.42f, oy + size * 0.08f, ox + size * 0.5f, oy + size * 0.24f, ox + size * 0.5f, oy + size * 0.28f)
                path.cubicTo(ox + size * 0.5f, oy + size * 0.24f, ox + size * 0.58f, oy + size * 0.08f, ox + size * 0.72f, oy + size * 0.14f)
                path.cubicTo(ox + size * 0.98f, oy + size * 0.25f, ox + size * 0.9f, oy + size * 0.6f, ox + size * 0.5f, oy + size * 0.88f)
                path.close()
            }
            PipShape.STAR -> {
                val cx = w / 2f
                val cy = h / 2f
                val outerR = min(w, h) * 0.48f
                val innerR = outerR * 0.42f
                for (i in 0 until 10) {
                    val angle = Math.toRadians((i * 36 - 90).toDouble())
                    val r = if (i % 2 == 0) outerR else innerR
                    val x = (cx + r * cos(angle)).toFloat()
                    val y = (cy + r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }

        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(base, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG))
        canvas.restore()

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawPath(path, borderPaint)
        base.recycle()
        return out
    }

    fun renderStickerBitmap(context: Context, kind: StickerKind): Bitmap {
        val typeface = ResourcesCompat.getFont(context, R.font.hind_siliguri) ?: Typeface.DEFAULT_BOLD
        return StickerBitmapDrawers.draw(kind, typeface)
    }
}
