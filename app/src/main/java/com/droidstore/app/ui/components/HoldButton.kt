package com.droidstore.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Кнопка «удержать, чтобы подтвердить». Заполнение идёт, пока палец на кнопке.
 * Если отпустить раньше времени, заполнение плавно уходит назад. Полностью заполнилась — срабатывает onConfirmed.
 * Нужна для опасных действий, чтобы их нельзя было нажать случайно.
 */
@Composable
fun HoldButton(
    text: String,
    modifier: Modifier = Modifier,
    holdMs: Int = 1200,
    containerColor: Color = MaterialTheme.colorScheme.errorContainer,
    contentColor: Color = MaterialTheme.colorScheme.onErrorContainer,
    onConfirmed: () -> Unit,
) {
    val fill = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(containerColor)
            .pointerInput(holdMs) {
                detectTapGestures(
                    onPress = {
                        val filling = scope.launch { fill.animateTo(1f, tween(holdMs, easing = LinearEasing)) }
                        tryAwaitRelease()
                        if (fill.value >= 0.999f) {
                            onConfirmed()
                            fill.snapTo(0f)
                        } else {
                            filling.cancel()
                            fill.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 400f))
                        }
                    },
                )
            },
    ) {
        // Заполнение слева направо, цвет того же оттенка, что и текст
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fill.value)
                .background(contentColor.copy(alpha = 0.18f)),
        )
        Box(Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.Center) {
            Text(text, color = contentColor, style = MaterialTheme.typography.labelLarge)
        }
    }
}
