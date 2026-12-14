package com.example.overlay

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.example.model.CrosshairConfig
import com.example.model.CrosshairStyle
import kotlin.math.cos
import kotlin.math.sin

object CrosshairRenderer {

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun drawCrosshair(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        density: Float,
        config: CrosshairConfig,
        customBitmap: Bitmap?,
        pulseScale: Float = 1f
    ) {
        val alphaInt = (config.opacity.coerceIn(0.1f, 1f) * 255).toInt()
        val mainColor = withAlpha(config.colorArgb.toInt(), alphaInt)
        val outlineColor = Color.argb((alphaInt * 0.85f).toInt(), 6, 10, 16)
        val glowColor = withAlpha(config.colorArgb.toInt(), (alphaInt * 0.45f).toInt())

        val sizePx = config.sizeDp * density * pulseScale
        val half = sizePx / 2f
        val strokePx = (config.thicknessDp * density).coerceAtLeast(1.5f)
        val gapPx = config.gapDp * density

        if (config.styleIsCustom(customBitmap)) {
            val bmp = customBitmap!!
            val dest = RectF(
                centerX - half,
                centerY - half,
                centerX + half,
                centerY + half
            )
            bitmapPaint.alpha = alphaInt
            if (config.showGlow) {
                glowPaint.style = Paint.Style.STROKE
                glowPaint.strokeWidth = strokePx * 2.2f
                glowPaint.color = glowColor
                glowPaint.maskFilter = BlurMaskFilter(strokePx * 2.6f, BlurMaskFilter.Blur.NORMAL)
                canvas.drawCircle(centerX, centerY, half * 0.72f, glowPaint)
                glowPaint.maskFilter = null
            }
            canvas.drawBitmap(bmp, null, dest, bitmapPaint)
            return
        }

        val effectiveStyle = if (config.activeStyle == CrosshairStyle.CUSTOM_IMAGE) {
            CrosshairStyle.TACTICAL_CROSS
        } else {
            config.activeStyle
        }

        strokePaint.color = mainColor
        strokePaint.strokeWidth = strokePx
        outlinePaint.color = outlineColor
        outlinePaint.strokeWidth = strokePx + (2.2f * density)

        glowPaint.color = glowColor
        glowPaint.strokeWidth = strokePx * 2.4f
        glowPaint.maskFilter = if (config.showGlow) {
            BlurMaskFilter(strokePx * 2.4f, BlurMaskFilter.Blur.NORMAL)
        } else null

        fun drawPass(paint: Paint) {
            when (effectiveStyle) {
                CrosshairStyle.TACTICAL_CROSS -> {
                    val inner = gapPx.coerceAtMost(half * 0.55f)
                    canvas.drawLine(centerX - half, centerY, centerX - inner, centerY, paint)
                    canvas.drawLine(centerX + inner, centerY, centerX + half, centerY, paint)
                    canvas.drawLine(centerX, centerY - half, centerX, centerY - inner, paint)
                    canvas.drawLine(centerX, centerY + inner, centerX, centerY + half, paint)
                }

                CrosshairStyle.RED_DOT -> {
                    val radius = (strokePx * 1.45f).coerceAtMost(half * 0.45f)
                    if (paint === outlinePaint) {
                        fillPaint.color = outlineColor
                        canvas.drawCircle(centerX, centerY, radius + 1.4f * density, fillPaint)
                    } else if (paint === glowPaint) {
                        fillPaint.color = glowColor
                        fillPaint.maskFilter = BlurMaskFilter(radius * 1.8f, BlurMaskFilter.Blur.NORMAL)
                        canvas.drawCircle(centerX, centerY, radius * 1.5f, fillPaint)
                        fillPaint.maskFilter = null
                    } else {
                        fillPaint.color = mainColor
                        canvas.drawCircle(centerX, centerY, radius, fillPaint)
                    }
                }

                CrosshairStyle.CYBER_CIRCLE -> {
                    val r = half * 0.68f
                    canvas.drawCircle(centerX, centerY, r, paint)
                    val tickInner = r * 0.72f
                    val tickOuter = half
                    canvas.drawLine(centerX - tickOuter, centerY, centerX - tickInner, centerY, paint)
                    canvas.drawLine(centerX + tickInner, centerY, centerX + tickOuter, centerY, paint)
                    canvas.drawLine(centerX, centerY - tickOuter, centerX, centerY - tickInner, paint)
                    canvas.drawLine(centerX, centerY + tickInner, centerX, centerY + tickOuter, paint)
                }

                CrosshairStyle.DELTA_CHEVRON -> {
                    val w = half * 0.78f
                    val h = half * 0.72f
                    val chevron = Path().apply {
                        moveTo(centerX - w, centerY + h * 0.55f)
                        lineTo(centerX, centerY - h * 0.45f)
                        lineTo(centerX + w, centerY + h * 0.55f)
                    }
                    canvas.drawPath(chevron, paint)
                    // Side precision wings
                    canvas.drawLine(centerX - half, centerY, centerX - half * 0.55f, centerY, paint)
                    canvas.drawLine(centerX + half * 0.55f, centerY, centerX + half, centerY, paint)
                }

                CrosshairStyle.SNIPER_MILDOT -> {
                    val inner = gapPx.coerceAtMost(half * 0.4f)
                    canvas.drawLine(centerX - half, centerY, centerX - inner, centerY, paint)
                    canvas.drawLine(centerX + inner, centerY, centerX + half, centerY, paint)
                    canvas.drawLine(centerX, centerY - half, centerX, centerY - inner, paint)
                    canvas.drawLine(centerX, centerY + inner, centerX, centerY + half, paint)
                    // Mil-dot ticks
                    val tick = half * 0.18f
                    val pos1 = half * 0.55f
                    val pos2 = half * 0.82f
                    for (p in floatArrayOf(pos1, pos2)) {
                        canvas.drawLine(centerX - p, centerY - tick, centerX - p, centerY + tick, paint)
                        canvas.drawLine(centerX + p, centerY - tick, centerX + p, centerY + tick, paint)
                        canvas.drawLine(centerX - tick, centerY + p, centerX + tick, centerY + p, paint)
                    }
                }

                CrosshairStyle.NEON_DIAMOND -> {
                    val r = half * 0.72f
                    val path = Path().apply {
                        moveTo(centerX, centerY - r)
                        lineTo(centerX + r, centerY)
                        lineTo(centerX, centerY + r)
                        lineTo(centerX - r, centerY)
                        close()
                    }
                    canvas.drawPath(path, paint)
                }

                CrosshairStyle.TRI_BEAM -> {
                    val inner = gapPx.coerceAtMost(half * 0.45f)
                    val angles = doubleArrayOf(-90.0, 30.0, 150.0)
                    for (deg in angles) {
                        val rad = Math.toRadians(deg)
                        val x1 = centerX + (cos(rad) * inner).toFloat()
                        val y1 = centerY + (sin(rad) * inner).toFloat()
                        val x2 = centerX + (cos(rad) * half).toFloat()
                        val y2 = centerY + (sin(rad) * half).toFloat()
                        canvas.drawLine(x1, y1, x2, y2, paint)
                    }
                }

                CrosshairStyle.HOLO_RING -> {
                    val outerR = half * 0.82f
                    val innerR = half * 0.42f
                    canvas.drawArc(
                        centerX - outerR, centerY - outerR, centerX + outerR, centerY + outerR,
                        -35f, 70f, false, paint
                    )
                    canvas.drawArc(
                        centerX - outerR, centerY - outerR, centerX + outerR, centerY + outerR,
                        145f, 70f, false, paint
                    )
                    canvas.drawCircle(centerX, centerY, innerR, paint)
                }

                CrosshairStyle.CUSTOM_IMAGE -> Unit
            }
        }

        if (config.showGlow) {
            drawPass(glowPaint)
            glowPaint.maskFilter = null
        }
        if (config.showOutline) {
            drawPass(outlinePaint)
        }
        drawPass(strokePaint)

        // Center dot for non-RED_DOT styles if enabled
        if (config.showCenterDot && effectiveStyle != CrosshairStyle.RED_DOT) {
            val dotR = (strokePx * 0.75f).coerceAtLeast(2f * density)
            if (config.showOutline) {
                fillPaint.color = outlineColor
                canvas.drawCircle(centerX, centerY, dotR + 1.1f * density, fillPaint)
            }
            fillPaint.color = mainColor
            canvas.drawCircle(centerX, centerY, dotR, fillPaint)
        }
    }

    private fun CrosshairConfig.styleIsCustom(customBitmap: Bitmap?): Boolean =
        activeStyle == CrosshairStyle.CUSTOM_IMAGE && customBitmap != null

    private fun withAlpha(color: Int, alpha: Int): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
}
