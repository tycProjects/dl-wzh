package com.nexplay.launcher.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.*

enum class Sec(val es: String, val en: String) {
    General("General", "General"), Appearance("Apariencia", "Appearance"), Media("Multimedia", "Media"),
    Apps("Aplicaciones", "Apps"), Games("Juegos", "Games"), Sites("Sitios web", "Websites"), System("Sistema", "System")
}

@Composable
fun SettingsScreen(vm: MainVM, p: Prefs) {
    val l = p.lang
    var sec by remember { mutableStateOf(SettingsJump.target ?: Sec.General) }
    LaunchedEffect(Unit) { SettingsJump.target = null }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        TopBar(tr(l, "Ajustes de NEXPLAY", "NEXPLAY Settings")) { vm.back() }
        Row(Modifier.weight(1f).padding(top = 12.dp)) {
            LazyColumn(Modifier.width(210.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(Sec.entries) { s ->
                    val sel = s == sec
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (sel) MaterialTheme.colorScheme.primary else Color(0x33FFFFFF))
                            .clickable { sec = s }.padding(16.dp)
                    ) { Text(tr(l, s.es, s.en), color = Color.White) }
                }
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(Color(0x77000000)).padding(20.dp)) {
                when (sec) {
                    Sec.General -> GeneralPane(vm, p)
                    Sec.Appearance -> AppearancePane(vm, p)
                    Sec.Media -> MediaPane(vm, p)
                    Sec.Apps -> AppsPane(vm, p)
                    Sec.Games -> GamesPane(vm, p)
                    Sec.Sites -> SitesManager(vm, p)
                    Sec.System -> SystemPane(p)
                }
            }
        }
    }
}

@Composable
private fun Scroll(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun GeneralPane(vm: MainVM, p: Prefs) = Scroll {
    val l = p.lang
    SectionTitle(tr(l, "Idioma", "Language"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(p.lang == "es", { vm.setLang("es") }, { Text("Español") })
        FilterChip(p.lang == "en", { vm.setLang("en") }, { Text("English") })
    }
    SectionTitle(tr(l, "Orientación", "Orientation"))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr(l, "Bloquear en horizontal", "Lock to landscape"), Modifier.weight(1f), color = Color.White)
        Switch(p.lockLandscape, { vm.setLock(it) })
    }
    SectionTitle(tr(l, "Sonidos", "Sounds"))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr(l, "Sonidos de navegación (modos Play y Portátil)", "Navigation sounds (Play and Handheld modes)"), Modifier.weight(1f), color = Color.White)
        Switch(p.sound, { vm.setSound(it) })
    }
    SectionTitle(tr(l, "Configuración inicial", "Initial setup"))
    OutlinedButton({ vm.setSetup(false) }) { Text(tr(l, "Reiniciar configuración inicial", "Restart initial setup")) }
}

@Composable
private fun AppearancePane(vm: MainVM, p: Prefs) = Scroll {
    val l = p.lang
    SectionTitle(tr(l, "Tema", "Theme"))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Themes.forEach { (id, c) -> ThemeSwatch(c, p.theme == id) { vm.setTheme(id) } }
    }
    SectionTitle(tr(l, "Forma de los iconos", "Icon shape"))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(p.iconShape == "round", { vm.setShape("round") }, { Text(tr(l, "Redondos", "Round")) })
        FilterChip(p.iconShape == "square", { vm.setShape("square") }, { Text(tr(l, "Cuadrados", "Square")) })
    }
    SectionTitle(tr(l, "Fondo", "Background"))
    BackgroundButtons(vm, p)
}

@Composable
fun ThemeSwatch(c: Pair<Color, Color>, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(72.dp).clip(shape).background(Brush.linearGradient(listOf(c.first, c.second)))
            .then(if (selected) Modifier.border(3.dp, Color.White, shape) else Modifier).clickable(onClick = onClick)
    )
}

@Composable
fun BackgroundButtons(vm: MainVM, p: Prefs) {
    val l = p.lang
    // Selector oficial de documentos de Android (SAF)
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importBackground) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button({ pick.launch(arrayOf("image/*")) }) { Text(tr(l, "Elegir imagen", "Choose image")) }
        if (p.bg != null) OutlinedButton({ vm.clearBackground() }) { Text(tr(l, "Quitar fondo", "Remove background")) }
    }
}

@Composable
private fun MediaPane(vm: MainVM, p: Prefs) = Scroll {
    val l = p.lang
    val ctx = LocalContext.current
    fun view(uri: android.net.Uri?) {
        uri ?: return
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, ctx.contentResolver.getType(uri))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { ctx.startActivity(i) }.onFailure { toast(ctx, tr(l, "No hay app para abrir este archivo", "No app can open this file")) }
    }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { view(it) }
    val music = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { view(it) }
    SectionTitle(tr(l, "Imágenes", "Images"))
    Text(tr(l, "Usa una imagen tuya como fondo del launcher.", "Use your own image as launcher background."), color = Color(0xCCFFFFFF))
    BackgroundButtons(vm, p)
    SectionTitle(tr(l, "Videos", "Videos"))
    Button({ video.launch(arrayOf("video/*")) }) { Text(tr(l, "Elegir y abrir un video", "Pick and open a video")) }
    SectionTitle(tr(l, "Música", "Music"))
    Button({ music.launch(arrayOf("audio/*")) }) { Text(tr(l, "Elegir y abrir una canción", "Pick and open a song")) }
    Text(tr(l, "Los archivos se abren con tu reproductor predeterminado.", "Files open with your default player."),
        color = Color(0xAAFFFFFF))
}

@Composable
private fun AppsPane(vm: MainVM, p: Prefs) {
    val l = p.lang
    val apps by vm.apps.collectAsState()
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tab == 0, { tab = 0 }, { Text(tr(l, "Visibles", "Visible")) })
            FilterChip(tab == 1, { tab = 1 }, { Text(tr(l, "Favoritas", "Favorites")) })
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            Text(tr(l, "Orden A–Z (apagado: Z–A)", "Order A–Z (off: Z–A)"), Modifier.weight(1f), color = Color.White)
            Switch(p.sortAsc, { vm.setSort(it) })
        }
        if (tab == 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ vm.setAll(SetKey.HIDDEN, emptySet()) }) { Text(tr(l, "Mostrar todas", "Show all")) }
                TextButton({ vm.setAll(SetKey.HIDDEN, apps.map { it.pkg }.toSet()) }) { Text(tr(l, "Ocultar todas", "Hide all")) }
            }
            AppChecklist(apps, { it !in p.hidden }, { vm.toggle(SetKey.HIDDEN, it) }, Modifier.weight(1f))
        } else {
            AppChecklist(apps, { it in p.favs }, { vm.toggle(SetKey.FAVS, it) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun GamesPane(vm: MainVM, p: Prefs) {
    val l = p.lang
    val apps by vm.apps.collectAsState()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f)) {
            SectionTitle(tr(l, "Juegos instalados", "Installed games"))
            AppChecklist(apps, { it in p.games }, { vm.toggle(SetKey.GAMES, it) }, Modifier.weight(1f))
        }
        Column(Modifier.weight(1f)) {
            SectionTitle(tr(l, "Emuladores", "Emulators"))
            AppChecklist(apps, { it in p.emus }, { vm.toggle(SetKey.EMUS, it) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SystemPane(p: Prefs) = Scroll {
    val l = p.lang
    val ctx = LocalContext.current
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0.1" }
    SectionTitle(tr(l, "Android", "Android"))
    Button({ openAndroidSettings(ctx) }) { Text(tr(l, "Abrir ajustes de Android", "Open Android settings")) }
    SectionTitle(tr(l, "Launcher predeterminado", "Default launcher"))
    Button({ requestDefaultLauncher(ctx) { roleLauncher.launch(it) } }) {
        Text(tr(l, "Establecer NEXPLAY como launcher", "Set NEXPLAY as default launcher"))
    }
    SectionTitle(tr(l, "Acerca de", "About"))
    SelectionContainer {
        Text("NEXPLAY V$version\n" + tr(l, "Launcher para Android. Los modos Play y Portátil llegarán en futuras versiones.",
            "Android launcher. Play and Handheld modes will arrive in future versions."), color = Color.White)
    }
}
