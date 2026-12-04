package com.droidstore.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.motion.MotionSprings

/** Столбчатый график скачиваний по дням: столбцы вырастают пружиной по очереди. */
@Composable
fun DownloadsChart(values: List<Pair<String, Int>>) {
    val max = (values.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val grow = remember(values.size) { List(values.size) { Animatable(0f) } }
    val primaryColor = MaterialTheme.colorScheme.primary
    LaunchedEffect(values) {
        grow.forEachIndexed { i, a ->
            a.animateTo(values[i].second.toFloat() / max, MotionSprings.settle())
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val n = values.size.coerceAtLeast(1)
            val gap = 6.dp.toPx()
            val barW = (size.width - gap * (n - 1)) / n
            values.forEachIndexed { i, _ ->
                val h = size.height * grow[i].value
                val x = i * (barW + gap)
                drawRoundRect(
                    color = primaryColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h.coerceAtLeast(2.dp.toPx())),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                )
            }
        }
        Text(
            "${values.firstOrNull()?.first.orEmpty()} — ${values.lastOrNull()?.first.orEmpty()} · всего ${values.sumOf { it.second }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
