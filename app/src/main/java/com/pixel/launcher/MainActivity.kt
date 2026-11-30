package com.pixel.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Peach = Color(0xFFFFCDBD)
private val Brown = Color(0xFF3B2925)
private val Bg = Color(0xFF17110F)
data class LaunchApp(val label: String, val packageName: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LauncherApp() }
    }
}

@Composable
fun LauncherApp() {
    val context = LocalContext.current
    var drawer by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var accent by remember { mutableStateOf(Peach) }
    var iconShape by remember { mutableIntStateOf(0) }
    var columns by remember { mutableIntStateOf(4) }
    var dy by remember { mutableFloatStateOf(0f) }

    val apps = remember {
        val pm = context.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL)
            .mapNotNull { r ->
                val a = r.activityInfo ?: return@mapNotNull null
                if (a.packageName == context.packageName) null else LaunchApp(r.loadLabel(pm).toString(), a.packageName)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = accent, background = Bg, surface = Brown, onSurface = Peach)) {
        Box(Modifier.fillMaxSize().background(Bg).pointerInput(drawer, settings) {
            detectDragGestures(onDragEnd = { if (dy < -65) drawer = true else if (dy > 65) drawer = false; dy = 0f },
                onDrag = { c, amount -> c.consume(); dy += amount.y })
        }) {
            when {
                settings -> SettingsPage(accent, iconShape, columns, { accent = it }, { iconShape = it }, { columns = it }, { settings = false })
                drawer -> Column(Modifier.fillMaxSize().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Приложения", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        TextButton(onClick = { drawer = false }) { Text("Назад") }
                    }
                    OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = { Text("Поиск приложений") }, singleLine = true)
                    LazyVerticalGrid(GridCells.Fixed(4), contentPadding = PaddingValues(top = 18.dp)) {
                        items(apps.filter { it.label.contains(search, true) }) { app ->
                            AppIcon(app, accent, iconShape) {
                                context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                            }
                        }
                    }
                }
                else -> HomePage(apps.take(12), accent, iconShape, columns,
                    { drawer = true }, { settings = true }) { app ->
                    context.packageManager.getLaunchIntentForPackage(app.packageName)?.let(context::startActivity)
                }
            }
        }
    }
}

@Composable
fun HomePage(apps: List<LaunchApp>, accent: Color, shape: Int, columns: Int,
             openDrawer: () -> Unit, openSettings: () -> Unit, launch: (LaunchApp) -> Unit) {
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { clock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()); delay(1000) } }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).pointerInput(Unit) {
        detectTapGestures(onLongPress = { openSettings() })
    }, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(58.dp))
        Text(SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date()), color = accent, fontSize = 18.sp)
        Text(clock, color = accent, fontSize = 76.sp, fontWeight = FontWeight.Bold, letterSpacing = (-3).sp)
        Spacer(Modifier.height(34.dp))
        LazyVerticalGrid(GridCells.Fixed(columns), Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(22.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(apps) { AppIcon(it, accent, shape) { launch(it) } }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 26.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = openDrawer) { Icon(Icons.Default.Search, "Приложения", tint = accent) }
            IconButton(onClick = openSettings) { Icon(Icons.Default.Settings, "Настройки", tint = accent) }
        }
    }
}

@Composable
fun AppIcon(app: LaunchApp, accent: Color, shape: Int, click: () -> Unit) {
    val mask = when (shape) {
        1 -> RoundedCornerShape(45)
        2 -> CircleShape
        3 -> RoundedCornerShape(20.dp)
        4 -> RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp, topEnd = 8.dp, bottomEnd = 8.dp)
        else -> RoundedCornerShape(24.dp)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(3.dp)) {
        Surface(onClick = click, modifier = Modifier.size(62.dp), shape = mask, color = Brown) {
            Box(contentAlignment = Alignment.Center) {
                Text(app.label.take(1).uppercase(), color = accent, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(app.label, color = Color.White, fontSize = 11.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
fun SettingsPage(accent: Color, shape: Int, columns: Int, setAccent: (Color) -> Unit,
                 setShape: (Int) -> Unit, setColumns: (Int) -> Unit, back: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Настройки", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = back) { Text("Готово") }
        }
        Spacer(Modifier.height(20.dp))
        Text("Акцентный цвет", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 12.dp)) {
            listOf(Peach, Color(0xFFC9B5FF), Color(0xFFB7E4C7), Color(0xFF9EDCF4)).forEach { c ->
                Surface(onClick = { setAccent(c) }, modifier = Modifier.size(42.dp), shape = CircleShape, color = c) {}
            }
        }
        Text("Форма иконок", fontWeight = FontWeight.Bold)
        listOf("Печенька", "Солнце", "Круг", "Скруглённый квадрат", "Капля").forEachIndexed { i, label ->
            TextButton(onClick = { setShape(i) }) { Text((if (shape == i) "● " else "○ ") + label, color = accent) }
        }
        Text("Колонки: $columns", fontWeight = FontWeight.Bold)
        Row { (3..5).forEach { n -> TextButton(onClick = { setColumns(n) }) { Text("$n", color = accent) } } }
        Text("Удерживай пустое место рабочего стола для настроек.", color = Color.LightGray)
    }
}
