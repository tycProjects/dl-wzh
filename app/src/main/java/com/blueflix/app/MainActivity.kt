package com.blueflix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val Navy = Color(0xFF050A14)
private val Panel = Color(0xFF101827)
private val Blue = Color(0xFF087CFF)
private val Muted = Color(0xFF9AA8BC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("blueflix", MODE_PRIVATE)
        setContent {
            var tab by remember { mutableStateOf("Inicio") }
            var query by remember { mutableStateOf("") }
            var showAdd by remember { mutableStateOf(false) }
            var repoInput by remember { mutableStateOf("") }
            var message by remember { mutableStateOf("") }
            var repos by remember { mutableStateOf(prefs.getStringSet("repos", setOf("kinotvapp/kino-plugin-archive"))!!.toList()) }
            val scope = rememberCoroutineScope()

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Blue, background = Navy, surface = Panel,
                onBackground = Color.White, onSurface = Color.White
            )) {
                Scaffold(
                    containerColor = Navy,
                    bottomBar = {
                        NavigationBar(containerColor = Color(0xFF0B1220), contentColor = Color.White) {
                            listOf("Inicio", "Explorar", "Mi lista", "Plugins", "Ajustes").forEach { name ->
                                val icon = when(name) {
                                    "Inicio" -> Icons.Default.Home
                                    "Explorar" -> Icons.Default.Movie
                                    "Mi lista" -> Icons.Default.Favorite
                                    "Plugins" -> Icons.Default.Extension
                                    else -> Icons.Default.Settings
                                }
                                NavigationBarItem(
                                    selected = tab == name,
                                    onClick = { tab = name },
                                    icon = { Icon(icon, null) },
                                    label = { Text(name, fontSize = 10.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Blue, selectedTextColor = Blue,
                                        indicatorColor = Color(0xFF102B50),
                                        unselectedIconColor = Muted, unselectedTextColor = Muted
                                    )
                                )
                            }
                        }
                    }
                ) { padding ->
                    when(tab) {
                        "Plugins" -> PluginScreen(
                            Modifier.padding(padding), repos,
                            onAdd = { showAdd = true },
                            onRemove = { repo ->
                                repos = repos.filterNot { it == repo }
                                prefs.edit().putStringSet("repos", repos.toSet()).apply()
                            }
                        )
                        "Explorar" -> ExploreScreen(Modifier.padding(padding), query, { query = it })
                        "Mi lista" -> SimpleScreen(Modifier.padding(padding), "Tu lista", "Guarda aquí tus películas y series favoritas.")
                        "Ajustes" -> SimpleScreen(Modifier.padding(padding), "Ajustes", "Versión 1.0 · Tema azul oscuro\nBlueFlix")
                        else -> HomeScreen(Modifier.padding(padding), query, { query = it })
                    }
                }

                if (showAdd) {
                    AlertDialog(
                        onDismissRequest = { showAdd = false },
                        containerColor = Panel,
                        title = { Text("Añadir repositorio") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Escribe propietario/repositorio de GitHub.", color = Muted)
                                OutlinedTextField(
                                    value = repoInput, onValueChange = { repoInput = it },
                                    singleLine = true, placeholder = { Text("usuario/mi-plugin") }
                                )
                                if (message.isNotBlank()) Text(message, color = Color(0xFFFFC66D), fontSize = 12.sp)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val candidate = repoInput.trim().removePrefix("https://github.com/").trimEnd('/')
                                if (!candidate.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) {
                                    message = "Formato no válido. Usa usuario/repositorio."
                                } else {
                                    scope.launch {
                                        message = "Comprobando manifiesto…"
                                        val result = validateRepo(candidate)
                                        if (result.first) {
                                            repos = (repos + candidate).distinct()
                                            prefs.edit().putStringSet("repos", repos.toSet()).apply()
                                            message = "Repositorio añadido: ${result.second}"
                                            showAdd = false
                                            repoInput = ""
                                        } else message = result.second
                                    }
                                }
                            }) { Text("Comprobar y añadir") }
                        },
                        dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancelar") } }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(modifier: Modifier, query: String, onQuery: (String) -> Unit) {
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth().height(250.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFF061A38), Color(0xFF102D55), Color(0xFF050A14))), RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PlayCircleFilled, null, tint = Blue, modifier = Modifier.size(38.dp))
                        Text("Blue", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                        Text("Flix", color = Blue, fontSize = 30.sp, fontWeight = FontWeight.Black)
                    }
                    Text("Películas, series y mucho más", color = Color(0xFFD5E4F8), fontSize = 16.sp)
                    Text("TU UNIVERSO DE ENTRETENIMIENTO", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar películas, series…", color = Muted) },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true, shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Blue, unfocusedBorderColor = Color(0xFF26364D),
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White
                )
            )
        }
        item { SectionTitle("EXPLORAR", "Explora por categoría") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Películas", "Series", "Anime", "Más").forEach { CategoryChip(it) }
            }
        }
        item { SectionTitle("LO MÁS POPULAR", "Catálogo de demostración") }
        item { FeaturedCard() }
        item { Text("Fuentes disponibles", color = Muted, fontSize = 13.sp) }
        item { Text("Añade repositorios compatibles desde la sección Plugins. Solo se muestran fuentes con manifiestos válidos.", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun ExploreScreen(modifier: Modifier, query: String, onQuery: (String) -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Explorar", fontSize = 27.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(query, onQuery, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Buscar en tus catálogos") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        listOf("Películas", "Series", "Anime", "Documentales", "Clásicos de dominio público").forEach { CategoryChip(it) }
        Text("Los resultados aparecerán cuando se conecten fuentes compatibles.", color = Muted)
    }
}

@Composable
private fun PluginScreen(modifier: Modifier, repos: List<String>, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Column(modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Plugins", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Administra repositorios de catálogos.", color = Muted)
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Añadir repositorio")
        }
        Text("INSTALADOS", color = Blue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        if (repos.isEmpty()) Text("Todavía no has añadido repositorios.", color = Muted)
        repos.forEach { repo ->
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Extension, null, tint = Blue, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(repo, fontWeight = FontWeight.SemiBold)
                        Text("Manifiesto registrado", color = Muted, fontSize = 11.sp)
                    }
                    IconButton(onClick = { onRemove(repo) }) { Icon(Icons.Default.DeleteOutline, "Quitar", tint = Muted) }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF10213A))) {
            Text(
                "Compatibilidad: Kino usa su propio entorno JavaScript (kino.fetch y API propia). Esta versión valida y registra manifiestos, pero no ejecuta plugin.js de Kino. Para reproducir desde una fuente hay que adaptar su proveedor al motor seguro de BlueFlix.",
                Modifier.padding(14.dp), color = Color(0xFFD3E4FA), fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun FeaturedCard() {
    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().height(155.dp).background(Brush.linearGradient(listOf(Color(0xFF063C70), Color(0xFF101827), Color(0xFF02050A)))), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Movie, null, tint = Color(0xFF58A9FF), modifier = Modifier.size(70.dp))
                Text("BLUEFLIX", color = Color.White, fontWeight = FontWeight.Black, modifier = Modifier.align(Alignment.BottomStart).padding(14.dp))
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Catálogo de ejemplo", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Añade fuentes de películas autorizadas para cargar títulos reales.", color = Muted, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, null, tint = Blue, modifier = Modifier.size(16.dp))
                    Text("  Contenido de demostración", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(name: String) {
    Surface(color = Color(0xFF0D1C31), shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Blue)) {
        Text(name, Modifier.padding(horizontal = 17.dp, vertical = 13.dp), color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(25.dp).background(Blue, RoundedCornerShape(3.dp)))
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(subtitle, color = Muted, modifier = Modifier.padding(start = 14.dp), fontSize = 13.sp)
    }
}

@Composable
private fun SimpleScreen(modifier: Modifier, title: String, description: String) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(description, color = Muted)
    }
}

private suspend fun validateRepo(repo: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
    try {
        val url = URL("https://raw.githubusercontent.com/$repo/HEAD/kino-plugin.json")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8000
            readTimeout = 8000
            requestMethod = "GET"
        }
        val code = conn.responseCode
        if (code !in 200..299) return@withContext false to "No se encontró kino-plugin.json (HTTP $code)."
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val id = json.optString("id")
        val name = json.optString("name", repo)
        val entry = json.optString("entry")
        if (id.isBlank() || name.isBlank() || entry != "plugin.js") {
            false to "El manifiesto no parece válido o no declara plugin.js."
        } else {
            true to name
        }
    } catch (e: Exception) {
        false to "No se pudo validar: ${e.message ?: "error de conexión"}"
    }
}
