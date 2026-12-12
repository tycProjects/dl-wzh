package com.smartapk.editor.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

class SnowfallView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private data class Flake(
        var x: Float,
        var y: Float,
        val r: Float,
        val speedY: Float,
        val alpha: Int,
        val phase: Float
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val flakes = mutableListOf<Flake>()
    private var tick = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        flakes.clear()
        if (w > 0 && h > 0) {
            repeat(85) {
                val layer = it % 3
                flakes.add(
                    Flake(
                        x = Random.nextFloat() * w,
                        y = Random.nextFloat() * h,
                        r = when (layer) { 0 -> 2.5f + Random.nextFloat() * 2f; 1 -> 4.5f + Random.nextFloat() * 3f; else -> 7f + Random.nextFloat() * 3.5f },
                        speedY = when (layer) { 0 -> 1.5f; 1 -> 2.8f; else -> 4.2f } + Random.nextFloat(),
                        alpha = when (layer) { 0 -> 120; 1 -> 175; else -> 230 },
                        phase = Random.nextFloat() * 6.28f
                    )
                )
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (visibility != VISIBLE) return
        tick += 0.04f
        for (f in flakes) {
            paint.color = Color.argb(f.alpha, 235, 245, 255)
            canvas.drawCircle(f.x, f.y, f.r, paint)
            f.y += f.speedY
            f.x += sin(tick + f.phase) * 0.9f
            if (f.y > height + 12f) {
                f.y = -12f
                f.x = Random.nextFloat() * width
            }
        }
        postInvalidateOnAnimation()
    }
}
