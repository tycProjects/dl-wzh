package com.droidstore.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/** Серый блок с бегущим бликом. Основа для скелетонов загрузки. */
@Composable
fun SkeletonBlock(modifier: Modifier = Modifier, radius: Int = 20) {
    val shift by rememberInfiniteTransition(label = "skeletonShift").animateFloat(
        initialValue = -600f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "skeletonX",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val glow = MaterialTheme.colorScheme.surface
    Box(
        modifier
            .clip(RoundedCornerShape(radius.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(base, glow.copy(alpha = 0.9f), base),
                    start = Offset(shift, 0f),
                    end = Offset(shift + 300f, 300f),
                ),
            ),
    )
}

/** Скелетон страницы: иконка, название, строки и карточки. Показывается вместо спиннера. */
@Composable
fun PageSkeleton() {
    Column(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(180.dp), radius = 32)
        SkeletonBlock(Modifier.fillMaxWidth(0.6f).height(24.dp), radius = 12)
        SkeletonBlock(Modifier.fillMaxWidth(0.4f).height(16.dp), radius = 8)
        SkeletonBlock(Modifier.fillMaxWidth().height(96.dp), radius = 28)
        SkeletonBlock(Modifier.fillMaxWidth().height(96.dp), radius = 28)
    }
}
