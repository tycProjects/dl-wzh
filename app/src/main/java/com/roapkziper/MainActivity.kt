package com.roapkziper

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.lingala.zip4j.ZipFile
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

private val Bg = Color(0xFF12121A)
private val Panel = Color(0xFF1E1E2E)
private val Purple = Color(0xFF6C5CE7)
private val Lilac = Color(0xFFA29BFE)
private val Muted = Color(0xFFAAA9C1)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppScreen() }
    }
}

@Composable
fun AppScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedName by remember { mutableStateOf("Файл ещё не выбран") }
    var entries by remember { mutableStateOf(listOf<String>()) }
    var status by remember { mutableStateOf("Выберите ZIP или APK для просмотра") }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            selectedName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex != -1) cursor.getString(nameIndex) else "Выбранный файл"
            } ?: "Выбранный файл"
            entries = emptyList()
            status = "Файл выбран. Нажмите «Просмотреть содержимое»."
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Lilac,
            secondary = Purple,
            background = Bg,
            surface = Panel
        )
    ) {
        Column(
            Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(17.dp))
                        .background(Brush.linearGradient(listOf(Purple, Lilac))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Archive, null, tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("ROapkZIPER", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("APK & ZIP WORKSPACE", color = Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                }
                Icon(Icons.Rounded.Android, null, tint = Lilac, modifier = Modifier.size(32.dp))
            }

            Spacer(Modifier.height(28.dp))
            Text("Привет!", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Работа с архивами прямо на телефоне", color = Muted, fontSize = 13.sp)

            Spacer(Modifier.height(22.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Purple, Lilac))).padding(20.dp)
            ) {
                Icon(Icons.Rounded.SwapHoriz, null, tint = Color.White, modifier = Modifier.size(35.dp))
                Spacer(Modifier.height(10.dp))
                Text("ZIP → APK", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                Text("Проверь Android-проект в архиве и подготовь его к сборке.",
                    color = Color.White.copy(alpha = .88f), fontSize = 13.sp)
                Spacer(Modifier.height(14.dp))
                Text("Важно: архив должен содержать исходный Android-проект.",
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(22.dp))
            Text("ИНСТРУМЕНТЫ", color = Muted, fontSize = 11.sp, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolCard("ZIP-менеджер", Icons.Rounded.FolderZip, Modifier.weight(1f))
                ToolCard("APK-файлы", Icons.Rounded.Android, Modifier.weight(1f))
            }

            Spacer(Modifier.height(22.dp))
            Text("РАБОТА С ФАЙЛОМ", color = Muted, fontSize = 11.sp, letterSpacing = 1.4.sp)
            Spacer(Modifier.height(10.dp))
            Surface(
                color = Panel, shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = .06f))
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.InsertDriveFile, null, tint = Lilac)
                        Spacer(Modifier.width(10.dp))
                        Text(selectedName, color = Color.White, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Pill("ВЫБРАТЬ ZIP / APK", true) {
                        picker.launch(arrayOf("application/zip", "application/vnd.android.package-archive", "application/octet-stream"))
                    }
                    Spacer(Modifier.height(9.dp))
                    Pill("ПРОСМОТРЕТЬ СОДЕРЖИМОЕ", false, enabled = selectedUri != null && !busy) {
                        val uri = selectedUri ?: return@Pill
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val temp = File(context.cacheDir, "inspect_${System.currentTimeMillis()}.zip")
                                    context.contentResolver.openInputStream(uri)!!.use { input ->
                                        temp.outputStream().use { output -> input.copyTo(output) }
                                    }
                                    val list = ZipFile(temp).fileHeaders.take(500).map { h ->
                                        (if (h.isDirectory) "📁 " else "📄 ") + h.fileName
                                    }
                                    temp.delete()
                                    list
                                }
                            }
                            entries = result.getOrElse { emptyList() }
                            status = if (result.isSuccess) "Найдено элементов: ${entries.size}" else
                                "Не удалось прочитать архив. Проверьте, что это ZIP/APK."
                            busy = false
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(status, color = Muted, fontSize = 12.sp)
                }
            }

            if (entries.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text("СОДЕРЖИМОЕ АРХИВА", color = Muted, fontSize = 11.sp, letterSpacing = 1.3.sp)
                Spacer(Modifier.height(8.dp))
                Surface(color = Panel, shape = RoundedCornerShape(22.dp)) {
                    LazyColumn(Modifier.heightIn(max = 300.dp).padding(12.dp)) {
                        items(entries) { entry ->
                            Text(entry, color = Color.White, fontSize = 12.sp,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp))
                            HorizontalDivider(color = Color.White.copy(alpha = .06f))
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Surface(color = Panel, shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Что можно собрать?", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("ZIP с Android-проектом: Gradle-файлами, папкой app и AndroidManifest.xml. Обычный архив с картинками или HTML нельзя автоматически превратить в нативный APK без подходящего проекта и компилятора.",
                        color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ToolCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier) {
    Column(modifier.height(112.dp).clip(RoundedCornerShape(25.dp))
        .background(Panel).border(1.dp, Color.White.copy(alpha = .06f), RoundedCornerShape(25.dp))
        .padding(15.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, tint = Lilac, modifier = Modifier.size(29.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun Pill(text: String, gradient: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(32.dp))
            .background(if (gradient) Brush.horizontalGradient(listOf(Purple, Lilac))
                else Brush.horizontalGradient(listOf(Color(0xFF343247), Color(0xFF343247))))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White.copy(alpha = if (enabled) 1f else .4f),
            fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .5.sp)
    }
}
