package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import com.droidstore.app.ui.components.glassCardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.droidstore.app.data.Api
import com.droidstore.app.data.ApiException
import com.droidstore.app.data.AppItem
import com.droidstore.app.data.Review
import com.droidstore.app.data.STATUS_LABELS
import com.droidstore.app.ui.components.AppIcon
import com.droidstore.app.ui.components.BadgeChip
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.RemoteImage
import com.droidstore.app.ui.components.SecurityNotice
import com.droidstore.app.ui.components.StarPicker
import com.droidstore.app.ui.components.Stars
import com.droidstore.app.ui.components.WavyLoader
import kotlinx.coroutines.launch

private val REPORT_REASONS = listOf(
    "fake_app" to tr("Поддельное приложение"),
    "brand_impersonation" to tr("Выдаёт себя за другой бренд"),
    "misleading_description" to tr("Обманчивое описание"),
    "suspicious_payments" to tr("Подозрительные платежи"),
    "suspicious_behavior" to tr("Подозрительное поведение"),
    "malicious_file" to tr("Вредоносный файл"),
    "fake_developer" to tr("Поддельный разработчик"),
    "copyright" to tr("Нарушение авторских прав"),
    "adult_content" to tr("Неприемлемый контент"),
    "violence" to tr("Насилие или угрозы"),
    "personal_data" to tr("Сбор персональных данных без согласия"),
    "spam" to tr("Спам или накрутка оценок"),
    "children_safety" to tr("Вред для детей"),
    "other" to tr("Другое"),
    "other" to tr("Другое"),
)

private const val NETWORK_ERROR = "Нет связи с сервером. Проверьте интернет."

private fun friendlyError(e: Exception): String = when ((e as? ApiException)?.message) {
    "app_not_found" -> tr("Приложение не найдено или скрыто.")
    "version_not_found" -> tr("У приложения пока нет загруженной версии.")
    "not_logged_in" -> tr("Войдите в аккаунт, чтобы продолжить.")
    "invalid_stars" -> tr("Выберите оценку от 1 до 5.")
    "own_app" -> tr("Разработчики не могут оценивать свои приложения.")
    null -> NETWORK_ERROR
    else -> tr("Ошибка сервера. Попробуйте позже.")
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun AppDetailScreen(appId: Int, onBack: () -> Unit, onOpenStudio: (Int, String) -> Unit = { _, _ -> }) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var app by remember { mutableStateOf<AppItem?>(null) }
    var reviews by remember { mutableStateOf<List<Review>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var myStars by remember { mutableStateOf(0) }
    var myComment by remember { mutableStateOf("") }
    var downloading by remember { mutableStateOf(false) }
    var dlProgress by remember { mutableStateOf<Float?>(null) }
    var trophyNames by remember { mutableStateOf<List<String>>(emptyList()) }
    var lastApkFile by remember { mutableStateOf<java.io.File?>(null) }
    LaunchedEffect(appId) {
        trophyNames = runCatching { Api.trophies("app", appId) }.getOrDefault(emptyList())
    }
    var showReport by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Int?>(null) }

    fun reload() {
        scope.launch {
            try {
                val a = Api.appDetail(appId)
                val (summary, list) = Api.ratings(appId)
                app = a.copy(ratingAverage = summary.average, ratingCount = summary.count)
                reviews = list
                error = null
            } catch (e: Exception) {
                error = friendlyError(e)
            }
        }
    }
    LaunchedEffect(appId) { reload() }

    val a = app
    if (a == null) {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (error == null) {
                com.droidstore.app.ui.components.PageSkeleton()
            } else {
                ErrorText(error)
                AnimatedFilledTonalButton(onClick = { error = null; reload() }) { Text(tr("Повторить")) }
            }
            TextButton(onClick = onBack) { Text(tr("Назад")) }
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { TextButton(onClick = onBack) { Text(tr("Назад")) } }

        // Баннер приложения (если загружен разработчиком)
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Кубки"), style = MaterialTheme.typography.titleMedium)
                if (trophyNames.isEmpty()) {
                    Text(tr("Кубков пока нет."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        trophyNames.forEach { name -> com.droidstore.app.ui.components.Trophy3D(name) }
                    }
                }
            }
        }
        // Баннер с иконкой поверх его нижнего левого края (как в App Store)
        a.bannerPath?.let { bannerPath ->
            item {
                Box(Modifier.fillMaxWidth().height(232.dp)) {
                    com.droidstore.app.ui.components.LiquidGlassImage(
                        url = Api.imageUrl(bannerPath),
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                    )
                    com.droidstore.app.ui.components.LiquidGlassImage(
                        url = Api.imageUrl(a.iconPath),
                        modifier = Modifier.align(Alignment.TopStart).offset(x = 16.dp, y = 128.dp).size(104.dp),
                        shape = RoundedCornerShape(32.dp),
                    )
                }
            }
        }
        // Шапка: большая иконка, название, разработчик, оценка
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (a.bannerPath == null) {
                    com.droidstore.app.ui.components.LiquidGlassImage(
                        url = Api.imageUrl(a.iconPath),
                        modifier = Modifier.size(104.dp),
                        shape = RoundedCornerShape(32.dp),
                    )
                    Spacer(Modifier.width(16.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(a.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(a.studioName ?: tr("Разработчик не указан"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { if (a.studioId > 0) onOpenStudio(a.studioId, a.studioName ?: "") })
                    com.droidstore.app.ui.components.VerifiedSeal(a.studioBadges, 16)
                    Stars(a.ratingAverage, a.ratingCount)
                    if (a.status == "suspended") {
                        Card(colors = glassCardColors(MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Text(tr("Приложение ограничено администрацией"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                Text(
                                    "Причина: ${a.restrictionReason.ifBlank { tr("неуказана") }}. Установка временно недоступна.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (a.badges.isNotEmpty() || a.isBeta) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(if (a.isBeta) listOf("beta") + a.badges else a.badges) { BadgeChip(it) }
                }
            }
        }

        // Ключевые цифры
        item {
            Card(colors = glassCardColors(MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceAround) {
                    StatItem(tr("Скачиваний"), a.downloads.toString())
                    StatItem(tr("Оценок"), a.ratingCount.toString())
                    StatItem(tr("Версия"), a.versionName ?: "—")
                }
            }
        }

        // Кнопка скачивания с понятным состоянием
        item {
            val published = a.status == "published"
            var isFav by remember(appId) { mutableStateOf(false) }
            LaunchedEffect(appId) { isFav = runCatching { Api.isFavorite(appId) }.getOrDefault(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.FilledTonalButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    val text = "Скачайте «${a.title}» в DroidStore: ${com.droidstore.app.data.Api.appShareLink(a.id)}"
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, text)
                    context.startActivity(android.content.Intent.createChooser(send, tr("Поделиться приложением")))
                },
                shape = androidx.compose.foundation.shape.CircleShape,
            ) { Text(tr("Поделиться")) }
            AnimatedOutlinedButton(
                onClick = {
                    scope.launch {
                        runCatching { Api.setFavorite(appId, !isFav) }.onSuccess { isFav = !isFav }
                    }
                },
                shape = androidx.compose.foundation.shape.CircleShape,
                modifier = Modifier.weight(1f),
            ) { Text(if (isFav) tr("В избранном") else tr("В избранное")) }
            }
            // Что с приложением на телефоне: установлено ли и есть ли новая версия в DroidStore
            val pm = context.packageManager
            var resumeTick by remember { mutableStateOf(0) }
            val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
            androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                    if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val installedCode = remember(a.packageName, resumeTick) {
                runCatching { pm.getPackageInfo(a.packageName, 0).longVersionCode.toInt() }.getOrNull()
            }
            var latestCode by remember(a.id) { mutableStateOf<Int?>(null) }
            var latestName by remember(a.id) { mutableStateOf("") }
            LaunchedEffect(a.id, resumeTick) {
                runCatching { Api.latestVersion(a.id) }.getOrNull()?.let {
                    latestCode = it.first
                    latestName = it.second
                }
            }
            Text(
                "Пакет: ${a.packageName} · на телефоне: ${installedCode ?: tr("неустановлено")} · в магазине: ${latestCode ?: tr("нетданных")}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedOutlinedButton(onClick = { resumeTick++ }, shape = androidx.compose.foundation.shape.CircleShape) {
                Text(tr("Проверить установку"))
            }
            lastApkFile?.let { apk ->
                if (installedCode == null) {
                    AnimatedFilledTonalButton(
                        onClick = {
                            if (!installApk(context, apk)) error = tr("Разрешите установку из DroidStore в открывшейся настройке, затем нажмите «Установить снова».")
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr("Установить снова")) }
                }
            }
            if (installedCode != null) {
                val hasUpdate = latestCode != null && latestCode!! > installedCode
                Text(
                    if (hasUpdate) "Установлено. Доступна версия $latestName" else tr("Установлено и актуально"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        pm.getLaunchIntentForPackage(a.packageName)?.let { context.startActivity(it) }
                    },
                    shape = androidx.compose.foundation.shape.CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(tr("Открыть")) }
                if (hasUpdate) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = {
                            scope.launch {
                                downloading = true
                                error = null
                                try {
                                    val file = Api.downloadApk(a.id, context.cacheDir) { f -> dlProgress = f }
                            lastApkFile = file
                                    dlProgress = null
                                    if (!installApk(context, file)) error = tr("Разрешите установку из DroidStore в открывшейся настройке, затем нажмите «Скачать» ещё раз.")
                                    reload()
                                } catch (e: Exception) {
                                    error = "Не удалось обновить: ${e.message ?: tr("ошибка")}"
                                } finally {
                                    downloading = false
                                }
                            }
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Обновить до $latestName") }
                }
            }
            dlProgress?.let { p -> com.droidstore.app.ui.components.DownloadCard(p) }
            AnimatedButton(
                onClick = {
                    scope.launch {
                        downloading = true
                        message = null
                        error = null
                        try {
                            val file = Api.downloadApk(a.id, context.cacheDir) { f -> dlProgress = f }
                            lastApkFile = file
                            dlProgress = null
                            message = tr("Скачано. Откроется установка.")
                            if (!installApk(context, file)) error = tr("Разрешите установку из DroidStore в открывшейся настройке, затем нажмите «Скачать» ещё раз.")
                            reload()
                        } catch (e: Exception) {
                            error = "Не удалось скачать: ${friendlyError(e)}"
                        } finally {
                            downloading = false
                        }
                    }
                },
                enabled = published && !downloading,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = CircleShape,
            ) {
                Text(
                    when {
                        downloading -> tr("Готовим загрузку...")
                        published -> tr("Скачать APK")
                        else -> "Недоступно: ${STATUS_LABELS[a.status] ?: a.status}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) }
            ErrorText(error)
        }

        // Скриншоты: нажатие открывает просмотр на весь экран
        if (a.screenshotPaths.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(a.screenshotPaths) { index, path ->
                        val isVideo = path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".mov")
                        if (isVideo) {
                            Box(
                                Modifier
                                    .height(340.dp)
                                    .width(220.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                                            .setDataAndType(Uri.parse(Api.imageUrl(path)), "video/*")
                                        context.startActivity(intent)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(tr("Смотреть видео"), style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            RemoteImage(
                                url = Api.imageUrl(path),
                                modifier = Modifier
                                    .height(340.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable { viewer = index },
                                contentScale = ContentScale.FillHeight,
                            )
                        }
                    }
                }
            }
        }

        item {
            Section(tr("Описание")) {
                Text(a.description.ifBlank { a.shortDescription }, style = MaterialTheme.typography.bodyLarge)
            }
        }

        item {
            Section(tr("Версия")) {
                Text("Версия ${a.versionName ?: tr("неуказана")}", style = MaterialTheme.typography.bodyMedium)
                Text("Скачиваний: ${a.downloads}", style = MaterialTheme.typography.bodyMedium)
            }
        }

        item { SecurityNotice(a.securityStatus, a.securityScore, a.securityLimitations) }
        if (a.downloads < 10 || a.ratingCount < 3) {
            item {
                Card(colors = glassCardColors(MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        tr("Мало данных о приложении: скачиваний и оценок пока немного. Оценка безопасности и рейтинг могут быть неточными."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        item {
            Text(
                tr("Приложение создано и загружено разработчиком. Платформа проверяет код автоматически, но не отвечает за действия разработчика и содержимое приложения. Перед установкой проверьте разрешения и отзывы."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Контакты разработчика и политика конфиденциальности
        item {
            Section(tr("Разработчик")) {
                Text(a.studioName ?: "—", style = MaterialTheme.typography.bodyMedium)
                if (a.supportEmail.isNotBlank()) {
                    TextButton(onClick = { openUrl(context, "mailto:${a.supportEmail}") }) { Text("Написать: ${a.supportEmail}") }
                }
                if (a.website.isNotBlank()) {
                    TextButton(onClick = { openUrl(context, a.website) }) { Text(tr("Сайт разработчика")) }
                }
                if (a.privacyPolicyUrl.isNotBlank()) {
                    TextButton(onClick = { openUrl(context, a.privacyPolicyUrl) }) { Text(tr("Политика конфиденциальности")) }
                }
            }
        }

        // Оценка и отзывы
        item {
            Section(tr("Оценки и отзывы")) {
                Text(tr("Ваша оценка"), style = MaterialTheme.typography.titleSmall)
                StarPicker(myStars) { myStars = it }
                OutlinedTextField(
                    value = myComment,
                    onValueChange = { myComment = it },
                    label = { Text(tr("Комментарий (необязательно)")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                AnimatedButton(
                    enabled = myStars in 1..5,
                    onClick = {
                        scope.launch {
                            try {
                                Api.rate(a.id, myStars, myComment.trim(), a.studioId)
                                myComment = ""
                                error = null
                                reload()
                            } catch (e: Exception) {
                                error = "Не удалось сохранить оценку: ${friendlyError(e)}"
                            }
                        }
                    },
                    shape = CircleShape,
                ) { Text(tr("Отправить оценку")) }
            }
        }

        if (reviews.isEmpty()) {
            item { Text(tr("Отзывов пока нет. Будьте первым."), style = MaterialTheme.typography.bodyMedium) }
        }
        items(reviews) { r ->
            Card(colors = glassCardColors(MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        repeat(5) { idx ->
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = if (idx < r.stars) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Text(r.userName.ifBlank { tr("Пользователь") }, style = MaterialTheme.typography.labelLarge)
                    if (r.comment.isNotBlank()) Text(r.comment, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            AnimatedOutlinedButton(onClick = { showReport = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                Text(tr("Пожаловаться на приложение"))
            }
        }
        item { Spacer(Modifier.height(32.dp)) }
    }

    // Полноэкранный просмотр скриншотов
    viewer?.let { start ->
        var index by remember(start) { mutableStateOf(start) }
        Dialog(onDismissRequest = { viewer = null }) {
            Column(
                Modifier.fillMaxSize().background(Color.Black).padding(12.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                RemoteImage(
                    url = Api.imageUrl(a.screenshotPaths[index]),
                    modifier = Modifier.fillMaxWidth().height(520.dp),
                    contentScale = ContentScale.Fit,
                )
                Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AnimatedOutlinedButton(onClick = { if (index > 0) index-- }, enabled = index > 0) { Text(tr("Назад")) }
                    Text("${index + 1} / ${a.screenshotPaths.size}", color = Color.White)
                    AnimatedOutlinedButton(onClick = { if (index < a.screenshotPaths.lastIndex) index++ }, enabled = index < a.screenshotPaths.lastIndex) { Text(tr("Далее")) }
                }
                TextButton(onClick = { viewer = null }) { Text(tr("Закрыть"), color = Color.White) }
            }
        }
    }

    if (showReport) {
        ReportDialog(
            onDismiss = { showReport = false },
            onSend = { reason, text ->
                scope.launch {
                    try {
                        Api.report(a.id, reason, text)
                        message = tr("Жалоба отправлена. Спасибо!")
                    } catch (e: Exception) {
                        error = "Жалоба не отправлена: ${friendlyError(e)}"
                    }
                    showReport = false
                }
            },
        )
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun ReportDialog(onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var reason by remember { mutableStateOf(REPORT_REASONS.first().first) }
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Пожаловаться")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                REPORT_REASONS.forEach { (key, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == key, onClick = { reason = key })
                        Text(label)
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(tr("Опишите проблему")) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { AnimatedButton(enabled = text.isNotBlank(), onClick = { onSend(reason, text.trim()) }) { Text(tr("Отправить")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
    )
}

/** Установка APK. Если Android не разрешает установку из DroidStore, открывает нужную настройку. Возвращает true, если установка запущена. */
private fun installApk(context: Context, file: java.io.File): Boolean {
    if (android.os.Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
        val settings = android.content.Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            android.net.Uri.parse("package:${context.packageName}"),
        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(settings)
        return false
    }
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "com.droidstore.app.fileprovider", file)
    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    return true
}
