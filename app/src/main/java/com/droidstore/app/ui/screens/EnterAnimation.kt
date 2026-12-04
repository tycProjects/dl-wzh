package com.droidstore.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.droidstore.app.ui.motion.MotionSprings
import kotlinx.coroutines.delay

/** Появление блока: плавно, снизу, с задержкой по номеру — блоки выходят по очереди. */
@Composable
fun EnterAnimation(index: Int, content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0f) }
    val offset = remember { Animatable(40f) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        alpha.animateTo(1f, MotionSprings.fade())
    }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        offset.animateTo(0f, MotionSprings.settle())
    }
    Box(
        Modifier.graphicsLayer {
            this.alpha = alpha.value
            translationY = offset.value
        },
    ) {
        content()
    }
}
