package com.droidstore.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.tr
import com.droidstore.app.data.Api
import com.droidstore.app.push.Push
import com.droidstore.app.ui.components.AnimatedOutlinedButton
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.glassCardColors
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Уведомления: список из базы и кнопка проверки доставки на телефон. */
@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch {
            try {
                items = Api.myNotifications()
                Api.markNotificationsRead()
                error = null
            } catch (e: Exception) {
                error = tr("Не удалось загрузить уведомления. Проверьте интернет.")
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TextButton(onClick = onBack) { Text(tr("Назад")) } }
        item {
            val nm = androidx.core.app.NotificationManagerCompat.from(context)
            val enabled = nm.areNotificationsEnabled()
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (enabled) tr("Уведомления на телефоне разрешены.") else tr("Уведомления на телефоне выключены. Включите их, иначе сообщения не будут появляться."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error,
                    )
                    AnimatedOutlinedButton(onClick = {
                        val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }, shape = androidx.compose.foundation.shape.CircleShape) { Text(tr("Открыть настройки уведомлений")) }
                }
            }
        }
        item { Text(tr("Уведомления"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            AnimatedOutlinedButton(
                onClick = {
                    scope.launch {
                        try {
                            Api.sendTestNotification()
                            Push.showLocal(context, tr("Тестовое уведомление"), tr("Если вы видите это, уведомления работают."))
                            info = tr("Тест отправлен. Проверьте шторку телефона.")
                            load()
                        } catch (e: Exception) {
                            error = "Не удалось отправить тест: ${e.message ?: tr("ошибка")}"
                        }
                    }
                },
                shape = androidx.compose.foundation.shape.CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Проверить уведомления")) }
        }
        item { info?.let { Text(it, style = MaterialTheme.typography.bodyMedium) } }
        item { ErrorText(error) }
        if (items.isEmpty() && error == null) {
            item { Text(tr("Уведомлений пока нет."), style = MaterialTheme.typography.bodyMedium) }
        }
        items(items) { n ->
            Card(shape = RoundedCornerShape(24.dp), colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(n.optString("title"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(n.optString("body"), style = MaterialTheme.typography.bodyMedium)
                    Text(n.optString("created_at").take(16).replace("T", " "), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
