package com.cxmt.manager

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Environment
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class Dlg {
    object NewFolder : Dlg()
    object NewFile : Dlg()
    object SortMenu : Dlg()
    class Rename(val f: File) : Dlg()
    class Delete(val fs: List<File>) : Dlg()
    class Props(val f: File) : Dlg()
    class Apk(val f: File) : Dlg()
    class ZipView(val f: File) : Dlg()
    class Hex(val f: File) : Dlg()
    class Hash(val f: File) : Dlg()
    class Compress(val fs: List<File>) : Dlg()
}

fun openExternal(ctx: Context, f: File, mimeOverride: String? = null) {
    try {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".provider", f)
        val mime = mimeOverride
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase())
            ?: "*/*"
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Abrir com"))
    } catch (e: Exception) {
        // sem app para abrir
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BrowserScreen(activity: ComponentActivity, panels: List<PanelState>, nav: (Screen) -> Unit, onExit: () -> Unit, pick: PickRequest? = null) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val root = remember { Environment.getExternalStorageDirectory() }
    var dual by remember { mutableStateOf(false) }
    var active by remember { mutableIntStateOf(0) }
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    var editing by remember { mutableStateOf<File?>(null) }
    var searching by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var fabOpen by remember { mutableStateOf(false) }
    var zipOrigin by remember { mutableStateOf<Pair<File, String>?>(null) }

    val cur = panels[active]
    val other = panels[1 - active]

    fun toast(m: String) { scope.launch { snack.showSnackbar(m) } }

    fun op(okMsg: String, block: () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                toast(okMsg)
            } catch (e: Exception) {
                toast("Erro: " + (e.message ?: e.javaClass.simpleName))
            }
            panels.forEach { it.refresh() }
        }
    }

    fun deliver(chosen: List<File>) {
        val files = chosen.filter { it.isFile }.let { if (pick?.multiple == true) it else it.take(1) }
        if (files.isEmpty()) return
        val uris = files.map { FileProvider.getUriForFile(ctx, ctx.packageName + ".provider", it) }
        val res = Intent()
        val cd = ClipData.newRawUri("", uris[0])
        uris.drop(1).forEach { cd.addItem(ClipData.Item(it)) }
        res.clipData = cd
        res.data = uris[0]
        res.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.setResult(Activity.RESULT_OK, res)
        activity.finish()
    }

    fun openFile(f: File) {
        if (pick != null && f.isFile) {
            deliver(listOf(f))
            return
        }
        zipOrigin = null
        val ext = f.extension.lowercase()
        when {
            f.isDirectory -> panels[active].open(f)
            Axml.isAxml(f) -> nav(Screen.Viewer(f.name, f))
            ext in setOf("db", "sqlite", "sqlite3", "db3") -> nav(Screen.Sqlite(f))
            ext == "dex" -> nav(Screen.Dex(f))
            FileOps.isApk(f) -> dlg = Dlg.Apk(f)
            FileOps.isZip(f) -> dlg = Dlg.ZipView(f)
            FileOps.isText(f) && f.length() < 2_000_000 -> editing = f
            else -> openExternal(ctx, f)
        }
    }

    fun openEntry(zip: File, name: String) {
        scope.launch {
            try {
                val f = withContext(Dispatchers.IO) { FileOps.extractEntry(zip, name, ctx.cacheDir) }
                openFile(f)
                zipOrigin = zip to name
            } catch (e: Exception) {
                toast("Erro: " + (e.message ?: "falhou"))
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            editing != null -> editing = null
            drawer.isOpen -> scope.launch { drawer.close() }
            searching -> { searching = false; cur.query = ""; cur.refresh() }
            cur.selected.isNotEmpty() -> cur.selected = emptySet()
            cur.up() -> {}
            else -> onExit()
        }
    }

    editing?.let { f ->
        Editor(f, zipOrigin, onClose = { editing = null; zipOrigin = null; panels.forEach { it.refresh() } }) { toast(it) }
        return
    }

    val shortcuts = remember {
        fun pub(t: String) = Environment.getExternalStoragePublicDirectory(t)
        listOf(
            "Armazenamento interno" to root,
            "Download" to pub(Environment.DIRECTORY_DOWNLOADS),
            "DCIM" to pub(Environment.DIRECTORY_DCIM),
            "Documentos" to pub(Environment.DIRECTORY_DOCUMENTS),
            "Músicas" to pub(Environment.DIRECTORY_MUSIC),
            "Imagens" to pub(Environment.DIRECTORY_PICTURES),
            "Vídeos" to pub(Environment.DIRECTORY_MOVIES),
            "Android/data" to File(root, "Android/data"),
            "Raiz do sistema (/)" to File("/")
        )
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Text("YuyoManager", Modifier.padding(20.dp), style = MaterialTheme.typography.titleLarge)
                NavigationDrawerItem(
                    label = { Text("Início") },
                    selected = false,
                    icon = { Icon(Icons.Default.Home, null) },
                    onClick = { scope.launch { drawer.close() }; onExit() },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                shortcuts.forEach { (name, f) ->
                    NavigationDrawerItem(
                        label = { Text(name) },
                        selected = false,
                        icon = { Icon(Icons.Default.Folder, null) },
                        onClick = {
                            panels[active].open(f)
                            scope.launch { drawer.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snack) },
            topBar = {
                Column {
                    TopAppBar(
                        navigationIcon = {
                            if (cur.selected.isNotEmpty()) {
                                IconButton(onClick = { cur.selected = emptySet() }) { Icon(Icons.Default.Close, "Cancelar") }
                            } else {
                                IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Menu") }
                            }
                        },
                        title = {
                            if (searching) {
                                TextField(
                                    value = cur.query,
                                    onValueChange = { cur.query = it; cur.refresh() },
                                    placeholder = { Text("Buscar nesta pasta") },
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent
                                    )
                                )
                            } else if (cur.selected.isNotEmpty()) {
                                Text("${cur.selected.size} selecionado(s)")
                            } else {
                                Text((if (pick != null) "Escolher • " else "") + cur.dir.name.ifEmpty { "/" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        },
                        actions = {
                            IconButton(onClick = {
                                searching = !searching
                                if (!searching) { cur.query = ""; cur.refresh() }
                            }) { Icon(Icons.Default.Search, "Buscar") }
                            IconButton(onClick = { dual = !dual }) {
                                Icon(Icons.Default.VerticalSplit, "Painel duplo")
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "Mais") }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Ordenar") }, onClick = { menuOpen = false; dlg = Dlg.SortMenu })
                                    DropdownMenuItem(
                                        text = { Text(if (cur.showHidden) "Ocultar arquivos ocultos" else "Mostrar arquivos ocultos") },
                                        onClick = { menuOpen = false; cur.showHidden = !cur.showHidden; cur.refresh() }
                                    )
                                    DropdownMenuItem(text = { Text("Atualizar") }, onClick = { menuOpen = false; cur.refresh() })
                                    DropdownMenuItem(
                                        text = { Text(if (cur.dir.path in Favs.list) "Remover dos favoritos" else "Favoritar esta pasta") },
                                        onClick = { menuOpen = false; Favs.toggle(ctx, cur.dir.path) }
                                    )
                                    DropdownMenuItem(text = { Text("Terminal") }, onClick = { menuOpen = false; nav(Screen.Terminal) })
                                    DropdownMenuItem(text = { Text("Compartilhar pasta (Wi-Fi)") }, onClick = { menuOpen = false; nav(Screen.Server(cur.dir)) })
                                    DropdownMenuItem(text = { Text("Início") }, onClick = { menuOpen = false; onExit() })
                                }
                            }
                        }
                    )
                    Breadcrumb(cur.dir) { cur.open(it) }
                }
            },
            bottomBar = {
                if (pick != null && cur.selected.isNotEmpty()) {
                    BottomAppBar {
                        Text("  ${cur.selected.size} selecionado(s)", Modifier.weight(1f))
                        Button(onClick = { deliver(cur.selected.toList()) }, modifier = Modifier.padding(end = 12.dp)) { Text("Escolher") }
                    }
                } else if (cur.selected.isNotEmpty()) {
                    BottomAppBar {
                        val sel = cur.selected.toList()
                        IconButton(onClick = { Clip.data = sel to false; cur.selected = emptySet(); toast("Copiado") }) { Icon(Icons.Default.ContentCopy, "Copiar") }
                        IconButton(onClick = { Clip.data = sel to true; cur.selected = emptySet(); toast("Recortado") }) { Icon(Icons.Default.ContentCut, "Mover") }
                        IconButton(onClick = { dlg = Dlg.Delete(sel) }) { Icon(Icons.Default.Delete, "Excluir") }
                        if (sel.size == 1) {
                            IconButton(onClick = { dlg = Dlg.Rename(sel[0]) }) { Icon(Icons.Default.Edit, "Renomear") }
                        }
                        IconButton(onClick = { cur.selected = cur.items.toSet() }) { Icon(Icons.Default.SelectAll, "Selecionar tudo") }
                        Box {
                            IconButton(onClick = { moreOpen = true }) { Icon(Icons.Default.MoreVert, "Mais") }
                            DropdownMenu(expanded = moreOpen, onDismissRequest = { moreOpen = false }) {
                                DropdownMenuItem(text = { Text("Compactar (ZIP)") }, onClick = { moreOpen = false; dlg = Dlg.Compress(sel) })
                                if (sel.size == 1) {
                                    val f = sel[0]
                                    DropdownMenuItem(text = { Text("Propriedades") }, onClick = { moreOpen = false; dlg = Dlg.Props(f) })
                                    if (f.isFile) {
                                        DropdownMenuItem(text = { Text("Hash (MD5/SHA)") }, onClick = { moreOpen = false; dlg = Dlg.Hash(f) })
                                        DropdownMenuItem(text = { Text("Visualizador HEX") }, onClick = { moreOpen = false; dlg = Dlg.Hex(f) })
                                        DropdownMenuItem(text = { Text("Editar como texto") }, onClick = { moreOpen = false; editing = f })
                                        DropdownMenuItem(text = { Text("Abrir com...") }, onClick = { moreOpen = false; openExternal(ctx, f) })
                                    }
                                }
                            }
                        }
                    }
                } else if (Clip.data != null) {
                    BottomAppBar {
                        val c = Clip.data!!
                        Text("  ${c.first.size} item(ns) ${if (c.second) "para mover" else "para copiar"}", Modifier.weight(1f))
                        TextButton(onClick = { Clip.data = null }) { Text("Cancelar") }
                        Button(onClick = {
                            val dest = cur.dir
                            val (files, cut) = c
                            Clip.data = null
                            op(if (cut) "Movido" else "Copiado") {
                                files.forEach { if (cut) FileOps.move(it, dest) else FileOps.copy(it, dest) }
                            }
                        }, modifier = Modifier.padding(end = 12.dp)) { Text("Colar aqui") }
                    }
                }
            },
            floatingActionButton = {
                if (cur.selected.isEmpty()) {
                    Box {
                        FloatingActionButton(onClick = { fabOpen = true }) { Icon(Icons.Default.Add, "Novo") }
                        DropdownMenu(expanded = fabOpen, onDismissRequest = { fabOpen = false }) {
                            DropdownMenuItem(text = { Text("Nova pasta") }, onClick = { fabOpen = false; dlg = Dlg.NewFolder })
                            DropdownMenuItem(text = { Text("Novo arquivo") }, onClick = { fabOpen = false; dlg = Dlg.NewFile })
                        }
                    }
                }
            }
        ) { pad ->
            BoxWithConstraints(Modifier.padding(pad).fillMaxSize()) {
                val wide = maxWidth > 600.dp
                @Composable
                fun pane(i: Int, m: Modifier) {
                    PanelView(panels[i], dual && active == i, m, onActivate = { active = i }, onOpen = { openFile(it) })
                }
                if (!dual) {
                    pane(active, Modifier.fillMaxSize())
                } else if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        pane(0, Modifier.weight(1f).fillMaxHeight())
                        pane(1, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        pane(0, Modifier.weight(1f).fillMaxWidth())
                        pane(1, Modifier.weight(1f).fillMaxWidth())
                    }
                }
            }
        }
    }

    // ---------- Diálogos ----------
    when (val d = dlg) {
        null -> {}
        Dlg.NewFolder -> InputDialog("Nova pasta", "", { dlg = null }) { name ->
            dlg = null
            val dir = cur.dir
            op("Pasta criada") { if (!File(dir, name).mkdirs()) throw java.io.IOException("Não foi possível criar") }
        }
        Dlg.NewFile -> InputDialog("Novo arquivo", "", { dlg = null }) { name ->
            dlg = null
            val dir = cur.dir
            op("Arquivo criado") { if (!File(dir, name).createNewFile()) throw java.io.IOException("Já existe ou sem permissão") }
        }
        is Dlg.Rename -> InputDialog("Renomear", d.f.name, { dlg = null }) { name ->
            dlg = null
            cur.selected = emptySet()
            op("Renomeado") { if (!d.f.renameTo(File(d.f.parentFile, name))) throw java.io.IOException("Falha ao renomear") }
        }
        is Dlg.Delete -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Excluir") },
            text = { Text("Excluir ${d.fs.size} item(ns) permanentemente?") },
            confirmButton = {
                TextButton(onClick = {
                    dlg = null
                    cur.selected = emptySet()
                    op("Excluído") { d.fs.forEach { FileOps.delete(it) } }
                }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancelar") } }
        )
        is Dlg.Compress -> {
            val def = if (d.fs.size == 1) d.fs[0].nameWithoutExtension + ".zip" else "arquivos.zip"
            InputDialog("Compactar em ZIP", def, { dlg = null }) { name ->
                dlg = null
                cur.selected = emptySet()
                val dir = cur.dir
                op("ZIP criado") { FileOps.zip(d.fs, FileOps.unique(File(dir, name))) }
            }
        }
        Dlg.SortMenu -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Ordenar por") },
            text = {
                Column {
                    SortMode.values().forEach { m ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = cur.sort == m, onClick = { cur.sort = m; cur.refresh(); dlg = null })
                            Text(m.label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dlg = null }) { Text("Fechar") } }
        )
        is Dlg.Props -> {
            var size by remember { mutableStateOf("calculando...") }
            LaunchedEffect(d.f) { size = withContext(Dispatchers.IO) { FileOps.human(FileOps.totalSize(d.f)) } }
            val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text("Propriedades") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Nome: ${d.f.name}")
                        Text("Caminho: ${d.f.absolutePath}")
                        Text("Tipo: ${if (d.f.isDirectory) "Pasta" else "Arquivo"}")
                        Text("Tamanho: $size")
                        Text("Modificado: ${fmt.format(Date(d.f.lastModified()))}")
                        Text("Leitura: ${d.f.canRead()}  Escrita: ${d.f.canWrite()}  Execução: ${d.f.canExecute()}")
                    }
                },
                confirmButton = { TextButton(onClick = { dlg = null }) { Text("Fechar") } }
            )
        }
        is Dlg.Hash -> {
            var res by remember { mutableStateOf("calculando...") }
            LaunchedEffect(d.f) {
                res = withContext(Dispatchers.IO) {
                    try {
                        "MD5:\n${FileOps.hash(d.f, "MD5")}\n\nSHA-1:\n${FileOps.hash(d.f, "SHA-1")}\n\nSHA-256:\n${FileOps.hash(d.f, "SHA-256")}"
                    } catch (e: Exception) { "Erro: ${e.message}" }
                }
            }
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text(d.f.name) },
                text = { Text(res, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
                confirmButton = { TextButton(onClick = { dlg = null }) { Text("Fechar") } }
            )
        }
        is Dlg.Hex -> {
            var res by remember { mutableStateOf("carregando...") }
            LaunchedEffect(d.f) { res = withContext(Dispatchers.IO) { try { FileOps.hexDump(d.f) } catch (e: Exception) { "Erro: ${e.message}" } } }
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text("HEX - ${d.f.name}") },
                text = {
                    Box(Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                        Text(res, fontFamily = FontFamily.Monospace, fontSize = 10.sp, softWrap = false)
                    }
                },
                confirmButton = { TextButton(onClick = { dlg = null }) { Text("Fechar") } }
            )
        }
        is Dlg.ZipView -> {
            var list by remember { mutableStateOf<List<Pair<String, Long>>?>(null) }
            var err by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(d.f) {
                try { list = withContext(Dispatchers.IO) { FileOps.listZip(d.f) } } catch (e: Exception) { err = e.message }
            }
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text(d.f.name) },
                text = {
                    when {
                        err != null -> Text("Erro: $err")
                        list == null -> Text("Lendo...")
                        else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(list!!) { (n, s) ->
                                Text(
                                    "$n  (${FileOps.human(maxOf(s, 0))})", fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth()
                                        .combinedClickable(onClick = { if (!n.endsWith("/")) { dlg = null; openEntry(d.f, n) } })
                                        .padding(vertical = 7.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Row {
                        TextButton(onClick = {
                            dlg = null
                            val dest = File(d.f.parentFile, d.f.nameWithoutExtension)
                            op("Extraído") { FileOps.unzip(d.f, FileOps.unique(dest)) }
                        }) { Text("Extrair") }
                        TextButton(onClick = {
                            dlg = null
                            op("Extraído aqui") { FileOps.unzip(d.f, d.f.parentFile!!) }
                        }) { Text("Aqui") }
                    }
                },
                dismissButton = { TextButton(onClick = { dlg = null }) { Text("Fechar") } }
            )
        }
        is Dlg.Apk -> {
            val pm = ctx.packageManager
            val info = remember(d.f) {
                try {
                    pm.getPackageArchiveInfo(d.f.absolutePath, PackageManager.GET_PERMISSIONS)?.also {
                        it.applicationInfo?.sourceDir = d.f.absolutePath
                        it.applicationInfo?.publicSourceDir = d.f.absolutePath
                    }
                } catch (e: Exception) { null }
            }
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text(info?.applicationInfo?.loadLabel(pm)?.toString() ?: d.f.name) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (info == null) {
                            Text("Não foi possível ler o APK.")
                        } else {
                            Text("Pacote: ${info.packageName}", fontSize = 13.sp)
                            Text("Versão: ${info.versionName} (${if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()})", fontSize = 13.sp)
                            Text("Tamanho: ${FileOps.human(d.f.length())}  •  ${(info.requestedPermissions ?: emptyArray()).size} permissões", fontSize = 13.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        ActionBtn("Instalar") { dlg = null; openExternal(ctx, d.f, "application/vnd.android.package-archive") }
                        ActionBtn("Ver conteúdo (ZIP / DEX / recursos)") { dlg = Dlg.ZipView(d.f) }
                        ActionBtn("Ver AndroidManifest.xml") { dlg = null; openEntry(d.f, "AndroidManifest.xml") }
                        ActionBtn("Assinar APK (v1 + v2 + v3)") {
                            dlg = null
                            val out = FileOps.unique(File(d.f.parentFile, d.f.nameWithoutExtension + "_assinado.apk"))
                            op("Assinado: " + out.name) { Signer.sign(ctx, d.f, out) }
                        }
                        ActionBtn("Extrair tudo para uma pasta") {
                            dlg = null
                            val dest = FileOps.unique(File(d.f.parentFile, d.f.nameWithoutExtension))
                            op("Extraído") { FileOps.unzip(d.f, dest) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { dlg = null }) { Text("Fechar") } }
            )
        }
    }
}

@Composable
fun InputDialog(title: String, initial: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank() && !text.contains('/')) onOk(text.trim()) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun Breadcrumb(dir: File, onGo: (File) -> Unit) {
    val parts = remember(dir) {
        val res = ArrayList<Pair<String, File>>()
        var f: File? = dir
        while (f != null) {
            res.add(0, (f.name.ifEmpty { "/" }) to f)
            f = f.parentFile
        }
        res
    }
    val scroll = rememberScrollState(Int.MAX_VALUE)
    LaunchedEffect(dir) { scroll.scrollTo(scroll.maxValue) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        parts.forEachIndexed { i, (n, f) ->
            if (i > 0) Text("›", Modifier.padding(horizontal = 2.dp))
            TextButton(onClick = { onGo(f) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text(n, fontSize = 13.sp) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PanelView(p: PanelState, highlighted: Boolean, modifier: Modifier, onActivate: () -> Unit, onOpen: (File) -> Unit) {
    val fmt = remember { SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()) }
    val m = if (highlighted) modifier.border(2.dp, MaterialTheme.colorScheme.primary) else modifier
    if (p.items.isEmpty()) {
        Box(m.clickableNoRipple(onActivate), contentAlignment = Alignment.Center) { Text("Pasta vazia") }
        return
    }
    LazyColumn(m) {
        items(p.items, key = { it.absolutePath }) { f ->
            val sel = f in p.selected
            Row(
                Modifier.fillMaxWidth()
                    .background(if (sel) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                    .combinedClickable(
                        onClick = {
                            onActivate()
                            if (p.selected.isNotEmpty()) p.toggle(f) else onOpen(f)
                        },
                        onLongClick = { onActivate(); p.toggle(f) }
                    )
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(iconFor(f), null, tint = tintFor(f), modifier = Modifier.size(36.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = if (f.isDirectory) "${f.list()?.size ?: 0} item(ns)" else FileOps.human(f.length())
                    Text("${fmt.format(Date(f.lastModified()))}  •  $sub", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                }
                if (p.selected.isNotEmpty()) Checkbox(checked = sel, onCheckedChange = { p.toggle(f) })
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.combinedClickable(onClick = onClick)

fun iconFor(f: File): ImageVector {
    if (f.isDirectory) return Icons.Default.Folder
    return when (f.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> Icons.Default.Image
        "mp4", "mkv", "avi", "3gp", "webm" -> Icons.Default.Movie
        "mp3", "wav", "ogg", "flac", "m4a" -> Icons.Default.MusicNote
        "apk" -> Icons.Default.Android
        "zip", "rar", "7z", "jar", "tar", "gz" -> Icons.Default.FolderZip
        "txt", "md", "log", "pdf", "doc", "docx" -> Icons.Default.Description
        "kt", "java", "js", "py", "xml", "json", "html", "css", "smali", "gd" -> Icons.Default.Code
        else -> Icons.Default.InsertDriveFile
    }
}

fun tintFor(f: File): Color {
    if (f.isDirectory) return Color(0xFFFFB300)
    return when (f.extension.lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> Color(0xFF43A047)
        "mp4", "mkv", "avi", "3gp", "webm" -> Color(0xFFE53935)
        "mp3", "wav", "ogg", "flac", "m4a" -> Color(0xFF8E24AA)
        "apk" -> Color(0xFF3DDC84)
        "zip", "rar", "7z", "jar", "tar", "gz" -> Color(0xFFFB8C00)
        "kt", "java", "js", "py", "xml", "json", "html", "css", "smali", "gd" -> Color(0xFF1E88E5)
        else -> Color(0xFF78909C)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Editor(file: File, zipTarget: Pair<File, String>?, onClose: () -> Unit, toast: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(try { file.readText() } catch (e: Exception) { "" }) }
    var dirty by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var repl by remember { mutableStateOf("") }
    BackHandler { onClose() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(file.name + if (dirty) " *" else "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Default.Close, "Fechar") } },
                actions = {
                    IconButton(onClick = { showFind = !showFind }) { Icon(Icons.Default.Search, "Buscar e substituir") }
                    IconButton(onClick = {
                        try { file.writeText(text); dirty = false; toast("Salvo") } catch (e: Exception) { toast("Erro: ${e.message}") }
                    }) { Icon(Icons.Default.Save, "Salvar") }
                    if (zipTarget != null) {
                        IconButton(onClick = {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        file.writeText(text)
                                        FileOps.replaceInZip(zipTarget.first, zipTarget.second, file)
                                    }
                                    dirty = false
                                    toast("Atualizado dentro de ${zipTarget.first.name}. Assine o APK de novo se for um APK.")
                                } catch (e: Exception) { toast("Erro: ${e.message}") }
                            }
                        }) { Icon(Icons.Default.FolderZip, "Salvar no ZIP") }
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            if (showFind) {
                val count = remember(text, find) { if (find.isEmpty()) 0 else text.split(find).size - 1 }
                Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(find, { find = it }, Modifier.weight(1f), singleLine = true, label = { Text("Buscar") })
                    OutlinedTextField(repl, { repl = it }, Modifier.weight(1f), singleLine = true, label = { Text("Substituir por") })
                }
                Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("$count ocorrência(s)", Modifier.weight(1f), fontSize = 12.sp)
                    TextButton(enabled = find.isNotEmpty() && count > 0, onClick = {
                        text = text.replace(find, repl)
                        dirty = true
                    }) { Text("Substituir tudo") }
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; dirty = true },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            )
        }
    }
}
