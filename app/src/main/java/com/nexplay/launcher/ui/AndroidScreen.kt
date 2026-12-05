package com.nexplay.launcher.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.*

private enum class Filter { All, Favs, Games }

@Composable
fun AndroidScreen(vm: MainVM, p: Prefs) {
    val ctx = LocalContext.current
    val l = p.lang
    val apps by vm.apps.collectAsState()
    var filter by remember { mutableStateOf(Filter.All) }

    val shown = remember(apps, p, filter) {
        val base = apps.filter { it.pkg !in p.hidden }
        val f = when (filter) {
            Filter.All -> base
            Filter.Favs -> base.filter { it.pkg in p.favs }
            Filter.Games -> base.filter { it.pkg in p.games || it.pkg in p.emus }
        }
        val ordered = if (p.sortAsc) f else f.reversed()
        if (filter == Filter.All) ordered.sortedByDescending { it.pkg in p.favs } else ordered
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        TopBar("ANDROID") { vm.screen = Screen.Home }
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filter == Filter.All, { filter = Filter.All }, { Text(tr(l, "Todas", "All")) })
            FilterChip(filter == Filter.Favs, { filter = Filter.Favs }, { Text(tr(l, "Favoritas", "Favorites")) })
            FilterChip(filter == Filter.Games, { filter = Filter.Games }, { Text(tr(l, "Juegos", "Games")) })
        }
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (filter == Filter.All) tr(l, "No hay aplicaciones visibles", "No visible apps")
                    else tr(l, "Aún no hay elementos aquí. Elígelos en Ajustes.", "Nothing here yet. Choose them in Settings."),
                    color = Color(0xCCFFFFFF),
                )
            }
        } else {
            LazyVerticalGrid(GridCells.Adaptive(112.dp), Modifier.fillMaxSize()) {
                items(shown, key = { it.pkg }) { a ->
                    AppTile(a, a.pkg in p.favs, p.iconShape, l,
                        onOpen = { vm.launchApp(ctx, a.pkg, l) },
                        onFav = { vm.toggle(SetKey.FAVS, a.pkg) },
                        onHide = { vm.toggle(SetKey.HIDDEN, a.pkg) },
                        onInfo = { openAppInfo(ctx, a.pkg) })
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppTile(
    app: AppInfo, fav: Boolean, shape: String, l: String,
    onOpen: () -> Unit, onFav: () -> Unit, onHide: () -> Unit, onInfo: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val sh = if (shape == "round") CircleShape else RoundedCornerShape(14.dp)
    Box {
        Column(
            Modifier.padding(4.dp).clip(RoundedCornerShape(20.dp)).combinedClickable(interactionSource = src, indication = LocalIndication.current, onClick = onOpen, onLongClick = { menu = true })
                .background(if (focused) Color(0x44FFFFFF) else Color.Transparent).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(64.dp).clip(sh)) { app.icon?.let { Image(it, app.label, Modifier.fillMaxSize()) } }
            Spacer(Modifier.height(6.dp))
            Text(
                (if (fav) "★ " else "") + app.label, color = Color.White, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem(
                text = { Text(if (fav) tr(l, "Quitar de favoritas", "Remove from favorites") else tr(l, "Añadir a favoritas", "Add to favorites")) },
                onClick = { menu = false; onFav() })
            DropdownMenuItem(text = { Text(tr(l, "Ocultar del launcher", "Hide from launcher")) }, onClick = { menu = false; onHide() })
            DropdownMenuItem(text = { Text(tr(l, "Información de la app", "App info")) }, onClick = { menu = false; onInfo() })
        }
    }
}
