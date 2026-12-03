package com.droidstore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.ScrollFx
import androidx.compose.runtime.getValue

/** Декоративные фигуры на фоне: круги, треугольники и скруглённые квадраты. Двигаются при прокрутке. */
@Composable
fun ShapesLayer(modifier: Modifier = Modifier) {
    val scroll = ScrollFx.offset
    val primary = MaterialTheme.colorScheme.primary
    val pink = MaterialTheme.colorScheme.secondary
    Canvas(modifier.fillMaxSize()) {
        val h = size.height
        val w = size.width
        fun wrap(base: Float, speed: Float): Float {
            val v = (base - scroll * speed) % h
            return if (v < 0) v + h else v
        }
        // круги
        drawCircle(primary.copy(alpha = 0.10f), radius = 120.dp.toPx(), center = Offset(w * 0.85f, wrap(h * 0.12f, 0.20f)))
        drawCircle(pink.copy(alpha = 0.08f), radius = 90.dp.toPx(), center = Offset(w * 0.10f, wrap(h * 0.55f, 0.35f)))
        // треугольник
        val tri = Path().apply {
            val cy = wrap(h * 0.78f, 0.28f)
            moveTo(w * 0.18f, cy - 40.dp.toPx())
            lineTo(w * 0.18f + 46.dp.toPx(), cy + 34.dp.toPx())
            lineTo(w * 0.18f - 46.dp.toPx(), cy + 34.dp.toPx())
            close()
        }
        drawPath(tri, primary.copy(alpha = 0.09f))
        // скруглённый квадрат
        val sq = 64.dp.toPx()
        val sy = wrap(h * 0.35f, 0.45f)
        drawRoundRect(
            color = pink.copy(alpha = 0.07f),
            topLeft = Offset(w * 0.72f, sy),
            size = Size(sq, sq),
            cornerRadius = CornerRadius(sq * 0.3f),
        )
    }
}
