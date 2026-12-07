package com.cxmt.manager

import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Cat(val label: String, val icon: ImageVector, val color: Color) {
    IMAGES("Imagens", Icons.Default.Image, Color(0xFF43A047)),
    VIDEOS("Vídeos", Icons.Default.Movie, Color(0xFFE53935)),
    AUDIO("Músicas", Icons.Default.MusicNote, Color(0xFF8E24AA)),
    DOCS("Documentos", Icons.Default.Description, Color(0xFF1E88E5)),
    DOWNLOADS("Downloads", Icons.Default.Download, Color(0xFF00897B)),
    APKS("APKs", Icons.Default.Android, Color(0xFF3DDC84)),
    ZIPS("Compactados", Icons.Default.FolderZip, Color(0xFFFB8C00)),
    RECENT("Recentes", Icons.Default.History, Color(0xFF6D4C41))
}

object MediaQuery {
    fun query(ctx: Context, cat: Cat): List<File> {
        val uri = MediaStore.Files.getContentUri("external")
        val d = MediaStore.Files.FileColumns.DATA
        val mt = MediaStore.Files.FileColumns.MEDIA_TYPE
        val mime = MediaStore.Files.FileColumns.MIME_TYPE
        val size = MediaStore.Files.FileColumns.SIZE
        var args: Array<String>? = null
        val sel: String = when (cat) {
            Cat.IMAGES -> { args = arrayOf("1"); "$mt=?" }
            Cat.AUDIO -> { args = arrayOf("2"); "$mt=?" }
            Cat.VIDEOS -> { args = arrayOf("3"); "$mt=?" }
            Cat.DOCS -> "$mime LIKE 'text/%' OR $mime='application/pdf' OR $mime LIKE '%officedocument%' OR $mime='application/msword' OR $mime LIKE 'application/vnd.ms-%'"
            Cat.DOWNLOADS -> "$d LIKE '%/Download/%' AND $size > 0"
            Cat.APKS -> "$d LIKE '%.apk'"
            Cat.ZIPS -> "$d LIKE '%.zip' OR $d LIKE '%.rar' OR $d LIKE '%.7z' OR $d LIKE '%.tar' OR $d LIKE '%.gz'"
            Cat.RECENT -> "$d NOT LIKE '%/.%' AND $d NOT LIKE '%/Android/%' AND $size > 0"
        }
        val sort = MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC"
        val res = ArrayList<File>()
        ctx.contentResolver.query(uri, arrayOf(d), sel, args, sort)?.use { c ->
            while (c.moveToNext() && res.size < 500) {
                val p = c.getString(0) ?: continue
                val f = File(p)
                if (f.isFile) res.add(f)
            }
        }
        return res
    }
}

data class Vol(val name: String, val dir: File, val total: Long, val free: Long, val icon: ImageVector)

fun storageVolumes(ctx: Context, root: File): List<Vol> {
    val res = ArrayList<Vol>()
    fun add(name: String, d: File, icon: ImageVector) {
        try {
            val s = StatFs(d.path)
            res.add(Vol(name, d, s.totalBytes, s.availableBytes, icon))
        } catch (e: Exception) {
        }
    }
    add("Armazenamento interno", root, Icons.Default.Storage)
    ctx.getExternalFilesDirs(null).drop(1).forEach { f ->
        if (f != null) add("Cartão SD", File(f.absolutePath.substringBefore("/Android")), Icons.Default.SdCard)
    }
    add("Raiz do sistema", File("/"), Icons.Default.AdminPanelSettings)
    return res
}

class HomeTile(val label: String, val icon: ImageVector, val color: Color, val action: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(root: File, nav: (Screen) -> Unit, openDir: (File) -> Unit) {
    val ctx = LocalContext.current
    val vols = remember { storageVolumes(ctx, root) }

    val cats = Cat.values().filter { it != Cat.RECENT }.map { c ->
        HomeTile(c.label, c.icon, c.color) { nav(Screen.Category(c)) }
    } + HomeTile("Apps", Icons.Default.Apps, Color(0xFF5E35B1)) { nav(Screen.Apps) }

    val tools = listOf(
        HomeTile("Recentes", Icons.Default.History, Color(0xFF6D4C41)) { nav(Screen.Category(Cat.RECENT)) },
        HomeTile("Terminal", Icons.Default.Terminal, Color(0xFF37474F)) { nav(Screen.Terminal) },
        HomeTile("Servidor Wi-Fi", Icons.Default.Wifi, Color(0xFF039BE5)) { nav(Screen.Server(root)) },
        HomeTile("Raiz (/)", Icons.Default.AdminPanelSettings, Color(0xFFD81B60)) { openDir(File("/")) },
        HomeTile("Android/data", Icons.Default.Folder, Color(0xFFFFB300)) { openDir(File(root, "Android/data")) },
        HomeTile("Android/obb", Icons.Default.Folder, Color(0xFFFFB300)) { openDir(File(root, "Android/obb")) },
        HomeTile("Gerenciador", Icons.Default.FolderOpen, Color(0xFF00ACC1)) { openDir(root) }
    )

    Scaffold(topBar = { TopAppBar(title = { Text("YuyoManager") }) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            SectionTitle("Armazenamento")
            vols.forEach { v -> StorageCard(v) { openDir(v.dir) } }

            SectionTitle("Categorias")
            TileGrid(cats)

            SectionTitle("Ferramentas e atalhos")
            TileGrid(tools)

            if (Favs.list.isNotEmpty()) {
                SectionTitle("Favoritos")
                Favs.list.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { openDir(File(p)) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Star, null, tint = Color(0xFFFFB300))
                        Spacer(Modifier.width(14.dp))
                        Text(p, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun SectionTitle(t: String) {
    Text(
        t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

@Composable
fun StorageCard(v: Vol, onClick: () -> Unit) {
    val used = (v.total - v.free).coerceAtLeast(0)
    val frac = if (v.total > 0) used.toFloat() / v.total.toFloat() else 0f
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(v.icon, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(v.name, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                Text("${FileOps.human(used)} usados de ${FileOps.human(v.total)}", fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun TileGrid(tiles: List<HomeTile>) {
    tiles.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth()) {
            row.forEach { t ->
                Column(
                    Modifier.weight(1f).clickable { t.action() }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(t.color),
                        contentAlignment = Alignment.Center
                    ) { Icon(t.icon, null, tint = Color.White) }
                    Spacer(Modifier.height(4.dp))
                    Text(t.label, fontSize = 11.sp, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CategoryScreen(cat: Cat, onBack: () -> Unit, showIn: (File) -> Unit) {
    val ctx = LocalContext.current
    var files by remember { mutableStateOf<List<File>?>(null) }
    LaunchedEffect(cat) { files = withContext(Dispatchers.IO) { MediaQuery.query(ctx, cat) } }
    BackHandler(onBack = onBack)
    val fmt = remember { SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()) }
    val external = cat == Cat.IMAGES || cat == Cat.VIDEOS || cat == Cat.AUDIO || cat == Cat.DOCS

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(cat.label) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar") } }
        )
    }) { pad ->
        val list = files
        when {
            list == null -> Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { Text("Nada encontrado") }
            else -> LazyColumn(Modifier.padding(pad)) {
                items(list, key = { it.absolutePath }) { f ->
                    Row(
                        Modifier.fillMaxWidth()
                            .combinedClickable(
                                onClick = { if (external) openExternal(ctx, f) else showIn(f) },
                                onLongClick = { showIn(f) }
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(iconFor(f), null, tint = tintFor(f), modifier = Modifier.size(36.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${fmt.format(Date(f.lastModified()))}  •  ${FileOps.human(f.length())}",
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.outline
                            )
                            Text(
                                f.parent ?: "", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }
            }
        }
    }
}
