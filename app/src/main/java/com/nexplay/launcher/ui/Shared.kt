package com.nexplay.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.composed
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.nexplay.launcher.data.AppInfo
import com.nexplay.launcher.data.Prefs
import com.nexplay.launcher.tr
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

class AppActions(val open: () -> Unit, val fav: () -> Unit, val info: () -> Unit, val hide: () -> Unit)

data class Details(val version: String, val installed: String, val updated: String)

fun appDetails(ctx: Context, pkg: String): Details {
    val pi = runCatching { ctx.packageManager.getPackageInfo(pkg, 0) }.getOrNull()
    val f = DateFormat.getDateInstance(DateFormat.MEDIUM)
    return Details(
        pi?.versionName ?: "?",
        pi?.let { f.format(Date(it.firstInstallTime)) } ?: "?",
        pi?.let { f.format(Date(it.lastUpdateTime)) } ?: "?",
    )
}

/** Color dominante del icono (ponderado por saturación) para teñir tarjetas y fondos. */
fun dominant(icon: ImageBitmap?): Color {
    val fallback = Color(0xFF3B3B6B)
    if (icon == null) return fallback
    return runCatching {
        val b = Bitmap.createScaledBitmap(icon.asAndroidBitmap(), 8, 8, true)
        var r = 0f; var g = 0f; var bl = 0f; var w = 0f
        for (x in 0 until 8) for (y in 0 until 8) {
            val c = b.getPixel(x, y)
            val a = android.graphics.Color.alpha(c) / 255f
            if (a < 0.5f) continue
            val cr = android.graphics.Color.red(c); val cg = android.graphics.Color.green(c); val cb = android.graphics.Color.blue(c)
            val sat = (maxOf(cr, cg, cb) - minOf(cr, cg, cb)) / 255f
            val wt = a * (0.2f + sat)
            r += cr * wt; g += cg * wt; bl += cb * wt; w += wt
        }
        if (w == 0f) fallback else Color(r / w / 255f * 0.8f, g / w / 255f * 0.8f, bl / w / 255f * 0.8f)
    }.getOrDefault(fallback)
}

fun visibleApps(apps: List<AppInfo>, p: Prefs): List<AppInfo> =
    apps.filter { it.pkg !in p.hidden }.let { if (p.sortAsc) it else it.reversed() }

/** Recientes -> favoritas -> resto (sin duplicados). */
fun homeOrder(vis: List<AppInfo>, p: Prefs): List<AppInfo> {
    val by = vis.associateBy { it.pkg }
    return (p.recents.mapNotNull { by[it] } + vis.filter { it.pkg in p.favs } + vis).distinctBy { it.pkg }
}

enum class LibFilter(val es: String, val en: String) {
    All("Todas", "All"), Favs("Favoritas", "Favorites"), Recents("Recientes", "Recent"),
    Games("Juegos", "Games"), Emus("Emuladores", "Emulators")
}

fun libList(vis: List<AppInfo>, p: Prefs, f: LibFilter): List<AppInfo> = when (f) {
    LibFilter.All -> vis
    LibFilter.Favs -> vis.filter { it.pkg in p.favs }
    LibFilter.Recents -> { val by = vis.associateBy { it.pkg }; p.recents.mapNotNull { by[it] } }
    LibFilter.Games -> vis.filter { it.pkg in p.games }
    LibFilter.Emus -> vis.filter { it.pkg in p.emus }
}

fun kindLabel(p: Prefs, pkg: String, l: String) = when {
    pkg in p.games -> tr(l, "Juego", "Game")
    pkg in p.emus -> tr(l, "Emulador", "Emulator")
    else -> tr(l, "Aplicación", "App")
}

val ProfileColors = listOf(
    Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFF22C55E),
    Color(0xFFF59E0B), Color(0xFFA855F7), Color(0xFF14B8A6),
)

@Composable
fun rememberClock(): String {
    val s by produceState("") {
        while (true) { value = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date()); delay(20_000) }
    }
    return s
}

/** Batería real (nivel, cargando). Sin permisos. Nivel -1 si no se conoce. */
@Composable
fun rememberBatteryState(): Pair<Int, Boolean> {
    val ctx = LocalContext.current
    val st by produceState(Pair(-1, false)) {
        val scope = this
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                i ?: return
                val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val chg = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
                if (l >= 0 && s > 0) scope.value = Pair(l * 100 / s, chg)
            }
        }
        ContextCompat.registerReceiver(ctx, r, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        awaitDispose { ctx.unregisterReceiver(r) }
    }
    return st
}

@Composable
fun rememberBattery(): Int = rememberBatteryState().first

/** true si la conexión activa es Wi-Fi (requiere ACCESS_NETWORK_STATE). */
@Composable
fun rememberWifi(): Boolean {
    val ctx = LocalContext.current
    val st by produceState(false) {
        val scope = this
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(n: Network, c: NetworkCapabilities) {
                scope.value = c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            }
            override fun onLost(n: Network) { scope.value = false }
        }
        val ok = runCatching { cm.registerDefaultNetworkCallback(cb) }.isSuccess
        awaitDispose { if (ok) runCatching { cm.unregisterNetworkCallback(cb) } }
    }
    return st
}

/** Hora separada del indicador AM/PM (vacío en formato 24 h). */
@Composable
fun rememberClockParts(): Pair<String, String> {
    val ctx = LocalContext.current
    val s by produceState(Pair("", "")) {
        while (true) {
            val d = Date()
            value = if (android.text.format.DateFormat.is24HourFormat(ctx))
                Pair(java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(d), "")
            else Pair(java.text.SimpleDateFormat("h:mm", java.util.Locale.getDefault()).format(d),
                java.text.SimpleDateFormat("a", java.util.Locale.getDefault()).format(d).uppercase())
            delay(15_000)
        }
    }
    return s
}

/** Icono en alta resolución del paquete (para el fondo grande); mientras carga usa el icono pequeño. */
@Composable
fun rememberHeroIcon(a: AppInfo?): ImageBitmap? {
    val ctx = LocalContext.current
    val hi by produceState<ImageBitmap?>(null, a?.pkg) {
        value = if (a == null) null else withContext(Dispatchers.Default) {
            runCatching { ctx.packageManager.getApplicationIcon(a.pkg).toBitmap(384, 384).asImageBitmap() }.getOrNull()
        }
    }
    return hi ?: a?.icon
}

@Composable
fun AppMenu(expanded: Boolean, onDismiss: () -> Unit, fav: Boolean, l: String, a: AppActions) {
    DropdownMenu(expanded, onDismiss) {
        DropdownMenuItem(text = { Text(tr(l, "Abrir", "Open")) }, onClick = { onDismiss(); a.open() })
        DropdownMenuItem(
            text = { Text(if (fav) tr(l, "Quitar de favoritos", "Remove from favorites") else tr(l, "Añadir a favoritos", "Add to favorites")) },
            onClick = { onDismiss(); a.fav() })
        DropdownMenuItem(text = { Text(tr(l, "Información", "Information")) }, onClick = { onDismiss(); a.info() })
        DropdownMenuItem(text = { Text(tr(l, "Ocultar", "Hide")) }, onClick = { onDismiss(); a.hide() })
    }
}

@Composable
fun AppInfoDialog(app: AppInfo, p: Prefs, onDismiss: () -> Unit, a: AppActions, onSystem: () -> Unit) {
    val l = p.lang
    val ctx = LocalContext.current
    val d = remember(app.pkg) { appDetails(ctx, app.pkg) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(app.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(kindLabel(p, app.pkg, l) + if (app.pkg in p.favs) "  ★" else "")
                Text(tr(l, "Versión: ", "Version: ") + d.version)
                Text(tr(l, "Instalada: ", "Installed: ") + d.installed)
                Text(tr(l, "Actualizada: ", "Updated: ") + d.updated)
                Text(app.pkg, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Row {
                TextButton({ onDismiss(); a.open() }) { Text(tr(l, "Abrir", "Open")) }
                TextButton({ a.fav() }) { Text(if (app.pkg in p.favs) "★" else "☆") }
                TextButton({ onSystem() }) { Text(tr(l, "Sistema", "System")) }
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(tr(l, "Cerrar", "Close")) } },
    )
}

@Composable
fun FilterRow(cur: LibFilter, l: String, onSel: (LibFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LibFilter.entries.forEach { f -> FilterChip(f == cur, { onSel(f) }, { Text(tr(l, f.es, f.en)) }) }
    }
}

/** Columnas reales que producirá GridCells.Adaptive(cell) con padding 8dp y separación 12dp. */
fun gridCols(width: Dp, cell: Dp): Int = ((width - 16.dp + 12.dp) / (cell + 12.dp)).toInt().coerceAtLeast(1)

@Composable
fun LibraryGrid(
    list: List<AppInfo>, sel: Int, favs: Set<String>, cell: Dp, dark: Boolean, accent: Color,
    state: LazyGridState, modifier: Modifier, onTap: (Int) -> Unit, onLong: (Int) -> Unit,
) {
    LaunchedEffect(sel) {
        val v = state.layoutInfo.visibleItemsInfo
        if (v.isEmpty() || sel < v.first().index || sel > v.last().index) state.animateScrollToItem(sel)
    }
    LazyVerticalGrid(
        GridCells.Adaptive(cell), modifier, state,
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(list, key = { _, a -> a.pkg }) { i, a ->
            GridTile(a, i == sel, a.pkg in favs, dark, accent, { onTap(i) }, { onLong(i) })
        }
    }
}

@Composable
private fun GridTile(a: AppInfo, selected: Boolean, fav: Boolean, dark: Boolean, accent: Color, onTap: () -> Unit, onLong: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1.08f else 1f, tween(160), label = "gs")
    val ring by animateFloatAsState(if (selected) 1f else 0f, tween(160), label = "gr")
    val tint = remember(a.pkg) { dominant(a.icon) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .pointerInput(a.pkg) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(shape)
                .background(Brush.linearGradient(listOf(tint, lerp(tint, Color.Black, 0.45f))))
                .border(3.dp, accent.copy(alpha = ring), shape),
            contentAlignment = Alignment.Center,
        ) {
            a.icon?.let { Image(it, a.label, Modifier.fillMaxSize(0.6f)) }
            if (fav) Text("★", color = Color(0xFFFFD54F), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
        Text(
            a.label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp,
            color = if (dark) Color.White else Color(0xFF2B2B33), modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * Deslizar = avanzar juego por juego: cada [stepPx] de arrastre dispara un paso (+1 al deslizar a la izquierda,
 * -1 a la derecha). Sustituye al scroll libre para que la selección siempre vaya ligada al elemento.
 */
fun Modifier.swipeStep(stepPx: Float, onStep: (Int) -> Unit): Modifier = composed {
    val cb by rememberUpdatedState(onStep)
    pointerInput(stepPx) {
        var acc = 0f
        detectHorizontalDragGestures(onDragStart = { acc = 0f }, onDragEnd = { acc = 0f }, onDragCancel = { acc = 0f }) { change, dx ->
            change.consume()
            acc += dx
            while (acc <= -stepPx) { acc += stepPx; cb(1) }
            while (acc >= stepPx) { acc -= stepPx; cb(-1) }
        }
    }
}
