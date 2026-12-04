package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedFilledTonalButton

import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.components.WavyLoader

/** Экран технических работ: иконка, волнистая анимация и текст от администрации. */
@Composable
fun MaintenanceScreen(message: String, onRetry: () -> Unit, onAdminExit: (() -> Unit)? = null) {
    val bob by androidx.compose.animation.core.rememberInfiniteTransition(label = "iconBob").animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1400),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "iconBobValue",
    )
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.Build,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp).graphicsLayer { translationY = bob },
        )
        WavyLoader(Modifier.padding(top = 24.dp))
        Text(
            tr("Технические работы"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 24.dp),
        )
        Text(
            message.ifBlank { tr("Ведутся технические работы. Скоро всё заработает.") },
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        AnimatedFilledTonalButton(
            onClick = onRetry,
            shape = CircleShape,
            modifier = Modifier.padding(top = 28.dp),
        ) { Text(tr("Проверить снова")) }
        if (onAdminExit != null) {
            androidx.compose.material3.TextButton(onClick = onAdminExit, modifier = Modifier.padding(top = 12.dp)) {
                Text(tr("Вернуться в админку"))
            }
        }
    }
}
