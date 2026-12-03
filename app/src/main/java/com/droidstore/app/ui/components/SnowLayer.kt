package com.droidstore.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/** Падающий снег для зимней темы: мягкие точки, которые медленно опускаются и чуть качаются. */
@Composable
fun SnowLayer(modifier: Modifier = Modifier, color: Color = Color.White) {
    val progress by rememberInfiniteTransition(label = "snowFall").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "snowProgress",
    )
    val flakes = remember(Unit) {
        val rnd = Random(42)
        List(48) { Triple(rnd.nextFloat(), rnd.nextFloat(), 1.5f + rnd.nextFloat() * 3f) }
    }
    Canvas(modifier.fillMaxSize()) {
        flakes.forEachIndexed { i, (x0, y0, r) ->
            val speed = 0.6f + (i % 5) * 0.15f
            val y = ((y0 + progress * speed) % 1f) * size.height
            val sway = kotlin.math.sin((progress * 6.28f) + i) * 12f
            val x = x0 * size.width + sway
            drawCircle(color.copy(alpha = 0.35f + 0.25f * (r / 4.5f)), radius = r.dp.toPx(), center = Offset(x, y))
        }
    }
}
