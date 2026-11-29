package com.example.pixelmaterial

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val icon: Drawable
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PixelLauncherApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelLauncherApp() {
    val context = LocalContext.current
    val pm = context.packageManager
    var apps by remember { mutableStateOf(emptyList<LaunchableApp>()) }
    var drawerOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var settingsOpen by remember { mutableStateOf(false) }

    fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                if (packageName == context.packageName) return@mapNotNull null
                LaunchableApp(
                    label = info.loadLabel(pm).toString(),
                    packageName = packageName,
                    icon = info.loadIcon(pm)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    LaunchedEffect(Unit) { loadApps() }
    BackHandler(enabled = drawerOpen || settingsOpen) {
        if (settingsOpen) settingsOpen = false else {
            drawerOpen = false
            query = ""
        }
    }

    val dynamic = android.os.Build.VERSION.SDK_INT >= 31
    val scheme = if (dynamic) {
        if (androidx.compose.foundation.isSystemInDarkTheme())
            dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (androidx.compose.foundation.isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    }

    MaterialTheme(colorScheme = scheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = scheme.surface) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Soft tonal background inspired by Pixel's Material You surfaces.
                Box(Modifier.fillMaxSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(scheme.primaryContainer.copy(alpha = .72f),
                            scheme.surface, scheme.surface)
                    )
                ))
                if (!drawerOpen) {
                    HomeScreen(
                        apps = apps,
                        onOpenDrawer = { drawerOpen = true },
                        onOpenSettings = { settingsOpen = true },
                        onLaunch = { launchApp(context, it.packageName) }
                    )
                } else {
                    AppDrawer(
                        apps = apps,
                        query = query,
                        onQuery = { query = it },
                        onBack = { drawerOpen = false; query = "" },
                        onLaunch = { launchApp(context, it.packageName) }
                    )
                }
                if (settingsOpen) {
                    SettingsDialog(
                        onDismiss = { settingsOpen = false },
                        appCount = apps.size
                    )
                }
            }
        }
    }
}

@Composable
fun HomeScreen(
    apps: List<LaunchableApp>,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onLaunch: (LaunchableApp) -> Unit
) {
    var time by remember { mutableStateOf(currentTime()) }
    var date by remember { mutableStateOf(currentDate()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = currentTime()
            date = currentDate()
            delay(1000)
        }
    }
    val favorites = apps.take(8)
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Настройки")
            }
        }
        Spacer(Modifier.height(52.dp))
        Text(time, fontSize = 68.sp, fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onSurface, letterSpacing = (-2).sp)
        Text(date.replaceFirstChar { it.uppercase() }, fontSize = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(34.dp))
        SearchPill(onClick = onOpenDrawer)
        Spacer(Modifier.weight(1f))
        if (favorites.isNotEmpty()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp),
                userScrollEnabled = false,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(favorites) { app ->
                    AppTile(app = app, onClick = { onLaunch(app) })
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .88f),
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier.fillMaxWidth().height(76.dp)
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                favorites.take(4).forEach { app ->
                    AppIcon(app, Modifier.size(44.dp).clickable { onLaunch(app) })
                }
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable(onClick = onOpenDrawer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Apps, contentDescription = "Все приложения",
                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
fun SearchPill(onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().height(56.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text("Поиск приложений", color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f), fontSize = 16.sp)
            Text("G", fontSize = 21.sp, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun AppDrawer(
    apps: List<LaunchableApp>,
    query: String,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onLaunch: (LaunchableApp) -> Unit
) {
    val filtered = remember(apps, query) {
        apps.filter { it.label.contains(query, ignoreCase = true) }
    }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Приложения", fontSize = 27.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Закрыть") }
        }
        Spacer(Modifier.height(14.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) Text("Найти приложение…",
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            inner()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("${filtered.size} приложений", color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            contentPadding = PaddingValues(bottom = 20.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                AppTile(app = app, onClick = { onLaunch(app) })
            }
        }
    }
}

@Composable
fun AppTile(app: LaunchableApp, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(app, Modifier.size(54.dp))
        Spacer(Modifier.height(7.dp))
        Text(app.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun AppIcon(app: LaunchableApp, modifier: Modifier = Modifier) {
    val bitmap = remember(app.packageName) { drawableToBitmap(app.icon).asImageBitmap() }
    Image(bitmap = bitmap, contentDescription = app.label, modifier = modifier)
}

fun drawableToBitmap(drawable: Drawable): Bitmap {
    val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
    val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
    val bitmap = Bitmap.createBitmap(width.coerceAtMost(192), height.coerceAtMost(192), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

fun launchApp(context: android.content.Context, app: LaunchableApp) {
    val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
    intent?.let {
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(it)
    }
}

fun currentTime(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
fun currentDate(): String = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())

@Composable
fun SettingsDialog(onDismiss: () -> Unit, appCount: Int) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
        title = { Text("Настройки лаунчера") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Pixel Material Launcher")
                Text("Установлено приложений: $appCount",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Цвета интерфейса автоматически подстраиваются под обои на Android 12 и новее.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Готово") } }
    )
}
