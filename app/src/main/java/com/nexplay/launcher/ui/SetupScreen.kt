package com.nexplay.launcher.ui

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexplay.launcher.*
import com.nexplay.launcher.data.*

private const val LAST = 6

@Composable
fun SetupScreen(vm: MainVM, p: Prefs) {
    val l = p.lang
    var step by remember { mutableIntStateOf(0) }
    val apps by vm.apps.collectAsState()
    androidx.activity.compose.BackHandler(enabled = step > 0) { step-- }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(32.dp)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AnimatedContent(step, transitionSpec = { (slideInHorizontally { it / 5 } + fadeIn()) togetherWith fadeOut() }, label = "step") { s ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (s) {
                        0 -> Center {
                            Text("NEXPLAY", fontSize = 56.sp, fontWeight = FontWeight.Black, letterSpacing = 10.sp, color = Color.White)
                            Text(tr(l, "Bienvenido. Vamos a configurar tu launcher.", "Welcome. Let's set up your launcher."), color = Color(0xCCFFFFFF))
                        }
                        1 -> {
                            H(tr(l, "Idioma", "Language"))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button({ vm.setLang("es") }, colors = chip(p.lang == "es")) { Text("Español") }
                                Button({ vm.setLang("en") }, colors = chip(p.lang == "en")) { Text("English") }
                            }
                        }
                        2 -> {
                            H(tr(l, "Apariencia", "Appearance"))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Themes.forEach { (id, c) -> ThemeSwatch(c, p.theme == id) { vm.setTheme(id) } }
                            }
                            Text(tr(l, "Fondo (opcional)", "Background (optional)"), color = Color.White)
                            BackgroundButtons(vm, p)
                        }
                        3 -> {
                            H(tr(l, "Aplicaciones en la pantalla principal", "Apps on the home screen"))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton({ vm.setAll(SetKey.HIDDEN, emptySet()) }) { Text(tr(l, "Todas", "All")) }
                                TextButton({ vm.setAll(SetKey.HIDDEN, apps.map { it.pkg }.toSet()) }) { Text(tr(l, "Ninguna", "None")) }
                            }
                            AppChecklist(apps, { it !in p.hidden }, { vm.toggle(SetKey.HIDDEN, it) }, Modifier.weight(1f))
                        }
                        4 -> {
                            H(tr(l, "Juegos y emuladores", "Games and emulators"))
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(tr(l, "Juegos", "Games"), color = Color.White, fontWeight = FontWeight.SemiBold)
                                    AppChecklist(apps, { it in p.games }, { vm.toggle(SetKey.GAMES, it) }, Modifier.weight(1f))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(tr(l, "Emuladores", "Emulators"), color = Color.White, fontWeight = FontWeight.SemiBold)
                                    AppChecklist(apps, { it in p.emus }, { vm.toggle(SetKey.EMUS, it) }, Modifier.weight(1f))
                                }
                            }
                        }
                        5 -> {
                            H(tr(l, "Accesos directos (favoritas)", "Shortcuts (favorites)"))
                            AppChecklist(apps.filter { it.pkg !in p.hidden }, { it in p.favs }, { vm.toggle(SetKey.FAVS, it) }, Modifier.weight(1f))
                        }
                        else -> Center {
                            H(tr(l, "¡Todo listo!", "All set!"))
                            Text(tr(l, "Puedes cambiar todo esto más tarde en Ajustes.", "You can change all this later in Settings."), color = Color(0xCCFFFFFF))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (step > 0) TextButton({ step-- }) { Text(tr(l, "Atrás", "Back")) }
            Spacer(Modifier.weight(1f))
            Text("${step + 1}/${LAST + 1}", color = Color(0xAAFFFFFF)); Spacer(Modifier.width(16.dp))
            Button({
                if (step < LAST) step++ else { vm.setSetup(true); vm.screen = Screen.Home }
            }) { Text(if (step == LAST) tr(l, "Finalizar", "Finish") else if (step == 0) tr(l, "Comenzar", "Start") else tr(l, "Siguiente", "Next")) }
        }
    }
}

@Composable private fun H(t: String) = Text(t, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)

@Composable
private fun chip(sel: Boolean) = ButtonDefaults.buttonColors(
    containerColor = if (sel) MaterialTheme.colorScheme.primary else Color(0x44FFFFFF))

@Composable
private fun Center(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally, content = content)
