package com.novalock.app

import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val ink = Color(0xFF101827)
private val glass = Color(0x55FFFFFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The panel animates in from the left edge, matching the edge gesture direction.
        overridePendingTransition(0, 0)
        setContent { NovaLockApp(onClose = { finish() }) }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }
}

@Composable
fun NovaLockApp(onClose: () -> Unit) {
    var page by remember { mutableStateOf(false) }
    var use24h by remember { mutableStateOf(true) }
    var showDate by remember { mutableStateOf(true) }
    var glassClock by remember { mutableStateOf(true) }
    var showWidgets by remember { mutableStateOf(true) }
    var clockScale by remember { mutableFloatStateOf(1f) }
    var pin by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(false) }
    var wallpaper by remember { mutableIntStateOf(0) }
    var panelVisible by remember { mutableStateOf(false) }
    var closeRequested by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { panelVisible = true }
    LaunchedEffect(closeRequested) {
        if (closeRequested) {
            panelVisible = false
            delay(420)
            onClose()
        }
    }
    BackHandler(enabled = true) {
        if (page) page = false else if (!closeRequested) closeRequested = true
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB9D7FF), background = ink)) {
        AnimatedVisibility(
            visible = panelVisible,
            enter = slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
            ) + fadeIn(animationSpec = spring(stiffness = 500f)) +
                scaleIn(initialScale = 0.94f, transformOrigin = TransformOrigin(0f, 0.5f),
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)),
            exit = slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 460f)
            ) + fadeOut(animationSpec = spring(stiffness = 500f)) +
                scaleOut(targetScale = 0.94f, transformOrigin = TransformOrigin(0f, 0.5f),
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f))
        ) {
            if (page) {
                SettingsScreen(
                    use24h, { use24h = it }, showDate, { showDate = it },
                    glassClock, { glassClock = it }, showWidgets, { showWidgets = it },
                    clockScale, { clockScale = it }, wallpaper, { wallpaper = it },
                    onBack = { page = false }, onEnableGesture = {
                        val ctx = LocalContext.current
                        ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
                    }
                )
            } else {
                LockPreview(
                    use24h, showDate, glassClock, showWidgets, clockScale, wallpaper,
                    pin, { pin = it }, unlocked, { unlocked = it },
                    onSettings = { page = true }, onWallpaper = { wallpaper = (wallpaper + 1) % 3 },
                    onClose = { if (!closeRequested) closeRequested = true }
                )
            }
        }
    }
}

@Composable
fun LockPreview(
    use24h: Boolean, showDate: Boolean, glassClock: Boolean, showWidgets: Boolean,
    clockScale: Float, wallpaper: Int, pin: String, onPin: (String) -> Unit,
    unlocked: Boolean, onUnlocked: (Boolean) -> Unit, onSettings: () -> Unit, onWallpaper: () -> Unit,
    onClose: () -> Unit
) {
    val backgrounds = listOf(
        listOf(Color(0xFF07152C), Color(0xFF345D78), Color(0xFFB5A7A0)),
        listOf(Color(0xFF251447), Color(0xFF694C8C), Color(0xFFED9D9A)),
        listOf(Color(0xFF071D1C), Color(0xFF176B61), Color(0xFFB4C7A3))
    )
    val now = LocalDateTime.now()
    val time = now.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm a"))
    val date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(backgrounds[wallpaper]))) {
        Row(
            Modifier.align(Alignment.TopStart).padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Закрыть Nova Lock", tint = Color.White)
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(24.dp)) {
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Настройки", tint = Color.White) }
        }
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 58.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(54.dp))
            if (showDate) Text(date.replaceFirstChar { it.uppercase() }, color = Color.White.copy(.8f), fontSize = 15.sp)
            Text(time, color = Color.White, fontSize = (76 * clockScale).sp, fontWeight = FontWeight.Light,
                letterSpacing = (-3).sp)
            if (glassClock) {
                Box(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(28.dp))
                    .background(glass).border(1.dp, Color.White.copy(.25f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 22.dp, vertical = 10.dp)) {
                    Text("ПОНЕДЕЛЬНИК  •  СПОКОЙСТВИЕ", color = Color.White.copy(.9f), fontSize = 10.sp, letterSpacing = 2.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            if (showWidgets) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassTile("ПОГОДА", "18°", "Ясно", Modifier.weight(1f))
                    GlassTile("БАТАРЕЯ", "86%", "Заряд", Modifier.weight(1f))
                }
                Spacer(Modifier.height(22.dp))
            }
            if (!unlocked) {
                Text("Введите PIN-код", color = Color.White.copy(.9f), fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { i ->
                        Box(Modifier.size(11.dp).clip(CircleShape)
                            .background(if (i < pin.length) Color.White else Color.White.copy(.35f)))
                    }
                }
                Spacer(Modifier.height(18.dp))
                val keys = listOf("1","2","3","4","5","6","7","8","9","⌫","0","✓")
                for (row in 0..3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                        for (col in 0..2) {
                            val key = keys[row * 3 + col]
                            Box(Modifier.size(62.dp).clip(CircleShape).background(Color.White.copy(.13f))
                                .clickable {
                                    when (key) {
                                        "⌫" -> onPin(pin.dropLast(1))
                                        "✓" -> if (pin.length >= 4) onUnlocked(true)
                                        else -> if (pin.length < 6) onPin(pin + key)
                                    }
                                }, contentAlignment = Alignment.Center) {
                                Text(key, color = Color.White, fontSize = 23.sp)
                            }
                        }
                    }
                }
                Text("Демо-интерфейс • не защищает устройство", color = Color.White.copy(.65f), fontSize = 11.sp)
            } else {
                Text("Добро пожаловать", color = Color.White, fontSize = 24.sp)
                Text("Это демонстрация собственного экрана блокировки", color = Color.White.copy(.75f), fontSize = 13.sp)
                TextButton(onClick = { onUnlocked(false); onPin("") }) { Text("Вернуться к экрану", color = Color.White) }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(26.dp)) {
                IconButton(onClick = onWallpaper) { Icon(Icons.Default.Wallpaper, "Сменить фон", tint = Color.White) }
                IconButton(onClick = { onPin(""); onUnlocked(false) }) { Icon(Icons.Default.Fingerprint, "Отпечаток (демо)", tint = Color.White) }
            }
        }
    }
}

@Composable
fun GlassTile(title: String, value: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).background(glass)
        .border(1.dp, Color.White.copy(.2f), RoundedCornerShape(22.dp)).padding(16.dp)) {
        Text(title, color = Color.White.copy(.7f), fontSize = 10.sp, letterSpacing = 1.5.sp)
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light)
        Text(subtitle, color = Color.White.copy(.75f), fontSize = 12.sp)
    }
}

@Composable
fun SettingsScreen(
    use24h: Boolean, on24h: (Boolean) -> Unit, showDate: Boolean, onDate: (Boolean) -> Unit,
    glass: Boolean, onGlass: (Boolean) -> Unit, widgets: Boolean, onWidgets: (Boolean) -> Unit,
    scale: Float, onScale: (Float) -> Unit, wallpaper: Int, onWallpaper: (Int) -> Unit,
    onBack: () -> Unit, onEnableGesture: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(ink).padding(22.dp)) {
        TextButton(onClick = onBack) { Text("←  Назад") }
        Text("Настройка Nova Lock", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
        Text("Настрой внешний вид экрана", color = Color.White.copy(.65f))
        Spacer(Modifier.height(24.dp))
        SettingSwitch("24-часовой формат", use24h, on24h)
        SettingSwitch("Показывать дату", showDate, onDate)
        SettingSwitch("Стеклянные часы", glass, onGlass)
        SettingSwitch("Виджеты погоды и батареи", widgets, onWidgets)
        Spacer(Modifier.height(20.dp))
        Text("Размер часов", color = Color.White)
        Slider(value = scale, onValueChange = onScale, valueRange = .75f..1.25f)
        Text("Обои", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Океан", "Сумерки", "Лес").forEachIndexed { index, name ->
                FilterChip(selected = wallpaper == index, onClick = { onWallpaper(index) }, label = { Text(name) })
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Жест с левого края", color = Color.White, fontWeight = FontWeight.SemiBold)
        Text("Проведи вниз от самого левого края экрана, чтобы открыть Nova Lock поверх других приложений. Для этого включи службу в настройках специальных возможностей Android.",
            color = Color.White.copy(.65f), fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onEnableGesture, modifier = Modifier.fillMaxWidth()) { Text("Включить жест в настройках Android") }
        Spacer(Modifier.height(16.dp))
        Text("Важно", color = Color.White, fontWeight = FontWeight.SemiBold)
        Text("Жест открывает демонстрационный экран приложения, но не заменяет защищённый системный экран блокировки Android. PIN и отпечаток в этой версии демонстрационные.",
            color = Color.White.copy(.65f), fontSize = 13.sp)
    }
}

@Composable
fun SettingSwitch(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}
