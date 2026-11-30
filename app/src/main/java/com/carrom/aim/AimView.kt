package com.carrom.aim

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import kotlin.math.max

class AimView(context: Context) : View(context) {
    private val striker = Point(.25f, .70f)
    private val coin = Point(.55f, .45f)
    private val pocket = Point(.90f, .10f)

    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GREEN
        strokeWidth = 5f
        style = Paint.Style.STROKE
    }
    private val targetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.RED
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }
    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.YELLOW
        strokeWidth = 4f
        style = Paint.Style.STROKE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        fun screen(p: Point) = Point(p.x * w, p.y * h)

        val s = screen(striker)
        val c = screen(coin)
        val p = screen(pocket)
        val result = ShotCalculator.calculate(s, c, p, 18f, 18f)
        val g = result.ghost

        canvas.drawLine(s.x, s.y, g.x, g.y, line)
        canvas.drawLine(c.x, c.y, p.x, p.y, targetPaint)
        canvas.drawCircle(g.x, g.y, 18f, ghostPaint)
        canvas.drawCircle(c.x, c.y, 18f, targetPaint)
        canvas.drawCircle(s.x, s.y, 20f, line)
        canvas.drawCircle(p.x, p.y, 25f, targetPaint)

        val info = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
            setShadowLayer(5f, 1f, 1f, Color.BLACK)
        }
        canvas.drawText("Demo aim line · calibrate board before use", 30f, max(55f, h - 55f), info)
        canvas.drawText("Angle: %.1f°  Power: %d%%".format(
            result.angleDegrees, (result.powerEstimate * 100).toInt()
        ), 30f, max(100f, h - 15f), info)
    }
}
