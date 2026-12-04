package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.glassCardColors
import kotlinx.coroutines.launch
import org.json.JSONObject

private val EVENT_KINDS = listOf(
    "custom" to "Свой список",
    "top_downloads" to "Самые популярные",
    "top_rated" to "Лучшие по рейтингу",
    "newest" to "Новинки",
    "vote" to "Голосование",
)

/** Создание и удаление событий-подборок. Видно только администратору. */
@Composable
fun EventsAdminTab() {
    val scope = rememberCoroutineScope()
    var events by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("top_downloads") }
    var ids by remember { mutableStateOf("") }
    var options by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var imageUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var videoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val imagePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { imageUri = it }
    val videoPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { videoUri = it }

    fun load() {
        scope.launch {
            try { events = Api.events(); error = null } catch (e: Exception) { error = "Не удалось загрузить события." }
        }
    }
    LaunchedEffect(Unit) { load() }

    // Сезонные шаблоны: одно нажатие заполняет форму, остаётся только нажать «Создать»
    val seasonTemplates = listOf(
        Triple("Лето", "Летняя распродажа", "Лучшие приложения для лета: отдых, путешествия и фото."),
        Triple("Зима", "Зимняя подборка", "Уютные приложения на холодные вечера."),
        Triple("Весна", "Весенний обзор", "Свежие приложения для весеннего обновления телефона."),
        Triple("Осень", "Осенняя подборка", "Полезные приложения для учёбы и работы осенью."),
        Triple("Новый год", "Новогодние приложения", "Праздничные приложения и подарки к Новому году."),
    )

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Сезонные шаблоны"), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    seasonTemplates.forEach { (name, ttl, desc) ->
                        AnimatedFilledTonalButton(onClick = { title = ttl; body = desc; kind = "top_downloads" }, shape = CircleShape) { Text(tr(name)) }
                    }
                }
            }
        }
        item { Text("События и подборки", style = MaterialTheme.typography.headlineSmall) }
        item { Text("Событие появляется в каталоге сверху. Подборки «топ» обновляются сами.", style = MaterialTheme.typography.bodySmall) }
        item { ErrorText(error) }
        item { info?.let { Text(it, style = MaterialTheme.typography.bodyMedium) } }
        item {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название события") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Описание (необязательно)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(onClick = { imagePicker.launch(arrayOf("image/*")) }, shape = CircleShape) {
                        Text(if (imageUri == null) "Добавить фото" else "Фото выбрано")
                    }
                    androidx.compose.material3.OutlinedButton(onClick = { videoPicker.launch(arrayOf("video/*")) }, shape = CircleShape) {
                        Text(if (videoUri == null) "Добавить видео" else "Видео выбрано")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EVENT_KINDS.forEach { (key, label) ->
                        FilterChip(selected = kind == key, onClick = { kind = key }, label = { Text(label) })
                    }
                }
                if (kind == "vote") {
                    OutlinedTextField(
                        value = options,
                        onValueChange = { options = it },
                        label = { Text(tr("Варианты через запятую")) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (kind == "custom") {
                    OutlinedTextField(
                        value = ids,
                        onValueChange = { ids = it },
                        label = { Text("Номера приложений через запятую, например 3, 7, 12") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                AnimatedButton(
                    onClick = {
                        scope.launch {
                            error = null; info = null
                            if (title.isBlank()) { error = "Введите название события."; return@launch }
                            val list = ids.split(",").mapNotNull { it.trim().toIntOrNull() }
                            if (kind == "custom" && list.isEmpty()) { error = "Укажите хотя бы один номер приложения."; return@launch }
                            try {
                                val imagePath = imageUri?.let { uri ->
                                    val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    } ?: throw IllegalStateException("Не удалось прочитать фото")
                                    Api.uploadImage("event", bytes, context.contentResolver.getType(uri) ?: "image/jpeg")
                                }
                                val videoPath = videoUri?.let { uri ->
                                    val bytes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    } ?: throw IllegalStateException("Не удалось прочитать видео")
                                    Api.uploadImage("event", bytes, context.contentResolver.getType(uri) ?: "video/mp4")
                                }
                                Api.createEvent(title, body, kind, if (kind == "custom") list else emptyList(), imagePath, videoPath, options.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                                imageUri = null
                                videoUri = null
                                title = ""; body = ""; ids = ""
                                info = "Событие создано."
                                load()
                            } catch (e: Exception) {
                                error = "Не удалось создать: ${e.message ?: "ошибка"}"
                            }
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Создать событие") }
            }
        }
        item { Text("Активные события (${events.size})", style = MaterialTheme.typography.titleMedium) }
        items(events, key = { it.optLong("id") }) { ev ->
            androidx.compose.material3.Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(ev.optString("title"), style = MaterialTheme.typography.titleMedium)
                    Text(EVENT_KINDS.firstOrNull { it.first == ev.optString("kind") }?.second ?: ev.optString("kind"), style = MaterialTheme.typography.bodySmall)
                    AnimatedOutlinedButton(onClick = {
                        scope.launch {
                            try { Api.setEventActive(ev.optLong("id"), false); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                        }
                    }, shape = CircleShape) { Text(tr("Завершить")) }
                    AnimatedOutlinedButton(onClick = {
                        scope.launch {
                            try { Api.deleteEvent(ev.optLong("id")); load() } catch (e: Exception) { error = "Не удалось удалить: ${e.message ?: "ошибка"}" }
                        }
                    }, shape = CircleShape) { Text("Удалить событие") }
                }
            }
        }
    }
}
