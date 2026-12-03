package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.glassCardColors
import kotlinx.coroutines.launch

/** Редактор правил и политики: текст видят пользователи в профиле. */
@Composable
fun PolicyAdminCard() {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(Api.DEFAULT_POLICY) }
    var info by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try { text = Api.policyText() } catch (e: Exception) { error = tr("Не удалось загрузить текст.") }
    }
    Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(tr("Правила и политика"), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(tr("Текст для пользователей")) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 4,
            )
            AnimatedButton(
                onClick = {
                    scope.launch {
                        try {
                            Api.setPolicyText(text)
                            info = tr("Правила сохранены.")
                            error = null
                        } catch (e: Exception) {
                            error = "Не удалось сохранить: ${e.message ?: tr("ошибка")}"
                        }
                    }
                },
                shape = CircleShape,
            ) { Text(tr("Сохранить правила")) }
            info?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            ErrorText(error)
        }
    }
}
