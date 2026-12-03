package com.droidstore.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset

/** Мягкий фон: несколько тональных кругов. Без градиентов и свечения. */
@Composable
fun DecorBackground(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val background = MaterialTheme.colorScheme.background
    Canvas(modifier.fillMaxSize()) {
        drawRect(background)
        drawCircle(primary.copy(alpha = 0.07f), radius = size.minDimension * 0.55f, center = Offset(size.width * 0.95f, size.height * 0.05f))
        drawCircle(tertiary.copy(alpha = 0.06f), radius = size.minDimension * 0.42f, center = Offset(0f, size.height * 0.88f))
        drawCircle(primary.copy(alpha = 0.05f), radius = size.minDimension * 0.3f, center = Offset(size.width * 0.9f, size.height * 0.72f))
    }
}
