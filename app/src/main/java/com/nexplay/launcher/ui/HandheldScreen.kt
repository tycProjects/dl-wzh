package com.nexplay.launcher.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.*

private val Ink = Color(0xFF2B2B33)
private val ScreenBg = Color(0xFFEBEBED)
private class BarItem(val id: String, val color: Color, val es: String, val en: String)
private val BAR = listOf(
    BarItem("home", Color(0xFFE8394A), "Inicio NEXPLAY", "NEXPLAY home"),
    BarItem("web", Color(0xFFF28A1E), "Chrome", "Chrome"),
    BarItem("news", Color(0xFF3DB04A), "Novedades", "News"),
    BarItem("store", Color(0xFFE5443B), "Google Play", "Google Play"),
    BarItem("library", Color(0xFF3F5FB5), "Biblioteca", "Library"),
    BarItem("favs", Color(0xFF22A8C8), "Favoritos", "Favorites"),
    BarItem("pads", Color(0xFF8A8A92), "Mandos", "Controllers"),
    BarItem("sites", Color(0xFF8A8A92), "Sitios guardados", "Saved sites"),
    BarItem("settings", Color(0xFF8A8A92), "Ajustes", "Settings"),
    BarItem("power", Color(0xFF8A8A92), "Modo Android", "Android mode"),
)
private enum class HView { Home, Library, News, Sites }

/**
 * MODO PORTÁTIL (distribución de consola híbrida, recursos originales):
 *  - Fondo gris claro; arriba-izquierda los perfiles; arriba-derecha hora, Wi-Fi y batería reales.
 *  - Una fila de tarjetas cuadradas (con huecos vacíos si hay pocas apps) con anillo pulsante en la seleccionada.
 *  - Barra inferior en forma de píldora con 10 accesos redondos; el seleccionado crece, lleva anillo y su nombre debajo.
 *  - Esquina inferior: marca NEXPLAY y pista "A OK".
 * Mando: cruceta/stick, A aceptar, B volver, Y/Menú opciones, X info, L1/R1 cambia de perfil.
 * Táctil: tocar abre; pulsación larga = opciones.
 */
@Composable
fun HandheldScreen(vm: MainVM, p: Prefs) {
    val acc = LocalAccent.current
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = acc.first, onPrimary = Color.White, secondary = acc.second,
            background = ScreenBg, surface = Color(0xFFF7F7FA), onSurface = Ink, onBackground = Ink,
        )
    ) { HandheldContent(vm, p) }
}

@Composable
private fun HandheldContent(vm: MainVM, p: Prefs) {
    val ctx = LocalContext.current
    val l = p.lang
    val accent = LocalAccent.current.first
    val apps by vm.apps.collectAsState()
    var view by remember { mutableStateOf(HView.Home) }
    var filter by remember { mutableStateOf(LibFilter.All) }
    var libSel by remember { mutableIntStateOf(0) }
    var info by remember { mutableStateOf<AppInfo?>(null) }
    var menu by remember { mutableStateOf(false) }
    var editIdx by remember { mutableStateOf<Int?>(null) }

    val vis = remember(apps, p.hidden, p.sortAsc) { visibleApps(apps, p) }
    val items = remember(vis, p.recents, p.favs) { homeOrder(vis, p).take(30) }
    val lib = remember(vis, p, filter) { libList(vis, p, filter) }
    LaunchedEffect(items.size) {
        vm.hTi = vm.hTi.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        if (items.isEmpty()) vm.hRow = 1
    }
    LaunchedEffect(lib.size) { libSel = libSel.coerceIn(0, (lib.size - 1).coerceAtLeast(0)) }

    val focus = remember { FocusRequester() }
    LaunchedEffect(info, menu, editIdx, view) { if (info == null && editIdx == null) runCatching { focus.requestFocus() } }
    BackHandler(enabled = view != HView.Home) { view = HView.Home; Sfx.back() }

    fun actionsFor(a: AppInfo) = AppActions(
        open = { Sfx.ok(); vm.launchApp(ctx, a.pkg, l) },
        fav = { vm.toggle(SetKey.FAVS, a.pkg) },
        info = { info = a },
        hide = { vm.toggle(SetKey.HIDDEN, a.pkg) },
    )
    fun runBar(id: String) {
        Sfx.ok()
        when (id) {
            "home" -> vm.screen = Screen.Home
            "web" -> openChrome(ctx, l)
            "news" -> view = HView.News
            "store" -> openPlay(ctx, l)
            "library" -> { filter = LibFilter.All; libSel = 0; view = HView.Library }
            "favs" -> { filter = LibFilter.Favs; libSel = 0; view = HView.Library }
            "pads" -> runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                .onFailure { toast(ctx, tr(l, "No se pudo abrir Bluetooth", "Could not open Bluetooth")) }
            "sites" -> view = HView.Sites
            "settings" -> vm.goSettings()
            "power" -> vm.screen = Screen.Android
        }
    }
    fun cycleProfile(d: Int) {
        val n = (p.profileIdx + d).mod(p.profiles.size)
        if (n != p.profileIdx) { vm.setProfiles(p.profiles, n); Sfx.tab() }
    }
    fun moveH(d: Int) {
        if (vm.hRow == 0) {
            if (items.isEmpty()) return
            val n = (vm.hTi + d).coerceIn(0, items.lastIndex)
            if (n != vm.hTi) { vm.hTi = n; Sfx.move() }
        } else {
            val n = (vm.hBi + d).coerceIn(0, BAR.lastIndex)
            if (n != vm.hBi) { vm.hBi = n; Sfx.move() }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val W = maxWidth
        val H = maxHeight
        val cols = gridCols(W, 110.dp)
        fun libMove(d: Int) {
            if (lib.isEmpty()) return
            val n = (libSel + d).coerceIn(0, lib.size - 1)
            if (n != libSel) { libSel = n; Sfx.move() }
        }

        Box(
            Modifier.fillMaxSize()
                .onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (e.key) {
                        Key.DirectionRight -> { if (view == HView.Library) libMove(1) else if (view == HView.Home) moveH(1); true }
                        Key.DirectionLeft -> { if (view == HView.Library) libMove(-1) else if (view == HView.Home) moveH(-1); true }
                        Key.DirectionDown -> {
                            if (view == HView.Library) libMove(cols)
                            else if (view == HView.Home && vm.hRow == 0) { vm.hRow = 1; Sfx.move() }
                            true
                        }
                        Key.DirectionUp -> {
                            if (view == HView.Library) libMove(-cols)
                            else if (view == HView.Home && vm.hRow == 1 && items.isNotEmpty()) { vm.hRow = 0; Sfx.move() }
                            true
                        }
                        Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.ButtonA -> {
                            when (view) {
                                HView.Home -> if (vm.hRow == 1) runBar(BAR[vm.hBi].id) else items.getOrNull(vm.hTi)?.let { actionsFor(it).open() }
                                HView.Library -> lib.getOrNull(libSel)?.let { actionsFor(it).open() }
                                else -> {}
                            }
                            true
                        }
                        Key.ButtonY, Key.Menu -> {
                            if ((view == HView.Library && lib.isNotEmpty()) || (view == HView.Home && vm.hRow == 0 && items.isNotEmpty())) menu = true
                            true
                        }
                        Key.ButtonX -> {
                            (if (view == HView.Library) lib.getOrNull(libSel) else if (vm.hRow == 0) items.getOrNull(vm.hTi) else null)?.let { info = it }
                            true
                        }
                        // L1/R1: juego anterior / siguiente (igual que las flechas). L2/R2: cambiar de perfil
                        Key.ButtonR1 -> { if (view == HView.Library) libMove(1) else if (view == HView.Home) moveH(1); true }
                        Key.ButtonL1 -> { if (view == HView.Library) libMove(-1) else if (view == HView.Home) moveH(-1); true }
                        Key.ButtonR2 -> { cycleProfile(1); true }
                        Key.ButtonL2 -> { cycleProfile(-1); true }
                        Key.ButtonB, Key.Escape -> { Sfx.back(); if (view != HView.Home) view = HView.Home else vm.screen = Screen.Home; true }
                        else -> false
                    }
                }
                .focusRequester(focus).focusable()
        ) {
            Box(Modifier.fillMaxSize().background(ScreenBg.copy(alpha = if (p.bg == null) 1f else 0.82f)))

            AnimatedContent(
                view,
                transitionSpec = { (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 24 }) togetherWith fadeOut(tween(120)) },
                label = "hview",
            ) { v ->
                // Columna: barra superior / contenido / pie. Cada zona tiene su hueco, nada se superpone.
                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                    HTopBar(vm, p, accent, W, H) { editIdx = it }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (v) {
                            HView.Home -> {
                                val density = LocalDensity.current
                                val tile = minOf(W * 0.2f, H * 0.28f)
                                val gapH = W * 0.018f
                                val stepPx = with(density) { (tile + gapH).toPx() }
                                val barH = maxOf(H * 0.13f, 48.dp)
                                val barW = W * 0.65f
                                val barStepPx = with(density) { (barW / BAR.size).toPx() }
                                val slots: List<AppInfo?> = items + List((5 - items.size).coerceAtLeast(0)) { null }
                                val ls = rememberLazyListState()
                                LaunchedEffect(vm.hTi) { ls.animateScrollToItem((vm.hTi - 2).coerceAtLeast(0)) }
                                Column(Modifier.fillMaxSize()) {
                                    Spacer(Modifier.weight(0.35f))
                                    // Fila de tarjetas: deslizar/flechas/L1-R1 = juego por juego
                                    Box(Modifier.fillMaxWidth().height(tile + 24.dp).swipeStep(stepPx) { d -> vm.hRow = 0; moveH(d) }) {
                                        LazyRow(
                                            state = ls, userScrollEnabled = false, modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(start = W * 0.082f, end = W * 0.1f, top = 12.dp, bottom = 12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(gapH),
                                        ) {
                                            itemsIndexed(slots, key = { i, a -> a?.pkg ?: "empty$i" }) { i, a ->
                                                HTile(a, a != null && i == vm.hTi && vm.hRow == 0, tile, accent, a != null && a.pkg in p.favs,
                                                    menuOpen = menu && a != null && i == vm.hTi && vm.hRow == 0 && view == HView.Home,
                                                    onDismissMenu = { menu = false }, p = p, l = l,
                                                    actions = a?.let { actionsFor(it) },
                                                    onTap = { if (a != null) { vm.hRow = 0; vm.hTi = i; actionsFor(a).open() } },
                                                    onLong = { if (a != null) { vm.hRow = 0; vm.hTi = i; menu = true } })
                                            }
                                        }
                                    }
                                    Box(Modifier.fillMaxWidth().height(30.dp).padding(start = W * 0.082f), contentAlignment = Alignment.CenterStart) {
                                        items.getOrNull(vm.hTi)?.let { a ->
                                            if (vm.hRow == 0) Text(
                                                a.label, color = Ink, fontSize = (H.value * 0.04f).sp, fontWeight = FontWeight.SemiBold,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = W * 0.6f),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.weight(0.65f))
                                    // Barra inferior en píldora
                                    Row(
                                        Modifier.align(Alignment.CenterHorizontally).width(barW).height(barH)
                                            .swipeStep(barStepPx) { d -> vm.hRow = 1; moveH(d) }
                                            .shadow(1.dp, RoundedCornerShape(50)).background(Color(0xFFF6F6F8), RoundedCornerShape(50)),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        BAR.forEachIndexed { i, b ->
                                            Box(
                                                Modifier.weight(1f).fillMaxHeight().pointerInput(i) { detectTapGestures { vm.hBi = i; vm.hRow = 1; runBar(b.id) } },
                                                contentAlignment = Alignment.Center,
                                            ) { BarIcon(b, vm.hRow == 1 && i == vm.hBi, barH) }
                                        }
                                    }
                                    Box(Modifier.fillMaxWidth().height(28.dp)) {
                                        if (vm.hRow == 1) {
                                            val cx = (W - barW) / 2 + barW * ((vm.hBi + 0.5f) / BAR.size)
                                            val b = BAR[vm.hBi]
                                            Text(
                                                tr(l, b.es, b.en), color = Color(0xFF2D6CDF), fontSize = (H.value * 0.034f).sp, textAlign = TextAlign.Center,
                                                maxLines = 1, modifier = Modifier.offset(x = cx - 110.dp, y = 6.dp).width(220.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            HView.Library -> Column(Modifier.fillMaxSize().padding(horizontal = W * 0.04f)) {
                                val gs = rememberLazyGridState()
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Text(tr(l, "Biblioteca", "Library"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    FilterRow(filter, l) { filter = it; libSel = 0; Sfx.tab() }
                                }
                                if (lib.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Text(tr(l, "No hay elementos en este filtro.", "Nothing in this filter."), color = Ink)
                                } else LibraryGrid(
                                    lib, libSel, p.favs, 110.dp, false, accent, gs, Modifier.weight(1f),
                                    onTap = { i -> if (i == libSel) actionsFor(lib[i]).open() else { libSel = i; Sfx.move() } },
                                    onLong = { i -> libSel = i; menu = true },
                                )
                                lib.getOrNull(libSel)?.let { cur ->
                                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Column(Modifier.weight(1f)) {
                                            Text(cur.label, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(kindLabel(p, cur.pkg, l) + if (cur.pkg in p.favs) "  ★" else "", color = Ink.copy(alpha = 0.7f), fontSize = 13.sp)
                                        }
                                        Button({ actionsFor(cur).open() }) { Text(tr(l, "Abrir", "Open")) }
                                        Box {
                                            OutlinedButton({ menu = true }) { Text(tr(l, "Opciones", "Options")) }
                                            AppMenu(menu && view == HView.Library, { menu = false }, cur.pkg in p.favs, l, actionsFor(cur))
                                        }
                                        TextButton({ info = cur }) { Text(tr(l, "Info", "Info")) }
                                    }
                                }
                            }
                            HView.News -> NewsPanel(p, apps.size, W, H)
                            HView.Sites -> SitesPanel(vm, p, W, H)
                        }
                    }
                    // Pie: marca y pista de botones
                    Row(Modifier.fillMaxWidth().padding(horizontal = W * 0.04f, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        HandheldGlyph(30.dp)
                        Text(" NEXPLAY", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 2.sp)
                        Spacer(Modifier.weight(1f))
                        if (v != HView.Home) { KeyHint("B", tr(l, "Atrás", "Back")); Spacer(Modifier.width(16.dp)) }
                        KeyHint("A", "OK")
                    }
                }
            }
        }
    }

    info?.let { a -> AppInfoDialog(a, p, { info = null }, actionsFor(a), { openAppInfo(ctx, a.pkg) }) }
    editIdx?.let { idx ->
        ProfileDialog(
            initial = p.profiles.getOrNull(idx), l = l, canDelete = idx >= 0 && p.profiles.size > 1,
            onDismiss = { editIdx = null },
            onDelete = {
                val nl = p.profiles.filterIndexed { i, _ -> i != idx }
                vm.setProfiles(nl, p.profileIdx.coerceAtMost(nl.lastIndex)); editIdx = null
            },
            onSave = { pr ->
                if (idx < 0) vm.setProfiles(p.profiles + pr, p.profiles.size)
                else vm.setProfiles(p.profiles.mapIndexed { i, o -> if (i == idx) pr else o }, p.profileIdx)
                editIdx = null
            },
        )
    }
}

@Composable
private fun KeyHint(key: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Ink), contentAlignment = Alignment.Center) {
            Text(key, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Text("  $text", color = Ink, fontSize = 15.sp)
    }
}

@Composable
private fun HTopBar(vm: MainVM, p: Prefs, accent: Color, W: Dp, H: Dp, onEdit: (Int) -> Unit) {
    val (time, ampm) = rememberClockParts()
    val (bat, charging) = rememberBatteryState()
    val wifi = rememberWifi()
    val sel = p.profileIdx.coerceIn(0, p.profiles.lastIndex)
    val av = maxOf(34.dp, H * 0.082f)
    Row(Modifier.padding(start = W * 0.04f, top = H * 0.055f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        p.profiles.forEachIndexed { i, pr ->
            val s = i == sel
            val ring by animateFloatAsState(if (s) 1f else 0f, tween(150), label = "pring")
            Box(
                Modifier.padding(end = 12.dp).size(av).clip(CircleShape)
                    .background(ProfileColors[pr.color.coerceIn(0, ProfileColors.lastIndex)])
                    .border(3.dp, accent.copy(alpha = ring), CircleShape)
                    .pointerInput(i) { detectTapGestures(onTap = { vm.setProfiles(p.profiles, i); Sfx.tab() }, onLongPress = { onEdit(i) }) },
                contentAlignment = Alignment.Center,
            ) { Text(pr.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
        }
        if (p.profiles.size < 4) Box(
            Modifier.size(av * 0.8f).clip(CircleShape).background(Color(0x22000000)).pointerInput(Unit) { detectTapGestures { onEdit(-1) } },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Default.Add, null, tint = Ink) }
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(end = W * 0.05f), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString { append(time); if (ampm.isNotEmpty()) withStyle(SpanStyle(fontSize = 13.sp)) { append(" $ampm") } },
                color = Ink, fontSize = (H.value * 0.048f).sp, fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(16.dp))
            WifiGlyph(22.dp, if (wifi) Ink else Ink.copy(alpha = 0.25f))
            if (bat >= 0) {
                Spacer(Modifier.width(14.dp))
                Text(
                    buildAnnotatedString { append("$bat"); withStyle(SpanStyle(fontSize = 13.sp)) { append("%") } },
                    color = Ink, fontSize = (H.value * 0.044f).sp, fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.width(8.dp))
                BatteryGlyph(bat, charging, 28.dp, Ink)
            }
        }
    }
}

@Composable
private fun PulseRing(accent: Color, shape: Shape, width: Dp = 4.dp) {
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse), label = "pa")
    Box(Modifier.fillMaxSize().border(width, accent.copy(alpha = a), shape))
}

@Composable
private fun HTile(
    a: AppInfo?, selected: Boolean, size: Dp, accent: Color, fav: Boolean,
    menuOpen: Boolean, onDismissMenu: () -> Unit, p: Prefs, l: String, actions: AppActions?,
    onTap: () -> Unit, onLong: () -> Unit,
) {
    val scale by animateFloatAsState(if (selected) 1.06f else 1f, tween(130), label = "hs")
    val elev by animateDpAsState(if (selected) 12.dp else 2.dp, tween(130), label = "he")
    val shape = RoundedCornerShape(10.dp)
    val tint = remember(a?.pkg) { dominant(a?.icon) }
    Box {
        Box(
            Modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.shadow(elev, shape)
                .background(if (a == null) Color(0xFFF5F5F7) else tint, shape)
                .pointerInput(a?.pkg) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) },
            contentAlignment = Alignment.Center,
        ) {
            if (a != null) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x44000000))), shape))
                a.icon?.let { Image(it, a.label, Modifier.fillMaxSize(0.62f)) }
                if (fav) Text("★", color = Color(0xFFFFD54F), modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
            if (selected) PulseRing(accent, shape)
        }
        if (a != null && actions != null) AppMenu(menuOpen, onDismissMenu, a.pkg in p.favs, l, actions)
    }
}

@Composable
private fun BarIcon(b: BarItem, selected: Boolean, barH: Dp) {
    val sz by animateDpAsState(if (selected) barH * 0.92f else barH * 0.6f, tween(130), label = "bi")
    val isHome = b.id == "home"
    Box(
        Modifier.size(sz).then(
            if (isHome) Modifier.background(b.color, CircleShape)
            else if (selected) Modifier.shadow(5.dp, CircleShape).background(Color.White, CircleShape)
            else Modifier
        ),
        contentAlignment = Alignment.Center,
    ) {
        BarGlyph(b.id, sz * (if (isHome) 0.72f else if (selected) 0.56f else 0.82f), if (isHome) Color.White else b.color)
        if (selected) Box(
            Modifier.fillMaxSize().border(3.dp, Brush.sweepGradient(listOf(Color(0xFF3B82F6), Color(0xFFEF4444), Color(0xFF3B82F6))), CircleShape)
        )
    }
}

@Composable
private fun NewsPanel(p: Prefs, appCount: Int, W: Dp, H: Dp) {
    val l = p.lang
    val ctx = LocalContext.current
    val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
    val lines = listOf(
        tr(l, "NEXPLAY versión $ver", "NEXPLAY version $ver"),
        tr(l, "$appCount aplicaciones instaladas detectadas", "$appCount installed apps detected"),
        tr(l, "${p.favs.size} favoritos · ${p.recents.size} recientes", "${p.favs.size} favorites · ${p.recents.size} recent"),
        tr(l, "${p.games.size} juegos y ${p.emus.size} emuladores elegidos", "${p.games.size} games and ${p.emus.size} emulators chosen"),
        tr(l, "Modos disponibles: Android, Play y Portátil", "Available modes: Android, Play and Handheld"),
    )
    Column(
        Modifier.padding(start = W * 0.082f, top = 8.dp, end = W * 0.082f).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(Color.White).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(tr(l, "Novedades y estado", "News and status"), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        lines.forEach { Text("• $it", color = Ink, fontSize = 16.sp) }
    }
}

@Composable
private fun SitesPanel(vm: MainVM, p: Prefs, W: Dp, H: Dp) {
    val l = p.lang
    val ctx = LocalContext.current
    Column(Modifier.padding(start = W * 0.082f, top = 8.dp, end = W * 0.082f, bottom = 8.dp).fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr(l, "Sitios guardados", "Saved sites"), Modifier.weight(1f), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            TextButton({ SettingsJump.target = Sec.Sites; vm.goSettings() }) { Text(tr(l, "Administrar", "Manage")) }
        }
        if (p.sites.isEmpty()) Text(tr(l, "No hay sitios guardados todavía.", "No saved sites yet."), color = Ink, modifier = Modifier.padding(top = 12.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(p.sites, key = { it.id }) { s ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White)
                        .pointerInput(s.id) { detectTapGestures { Sfx.ok(); openUrlInChrome(ctx, s.url, l) } }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(s.url, color = Ink.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(tr(l, "Abrir", "Open"), color = Color(0xFF2D6CDF), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ProfileDialog(
    initial: Profile?, l: String, canDelete: Boolean,
    onDismiss: () -> Unit, onDelete: () -> Unit, onSave: (Profile) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var color by remember { mutableIntStateOf(initial?.color ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr(l, "Nuevo perfil", "New profile") else tr(l, "Editar perfil", "Edit profile")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it.take(16) }, label = { Text(tr(l, "Nombre", "Name")) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileColors.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(c)
                                .then(if (i == color) Modifier.border(3.dp, Ink, CircleShape) else Modifier)
                                .pointerInput(i) { detectTapGestures { color = i } }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton({ if (name.isNotBlank()) onSave(Profile(name.trim(), color)) }) { Text(tr(l, "Guardar", "Save")) } },
        dismissButton = {
            Row {
                if (canDelete) TextButton(onDelete) { Text(tr(l, "Eliminar", "Delete")) }
                TextButton(onDismiss) { Text(tr(l, "Cancelar", "Cancel")) }
            }
        },
    )
}
