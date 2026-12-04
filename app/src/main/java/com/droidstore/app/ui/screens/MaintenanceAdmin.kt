package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.glassCardColors
import kotlinx.coroutines.launch

/** Карточка технических работ для администратора: включить, выключить и изменить текст. */
@Composable
fun MaintenanceAdminCard() {
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf(tr("Ведутся технические работы. Скоро всё заработает.")) }
    var info by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val (on, text) = Api.maintenance()
            enabled = on
            if (text.isNotBlank()) message = text
        } catch (e: Exception) {
            error = tr("Не удалось загрузить состояние.")
        }
    }

    Card(colors = glassCardColors(MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(tr("Технические работы"), style = MaterialTheme.typography.titleMedium)
                    Text(if (enabled) tr("Включены: обычные пользователи видят экран работ") else tr("Выключены"), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { v ->
                        enabled = v
                        scope.launch {
                            try {
                                Api.setMaintenance(v, message)
                                info = if (v) tr("Технические работы включены.") else tr("Технические работы выключены.")
                                error = null
                            } catch (e: Exception) {
                                enabled = !v
                                error = "Не удалось сохранить: ${e.message ?: tr("ошибка")}"
                            }
                        }
                    },
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(tr("Смотреть как пользователь"), style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = com.droidstore.app.ui.MaintenancePreview.asUser,
                    onCheckedChange = { com.droidstore.app.ui.MaintenancePreview.asUser = it },
                )
            }
            OutlinedTextField(
                value = message,
                onValueChange = { message = it },
                label = { Text(tr("Текст для пользователей")) },
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedButton(
                onClick = {
                    scope.launch {
                        try {
                            Api.setMaintenance(enabled, message)
                            info = tr("Текст сохранён.")
                            error = null
                        } catch (e: Exception) {
                            error = "Не удалось сохранить текст: ${e.message ?: tr("ошибка")}"
                        }
                    }
                },
                shape = CircleShape,
            ) { Text(tr("Сохранить текст")) }
            info?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            ErrorText(error)
        }
    }
}
