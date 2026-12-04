package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import com.droidstore.app.ui.components.glassCardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.data.AppForm
import com.droidstore.app.data.AppItem
import com.droidstore.app.data.STATUS_LABELS
import com.droidstore.app.data.Studio
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.SecurityNotice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val EDITOR_CATEGORIES = listOf(
    "tools" to tr("Инструменты"),
    "games" to tr("Игры"),
    "productivity" to tr("Продуктивность"),
    "education" to tr("Образование"),
    "music" to tr("Музыка"),
    "photo" to tr("Фото"),
    "social" to tr("Общение"),
    "finance" to tr("Финансы"),
    "health" to tr("Здоровье"),
    "other" to tr("Другое"),
)

/** Точка входа в DroidStore Studio: создание студии или управление приложениями. */
@Composable
fun StudioScreen(onOpenEditor: (studioId: Int, appId: Int?) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var studios by remember { mutableStateOf<List<Studio>?>(null) }
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var askDelete by remember { mutableStateOf<AppItem?>(null) }
    var hidden by remember { mutableStateOf(setOf<Int>()) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(6000)
            notice = null
        }
    }

    fun reload() {
        scope.launch {
            try {
                val list = Api.myStudios()
                studios = list
                apps = list.firstOrNull()?.let { Api.studioApps(it.id) }.orEmpty()
            } catch (e: Exception) {
                // Ошибка всегда должна быть заполнена, иначе экран останется в состоянии загрузки
                error = "Нет связи с сервером или база не настроена: ${e.message ?: e.javaClass.simpleName}"
            }
        }
    }
    LaunchedEffect(Unit) { reload() }

    val list = studios
    when {
        list == null && error == null -> com.droidstore.app.ui.components.PageSkeleton()
        list == null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("Не удалось загрузить студию."), style = MaterialTheme.typography.titleMedium)
            ErrorText(error)
            AnimatedFilledTonalButton(onClick = { error = null; reload() }) { Text(tr("Повторить")) }
        }
        list.isEmpty() -> CreateStudioForm(onCreated = { reload() })
        else -> {
            val studio = list.first()
            val context = LocalContext.current
            val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                if (uri == null) return@rememberLauncherForActivityResult
                scope.launch {
                    try {
                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                        val bytes = withContext(Dispatchers.IO) {
                            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                ?: throw IllegalStateException(tr("Не удалось прочитать файл"))
                        }
                        Api.setStudioBanner(studio.id, bytes, mime)
                        reload()
                    } catch (e: Exception) {
                        error = "Не удалось загрузить баннер: ${e.message}"
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Шапка студии: крупная цветная карточка с баннером, названием и кнопкой баннера
                item {
                    Card(
                        shape = RoundedCornerShape(40.dp),
                        colors = glassCardColors(MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            studio.bannerPath?.let { path ->
                                com.droidstore.app.ui.components.LiquidGlassImage(
                                    url = Api.imageUrl(path),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                studio.badges.forEach { com.droidstore.app.ui.components.BadgeChip(it) }
                            }
                            Text(
                                studio.name,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                studio.contactEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            androidx.compose.material3.FilledTonalButton(
                                onClick = { bannerPicker.launch(arrayOf("image/*")) },
                                shape = androidx.compose.foundation.shape.CircleShape,
                            ) { Text(if (studio.bannerPath == null) tr("Загрузить баннер") else tr("Сменить баннер")) }
                        }
                    }
                }
                // Главное действие — кнопка-капсула
                item {
                    AnimatedButton(
                        onClick = { onOpenEditor(studio.id, null) },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text(tr("Опубликовать новое приложение"), style = MaterialTheme.typography.titleMedium) }
                }
                item {
                    Text(
                        tr("Приложения студии"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    )
                }
                item { ErrorText(error) }
                notice?.let { msg ->
                    item {
                        Card(shape = RoundedCornerShape(24.dp), colors = glassCardColors(MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                            Text(msg, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                        }
                    }
                }
                if (apps.isEmpty()) {
                    item { Text(tr("Пока нет приложений. Опубликуйте первое."), style = MaterialTheme.typography.bodyMedium) }
                }
                items(apps.size) { i ->
                    val app = apps[i]
                    Card(
                        shape = RoundedCornerShape(32.dp),
                        colors = glassCardColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth().clickable {
                            // Редактировать можно только черновики, отклонённые и с запрошенными изменениями
                            if (app.status in listOf("draft", "changes_requested", "rejected")) onOpenEditor(studio.id, app.id)
                        },
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(app.title, style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            Text(
                                "${STATUS_LABELS[app.status] ?: app.status} · v${app.versionName ?: "—"}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("Скачиваний: ${app.downloads}", style = MaterialTheme.typography.bodySmall)
                            if (app.status == "published" || app.status == "approved") {
                                AnimatedFilledTonalButton(
                                    onClick = { onOpenEditor(studio.id, app.id) },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                ) { Text(tr("Выпустить обновление")) }
                            }
                            if (app.status == "security_scan") {
                                AnimatedOutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                Api.rescan(app.id)
                                                reload()
                                            } catch (e: Exception) {
                                                error = "Проверка не запустилась: ${e.message ?: tr("неизвестнаяошибка")}"
                                            }
                                        }
                                    },
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                ) { Text(tr("Повторить проверку")) }
                            }
                            if (app.status == "changes_requested" || app.status == "rejected") {
                                Text(tr("Нажмите, чтобы отредактировать"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            if (app.securityStatus != null) SecurityNotice(app.securityStatus, app.securityScore, app.securityLimitations)
                            if (app.status != "published") {
                                com.droidstore.app.ui.components.HoldButton(text = tr("Удерживайте, чтобы удалить")) { askDelete = app }
                            }
                        }
                    }
                }
            }
        }
    }

    askDelete?.let { app ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askDelete = null },
            title = { Text("Удалить «${app.title}»?") },
            text = { Text(tr("Приложение и все его загруженные версии будут удалены. Это нельзя отменить.")) },
            confirmButton = {
                AnimatedButton(onClick = {
                    askDelete = null
                    hidden = hidden + app.id
                    scope.launch {
                        delay(350)
                        try {
                            Api.deleteApp(app.id)
                            notice = "Приложение «${app.title}» удалено"
                            android.widget.Toast.makeText(context, "Приложение «${app.title}» удалено", android.widget.Toast.LENGTH_LONG).show()
                            reload()
                        } catch (e: Exception) {
                            error = "Не удалось удалить: ${e.message ?: tr("неизвестнаяошибка")}"
                        } finally {
                            hidden = hidden - app.id
                        }
                    }
                }) { Text(tr("Удалить")) }
            },
            dismissButton = { TextButton(onClick = { askDelete = null }) { Text(tr("Отмена")) } },
        )
    }

}

@Composable
private fun CreateStudioForm(onCreated: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var website by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(tr("Создание студии"), style = MaterialTheme.typography.headlineSmall)
        Text(
            tr("Студия нужна, чтобы публиковать приложения. Галочки Verified выдаёт администрация после проверки."),
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(name, { name = it }, label = { Text(tr("Название студии")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text(tr("Описание")) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(email, { email = it }, label = { Text(tr("Контактный email")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(website, { website = it }, label = { Text(tr("Сайт (необязательно)")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        ErrorText(error)
        AnimatedButton(
            enabled = !busy && name.isNotBlank() && email.isNotBlank(),
            onClick = {
                scope.launch {
                    busy = true
                    try {
                        Api.createStudio(name.trim(), description.trim(), email.trim(), website.trim())
                        onCreated()
                    } catch (e: Exception) {
                        error = "Не удалось создать студию: ${e.message}"
                    } finally {
                        busy = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (busy) tr("Создаём...") else tr("Создать студию")) }
    }
}

/** Редактор приложения: метаданные, APK, иконка, скриншоты и отправка на модерацию. */
@Composable
fun AppEditorScreen(studioId: Int, appId: Int?, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var packageName by remember { mutableStateOf("") }
    var shortDescription by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("tools") }
    var website by remember { mutableStateOf("") }
    var supportEmail by remember { mutableStateOf("") }
    var privacyUrl by remember { mutableStateOf("") }
    var versionName by remember { mutableStateOf("1.0") }
    var versionCode by remember { mutableStateOf("1") }
    var releaseNotes by remember { mutableStateOf("") }
    var apkUri by remember { mutableStateOf<Uri?>(null) }
    var iconUri by remember { mutableStateOf<Uri?>(null) }
    var bannerUri by remember { mutableStateOf<Uri?>(null) }
    var shotUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var status by remember { mutableStateOf(tr("Черновик")) }
    var progress by remember { mutableStateOf<String?>(null) }
    var stage by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var currentId by remember { mutableStateOf(appId) }
    var beta by remember { mutableStateOf(false) }

    // Загрузка существующего приложения для редактирования
    LaunchedEffect(appId) {
        if (appId != null) {
            try {
                val a = Api.appDetail(appId)
                title = a.title
                packageName = a.packageName
                shortDescription = a.shortDescription
                description = a.description
                category = a.category
                supportEmail = a.supportEmail
                privacyUrl = a.privacyPolicyUrl
                beta = a.isBeta
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { apkUri = it }
    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { iconUri = it }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { bannerUri = it }
    val shotPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { shotUris = (shotUris + it).distinct().take(20) }

    fun readBytes(uri: Uri): ByteArray =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException(tr("Не удалось прочитать файл"))

    fun mimeOf(uri: Uri): String = context.contentResolver.getType(uri) ?: "image/png"

    fun publish() {
        scope.launch {
            error = null
            try {
                val form = AppForm(
                    packageName.trim(), title.trim(), shortDescription.trim(), description.trim(),
                    category, website.trim(), supportEmail.trim(), privacyUrl.trim(), isBeta = beta,
                )
                if (apkUri == null && currentId == null) throw IllegalStateException(tr("Выберите APK-файл"))

                progress = tr("Сохраняем карточку приложения...")
                stage = 0
                val id = currentId ?: Api.createApp(studioId, form).id.also { currentId = it }

                apkUri?.let { uri ->
                    progress = tr("Загружаем APK...")
                    stage = 1
                    val bytes = withContext(Dispatchers.IO) { readBytes(uri) }
                    Api.uploadApk(id, bytes, versionCode.toIntOrNull() ?: 1, versionName.trim(), releaseNotes.trim()) { f ->
                        progress = "Загружаем APK... ${(f * 100).toInt()}%"
                    }
                }

                var bannerPath: String? = null
                bannerUri?.let { uri ->
                    progress = tr("Загружаем баннер...")
                    val bytes = withContext(Dispatchers.IO) { readBytes(uri) }
                    bannerPath = Api.uploadImage("banner", bytes, mimeOf(uri))
                }

                var iconPath: String? = null
                iconUri?.let { uri ->
                    progress = tr("Загружаем иконку...")
                    val bytes = withContext(Dispatchers.IO) { readBytes(uri) }
                    iconPath = Api.uploadImage("icon", bytes, mimeOf(uri))
                }

                val shotPaths = mutableListOf<String>()
                shotUris.forEachIndexed { i, uri ->
                    progress = "Загружаем файл ${i + 1} из ${shotUris.size}..."
                    val bytes = withContext(Dispatchers.IO) { readBytes(uri) }
                    shotPaths += Api.uploadImage("screenshot", bytes, mimeOf(uri))
                }

                progress = tr("Сохраняем...")
                val current = Api.appDetail(id)
                Api.updateApp(
                    id, form,
                    iconPath ?: current.iconPath,
                    if (shotPaths.isNotEmpty()) shotPaths else current.screenshotPaths,
                    bannerPath ?: current.bannerPath,
                )

                progress = tr("Отправляем на проверку...")
                stage = 2
                Api.submit(id)
                status = STATUS_LABELS["security_scan"] ?: tr("Проверка кода")
                progress = null
                onDone()
            } catch (e: Exception) {
                progress = null
                error = "Ошибка: ${e.message ?: tr("неизвестнаяошибка")}"
            }
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (appId == null) tr("Новое приложение") else tr("Выпуск обновления"), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(title, { title = it }, label = { Text(tr("Название")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(packageName, { packageName = it }, label = { Text("Package name, например com.studio.app") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(shortDescription, { shortDescription = it }, label = { Text(tr("Краткое описание")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text(tr("Полное описание")) }, modifier = Modifier.fillMaxWidth())

        Text(tr("Категория"), style = MaterialTheme.typography.labelLarge)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EDITOR_CATEGORIES.forEach { (key, label) ->
                FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label) })
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Checkbox(checked = beta, onCheckedChange = { beta = it })
            Text(tr("Бета-версия (пользователи увидят отметку «Бета»)"), style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedTextField(website, { website = it }, label = { Text(tr("Сайт")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(supportEmail, { supportEmail = it }, label = { Text("Email поддержки") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(privacyUrl, { privacyUrl = it }, label = { Text(tr("Ссылка на политику конфиденциальности")) }, singleLine = true, modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(versionName, { versionName = it }, label = { Text(tr("Версия")) }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(versionCode, { versionCode = it }, label = { Text(tr("Номер версии")) }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(releaseNotes, { releaseNotes = it }, label = { Text(tr("Что нового")) }, modifier = Modifier.fillMaxWidth())

        com.droidstore.app.ui.motion.FileDropZone(
            title = if (apkUri == null) tr("Загрузите APK") else "APK выбран",
            hint = if (apkUri == null) tr("Нажмите, чтобы выбрать файл. До 150 МБ.") else tr("Нажмите, чтобы выбрать другой файл."),
            onPick = { apkPicker.launch(arrayOf("*/*")) },
            progress = null,
        )
        AnimatedOutlinedButton(onClick = { bannerPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (bannerUri == null) tr("Выбрать баннер приложения") else tr("Баннер выбран"))
        }
        AnimatedOutlinedButton(onClick = { iconPicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text(if (iconUri == null) tr("Выбрать иконку") else tr("Иконка выбрана"))
        }
        Text(tr("Скриншоты и видео (до 20). Можно выбрать сразу несколько."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedFilledTonalButton(onClick = { shotPicker.launch(arrayOf("image/*", "video/*")) }, shape = androidx.compose.foundation.shape.CircleShape) {
                Text(if (shotUris.isEmpty()) tr("Добавить фото или видео") else tr("Добавить ещё"))
            }
            if (shotUris.isNotEmpty()) {
                TextButton(onClick = { shotUris = emptyList() }) { Text("Очистить (${shotUris.size})") }
            }
        }
        shotUris.forEachIndexed { i, uri ->
            val isVideo = (context.contentResolver.getType(uri) ?: "").startsWith("video")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${i + 1}. ${if (isVideo) tr("Видео") else tr("Фото")}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { shotUris = shotUris.filterIndexed { idx, _ -> idx != i } }) { Text(tr("Убрать")) }
            }
        }

        progress?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        ErrorText(error)
        AnimatedButton(
            enabled = progress == null && title.isNotBlank() && packageName.isNotBlank(),
            onClick = { publish() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(tr("Отправить на модерацию")) }
        Text("Статус: $status", style = MaterialTheme.typography.bodySmall)
        AnimatedOutlinedButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(tr("Назад")) }
    }

    if (progress != null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}) {
            androidx.compose.material3.Card(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(36.dp),
                colors = glassCardColors(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    com.droidstore.app.ui.motion.StepProgress(
                        steps = listOf(tr("Карточка"), "APK", tr("Проверка"), tr("Готово")),
                        current = stage,
                        onBack = {},
                        onNext = {},
                        showButtons = false,
                    )
                    Text(progress.orEmpty(), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 20.dp))
                }
            }
        }
    }
}
