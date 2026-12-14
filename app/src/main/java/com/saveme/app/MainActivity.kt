package com.saveme.app
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun sizeText(b: Long) = if (b < 1048576) "${b / 1024} KB" else "%.1f MB".format(b / 1048576.0)

@Composable fun AppTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF7FD6C2))
        else lightColorScheme(primary = Color(0xFF0B6B5D))
    val custom = config(LocalContext.current).optString("color")
    val themed = if (custom.isEmpty()) colors else colors.copy(primary = Color(android.graphics.Color.parseColor(custom)), onPrimary = Color.White)
    MaterialTheme(themed) { CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Surface(Modifier.fillMaxSize(), content = content) } }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { AppTheme { Home() } } }
}

@Composable fun Home() {
    val ctx = LocalContext.current
    val dao = remember { Db.get(ctx).files() }
    val all by dao.all().collectAsState(emptyList())
    val scope = rememberCoroutineScope()
    val cfg = remember { config(ctx) }
    val hidden = remember { cfg.optJSONArray("hide")?.let { a -> List(a.length()) { a.optString(it) } }.orEmpty() }
    var names by remember { mutableStateOf(folders(ctx)) }
    var folder by remember { mutableStateOf("") }
    var newFolder by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<SavedFile?>(null) }
    var moveFor by remember { mutableStateOf<SavedFile?>(null) }
    if (newFolder) TextDialog("اسم المجلد", "", { n -> if (n.isNotEmpty()) { names = (names + n).distinct().sorted(); saveFolders(ctx, names) } }) { newFolder = false }
    noteFor?.let { f -> TextDialog("ملاحظة", f.note, { n -> scope.launch { dao.update(f.copy(note = n)) } }) { noteFor = null } }
    moveFor?.let { f -> MoveDialog(names, { n -> scope.launch { dao.update(f.copy(folder = n)) } }) { moveFor = null } }
    var settings by remember { mutableStateOf(false) }
    if (settings) UpdateDialog { settings = false }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("الكل") }
    var confirm by remember { mutableStateOf<SavedFile?>(null) }
    val shown = all.filter { f ->
        (if (filter == "المحذوفات") f.trashed else !f.trashed && (filter == "الكل" || f.category == filter || filter == "المفضلة" && f.favorite)) &&
            (folder.isEmpty() || f.folder == folder) &&
            (f.note.contains(query, true) || f.name.contains(query, true) || f.source.contains(query, true))
    }
    fun send(f: SavedFile, action: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "com.saveme.app.files", File(f.path))
            val i = Intent(action).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (action == Intent.ACTION_VIEW) i.setDataAndType(uri, f.mime) else i.setType(f.mime).putExtra(Intent.EXTRA_STREAM, uri)
            ctx.startActivity(Intent.createChooser(i, f.name))
        }.onFailure { Toast.makeText(ctx, "تعذر فتح الملف", Toast.LENGTH_SHORT).show() }
    }
    Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
        Text(cfg.optString("title", "Save Me"), style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({ settings = true }) { Text("الإعدادات") }
            cfg.optJSONArray("buttons")?.let { a ->
                for (n in 0 until a.length()) {
                    val b = a.getJSONObject(n)
                    TextButton({ runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(b.getString("url")))) } }) { Text(b.getString("label")) }
                }
            }
        }
        val live = all.filter { !it.trashed }
        Text("${live.size} ملف | ${sizeText(live.sumOf { it.size })}")
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("ابحث بالاسم أو المصدر") })
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf("الكل", "المفضلة", "صور", "فيديو", "صوت", "مستندات", "مضغوطة", "أخرى", "المحذوفات").forEach {
                FilterChip(filter == it, { filter = it }, { Text(it) }, Modifier.padding(end = 6.dp))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({ newFolder = true }) { Text("مجلد جديد") }
            names.forEach { n -> FilterChip(folder == n, { folder = if (folder == n) "" else n }, { Text(n) }, Modifier.padding(end = 6.dp)) }
            if (folder.isNotEmpty()) TextButton({
                val gone = folder; folder = ""; names = names - gone; saveFolders(ctx, names)
                scope.launch { all.filter { it.folder == gone }.forEach { dao.update(it.copy(folder = "")) } }
            }) { Text("حذف المجلد (الملفات تبقى)") }
        }
        if (shown.isEmpty()) Text("لا توجد ملفات هنا. شارك ملفا من أي تطبيق واختر Save Me.", Modifier.padding(top = 24.dp))
        LazyColumn {
            items(shown, key = { it.id }) { f ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    ListItem(headlineContent = { Text(f.name) }, supportingContent = { Text("${f.source} | ${f.category} | ${sizeText(f.size)}" + (if (f.folder.isEmpty()) "" else "\nالمجلد: ${f.folder}") + (if (f.note.isEmpty()) "" else "\nملاحظة: ${f.note}")) })
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        if (f.trashed) {
                            TextButton({ scope.launch { dao.update(f.copy(trashed = false)) } }) { Text("استعادة") }
                            TextButton({ confirm = f }) { Text("حذف نهائي") }
                        } else {
                            TextButton({ noteFor = f }) { Text("ملاحظة") }
                            TextButton({ moveFor = f }) { Text("نقل لمجلد") }
                            if (android.os.Build.VERSION.SDK_INT >= 29 && "تنزيل" !in hidden) TextButton({ scope.launch {
                                val done = withContext(Dispatchers.IO) { copyToDownloads(ctx, File(f.path), f.name, f.mime) }
                                Toast.makeText(ctx, if (done) "تم الحفظ في التنزيلات" else "فشل الحفظ في التنزيلات", Toast.LENGTH_SHORT).show()
                            } }) { Text("تنزيل") }
                            if ("فتح" !in hidden) TextButton({ send(f, Intent.ACTION_VIEW) }) { Text("فتح") }
                            if ("مشاركة" !in hidden) TextButton({ send(f, Intent.ACTION_SEND) }) { Text("مشاركة") }
                            TextButton({ scope.launch { dao.update(f.copy(favorite = !f.favorite)) } }) { Text(if (f.favorite) "إزالة من المفضلة" else "تفضيل") }
                            TextButton({ scope.launch { dao.update(f.copy(trashed = true)) } }) { Text("حذف") }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { f ->
        AlertDialog({ confirm = null }, title = { Text("حذف نهائي؟") }, text = { Text(f.name) },
            confirmButton = { TextButton({ confirm = null; scope.launch { if (!File(f.path).exists() || File(f.path).delete()) dao.delete(f) } }) { Text("حذف") } },
            dismissButton = { TextButton({ confirm = null }) { Text("إلغاء") } })
    }
}
