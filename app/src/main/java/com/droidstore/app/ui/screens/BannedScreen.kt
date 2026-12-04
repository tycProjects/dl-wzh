package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedFilledTonalButton

import android.app.Activity
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.data.Session
import kotlinx.coroutines.launch

/** Экран для заблокированного аккаунта: вход сбрасывается, показывается причина. */
@Composable
fun BannedScreen() {
    val bob by androidx.compose.animation.core.rememberInfiniteTransition(label = "iconBob").animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1400),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "iconBobValue",
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var supportId by remember { mutableStateOf<String?>(null) }
    var supportError by remember { mutableStateOf<String?>(null) }
    var banReason by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        banReason = runCatching { Api.blockInfo().second }.getOrDefault("")
    }
    if (supportId != null) {
        ChatScreen(peerId = supportId!!, peerName = tr("Поддержка"), onBack = { supportId = null })
        return
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(72.dp).graphicsLayer { translationY = bob })
        Text(
            tr("Аккаунт заблокирован"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            tr("Администрация ограничила доступ к этому аккаунту. Если считаете, что это ошибка, напишите в поддержку."),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        if (banReason.isNotBlank()) {
            Text(
                "Причина: $banReason",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        AnimatedFilledTonalButton(
            onClick = {
                scope.launch {
                    try {
                        supportId = Api.supportUserId()
                        supportError = if (supportId == null) tr("Поддержка пока не назначена.") else null
                    } catch (e: Exception) {
                        supportError = tr("Нет связи с сервером.")
                    }
                }
            },
            shape = CircleShape,
            modifier = Modifier.padding(top = 20.dp),
        ) { Text(tr("Написать в поддержку")) }
        supportError?.let { Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp)) }
        AnimatedFilledTonalButton(
            onClick = {
                scope.launch {
                    runCatching { Api.logout() }
                    Session.clear()
                    (context as? Activity)?.recreate()
                }
            },
            shape = CircleShape,
            modifier = Modifier.padding(top = 28.dp),
        ) { Text(tr("Выйти из аккаунта")) }
    }
}
