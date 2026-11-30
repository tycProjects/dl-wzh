package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.OverlayItem
import com.example.model.OverlayType
import com.example.model.PipShape
import com.example.model.StickerKind
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object OverlayBitmapRenderer {

    fun renderOverlayBitmap(context: Context, item: OverlayItem): Bitmap {
        return when (item.type) {
            OverlayType.TEXT -> renderTextBitmap(context, item)
            OverlayType.IMAGE -> renderImageBitmap(item.imagePath, item.pipShape)
            OverlayType.STICKER -> renderStickerBitmap(context, item.stickerKind ?: StickerKind.LIVE_BADGE)
        }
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

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = item.textColorArgb.toInt()
            textSize = textSizePx
            typeface = Typeface.create(baseTypeface, textStyle)
            isUnderlineText = item.isUnderline
            if (item.hasShadow) {
                setShadowLayer(10f, 3f, 5f, Color.argb(200, 0, 0, 0))
            }
        }

        val alignment = when (item.textAlign) {
            0 -> Layout.Alignment.ALIGN_NORMAL
            2 -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_CENTER
        }

        val maxWidth = 880
        val staticLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, maxWidth)
            .setAlignment(alignment)
            .setIncludePad(false)
            .build()

        var actualTextWidth = 0f
        for (line in 0 until staticLayout.lineCount) {
            actualTextWidth = max(actualTextWidth, staticLayout.getLineWidth(line))
        }

        val padH = 38f
        val padV = 24f
        val bmpW = (actualTextWidth + padH * 2f).toInt().coerceIn(96, 980)
        val bmpH = (staticLayout.height + padV * 2f).toInt().coerceIn(68, 760)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = item.backgroundColorArgb.toInt()
        if (Color.alpha(bgColor) > 0) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = bgColor
                style = Paint.Style.FILL
            }
            val rect = RectF(0f, 0f, bmpW.toFloat(), bmpH.toFloat())
            canvas.drawRoundRect(rect, 28f, 28f, bgPaint)
        }

        canvas.save()
        val dx = when (item.textAlign) {
            0 -> padH
            2 -> bmpW - padH - maxWidth
            else -> (bmpW - maxWidth) / 2f
        }
        canvas.translate(dx, padV)
        staticLayout.draw(canvas)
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
                path.cubicTo(
                    ox + size * 0.1f, oy + size * 0.6f,
                    ox + size * 0.02f, oy + size * 0.25f,
                    ox + size * 0.28f, oy + size * 0.14f
                )
                path.cubicTo(
                    ox + size * 0.42f, oy + size * 0.08f,
                    ox + size * 0.5f, oy + size * 0.24f,
                    ox + size * 0.5f, oy + size * 0.28f
                )
                path.cubicTo(
                    ox + size * 0.5f, oy + size * 0.24f,
                    ox + size * 0.58f, oy + size * 0.08f,
                    ox + size * 0.72f, oy + size * 0.14f
                )
                path.cubicTo(
                    ox + size * 0.98f, oy + size * 0.25f,
                    ox + size * 0.9f, oy + size * 0.6f,
                    ox + size * 0.5f, oy + size * 0.88f
                )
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
        return when (kind) {
            // EMOJI
            StickerKind.CROWN_KING -> drawCrownSticker()
            StickerKind.STAR_SPARKLE -> drawStarSticker()
            StickerKind.HUNDRED_SCORE -> drawHundredSticker(typeface)
            StickerKind.EMOJI_HEART_EYES -> drawEmojiFaceSticker(EmojiMood.HEART_EYES)
            StickerKind.EMOJI_COOL -> drawEmojiFaceSticker(EmojiMood.COOL)
            StickerKind.EMOJI_CRY -> drawEmojiFaceSticker(EmojiMood.CRY)
            StickerKind.EMOJI_WOW -> drawEmojiFaceSticker(EmojiMood.WOW)
            StickerKind.EMOJI_SHOCK -> drawEmojiFaceSticker(EmojiMood.SHOCK)

            // LOVE
            StickerKind.HEART_RED -> drawHeartSticker(
                Color.parseColor("#FF2E54"),
                Color.parseColor("#FF6B9D"),
                glow = false
            )
            StickerKind.HEART_NEON_PURPLE -> drawNeonHeartOutlineSticker(
                Color.parseColor("#B54CFF"),
                Color.parseColor("#38BDF8")
            )
            StickerKind.HEART_GLOW_PINK -> drawHeartSticker(
                Color.parseColor("#FF4D8D"),
                Color.parseColor("#A855F7"),
                glow = true
            )
            StickerKind.HEART_LOVE -> drawPillBadge(
                width = 320,
                height = 104,
                startColor = Color.parseColor("#FF4D8D"),
                endColor = Color.parseColor("#9D7BFF"),
                label = "❤ লাভ ইউ",
                dotColor = null,
                typeface = typeface
            )
            StickerKind.FIRE_HOT -> drawFireSticker()

            // ARROW & GESTURE
            StickerKind.ARROW_NEON_GREEN -> drawArrowSticker(
                Color.parseColor("#00E676"),
                Color.parseColor("#69F0AE"),
                angleDeg = -35f
            )
            StickerKind.ARROW_RIGHT -> drawArrowSticker(
                Color.parseColor("#2EE6D6"),
                Color.parseColor("#38BDF8"),
                angleDeg = 0f
            )
            StickerKind.ARROW_UP -> drawArrowSticker(
                Color.parseColor("#FFC857"),
                Color.parseColor("#FF6B35"),
                angleDeg = -90f
            )
            StickerKind.HAND_TAP -> drawCircleEmojiBadge("👆", Color.parseColor("#1E293B"), Color.parseColor("#00E676"))
            StickerKind.THUMBS_UP -> drawCircleEmojiBadge("👍", Color.parseColor("#1D4ED8"), Color.parseColor("#38BDF8"))

            // SOCIAL & FRAMES
            StickerKind.LIVE_BADGE -> drawPillBadge(
                width = 300,
                height = 104,
                startColor = Color.parseColor("#FF2E54"),
                endColor = Color.parseColor("#FF6B35"),
                label = "LIVE",
                dotColor = Color.WHITE,
                typeface = typeface
            )
            StickerKind.SUBSCRIBE_PILL -> drawPillBadge(
                width = 390,
                height = 112,
                startColor = Color.parseColor("#FF3B30"),
                endColor = Color.parseColor("#D70040"),
                label = "▶  সাবস্ক্রাইব",
                dotColor = null,
                typeface = typeface
            )
            StickerKind.FOLLOW_GREEN -> drawPillBadge(
                width = 330,
                height = 104,
                startColor = Color.parseColor("#00C853"),
                endColor = Color.parseColor("#00E676"),
                label = "+  ফলো করুন",
                dotColor = null,
                typeface = typeface,
                textColor = Color.parseColor("#04140B")
            )
            StickerKind.SHARE_PILL -> drawPillBadge(
                width = 310,
                height = 104,
                startColor = Color.parseColor("#7C3AED"),
                endColor = Color.parseColor("#EC4899"),
                label = "↗  শেয়ার",
                dotColor = null,
                typeface = typeface
            )
            StickerKind.LOCATION_PIN -> drawPillBadge(
                width = 350,
                height = 104,
                startColor = Color.parseColor("#131722"),
                endColor = Color.parseColor("#1F2638"),
                label = "📍 ঢাকা, বাংলাদেশ",
                dotColor = Color.parseColor("#2EE6D6"),
                typeface = typeface,
                borderColor = Color.parseColor("#2EE6D6")
            )
            StickerKind.FLASH_DEAL -> drawPillBadge(
                width = 330,
                height = 104,
                startColor = Color.parseColor("#2EE6D6"),
                endColor = Color.parseColor("#2E90FA"),
                label = "⚡ হাইলাইট",
                dotColor = null,
                typeface = typeface,
                textColor = Color.parseColor("#0B0D12")
            )
            StickerKind.NEON_RING -> drawNeonRingSticker()
            StickerKind.CINEMA_FRAME -> drawCinemaCornerFrame()
        }
    }

    private enum class EmojiMood { HEART_EYES, COOL, CRY, WOW, SHOCK }

    private fun drawEmojiFaceSticker(mood: EmojiMood): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val r = 88f

        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                if (mood == EmojiMood.SHOCK) Color.parseColor("#FDE047") else Color.parseColor("#FACC15"),
                if (mood == EmojiMood.SHOCK) Color.parseColor("#38BDF8") else Color.parseColor("#F59E0B"),
                Shader.TileMode.CLAMP
            )
            setShadowLayer(12f, 0f, 5f, Color.argb(140, 0, 0, 0))
        }
        canvas.drawCircle(cx, cy, r, facePaint)

        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E1B18")
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E1B18")
            style = Paint.Style.STROKE
            strokeWidth = 9f
            strokeCap = Paint.Cap.ROUND
        }

        when (mood) {
            EmojiMood.HEART_EYES -> {
                val heartPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
                drawMiniHeart(canvas, cx - 32f, cy - 16f, 22f, heartPaint)
                drawMiniHeart(canvas, cx + 32f, cy - 16f, 22f, heartPaint)
                canvas.drawArc(RectF(cx - 34f, cy + 2f, cx + 34f, cy + 48f), 15f, 150f, false, strokePaint)
            }
            EmojiMood.COOL -> {
                val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
                canvas.drawRoundRect(RectF(cx - 64f, cy - 34f, cx - 8f, cy + 4f), 12f, 12f, glassPaint)
                canvas.drawRoundRect(RectF(cx + 8f, cy - 34f, cx + 64f, cy + 4f), 12f, 12f, glassPaint)
                canvas.drawLine(cx - 10f, cy - 20f, cx + 10f, cy - 20f, strokePaint)
                canvas.drawArc(RectF(cx - 32f, cy + 8f, cx + 32f, cy + 46f), 15f, 145f, false, strokePaint)
            }
            EmojiMood.CRY -> {
                canvas.drawArc(RectF(cx - 46f, cy - 24f, cx - 18f, cy - 6f), 190f, 160f, false, strokePaint)
                canvas.drawArc(RectF(cx + 18f, cy - 24f, cx + 46f, cy - 6f), 190f, 160f, false, strokePaint)
                val tearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
                canvas.drawRoundRect(RectF(cx - 46f, cy - 4f, cx - 22f, cy + 48f), 12f, 12f, tearPaint)
                canvas.drawRoundRect(RectF(cx + 22f, cy - 4f, cx + 46f, cy + 48f), 12f, 12f, tearPaint)
                canvas.drawOval(RectF(cx - 18f, cy + 16f, cx + 18f, cy + 48f), darkPaint)
            }
            EmojiMood.WOW -> {
                canvas.drawCircle(cx - 30f, cy - 18f, 11f, darkPaint)
                canvas.drawCircle(cx + 30f, cy - 18f, 11f, darkPaint)
                canvas.drawOval(RectF(cx - 20f, cy + 10f, cx + 20f, cy + 54f), darkPaint)
            }
            EmojiMood.SHOCK -> {
                val eyeWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(cx - 30f, cy - 16f, 16f, eyeWhite)
                canvas.drawCircle(cx + 30f, cy - 16f, 16f, eyeWhite)
                canvas.drawCircle(cx - 30f, cy - 16f, 7f, darkPaint)
                canvas.drawCircle(cx + 30f, cy - 16f, 7f, darkPaint)
                canvas.drawOval(RectF(cx - 22f, cy + 14f, cx + 22f, cy + 56f), darkPaint)
            }
        }
        return bmp
    }

    private fun drawMiniHeart(canvas: Canvas, cx: Float, cy: Float, r: Float, paint: Paint) {
        val p = Path()
        p.moveTo(cx, cy + r * 0.75f)
        p.cubicTo(cx - r * 1.1f, cy + r * 0.1f, cx - r * 1.0f, cy - r * 0.9f, cx, cy - r * 0.25f)
        p.cubicTo(cx + r * 1.0f, cy - r * 0.9f, cx + r * 1.1f, cy + r * 0.1f, cx, cy + r * 0.75f)
        p.close()
        canvas.drawPath(p, paint)
    }

    private fun drawCrownSticker(): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val path = Path().apply {
            moveTo(28f, 164f)
            lineTo(24f, 66f)
            lineTo(74f, 110f)
            lineTo(110f, 44f)
            lineTo(146f, 110f)
            lineTo(196f, 66f)
            lineTo(192f, 164f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(24f, 44f, 196f, 170f, Color.parseColor("#FFE066"), Color.parseColor("#F59E0B"), Shader.TileMode.CLAMP)
            setShadowLayer(12f, 0f, 5f, Color.argb(160, 0, 0, 0))
        }
        canvas.drawPath(path, paint)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D97706") }
        canvas.drawRoundRect(RectF(28f, 158f, 192f, 180f), 10f, 10f, basePaint)
        val gemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00E676") }
        canvas.drawCircle(110f, 134f, 11f, gemPaint)
        return bmp
    }

    private fun drawHeartSticker(startColor: Int, endColor: Int, glow: Boolean): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(20f, 20f, 200f, 200f, startColor, endColor, Shader.TileMode.CLAMP)
            setShadowLayer(if (glow) 22f else 10f, 0f, 4f, if (glow) startColor else Color.argb(150, 0, 0, 0))
        }
        drawMiniHeart(canvas, 110f, 114f, 82f, paint)
        return bmp
    }

    private fun drawNeonHeartOutlineSticker(c1: Int, c2: Int): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 14f
            strokeJoin = Paint.Join.ROUND
            shader = LinearGradient(20f, 20f, 200f, 200f, c1, c2, Shader.TileMode.CLAMP)
            setShadowLayer(18f, 0f, 0f, c1)
        }
        drawMiniHeart(canvas, 110f, 114f, 76f, paint)
        return bmp
    }

    private fun drawFireSticker(): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val outer = Path().apply {
            moveTo(110f, 24f)
            cubicTo(156f, 68f, 184f, 118f, 166f, 164f)
            cubicTo(150f, 198f, 70f, 198f, 54f, 164f)
            cubicTo(38f, 120f, 70f, 76f, 110f, 24f)
            close()
        }
        val paintOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(110f, 24f, 110f, 198f, Color.parseColor("#FFDD00"), Color.parseColor("#FF2E00"), Shader.TileMode.CLAMP)
            setShadowLayer(14f, 0f, 4f, Color.argb(160, 255, 80, 0))
        }
        canvas.drawPath(outer, paintOuter)
        val inner = Path().apply {
            moveTo(110f, 88f)
            cubicTo(136f, 118f, 146f, 148f, 134f, 174f)
            cubicTo(124f, 192f, 96f, 192f, 86f, 174f)
            cubicTo(76f, 148f, 86f, 118f, 110f, 88f)
            close()
        }
        val paintInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFF59D")
        }
        canvas.drawPath(inner, paintInner)
        return bmp
    }

    private fun drawArrowSticker(startColor: Int, endColor: Int, angleDeg: Float): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        canvas.rotate(angleDeg, size / 2f, size / 2f)
        val path = Path().apply {
            moveTo(30f, 92f)
            lineTo(126f, 92f)
            lineTo(126f, 56f)
            lineTo(194f, 110f)
            lineTo(126f, 164f)
            lineTo(126f, 128f)
            lineTo(30f, 128f)
            close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(30f, 56f, 194f, 164f, startColor, endColor, Shader.TileMode.CLAMP)
            setShadowLayer(14f, 0f, 4f, Color.argb(160, 0, 0, 0))
        }
        canvas.drawPath(path, paint)
        canvas.restore()
        return bmp
    }

    private fun drawHundredSticker(typeface: Typeface): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF2E54")
            textSize = 96f
            this.typeface = Typeface.create(typeface, Typeface.BOLD_ITALIC)
            textAlign = Paint.Align.CENTER
            setShadowLayer(10f, 0f, 4f, Color.argb(180, 0, 0, 0))
        }
        canvas.drawText("100", size / 2f, 118f, paint)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FF2E54")
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(38f, 144f, 182f, 134f, linePaint)
        canvas.drawLine(48f, 168f, 174f, 158f, linePaint)
        return bmp
    }

    private fun drawCircleEmojiBadge(emoji: String, bgColor: Int, borderColor: Int): Bitmap {
        val size = 200
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val r = 82f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            setShadowLayer(10f, 0f, 4f, Color.argb(160, 0, 0, 0))
        }
        canvas.drawCircle(size / 2f, size / 2f, r, bgPaint)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 7f
        }
        canvas.drawCircle(size / 2f, size / 2f, r, stroke)
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 84f
            textAlign = Paint.Align.CENTER
        }
        val fm = txt.fontMetrics
        canvas.drawText(emoji, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, txt)
        return bmp
    }

    private fun drawNeonRingSticker(): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            shader = LinearGradient(20f, 20f, 200f, 200f, Color.parseColor("#FF2E54"), Color.parseColor("#00E676"), Shader.TileMode.CLAMP)
            setShadowLayer(16f, 0f, 0f, Color.parseColor("#00E676"))
        }
        canvas.drawCircle(size / 2f, size / 2f, 76f, paint)
        return bmp
    }

    private fun drawPillBadge(
        width: Int,
        height: Int,
        startColor: Int,
        endColor: Int,
        label: String,
        dotColor: Int?,
        typeface: Typeface,
        borderColor: Int? = null,
        textColor: Int = Color.WHITE
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(6f, 6f, width - 6f, height - 6f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
            setShadowLayer(10f, 0f, 4f, Color.argb(140, 0, 0, 0))
        }
        canvas.drawRoundRect(rect, height / 2f, height / 2f, bgPaint)

        if (borderColor != null) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                style = Paint.Style.STROKE
                strokeWidth = 4f
            }
            canvas.drawRoundRect(rect, height / 2f, height / 2f, strokePaint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textColor
            textSize = 40f
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val textX = if (dotColor != null) width / 2f + 16f else width / 2f
        if (dotColor != null) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
            canvas.drawCircle(44f, height / 2f, 11f, dotPaint)
        }
        val fm = textPaint.fontMetrics
        val textY = height / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, textX, textY, textPaint)
        return bmp
    }

    private fun drawStarSticker(): Bitmap {
        val size = 220
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val path = Path()
        val outerR = 92f
        val innerR = 40f
        for (i in 0 until 10) {
            val angle = Math.toRadians((i * 36 - 90).toDouble())
            val r = if (i % 2 == 0) outerR else innerR
            val x = (cx + r * cos(angle)).toFloat()
            val y = (cy + r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), Color.parseColor("#FFE066"), Color.parseColor("#FF6B35"), Shader.TileMode.CLAMP)
            setShadowLayer(12f, 0f, 4f, Color.argb(160, 0, 0, 0))
        }
        canvas.drawPath(path, paint)
        return bmp
    }

    private fun drawCinemaCornerFrame(): Bitmap {
        val w = 800
        val h = 800
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
        }
        val m = 24f
        val len = 110f
        canvas.drawLine(m, m, m + len, m, stroke)
        canvas.drawLine(m, m, m, m + len, stroke)
        canvas.drawLine(w - m - len, m, w - m, m, stroke)
        canvas.drawLine(w - m, m, w - m, m + len, stroke)
        canvas.drawLine(m, h - m, m + len, h - m, stroke)
        canvas.drawLine(m, h - m - len, m, h - m, stroke)
        canvas.drawLine(w - m - len, h - m, w - m, h - m, stroke)
        canvas.drawLine(w - m, h - m - len, w - m, h - m, stroke)
        return bmp
    }
}
