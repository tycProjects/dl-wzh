package com.nexplay.launcher.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.Prefs

/**
 * Menú principal minimalista: marca discreta y hora arriba, tres bloques iguales con icono de línea fina
 * y accesos rápidos sin cajas abajo. Sin degradados llamativos; el foco se marca con un borde fino.
 */
@Composable
fun HomeScreen(vm: MainVM, p: Prefs) {
    val ctx = LocalContext.current
    val l = p.lang
    val apps by vm.apps.collectAsState()
    var chromeMenu by remember { mutableStateOf(false) }
    val clock = rememberClock()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val W = maxWidth
        val H = maxHeight
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = W * 0.07f, vertical = H * 0.06f)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("NEXPLAY", color = Color.White.copy(alpha = 0.92f), fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 6.sp)
                Spacer(Modifier.weight(1f))
                Text(clock, color = Color.White.copy(alpha = 0.6f), fontSize = 15.sp)
            }
            Spacer(Modifier.weight(0.7f))
            Row(Modifier.fillMaxWidth().height(H * 0.4f), horizontalArrangement = Arrangement.spacedBy(W * 0.025f)) {
                ModeTile(Modifier.weight(1f).fillMaxHeight(), "ANDROID", tr(l, "Aplicaciones y juegos", "Apps and games"), "android") { vm.screen = Screen.Android }
                ModeTile(Modifier.weight(1f).fillMaxHeight(), "PLAY", tr(l, "Modo consola", "Console mode"), "play") { vm.screen = Screen.Play }
                ModeTile(Modifier.weight(1f).fillMaxHeight(), tr(l, "PORTÁTIL", "HANDHELD"), tr(l, "Modo portátil", "Handheld mode"), "handheld") { vm.screen = Screen.Handheld }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                QuietButton(Modifier.width(W * 0.2f), tr(l, "Ajustes", "Settings"), { vm.goSettings() }) { GearGlyph(22.dp, Color.White.copy(alpha = 0.85f)) }
                Spacer(Modifier.width(W * 0.03f))
                Box(Modifier.width(W * 0.2f)) {
                    QuietButton(Modifier.fillMaxWidth(), "Chrome", { openChrome(ctx, l) }, { chromeMenu = true }) {
                        apps.firstOrNull { it.pkg == CHROME }?.icon?.let { Image(it, null, Modifier.size(22.dp)) }
                    }
                    // Menú contextual propio del launcher (independiente del menú de Chrome)
                    DropdownMenu(expanded = chromeMenu, onDismissRequest = { chromeMenu = false }) {
                        DropdownMenuItem(text = { Text(tr(l, "Abrir Chrome", "Open Chrome")) }, onClick = { chromeMenu = false; openChrome(ctx, l) })
                        p.sites.forEach { s ->
                            DropdownMenuItem(
                                text = { Column { Text(s.name); Text(s.url, fontSize = 11.sp, color = Color.Gray) } },
                                onClick = { chromeMenu = false; openUrlInChrome(ctx, s.url, l) },
                            )
                        }
                        DropdownMenuItem(text = { Text(tr(l, "Administrar sitios…", "Manage sites…")) },
                            onClick = { chromeMenu = false; vm.goSettings(); SettingsJump.target = Sec.Sites })
                    }
                }
                Spacer(Modifier.width(W * 0.03f))
                QuietButton(Modifier.width(W * 0.2f), "Google Play", { openPlay(ctx, l) }) {
                    apps.firstOrNull { it.pkg == PLAY }?.icon?.let { Image(it, null, Modifier.size(22.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ModeTile(modifier: Modifier, title: String, caption: String, glyph: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.02f else 1f, tween(160), label = "tileScale")
    BoxWithConstraints(
        modifier.scale(scale).clip(shape)
            .background(Color.White.copy(alpha = if (focused) 0.12f else 0.06f))
            .border(if (focused) 1.5.dp else 1.dp, Color.White.copy(alpha = if (focused) 0.75f else 0.12f), shape)
            .clickable(interactionSource = src, indication = LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val maxH = maxHeight
        val g = (maxH * 0.34f).coerceIn(34.dp, 64.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ModeGlyph(glyph, g, Color.White.copy(alpha = 0.9f))
            Spacer(Modifier.height(maxH * 0.08f))
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 3.sp)
            if (maxH > 120.dp) Text(caption, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuietButton(modifier: Modifier, label: String, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, icon: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    Row(
        modifier.height(44.dp).clip(shape)
            .background(Color.White.copy(alpha = if (focused) 0.12f else 0f))
            .border(1.dp, Color.White.copy(alpha = if (focused) 0.6f else 0f), shape)
            .combinedClickable(interactionSource = src, indication = LocalIndication.current, onClick = onClick, onLongClick = onLongClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        icon(); Spacer(Modifier.width(10.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, maxLines = 1)
    }
}

/** Permite que el menú de Chrome abra Ajustes directamente en la sección Sitios web. */
object SettingsJump { var target: Sec? = null }