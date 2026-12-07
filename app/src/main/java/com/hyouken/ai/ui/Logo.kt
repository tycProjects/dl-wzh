package com.hyouken.ai.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Logo Hyouken: bilah pedang es. [progress] 0..1 menggambar garis bilah,
 * lalu pelindung tangan dan gagang muncul di paruh akhir.
 */
@Composable
fun HyoukenLogo(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = HC.Accent,
    guard: Color = HC.Cream,
    strokeFraction: Float = 0.045f,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val sw = size.minDimension * strokeFraction

        fun p(x: Float, y: Float) = Offset(w * x, h * y)

        val blade = Path().apply {
            moveTo(w * 0.88f, h * 0.12f)
            lineTo(w * 0.815f, h * 0.385f)
            lineTo(w * 0.22f, h * 0.78f)
            lineTo(w * 0.615f, h * 0.185f)
            close()
        }
        val bladeP = (progress * 1.4f).coerceIn(0f, 1f)
        val pm = PathMeasure()
        pm.setPath(blade, false)
        val seg = Path()
        pm.getSegment(0f, pm.length * bladeP, seg, true)
        drawPath(seg, color, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (bladeP >= 1f) drawPath(blade, color.copy(alpha = ((progress - 0.7f) / 0.3f).coerceIn(0f, 1f)), style = Fill)

        val g = ((progress - 0.6f) / 0.4f).coerceIn(0f, 1f)
        if (g > 0f) {
            drawLine(guard.copy(alpha = g), p(0.30f, 0.46f), p(0.30f + 0.24f * g, 0.46f + 0.24f * g), sw * 1.2f, StrokeCap.Round)
            drawCircle(guard.copy(alpha = g), size.minDimension * 0.04f * g, p(0.22f, 0.78f))
        }
    }
}
