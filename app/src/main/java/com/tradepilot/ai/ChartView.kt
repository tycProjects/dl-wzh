package com.tradepilot.ai

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import kotlin.math.max
import kotlin.math.min

/** Dependency-free chart: candlesticks with EMA12/EMA26 overlays, or a gradient line chart. */
class ChartView @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : View(ctx, attrs) {

    private var data: List<Candle> = emptyList()
    private var candleMode = true
    private val d = resources.displayMetrics.density
    private val upC = ContextCompat.getColor(ctx, R.color.tp_green)
    private val dnC = ContextCompat.getColor(ctx, R.color.tp_red)
    private val gridP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(ctx, R.color.tp_stroke); strokeWidth = d
    }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(ctx, R.color.tp_text2); textSize = 10f * d
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    fun showCandles(c: List<Candle>) { data = c; candleMode = true; invalidate() }

    fun showLine(values: List<Double>) {
        data = values.mapIndexed { i, v -> Candle(i.toLong(), v, v, v, v, 0.0) }
        candleMode = false
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val n = data.size
        if (n < 2) {
            c.drawText(context.getString(R.string.no_data), 8f * d, height / 2f, textP)
            return
        }
        val labelW = 56f * d
        val w = width - labelW
        val top = 8f * d
        val hh = height - 16f * d

        var lo = Double.MAX_VALUE
        var hi = -Double.MAX_VALUE
        for (k in data) {
            val l = if (candleMode) k.low else k.close
            val h = if (candleMode) k.high else k.close
            if (l < lo) lo = l
            if (h > hi) hi = h
        }
        if (hi - lo < 1e-9) { hi += 1.0; lo -= 1.0 }
        val pad = (hi - lo) * 0.06
        lo -= pad; hi += pad
        val low = lo
        val high = hi
        val range = high - low
        fun y(v: Double): Float = (top + (high - v) / range * hh).toFloat()

        for (i in 0..3) {
            val gy = top + i * hh / 3f
            c.drawLine(0f, gy, w, gy, gridP)
            c.drawText((high - i * range / 3).price(), w + 4f * d, gy + 4f * d, textP)
        }

        val step = w / n
        fun line(vals: List<Double>, color: Int) {
            path.reset()
            vals.forEachIndexed { i, v ->
                val x = i * step + step / 2
                if (i == 0) path.moveTo(x, y(v)) else path.lineTo(x, y(v))
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f * d
            paint.color = color
            c.drawPath(path, paint)
        }

        val closes = data.map { it.close }
        if (candleMode) {
            val half = max(step * 0.34f, 0.8f)
            for ((i, k) in data.withIndex()) {
                val x = i * step + step / 2
                paint.color = if (k.close >= k.open) upC else dnC
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1f, 0.8f * d)
                c.drawLine(x, y(k.high), x, y(k.low), paint)
                paint.style = Paint.Style.FILL
                val t = y(max(k.open, k.close))
                var b = y(min(k.open, k.close))
                if (b - t < 1f) b = t + 1f
                c.drawRect(x - half, t, x + half, b, paint)
            }
            line(Indicators.ema(closes, 12), Color.parseColor("#FFC107"))
            line(Indicators.ema(closes, 26), Color.parseColor("#40C4FF"))
        } else {
            val col = if (closes.last() >= closes.first()) upC else dnC
            line(closes, col)
            path.lineTo((n - 1) * step + step / 2, top + hh)
            path.lineTo(step / 2, top + hh)
            path.close()
            paint.style = Paint.Style.FILL
            paint.shader = LinearGradient(0f, top, 0f, top + hh, ColorUtils.setAlphaComponent(col, 90), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawPath(path, paint)
            paint.shader = null
        }
    }
}
