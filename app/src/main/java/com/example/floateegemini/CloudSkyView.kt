package com.example.floateegemini

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

class CloudSkyView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private data class CloudItem(
        var x: Float,
        var y: Float,
        val scale: Float,
        val speed: Float,
        val alpha: Int
    )

    private data class SparkleItem(
        var x: Float,
        var y: Float,
        val radius: Float,
        var phase: Float
    )

    private val clouds = mutableListOf<CloudItem>()
    private val sparkles = mutableListOf<SparkleItem>()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E0F2FE")
        style = Paint.Style.FILL
    }
    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    var skyTheme: Int = 0 // 0 = Biru Langit Cerah, 1 = Senja Hangat, 2 = Malam Bintang
        set(value) {
            field = value
            when (value) {
                1 -> {
                    paint.color = Color.parseColor("#FFF7ED")
                    highlightPaint.color = Color.parseColor("#FED7AA")
                }
                2 -> {
                    paint.color = Color.parseColor("#CBD5E1")
                    highlightPaint.color = Color.parseColor("#64748B")
                }
                else -> {
                    paint.color = Color.WHITE
                    highlightPaint.color = Color.parseColor("#E0F2FE")
                }
            }
            invalidate()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0) {
            generateRandomClouds(w, h)
        }
    }

    fun generateRandomClouds(w: Int = width, h: Int = height) {
        if (w <= 0 || h <= 0) return
        clouds.clear()
        sparkles.clear()
        val count = if (h > 900) 10 else 5
        for (i in 0 until count) {
            clouds.add(
                CloudItem(
                    x = Random.nextFloat() * w,
                    y = Random.nextFloat() * h,
                    scale = 0.50f + Random.nextFloat() * 0.90f,
                    speed = 0.20f + Random.nextFloat() * 0.55f,
                    alpha = Random.nextInt(135, 240)
                )
            )
        }
        val starCount = if (h > 900) 16 else 8
        for (i in 0 until starCount) {
            sparkles.add(
                SparkleItem(
                    x = Random.nextFloat() * w,
                    y = Random.nextFloat() * h,
                    radius = 2f + Random.nextFloat() * 3.5f,
                    phase = Random.nextFloat() * 6.28f
                )
            )
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (sp in sparkles) {
            sp.phase += 0.08f
            val pulseAlpha = ((Math.sin(sp.phase.toDouble()) + 1.0) * 0.5 * 190).toInt()
            sparklePaint.alpha = pulseAlpha.coerceIn(20, 210)
            canvas.drawCircle(sp.x, sp.y, sp.radius, sparklePaint)
        }
        for (cloud in clouds) {
            drawFluffyCloud(canvas, cloud.x, cloud.y, cloud.scale, cloud.alpha)
            cloud.x += cloud.speed
            if (cloud.x > width + 180f * cloud.scale) {
                cloud.x = -180f * cloud.scale
                cloud.y = Random.nextFloat() * height
            }
        }
        postInvalidateDelayed(35L)
    }

    private fun drawFluffyCloud(canvas: Canvas, cx: Float, cy: Float, s: Float, alphaVal: Int) {
        highlightPaint.alpha = (alphaVal * 0.65f).toInt()
        canvas.drawCircle(cx, cy + 8f * s, 32f * s, highlightPaint)
        canvas.drawCircle(cx - 28f * s, cy + 12f * s, 24f * s, highlightPaint)
        canvas.drawCircle(cx + 30f * s, cy + 12f * s, 26f * s, highlightPaint)

        paint.alpha = alphaVal
        canvas.drawCircle(cx, cy, 34f * s, paint)
        canvas.drawCircle(cx - 30f * s, cy + 6f * s, 24f * s, paint)
        canvas.drawCircle(cx + 32f * s, cy + 6f * s, 26f * s, paint)
        canvas.drawCircle(cx - 14f * s, cy - 12f * s, 22f * s, paint)
        canvas.drawCircle(cx + 16f * s, cy - 10f * s, 24f * s, paint)
        canvas.drawRoundRect(
            cx - 52f * s,
            cy + 4f * s,
            cx + 56f * s,
            cy + 30f * s,
            18f * s,
            18f * s,
            paint
        )
    }
}
