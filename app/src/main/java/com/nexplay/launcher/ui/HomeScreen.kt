package com.nexplay.launcher.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.Prefs
import androidx.compose.ui.draw.clip

@Composable
fun HomeScreen(vm: MainVM, p: Prefs) {
    val ctx = LocalContext.current
    val l = p.lang
    val apps by vm.apps.collectAsState()
    var chromeMenu by remember { mutableStateOf(false) }
    val accent = LocalAccent.current

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 40.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("NEXPLAY", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 6.sp)

        // Tres secciones con el mismo peso y tamaño
        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            ConsoleCard(
                Modifier.weight(1f).fillMaxHeight(), "ANDROID", tr(l, "Tus apps y juegos", "Your apps and games"),
                listOf(Color(0xFF16A34A), Color(0xFF065F46)), true, { vm.screen = Screen.Android },
            ) { g -> AndroidGlyph(g) }
            ConsoleCard(
                Modifier.weight(1f).fillMaxHeight(), "PLAY", tr(l, "Modo consola", "Console mode"),
                listOf(accent.first, accent.second), true, { vm.screen = Screen.Play },
            ) { g -> PlayGlyph(g) }
            ConsoleCard(
                Modifier.weight(1f).fillMaxHeight(), tr(l, "PORTÁTIL", "HANDHELD"), tr(l, "Modo portátil", "Handheld mode"),
                listOf(Color(0xFFEC4899), Color(0xFF9333EA)), true, { vm.screen = Screen.Handheld },
            ) { g -> HandheldGlyph(g) }
        }

        // Tres accesos con el mismo tamaño
        Row(Modifier.height(88.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            ShortcutTile(Modifier.weight(1f).fillMaxHeight(), tr(l, "Ajustes", "Settings"), onClick = { vm.goSettings() }) {
                GearGlyph()
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
                ShortcutTile(
                    Modifier.fillMaxSize(), "Chrome",
                    onClick = { openChrome(ctx, l) }, onLongClick = { chromeMenu = true },
                ) { apps.firstOrNull { it.pkg == CHROME }?.icon?.let { Image(it, null, Modifier.size(44.dp)) } }
                // Menú contextual propio del launcher (independiente del menú de Chrome)
                DropdownMenu(expanded = chromeMenu, onDismissRequest = { chromeMenu = false }) {
                    DropdownMenuItem(text = { Text(tr(l, "Abrir Chrome", "Open Chrome")) },
                        onClick = { chromeMenu = false; openChrome(ctx, l) })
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
            ShortcutTile(Modifier.weight(1f).fillMaxHeight(), "Google Play", onClick = { openPlay(ctx, l) }) {
                apps.firstOrNull { it.pkg == PLAY }?.icon?.let { Image(it, null, Modifier.size(44.dp)) }
            }
        }
    }
}

@Composable
fun ConsoleCard(
    modifier: Modifier, title: String, subtitle: String, colors: List<Color>,
    enabled: Boolean, onClick: () -> Unit, glyph: @Composable (Dp) -> Unit,
) {
    val shape = RoundedCornerShape(28.dp)
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "cardScale")
    BoxWithConstraints(
        modifier.scale(scale).clip(shape)
            .then(if (focused) Modifier.border(3.dp, Color.White, shape) else Modifier)
    ) {
        val maxH = maxHeight
        val g = (maxH * 0.4f).coerceIn(40.dp, 96.dp) // se adapta a la altura disponible
        Box(
            Modifier.fillMaxSize()
                .background(Brush.linearGradient(colors.map { it.copy(alpha = if (enabled) 1f else 0.55f) }))
                .clickable(interactionSource = src, indication = LocalIndication.current, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                glyph(g)
                Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                if (maxH > 150.dp) Text(subtitle, color = Color(0xCCFFFFFF), fontSize = 13.sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortcutTile(
    modifier: Modifier, label: String, onClick: () -> Unit, onLongClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Box(modifier.clip(shape).then(if (focused) Modifier.border(3.dp, Color.White, shape) else Modifier)) {
        Row(
            Modifier.fillMaxSize().background(Color(0x40FFFFFF))
                .combinedClickable(interactionSource = src, indication = LocalIndication.current, onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            icon(); Spacer(Modifier.width(14.dp))
            Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** Permite que el menú de Chrome abra Ajustes directamente en la sección Sitios web. */
object SettingsJump { var target: Sec? = null }
