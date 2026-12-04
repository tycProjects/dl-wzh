package com.droidstore.app.ui.components

import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.droidstore.app.ui.theme.ThemeSettings

/**
 * Цвета карточки. При включённом Liquid Glass карточка полупрозрачная (стеклянный вид),
 * при выключенном — обычная непрозрачная. Общая точка для всех карточек приложения.
 */
@Composable
fun glassCardColors(base: Color = MaterialTheme.colorScheme.surfaceContainerHigh): CardColors =
    CardDefaults.cardColors(
        containerColor = if (ThemeSettings.glass) base.copy(alpha = 0.74f) else base,
    )
