package com.droidstore.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.glassCardColors

/** Помощник: отвечает на частые вопросы по ключевым словам. Работает без интернета. */
@Composable
fun HelperScreen(onBack: () -> Unit) {
    val messages = remember { mutableStateListOf(Pair(false, tr("Привет! Я помощник DroidStore. Спросите про публикацию, обновление, ограничение, блокировку, уведомления, пароль, установку или поддержку."))) }
    var input by remember { mutableStateOf("") }

    fun answer(q: String): String {
        val t = q.lowercase()
        return when {
            t.contains("опублик") || t.contains("publish") || t.contains("студи") || t.contains("studio") -> tr("Чтобы опубликовать приложение: откройте «Студия», создайте студию, нажмите «Опубликовать новое приложение», добавьте APK, иконку и скриншоты и отправьте на проверку.")
            t.contains("обнов") || t.contains("update") || t.contains("версия") || t.contains("version") -> tr("Чтобы выпустить обновление: в «Студии» у опубликованного приложения нажмите «Выпустить обновление», выберите APK и укажите номер версии больше прежнего.")
            t.contains("огранич") || t.contains("restrict") || t.contains("приостан") || t.contains("suspend") -> tr("Приложение ограничено администрацией. Причина написана на его странице и пришла в «Уведомления». Чтобы снять ограничение, напишите в поддержку.")
            t.contains("блок") || t.contains("block") || t.contains("бан") || t.contains("ban") -> tr("Аккаунт заблокирован администрацией. Причина видна на экране блокировки. Оттуда можно написать в поддержку.")
            t.contains("уведом") || t.contains("notif") || t.contains("смс") || t.contains("sms") || t.contains("сообщ") || t.contains("message") && t.contains("придет") || t.contains("arrive") -> tr("Уведомления — в профиле, раздел «Уведомления». Кнопка «Проверить уведомления» покажет тест на телефоне и в списке.")
            t.contains("парол") || t.contains("password") || t.contains("войти") || t.contains("sign in") || t.contains("вход") || t.contains("login") -> tr("Не получается войти? На экране входа нажмите «Забыли пароль?» и введите почту аккаунта, на неё придёт письмо для смены пароля.")
            t.contains("скач") || t.contains("download") || t.contains("устан") || t.contains("install") || t.contains("открыт") || t.contains("open") -> tr("Нажмите «Скачать». После загрузки откроется установка. Когда приложение установлено, кнопка меняется на «Открыть».")
            t.contains("поддерж") || t.contains("support") || t.contains("помощ") || t.contains("help") && t.contains("человек") || t.contains("person") -> tr("Написать в поддержку можно из профиля. Ответ придёт в личном чате.")
            else -> tr("Не поняла вопрос. Попробуйте слова: публикация, обновление, ограничение, блокировка, уведомления, пароль, установка, поддержка.")
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { TextButton(onClick = onBack) { Text(tr("Назад")) } }
        item { Text(tr("Помощник"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        items(messages) { (fromBot, text) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (fromBot) Arrangement.Start else Arrangement.End) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = glassCardColors(
                        if (fromBot) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(tr("Ваш вопрос")) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                AnimatedButton(
                    onClick = {
                        val q = input.trim()
                        if (q.isNotEmpty()) {
                            messages.add(true to q)
                            messages.add(false to answer(q))
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank(),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("Отправить")) }
            }
        }
    }
}
