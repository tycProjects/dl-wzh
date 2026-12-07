package com.cxmt.manager

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import kotlin.concurrent.thread

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Voltar") } },
        actions = actions
    )
}

// ===================================================================== APPS

data class AppItem(val label: String, val pkg: String, val version: String, val apk: String, val system: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(onBack: () -> Unit, openDir: (File) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var filter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf<AppItem?>(null) }
    BackHandler(onBack = onBack)

    fun toast(m: String) { scope.launch { snack.showSnackbar(m) } }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.getInstalledPackages(0).mapNotNull { pi ->
                val ai = pi.applicationInfo ?: return@mapNotNull null
                AppItem(
                    ai.loadLabel(pm).toString(), pi.packageName, pi.versionName ?: "",
                    ai.sourceDir, (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                )
            }.sortedBy { it.label.lowercase() }
        }
    }

    Scaffold(
        topBar = { ToolBar("Apps instalados", onBack) },
        snackbarHost = { SnackbarHost(snack) }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Usuário", "Sistema", "Todos").forEachIndexed { i, n ->
                    FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(n) })
                }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                placeholder = { Text("Buscar app ou pacote") },
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            )
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val shown = list.filter {
                    (filter == 2 || (filter == 0 && !it.system) || (filter == 1 && it.system)) &&
                        (query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true))
                }
                Text("${shown.size} app(s)", Modifier.padding(horizontal = 16.dp), fontSize = 12.sp)
                LazyColumn {
                    items(shown, key = { it.pkg }) { a ->
                        val icon by produceState<ImageBitmap?>(null, a.pkg) {
                            value = withContext(Dispatchers.IO) {
                                try { ctx.packageManager.getApplicationIcon(a.pkg).toBitmap(96, 96).asImageBitmap() } catch (e: Exception) { null }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().clickable { sel = a }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val ic = icon
                            if (ic != null) Image(ic, null, Modifier.size(40.dp))
                            else Icon(Icons.Default.Android, null, Modifier.size(40.dp))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(a.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${a.pkg}  •  v${a.version}", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                }
            }
        }
    }

    sel?.let { a ->
        fun act(block: () -> Unit) {
            try { block() } catch (e: Exception) { toast("Erro: " + (e.message ?: "falhou")) }
        }
        AlertDialog(
            onDismissRequest = { sel = null },
            title = { Text(a.label) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(a.pkg, fontSize = 12.sp)
                    Text("Versão ${a.version}  •  ${FileOps.human(File(a.apk).length())}", fontSize = 12.sp)
                    Text(a.apk, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                    Spacer(Modifier.height(8.dp))
                    ActionBtn("Abrir") {
                        sel = null
                        act {
                            val i = ctx.packageManager.getLaunchIntentForPackage(a.pkg)
                            if (i == null) toast("Este app não tem tela inicial") else ctx.startActivity(i)
                        }
                    }
                    ActionBtn("Informações do app") {
                        sel = null
                        act { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg))) }
                    }
                    ActionBtn("Extrair APK (pasta Download/YuyoManager)") {
                        sel = null
                        scope.launch {
                            try {
                                val out = withContext(Dispatchers.IO) { extractApk(a) }
                                toast("Salvo em ${out.absolutePath}")
                            } catch (e: Exception) { toast("Erro: " + e.message) }
                        }
                    }
                    ActionBtn("Compartilhar APK") {
                        sel = null
                        scope.launch {
                            try {
                                val out = withContext(Dispatchers.IO) { extractApk(a) }
                                val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".provider", out)
                                val i = Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
                                    .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                ctx.startActivity(Intent.createChooser(i, "Compartilhar APK"))
                            } catch (e: Exception) { toast("Erro: " + e.message) }
                        }
                    }
                    ActionBtn("Ver pasta do APK") {
                        sel = null
                        File(a.apk).parentFile?.let { openDir(it) }
                    }
                    ActionBtn("Desinstalar") {
                        sel = null
                        act { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + a.pkg))) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { sel = null }) { Text("Fechar") } }
        )
    }
}

@Composable
fun ActionBtn(text: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(text, modifier = Modifier.fillMaxWidth())
    }
}

fun extractApk(a: AppItem): File {
    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "YuyoManager")
    dir.mkdirs()
    val safe = a.label.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val out = FileOps.unique(File(dir, safe + "_" + a.version + ".apk"))
    File(a.apk).copyTo(out)
    return out
}

// ================================================================= TERMINAL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(startDir: File, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var out by remember { mutableStateOf("YuyoManager Terminal\nUse 'cd' para mudar de pasta.\n\n") }
    var input by remember { mutableStateOf("") }
    var su by remember { mutableStateOf(false) }
    var cwd by remember { mutableStateOf(startDir) }
    var running by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    BackHandler(onBack = onBack)
    LaunchedEffect(out) { scroll.scrollTo(scroll.maxValue) }

    fun append(s: String) {
        out = (out + s).takeLast(30000)
    }

    fun run(cmd: String) {
        append("${if (su) "#" else "$"} ${cwd.absolutePath} > $cmd\n")
        if (cmd.trim() == "clear") { out = ""; return }
        if (cmd.trim() == "cd" || cmd.trim().startsWith("cd ")) {
            val arg = cmd.trim().removePrefix("cd").trim().ifEmpty { "/storage/emulated/0" }
            val target = if (arg.startsWith("/")) File(arg) else File(cwd, arg)
            val canon = try { target.canonicalFile } catch (e: Exception) { target }
            if (canon.isDirectory) cwd = canon else append("cd: pasta não encontrada\n")
            return
        }
        running = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val args = if (su) listOf("su", "-c", "cd '" + cwd.absolutePath + "' && " + cmd)
                    else listOf("sh", "-c", cmd)
                    val p = ProcessBuilder(args).directory(cwd).redirectErrorStream(true).start()
                    p.inputStream.bufferedReader().forEachLine { append(it + "\n") }
                    val code = p.waitFor()
                    append("[código de saída $code]\n\n")
                }
            } catch (e: Exception) {
                append("Erro: ${e.message}\n\n")
            }
            running = false
        }
    }

    Scaffold(topBar = {
        ToolBar("Terminal", onBack) {
            FilterChip(selected = su, onClick = { su = !su }, label = { Text("root (su)") })
            Spacer(Modifier.width(8.dp))
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            SelectionContainer(Modifier.weight(1f).fillMaxWidth()) {
                Text(
                    out, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    modifier = Modifier.verticalScroll(scroll).padding(8.dp).fillMaxWidth()
                )
            }
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it }, singleLine = true,
                    placeholder = { Text("comando") }, modifier = Modifier.weight(1f)
                )
                IconButton(
                    enabled = !running && input.isNotBlank(),
                    onClick = { val c = input; input = ""; run(c) }
                ) { Icon(Icons.Default.Send, "Executar") }
            }
        }
    }
}

// ============================================================ SERVIDOR HTTP

class HttpShare(private val root: File, private val port: Int, val pin: String) {
    private var ss: ServerSocket? = null

    fun start() {
        val s = ServerSocket(port)
        ss = s
        thread(isDaemon = true) {
            while (true) {
                val c = try { s.accept() } catch (e: Exception) { break }
                thread(isDaemon = true) { try { handle(c) } catch (e: Exception) { } }
            }
        }
    }

    fun stop() {
        try { ss?.close() } catch (e: Exception) { }
        ss = null
    }

    private fun handle(s: Socket) {
        s.use {
            val r = it.getInputStream().bufferedReader(Charsets.ISO_8859_1)
            val first = r.readLine() ?: return
            while (true) {
                val h = r.readLine() ?: break
                if (h.isEmpty()) break
            }
            val out = it.getOutputStream()
            val parts = first.split(" ")
            if (parts.size < 2 || parts[0] != "GET") { reply(out, 405, "Método não permitido"); return }
            val path = URLDecoder.decode(parts[1].substringBefore('?'), "UTF-8")
            val prefix = "/$pin"
            if (path != prefix && !path.startsWith("$prefix/")) { reply(out, 403, "Acesso negado"); return }
            val rel = path.removePrefix(prefix)
            val f = File(root, rel).canonicalFile
            val base = root.canonicalPath
            if (f.path != base && !f.path.startsWith(base + File.separator)) { reply(out, 403, "Acesso negado"); return }
            if (!f.exists()) { reply(out, 404, "Não encontrado"); return }
            if (f.isDirectory) {
                val sb = StringBuilder("<html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width'><title>YuyoManager</title></head><body><h3>")
                sb.append(html(f.name.ifEmpty { "/" })).append("</h3><ul>")
                val relBase = rel.trimEnd('/')
                f.listFiles()?.sortedWith(compareByDescending<File> { it.isDirectory }.thenBy { it.name.lowercase() })?.forEach { k ->
                    val href = "/$pin" + relBase + "/" + URLEncoder.encode(k.name, "UTF-8").replace("+", "%20")
                    sb.append("<li><a href='").append(href).append("'>").append(html(k.name))
                    if (k.isDirectory) sb.append("/")
                    sb.append("</a> ").append(if (k.isFile) FileOps.human(k.length()) else "").append("</li>")
                }
                sb.append("</ul></body></html>")
                val bytes = sb.toString().toByteArray(Charsets.UTF_8)
                header(out, 200, "text/html; charset=utf-8", bytes.size.toLong())
                out.write(bytes)
            } else {
                val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
                header(out, 200, mime, f.length())
                f.inputStream().use { i -> i.copyTo(out) }
            }
            out.flush()
        }
    }

    private fun html(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun header(out: java.io.OutputStream, code: Int, mime: String, len: Long) {
        val h = "HTTP/1.1 $code ${if (code == 200) "OK" else "Error"}\r\nContent-Type: $mime\r\nContent-Length: $len\r\nConnection: close\r\n\r\n"
        out.write(h.toByteArray(Charsets.ISO_8859_1))
    }

    private fun reply(out: java.io.OutputStream, code: Int, msg: String) {
        val b = msg.toByteArray(Charsets.UTF_8)
        header(out, code, "text/plain; charset=utf-8", b.size.toLong())
        out.write(b)
        out.flush()
    }
}

fun localIp(): String? {
    try {
        val en = NetworkInterface.getNetworkInterfaces()
        while (en.hasMoreElements()) {
            val ni = en.nextElement()
            val ad = ni.inetAddresses
            while (ad.hasMoreElements()) {
                val a = ad.nextElement()
                if (a is Inet4Address && !a.isLoopbackAddress && a.isSiteLocalAddress) return a.hostAddress
            }
        }
    } catch (e: Exception) {
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerScreen(dir: File, onBack: () -> Unit) {
    val server = remember { HttpShare(dir, 8080, (1000..9999).random().toString()) }
    var running by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onBack)
    DisposableEffect(Unit) { onDispose { server.stop() } }
    val ip = remember(running) { localIp() }

    Scaffold(topBar = { ToolBar("Servidor Wi-Fi", onBack) }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).fillMaxSize()) {
            Text("Compartilha a pasta abaixo pela rede Wi-Fi: qualquer aparelho conectado na mesma rede e com o endereço consegue baixar os arquivos pelo navegador.")
            Spacer(Modifier.height(12.dp))
            Text(dir.absolutePath, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
            Button(onClick = {
                if (running) {
                    server.stop()
                    running = false
                } else {
                    try {
                        server.start()
                        running = true
                        err = null
                    } catch (e: Exception) {
                        err = e.message
                    }
                }
            }) { Text(if (running) "Parar servidor" else "Iniciar servidor") }
            Spacer(Modifier.height(16.dp))
            if (running) {
                Text("Abra no navegador:")
                SelectionContainer {
                    Text(
                        "http://${ip ?: "IP-do-celular"}:8080/${server.pin}/",
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text("O número no endereço funciona como senha simples. Só deixe o servidor ligado em redes em que você confia e pare quando terminar.", fontSize = 12.sp)
            }
            err?.let { Text("Erro: $it", color = MaterialTheme.colorScheme.error) }
        }
    }
}

// ================================================================== SQLITE

fun runSql(db: SQLiteDatabase, sql: String, limit: Int = 300): Pair<List<String>, List<List<String>>> {
    db.rawQuery(sql, null).use { c ->
        val cols = c.columnNames.toList()
        val rows = ArrayList<List<String>>()
        while (c.moveToNext() && rows.size < limit) {
            rows.add(cols.indices.map { i ->
                when (c.getType(i)) {
                    Cursor.FIELD_TYPE_NULL -> "NULL"
                    Cursor.FIELD_TYPE_BLOB -> "[BLOB ${c.getBlob(i).size}]"
                    else -> c.getString(i) ?: ""
                }
            })
        }
        return cols to rows
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SqliteScreen(f: File, onBack: () -> Unit) {
    val db = remember(f) {
        try { SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY) } catch (e: Exception) { null }
    }
    DisposableEffect(db) { onDispose { db?.close() } }
    BackHandler(onBack = onBack)
    var tables by remember { mutableStateOf(listOf<String>()) }
    var sql by remember { mutableStateOf("") }
    var cols by remember { mutableStateOf(listOf<String>()) }
    var rows by remember { mutableStateOf(listOf<List<String>>()) }
    var err by remember { mutableStateOf<String?>(null) }

    fun exec(q: String) {
        val d = db ?: return
        try {
            val (c, r) = runSql(d, q)
            cols = c; rows = r; err = null
        } catch (e: Exception) {
            err = e.message
        }
    }

    LaunchedEffect(db) {
        val d = db ?: return@LaunchedEffect
        try {
            tables = runSql(d, "SELECT name FROM sqlite_master WHERE type IN ('table','view') ORDER BY name", 1000).second.map { it[0] }
        } catch (e: Exception) { err = e.message }
    }

    Scaffold(topBar = { ToolBar(f.name, onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (db == null) {
                Text("Não foi possível abrir o banco de dados.", Modifier.padding(16.dp))
                return@Column
            }
            LazyRow(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tables) { t ->
                    AssistChip(onClick = {
                        sql = "SELECT * FROM \"" + t.replace("\"", "") + "\""
                        exec(sql)
                    }, label = { Text(t) })
                }
            }
            Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = sql, onValueChange = { sql = it }, placeholder = { Text("SELECT ...") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { exec(sql) }) { Icon(Icons.Default.PlayArrow, "Executar") }
            }
            err?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp)) }
            if (cols.isNotEmpty()) {
                Text("${rows.size} linha(s)", Modifier.padding(horizontal = 12.dp), fontSize = 12.sp)
                Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    LazyColumn {
                        item {
                            Row {
                                cols.forEach {
                                    Text(it, Modifier.width(150.dp).padding(4.dp), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            HorizontalDivider()
                        }
                        items(rows) { r ->
                            Row {
                                r.forEach {
                                    Text(it, Modifier.width(150.dp).padding(4.dp), fontFamily = FontFamily.Monospace, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ====================================================================== DEX

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DexScreen(f: File, onBack: () -> Unit) {
    var info by remember { mutableStateOf<DexInfo?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)
    LaunchedEffect(f) {
        try { info = withContext(Dispatchers.IO) { Dex.read(f) } } catch (e: Exception) { err = e.message }
    }
    Scaffold(topBar = { ToolBar(f.name, onBack) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val i = info
            when {
                err != null -> Text("Erro: $err", Modifier.padding(16.dp))
                i == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                else -> {
                    Text(
                        "DEX ${i.version}  •  ${i.classes.size} classes  •  ${i.methods} métodos  •  ${i.fields} campos  •  ${i.strings} strings",
                        Modifier.padding(12.dp), fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        placeholder = { Text("Buscar classe") },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    )
                    val shown = if (query.isBlank()) i.classes else i.classes.filter { it.contains(query, true) }
                    LazyColumn {
                        items(shown) { n ->
                            Text(n, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// =================================================================== VIEWER

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(title: String, f: File, onBack: () -> Unit) {
    var lines by remember { mutableStateOf<List<String>?>(null) }
    BackHandler(onBack = onBack)
    LaunchedEffect(f) {
        lines = withContext(Dispatchers.IO) {
            try { Axml.decode(f).lines() } catch (e: Exception) { listOf("Erro: " + e.message) }
        }
    }
    Scaffold(topBar = { ToolBar(title + " (XML decodificado)", onBack) }) { pad ->
        val l = lines
        if (l == null) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            SelectionContainer(Modifier.padding(pad)) {
                Box(Modifier.fillMaxSize().horizontalScroll(rememberScrollState())) {
                    LazyColumn {
                        items(l) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, softWrap = false, modifier = Modifier.padding(horizontal = 8.dp)) }
                    }
                }
            }
        }
    }
}
