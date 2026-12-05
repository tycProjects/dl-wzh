package com.nexplay.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.*
import kotlin.math.cos
import kotlin.math.sin

/**
 * MODO PLAY (distribución de consola de sobremesa, recursos originales):
 *  - Arriba: pestañas Juegos / Aplicaciones a la izquierda; búsqueda, ajustes, perfil y hora a la derecha.
 *  - Fila superior de iconos pequeños; el seleccionado crece y queda anclado a la izquierda, con su nombre al lado.
 *  - Fondo a pantalla completa que cambia (fundido) con la selección: arte original teñido + icono grande + título.
 *  - Fila inferior de tarjetas apaisadas (Recientes / Favoritos / Todas) con su rótulo.
 *  - A / pulsar: panel de opciones (Abrir, Favorito, Información, Ocultar).
 * Mando: cruceta o stick ←→ ↑↓, A aceptar, B volver, Y/Menú opciones, X info, L1/R1 pestañas, L2/R2 cambia fila inferior.
 */
@Composable
fun PlayScreen(vm: MainVM, p: Prefs) {
    val ctx = LocalContext.current
    val l = p.lang
    val apps by vm.apps.collectAsState()
    val vis = remember(apps, p.hidden, p.sortAsc) { visibleApps(apps, p) }
    val ordered = remember(vis, p.recents, p.favs) { homeOrder(vis, p) }
    LaunchedEffect(Unit) { if (vm.pTab < 0) vm.pTab = if (p.games.isNotEmpty() || p.emus.isNotEmpty()) 0 else 1 }
    val tab = vm.pTab.coerceAtLeast(0)
    val top = remember(ordered, p.games, p.emus, tab) {
        if (tab == 0) ordered.filter { it.pkg in p.games || it.pkg in p.emus } else ordered
    }
    val byPkg = remember(vis) { vis.associateBy { it.pkg } }
    val mode = vm.pBottomMode
    val bottom = remember(vis, p.recents, p.favs, mode) {
        when (mode) { 0 -> p.recents.mapNotNull { byPkg[it] }; 1 -> vis.filter { it.pkg in p.favs }; else -> vis }
    }
    LaunchedEffect(top.size) { vm.pTop = vm.pTop.coerceIn(0, (top.size - 1).coerceAtLeast(0)) }
    LaunchedEffect(bottom.size) {
        vm.pBottom = vm.pBottom.coerceIn(0, (bottom.size - 1).coerceAtLeast(0))
        if (bottom.isEmpty() && vm.pRow == 1) vm.pRow = 0
    }
    val cur = if (vm.pRow == 1) bottom.getOrNull(vm.pBottom) else top.getOrNull(vm.pTop)

    var optFor by remember { mutableStateOf<AppInfo?>(null) }
    var optIdx by remember { mutableIntStateOf(0) }
    var info by remember { mutableStateOf<AppInfo?>(null) }
    var libOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var libFilter by remember { mutableStateOf(LibFilter.All) }
    var libSel by remember { mutableIntStateOf(0) }
    var profMenu by remember { mutableStateOf(false) }
    val lib = remember(vis, p, libFilter, query) {
        libList(vis, p, libFilter).filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
    }
    LaunchedEffect(lib.size) { libSel = libSel.coerceIn(0, (lib.size - 1).coerceAtLeast(0)) }

    val focus = remember { FocusRequester() }
    LaunchedEffect(optFor, info, libOpen, profMenu) {
        if (info == null && !profMenu && !libOpen) runCatching { focus.requestFocus() }
    }
    BackHandler(enabled = libOpen) { libOpen = false; Sfx.back() }
    BackHandler(enabled = optFor != null) { optFor = null; Sfx.back() }

    fun launchApp(a: AppInfo) { Sfx.ok(); optFor = null; vm.launchApp(ctx, a.pkg, l) }
    fun optionsOf(a: AppInfo): List<Pair<String, () -> Unit>> {
        val favText = if (a.pkg in p.favs) tr(l, "Quitar de favoritos", "Remove from favorites") else tr(l, "Añadir a favoritos", "Add to favorites")
        val onOpen: () -> Unit = { launchApp(a) }
        val onFav: () -> Unit = { vm.toggle(SetKey.FAVS, a.pkg) }
        val onInfo: () -> Unit = { optFor = null; info = a }
        val onHide: () -> Unit = { optFor = null; vm.toggle(SetKey.HIDDEN, a.pkg) }
        val onClose: () -> Unit = { optFor = null }
        return listOf(
            Pair(tr(l, "Abrir", "Open"), onOpen), Pair(favText, onFav),
            Pair(tr(l, "Información", "Information"), onInfo), Pair(tr(l, "Ocultar", "Hide"), onHide),
            Pair(tr(l, "Cerrar", "Close"), onClose),
        )
    }
    fun showOptions(a: AppInfo?) { if (a != null) { optFor = a; optIdx = 0; Sfx.ok() } }
    fun moveTop(d: Int) {
        if (top.isEmpty()) return
        val n = (vm.pTop + d).coerceIn(0, top.size - 1)
        if (n != vm.pTop) { vm.pTop = n; Sfx.move() }
    }
    fun moveBottom(d: Int) {
        if (bottom.isEmpty()) return
        val n = (vm.pBottom + d).coerceIn(0, bottom.size - 1)
        if (n != vm.pBottom) { vm.pBottom = n; Sfx.move() }
    }
    fun setRow(r: Int) {
        if (r == 1 && bottom.isEmpty()) return
        if (r == 0 && top.isEmpty()) return
        if (vm.pRow != r) { vm.pRow = r; Sfx.move() }
    }
    fun switchTab(d: Int) {
        val n = (tab + d).coerceIn(0, 1)
        if (n != tab) { vm.pTab = n; vm.pTop = 0; vm.pRow = 0; Sfx.tab() }
    }
    fun cycleBottom(d: Int) { vm.pBottomMode = (vm.pBottomMode + d).mod(3); vm.pBottom = 0; Sfx.tab() }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF07061A))) {
        val W = maxWidth
        val H = maxHeight
        val cols = gridCols(W, 104.dp)
        val fs = { f: Float -> (H.value * f).sp }

        Box(
            Modifier.fillMaxSize()
                .onKeyEvent { e ->
                    if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val oa = optFor
                    when {
                        oa != null -> {
                            val opts = optionsOf(oa)
                            when (e.key) {
                                Key.DirectionDown -> { optIdx = (optIdx + 1).coerceAtMost(opts.lastIndex); Sfx.move(); true }
                                Key.DirectionUp -> { optIdx = (optIdx - 1).coerceAtLeast(0); Sfx.move(); true }
                                Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.ButtonA -> { opts[optIdx.coerceIn(0, opts.lastIndex)].second(); true }
                                Key.ButtonB, Key.Escape -> { optFor = null; Sfx.back(); true }
                                else -> false
                            }
                        }
                        libOpen -> when (e.key) {
                            Key.DirectionRight -> { libSel = (libSel + 1).coerceAtMost((lib.size - 1).coerceAtLeast(0)); Sfx.move(); true }
                            Key.DirectionLeft -> { libSel = (libSel - 1).coerceAtLeast(0); Sfx.move(); true }
                            Key.DirectionDown -> { libSel = (libSel + cols).coerceAtMost((lib.size - 1).coerceAtLeast(0)); Sfx.move(); true }
                            Key.DirectionUp -> { libSel = (libSel - cols).coerceAtLeast(0); Sfx.move(); true }
                            Key.DirectionCenter, Key.ButtonA -> { showOptions(lib.getOrNull(libSel)); true }
                            Key.ButtonB, Key.Escape -> { libOpen = false; Sfx.back(); true }
                            else -> false
                        }
                        else -> when (e.key) {
                            Key.DirectionRight -> { if (vm.pRow == 0) moveTop(1) else moveBottom(1); true }
                            Key.DirectionLeft -> { if (vm.pRow == 0) moveTop(-1) else moveBottom(-1); true }
                            Key.DirectionDown -> { setRow(1); true }
                            Key.DirectionUp -> { setRow(0); true }
                            Key.ButtonR1, Key.PageDown -> { switchTab(1); true }
                            Key.ButtonL1, Key.PageUp -> { switchTab(-1); true }
                            Key.ButtonR2 -> { cycleBottom(1); true }
                            Key.ButtonL2 -> { cycleBottom(-1); true }
                            Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.ButtonA -> { showOptions(cur); true }
                            Key.ButtonY, Key.Menu -> { showOptions(cur); true }
                            Key.ButtonX -> { cur?.let { info = it }; true }
                            Key.ButtonStart -> { vm.goSettings(); true }
                            Key.ButtonB, Key.Escape -> { Sfx.back(); vm.screen = Screen.Home; true }
                            else -> false
                        }
                    }
                }
                .focusRequester(focus).focusable()
        ) {
            // ---- Fondo dinámico (fundido entre selecciones) ----
            Crossfade(cur, animationSpec = tween(520), label = "hero") { a ->
                HeroArt(a, W, H, if (a != null) kindLabel(p, a.pkg, l) else "")
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0xA0000000), 0.22f to Color.Transparent, 0.68f to Color.Transparent, 1f to Color(0xCC000000))))

            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                // ---- Barra superior ----
                Row(
                    Modifier.fillMaxWidth().padding(start = W * 0.048f, end = W * 0.045f, top = H * 0.045f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(tr(l, "Juegos", "Games"), tr(l, "Aplicaciones", "Apps")).forEachIndexed { i, name ->
                        val sel = i == tab
                        val alpha by animateFloatAsState(if (sel) 1f else 0.55f, tween(160), label = "tabA")
                        Text(
                            name, color = Color.White.copy(alpha = alpha), fontSize = fs(0.03f),
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(end = W * 0.03f)
                                .pointerInput(i) { detectTapGestures { if (i != tab) { vm.pTab = i; vm.pTop = 0; vm.pRow = 0; Sfx.tab() } } },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(34.dp).pointerInput(Unit) { detectTapGestures { Sfx.ok(); libOpen = true; libSel = 0 } }, contentAlignment = Alignment.Center) { SearchGlyph(22.dp) }
                    Spacer(Modifier.width(W * 0.012f))
                    Box(Modifier.size(34.dp).pointerInput(Unit) { detectTapGestures { Sfx.ok(); vm.goSettings() } }, contentAlignment = Alignment.Center) { GearGlyph(22.dp) }
                    Spacer(Modifier.width(W * 0.012f))
                    val prof = p.profiles.getOrElse(p.profileIdx) { p.profiles.first() }
                    Box {
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(ProfileColors[prof.color.coerceIn(0, ProfileColors.lastIndex)])
                                .pointerInput(Unit) { detectTapGestures { profMenu = true } },
                            contentAlignment = Alignment.Center,
                        ) { Text(prof.name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                        DropdownMenu(profMenu, { profMenu = false }) {
                            p.profiles.forEachIndexed { i, pr ->
                                DropdownMenuItem(
                                    text = { Text((if (i == p.profileIdx) "● " else "○ ") + pr.name) },
                                    onClick = { profMenu = false; vm.setProfiles(p.profiles, i) })
                            }
                            DropdownMenuItem(text = { Text(tr(l, "Volver a inicio NEXPLAY", "Back to NEXPLAY home")) },
                                onClick = { profMenu = false; vm.screen = Screen.Home })
                        }
                    }
                    Spacer(Modifier.width(W * 0.025f))
                    Text(rememberClock(), color = Color.White, fontSize = fs(0.031f))
                }

                // ---- Fila superior: iconos pequeños, el seleccionado crece y se ancla a la izquierda ----
                val small = maxOf(40.dp, W * 0.056f)
                val big = small * 1.65f
                val rowTop = H * 0.117f
                if (top.isNotEmpty()) {
                    val ls = rememberLazyListState()
                    LaunchedEffect(vm.pTop, tab) { ls.animateScrollToItem(vm.pTop) }
                    LazyRow(
                        state = ls,
                        modifier = Modifier.offset(y = rowTop).fillMaxWidth().height(big + 4.dp),
                        contentPadding = PaddingValues(start = W * 0.088f, end = W * 0.5f),
                        horizontalArrangement = Arrangement.spacedBy(W * 0.0045f),
                        verticalAlignment = Alignment.Top,
                    ) {
                        itemsIndexed(top, key = { _, a -> a.pkg }) { i, a ->
                            TopTile(a, i == vm.pTop, vm.pRow == 0, small, big,
                                onTap = { vm.pRow = 0; if (i == vm.pTop) showOptions(a) else { vm.pTop = i; Sfx.move() } },
                                onLong = { vm.pRow = 0; vm.pTop = i; showOptions(a) })
                        }
                    }
                    // Nombre del seleccionado, a la derecha de su icono (bajo los iconos pequeños)
                    top.getOrNull(vm.pTop)?.let { a ->
                        if (vm.pRow == 0) Text(
                            a.label, color = Color.White, fontSize = fs(0.026f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.offset(x = W * 0.088f + big + W * 0.0045f + 2.dp, y = rowTop + small + 8.dp).widthIn(max = W * 0.4f),
                        )
                    }
                } else {
                    Column(Modifier.offset(x = W * 0.088f, y = H * 0.14f)) {
                        Text(
                            if (tab == 0) tr(l, "Aún no has elegido juegos ni emuladores.", "You haven't chosen games or emulators yet.")
                            else tr(l, "No hay aplicaciones para mostrar.", "No apps to show."),
                            color = Color.White, fontSize = fs(0.026f),
                        )
                        if (tab == 0) Button({ SettingsJump.target = Sec.Games; vm.goSettings() }, Modifier.padding(top = 8.dp)) {
                            Text(tr(l, "Elegir en Ajustes", "Choose in Settings"))
                        }
                    }
                }

                // ---- Fila inferior: rótulo + tarjetas apaisadas ----
                val bw = W * 0.124f
                val bh = H * 0.124f
                val label = when (mode) { 0 -> tr(l, "Recientes", "Recent"); 1 -> tr(l, "Favoritos", "Favorites"); else -> tr(l, "Todas", "All") }
                Row(
                    Modifier.offset(x = W * 0.09f, y = H * 0.775f).pointerInput(mode) { detectTapGestures { cycleBottom(1) } },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = Color.White, fontSize = fs(0.026f))
                    Text("  ⇄", color = Color(0x99FFFFFF), fontSize = fs(0.024f))
                }
                if (bottom.isEmpty()) {
                    Text(
                        when (mode) { 0 -> tr(l, "Aún no has abierto nada desde aquí.", "You haven't opened anything from here yet."); 1 -> tr(l, "Aún no tienes favoritos.", "No favorites yet."); else -> "" },
                        color = Color(0xAAFFFFFF), fontSize = fs(0.024f),
                        modifier = Modifier.offset(x = W * 0.09f, y = H * 0.84f),
                    )
                } else {
                    val bs = rememberLazyListState()
                    LaunchedEffect(vm.pBottom, mode) { bs.animateScrollToItem((vm.pBottom - 1).coerceAtLeast(0)) }
                    LazyRow(
                        state = bs,
                        modifier = Modifier.offset(y = H * 0.828f).fillMaxWidth().height(bh + 10.dp),
                        contentPadding = PaddingValues(start = W * 0.089f - 5.dp, end = W * 0.05f),
                        horizontalArrangement = Arrangement.spacedBy(W * 0.016f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        itemsIndexed(bottom, key = { _, a -> a.pkg }) { i, a ->
                            WideTile(a, i == vm.pBottom && vm.pRow == 1, bw, bh,
                                onTap = { vm.pRow = 1; if (i == vm.pBottom) showOptions(a) else { vm.pBottom = i; Sfx.move() } },
                                onLong = { vm.pRow = 1; vm.pBottom = i; showOptions(a) })
                        }
                    }
                }

                // ---- Panel de opciones ----
                optFor?.let { a ->
                    val opts = optionsOf(a)
                    Column(
                        Modifier.align(Alignment.BottomStart).padding(start = W * 0.09f, bottom = H * 0.06f).width(260.dp)
                            .clip(RoundedCornerShape(16.dp)).background(Color(0xE60B0A24)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(a.label, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(6.dp))
                        opts.forEachIndexed { i, (name, exec) ->
                            val s = i == optIdx.coerceIn(0, opts.lastIndex)
                            val bg by animateColorAsState(if (s) Color.White else Color.Transparent, tween(120), label = "optbg")
                            Text(
                                name, color = if (s) Color(0xFF0B0A24) else Color.White, fontWeight = if (s) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(bg)
                                    .pointerInput(i) { detectTapGestures { optIdx = i; exec() } }.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }

            // ---- Biblioteca / búsqueda ----
            AnimatedVisibility(libOpen, enter = fadeIn(tween(180)), exit = fadeOut(tween(140))) {
                val gs = rememberLazyGridState()
                Column(Modifier.fillMaxSize().background(Color(0xF2080716)).safeDrawingPadding().padding(horizontal = 40.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton({ libOpen = false; Sfx.back() }) { Text("‹ " + tr(l, "Volver", "Back"), color = Color.White) }
                        OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.weight(1f),
                            placeholder = { Text(tr(l, "Buscar en la biblioteca…", "Search library…")) })
                    }
                    FilterRow(libFilter, l) { libFilter = it; libSel = 0; Sfx.tab() }
                    LibraryGrid(
                        lib, libSel, p.favs, 104.dp, true, Color.White, gs, Modifier.weight(1f),
                        onTap = { i -> if (i == libSel) showOptions(lib[i]) else { libSel = i; Sfx.move() } },
                        onLong = { i -> libSel = i; showOptions(lib[i]) },
                    )
                }
            }
            // Opciones sobre la biblioteca
            if (libOpen) optFor?.let { a ->
                val opts = optionsOf(a)
                Column(
                    Modifier.align(Alignment.Center).width(280.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xF00B0A24)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(a.label, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(6.dp))
                    opts.forEachIndexed { i, (name, exec) ->
                        val s = i == optIdx.coerceIn(0, opts.lastIndex)
                        Text(
                            name, color = if (s) Color(0xFF0B0A24) else Color.White,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(if (s) Color.White else Color.Transparent)
                                .pointerInput(i) { detectTapGestures { optIdx = i; exec() } }.padding(horizontal = 14.dp, vertical = 9.dp),
                        )
                    }
                }
            }
        }
    }

    info?.let { a -> AppInfoDialog(a, p, { info = null }, AppActions({ info = null; launchApp(a) }, { vm.toggle(SetKey.FAVS, a.pkg) }, { }, { info = null; vm.toggle(SetKey.HIDDEN, a.pkg) }), { openAppInfo(ctx, a.pkg) }) }
}

/** Fondo del héroe: arte ORIGINAL (degradado + resplandor + rayos) teñido con el color del icono, icono grande y título. */
@Composable
private fun HeroArt(a: AppInfo?, W: Dp, H: Dp, kind: String) {
    val tint = remember(a?.pkg) { if (a == null) Color(0xFF5B2FB8) else dominant(a.icon) }
    val seed = a?.pkg?.hashCode() ?: 7
    val hi = rememberHeroIcon(a)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.72f, size.height * 0.46f)
            drawRect(Brush.linearGradient(listOf(Color(0xFF07061A), lerp(tint, Color.Black, 0.62f), Color(0xFF0B0A1E))))
            drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.85f), Color.Transparent), center = c, radius = size.height * 0.8f), size.height * 0.8f, c)
            val rnd = java.util.Random(seed.toLong())
            repeat(16) {
                val ang = rnd.nextFloat() * 6.2831f
                val r1 = size.height * (0.22f + rnd.nextFloat() * 0.2f)
                val r2 = r1 + size.height * (0.2f + rnd.nextFloat() * 0.45f)
                drawLine(Color.White.copy(alpha = 0.08f + 0.12f * rnd.nextFloat()),
                    Offset(c.x + cos(ang) * r1, c.y + sin(ang) * r1), Offset(c.x + cos(ang) * r2, c.y + sin(ang) * r2),
                    strokeWidth = 2f + rnd.nextFloat() * 3f)
            }
        }
        if (a != null) {
            hi?.let {
                Image(it, null, Modifier.align(Alignment.CenterEnd).padding(end = W * 0.13f, top = H * 0.04f).size(H * 0.56f))
            }
            Column(Modifier.align(Alignment.CenterStart).padding(start = W * 0.095f, top = H * 0.14f).widthIn(max = W * 0.46f)) {
                Text(
                    a.label, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = TextStyle(
                        brush = Brush.verticalGradient(listOf(lerp(tint, Color.White, 0.92f), lerp(tint, Color.White, 0.5f))),
                        fontSize = (H.value * 0.105f).sp, lineHeight = (H.value * 0.108f).sp,
                        fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                        shadow = Shadow(Color(0xAA000000), Offset(0f, 6f), 14f),
                    ),
                )
                Text(kind.uppercase(), color = lerp(tint, Color.White, 0.75f), fontSize = (H.value * 0.026f).sp, letterSpacing = 6.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TopTile(a: AppInfo, selected: Boolean, rowFocused: Boolean, small: Dp, big: Dp, onTap: () -> Unit, onLong: () -> Unit) {
    val size by animateDpAsState(if (selected) big else small, tween(190, easing = FastOutSlowInEasing), label = "ts")
    val ring by animateFloatAsState(if (selected && rowFocused) 1f else 0f, tween(150), label = "tr")
    val tint = remember(a.pkg) { dominant(a.icon) }
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(size).clip(shape)
            .background(Brush.linearGradient(listOf(lerp(tint, Color.Black, 0.4f), lerp(tint, Color.Black, 0.75f))))
            .border(2.dp, Color.White.copy(alpha = 0.9f * ring), shape)
            .pointerInput(a.pkg) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) },
        contentAlignment = Alignment.Center,
    ) { a.icon?.let { Image(it, a.label, Modifier.fillMaxSize(0.66f)) } }
}

@Composable
private fun WideTile(a: AppInfo, selected: Boolean, w: Dp, h: Dp, onTap: () -> Unit, onLong: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1.07f else 1f, tween(150), label = "ws")
    val ring by animateFloatAsState(if (selected) 1f else 0f, tween(150), label = "wr")
    val tint = remember(a.pkg) { dominant(a.icon) }
    val shape = RoundedCornerShape(5.dp)
    Row(
        Modifier.size(w, h).graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
            .background(Brush.linearGradient(listOf(lerp(tint, Color.Black, 0.25f), lerp(tint, Color.Black, 0.65f))))
            .border(2.dp, Color.White.copy(alpha = ring), shape)
            .pointerInput(a.pkg) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        a.icon?.let { Image(it, null, Modifier.size(h * 0.62f)) }
        Spacer(Modifier.width(6.dp))
        Text(a.label, color = Color.White, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
    }
}
