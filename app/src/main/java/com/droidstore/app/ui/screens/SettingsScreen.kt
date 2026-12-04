package com.droidstore.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.R
import com.droidstore.app.data.Api
import com.droidstore.app.data.Session
import com.droidstore.app.data.User
import com.droidstore.app.ui.Lang
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton
import com.droidstore.app.ui.components.AvatarPrefs
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.PillSegmented
import com.droidstore.app.ui.components.RemoteImage
import com.droidstore.app.ui.components.avatarShape
import com.droidstore.app.ui.components.glassCardColors
import com.droidstore.app.ui.t
import com.droidstore.app.ui.theme.ThemeSettings
import com.droidstore.app.ui.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


private val LANGUAGES = listOf(
    Triple("ru", "Русский", "RU"),
    Triple("uk", "Українська", "UA"),
    Triple("en", "English", "EN"),
    Triple("zh", "中文", "中"),
)

/** Все настройки на одной вкладке: язык, внешний вид и эффекты. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenHelper: () -> Unit = {},
    onSupport: (String) -> Unit = {},
    onLoggedOut: () -> Unit = {},
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) { Text(tr("Назад")) }
        Text(tr("Настройки"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Text(tr("Язык интерфейса"), style = MaterialTheme.typography.titleMedium)
        LANGUAGES.forEach { (code, name, badge) ->
            val selected = Lang.code == code
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier.fillMaxWidth().clickable {
                    Lang.code = code
                    Session.saveLang()
                },
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(Modifier.size(44.dp), verticalArrangement = Arrangement.Center) {
                        Text(badge, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (selected) {
                        Icon(Icons.Filled.Done, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Text(tr("Аккаунт и помощь"), style = MaterialTheme.typography.titleMedium)
        com.droidstore.app.ui.components.AnimatedOutlinedButton(onClick = onOpenNotifications, shape = androidx.compose.foundation.shape.CircleShape, modifier = Modifier.fillMaxWidth()) { Text(tr("Уведомления")) }
        com.droidstore.app.ui.components.AnimatedOutlinedButton(onClick = onOpenFavorites, shape = androidx.compose.foundation.shape.CircleShape, modifier = Modifier.fillMaxWidth()) { Text(tr("Избранное")) }
        com.droidstore.app.ui.components.AnimatedFilledTonalButton(onClick = onOpenHelper, shape = androidx.compose.foundation.shape.CircleShape, modifier = Modifier.fillMaxWidth()) { Text(tr("Помощник")) }
        com.droidstore.app.ui.components.AnimatedOutlinedButton(
            onClick = {
                scope.launch {
                    runCatching { com.droidstore.app.data.Api.supportUserId() }.getOrNull()?.let { onSupport(it) }
                }
            },
            shape = androidx.compose.foundation.shape.CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("Написать в поддержку")) }

        Text(tr("Размер текста"), style = MaterialTheme.typography.titleMedium)
        val sizes = listOf("0.9" to tr("Мелкий"), "1.0" to tr("Обычный"), "1.15" to tr("Крупный"))
        com.droidstore.app.ui.components.PillSegmented(
            options = sizes,
            selected = ThemeSettings.fontScale.toString().let { if (it.startsWith("1.1")) "1.15" else if (it.startsWith("0.9")) "0.9" else "1.0" },
            onSelect = {
                ThemeSettings.fontScale = it.toFloat()
                Session.saveTheme()
            },
        )

        Text(tr("Хранилище"), style = MaterialTheme.typography.titleMedium)
        var cleanInfo by remember { mutableStateOf<String?>(null) }
        val cleanContext = androidx.compose.ui.platform.LocalContext.current
        com.droidstore.app.ui.components.AnimatedOutlinedButton(
            onClick = {
                val dir = java.io.File(cleanContext.cacheDir, "apk")
                val freed = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                dir.deleteRecursively()
                cleanInfo = tr("Освобождено") + ": " + (freed / (1024 * 1024)).toString() + " " + tr("МБ")
            },
            shape = androidx.compose.foundation.shape.CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("Очистить загруженные APK")) }
        cleanInfo?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }

        Text(tr("Фон"), style = MaterialTheme.typography.titleMedium)
        val bgOptions = listOf(
            Triple("signature", "Авторский", listOf(androidx.compose.ui.graphics.Color(0xFF2A1A4A), androidx.compose.ui.graphics.Color(0xFF121018))),
            Triple("graphite", "Графит", listOf(androidx.compose.ui.graphics.Color(0xFF221D2E), androidx.compose.ui.graphics.Color(0xFF141318))),
            Triple("violet", "Фиолет", listOf(androidx.compose.ui.graphics.Color(0xFF2E1B52), androidx.compose.ui.graphics.Color(0xFF141318))),
            Triple("midnight", "Полночь", listOf(androidx.compose.ui.graphics.Color(0xFF0E1B33), androidx.compose.ui.graphics.Color(0xFF0B0C12))),
            Triple("sunset", "Закат", listOf(androidx.compose.ui.graphics.Color(0xFF3A1F33), androidx.compose.ui.graphics.Color(0xFF141318))),
            Triple("plain", "Однотонный", listOf(androidx.compose.ui.graphics.Color(0xFF141318), androidx.compose.ui.graphics.Color(0xFF141318))),
        )
        val bgIcons = mapOf(
            "signature" to Icons.Filled.Star,
            "graphite" to Icons.Filled.Home,
            "violet" to Icons.Filled.Star,
            "midnight" to Icons.Filled.Info,
            "sunset" to Icons.Filled.Favorite,
            "plain" to Icons.Filled.Done,
        )
        bgOptions.forEach { (key, name, colors) ->
            val chosen = ThemeSettings.bgStyle == key
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                modifier = Modifier.fillMaxWidth().clickable {
                    ThemeSettings.bgStyle = key
                    Session.saveTheme()
                },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(bgIcons[key] ?: Icons.Filled.Done, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(84.dp, 52.dp).clip(RoundedCornerShape(16.dp))
                            .background(androidx.compose.ui.graphics.Brush.verticalGradient(colors)),
                    )
                    Text(tr(name), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (chosen) Icon(Icons.Filled.Done, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        Text(tr("Внешний вид"), style = MaterialTheme.typography.titleMedium)
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Графитовая тема"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.graphite, onCheckedChange = {
                        ThemeSettings.graphite = it
                        Session.saveTheme()
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Material You: цвета из обоев"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.dynamic, onCheckedChange = {
                        ThemeSettings.dynamic = it
                        Session.saveTheme()
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Новогодняя тема"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.newYear, onCheckedChange = {
                        ThemeSettings.newYear = it
                        Session.saveTheme()
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Зимняя тема"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.winter, onCheckedChange = {
                        ThemeSettings.winter = it
                        Session.saveTheme()
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Подписи на нижней панели"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.navLabels, onCheckedChange = {
                        ThemeSettings.navLabels = it
                        Session.saveTheme()
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Вибрация при нажатии"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.haptics, onCheckedChange = {
                        ThemeSettings.haptics = it
                        Session.saveTheme()
                    })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(tr("Эффект стекла"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = ThemeSettings.glass, onCheckedChange = {
                        ThemeSettings.glass = it
                        Session.saveTheme()
                    })
                }
            }
        }
    
        Text(tr("Аккаунт и правила"), style = MaterialTheme.typography.titleMedium)
        var showVerify by remember { mutableStateOf(false) }
        var verifyMsg by remember { mutableStateOf("") }
        var verifyInfo by remember { mutableStateOf<String?>(null) }
        AnimatedOutlinedButton(onClick = { showVerify = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Заявка на галочку"))
        }
        if (showVerify) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showVerify = false },
                title = { Text(tr("Заявка на галочку")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Расскажите, кто вы или ваша студия. Администрация проверит заявку."), style = MaterialTheme.typography.bodyMedium)
                        androidx.compose.material3.OutlinedTextField(
                            value = verifyMsg,
                            onValueChange = { verifyMsg = it },
                            label = { Text(tr("Описание")) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        verifyInfo?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        scope.launch {
                            try {
                                val studios = com.droidstore.app.data.Api.myStudios()
                                val (kind, target) = if (studios.isNotEmpty()) "studio" to studios.first().id.toString() else "person" to "0"
                                com.droidstore.app.data.Api.submitVerification(kind, target, verifyMsg)
                                verifyInfo = tr("Заявка отправлена. Ответ придёт в уведомлениях.")
                                verifyMsg = ""
                            } catch (e: Exception) {
                                verifyInfo = tr("Не удалось отправить заявку. Проверьте интернет.")
                            }
                        }
                    }) { Text(tr("Отправить")) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showVerify = false }) { Text(tr("Закрыть")) }
                },
            )
        }
        var showWhatsNew by remember { mutableStateOf(false) }
        AnimatedOutlinedButton(onClick = { showWhatsNew = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Text(tr("Что нового"))
        }
        if (showWhatsNew) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showWhatsNew = false },
                title = { Text(tr("Что нового в 0.21.0")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "Новый графитовый дизайн и тёмная тема по умолчанию",
                            "Перевод на украинский и английский, выбор языка при входе",
                            "Кубки для приложений и студий с объёмным вращением",
                            "Стеклянная нижняя панель с размытием на Android 12 и новее",
                            "Честный счётчик скачиваний и кнопка «Установить снова»",
                            "Новая иконка, аватарка и экран загрузки",
                        ).forEach { Text("• " + tr(it)) }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { showWhatsNew = false }) { Text(tr("Закрыть")) }
                },
            )
        }
        var showPolicy by remember { mutableStateOf(false) }
        var policyText by remember { mutableStateOf("") }
        LaunchedEffect(showPolicy) {
            if (showPolicy) policyText = runCatching { com.droidstore.app.data.Api.policyText() }.getOrDefault(com.droidstore.app.data.Api.DEFAULT_POLICY)
        }
        AnimatedOutlinedButton(onClick = { showPolicy = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Text(t("policy"))
        }
        if (showPolicy) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showPolicy = false },
                title = { Text(t("policy")) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) { Text(policyText) }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { showPolicy = false }) { Text(tr("Закрыть")) }
                },
            )
        }
        var updateText by remember { mutableStateOf<String?>(null) }
        var updateUrl by remember { mutableStateOf<String?>(null) }
        val checkScope = rememberCoroutineScope()
        AnimatedOutlinedButton(
            onClick = {
                checkScope.launch {
                    try {
                        val latest = com.droidstore.app.data.Api.latestUpdate()
                        val current = com.droidstore.app.data.Config.APP_VERSION.substringBefore(" ")
                        if (latest == null) {
                            updateText = tr("Новых версий пока нет.")
                            updateUrl = null
                        } else if (latest.first != current) {
                            updateText = "Доступна версия ${latest.first}. Скачайте и установите её."
                            updateUrl = latest.second
                        } else {
                            updateText = "У вас последняя версия (${current})."
                            updateUrl = null
                        }
                    } catch (e: Exception) {
                        updateText = tr("Не удалось проверить. Проверьте интернет.")
                        updateUrl = null
                    }
                }
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(t("check_update")) }
        updateText?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        updateUrl?.let { url ->
            AnimatedFilledTonalButton(
                onClick = { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))) },
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(tr("Скачать обновление")) }
        }

        AnimatedOutlinedButton(
            onClick = {
                scope.launch {
                    Api.logout()
                    Session.clear()
                    onLoggedOut()
                }
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(t("logout")) }

}
}
