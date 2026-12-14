package com.saveme.app
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import java.io.File
import java.security.MessageDigest

data class Incoming(val name: String, val mime: String, val size: Long, val uri: Uri?, val text: String?)

fun categoryOf(mime: String, name: String) = when {
    mime.startsWith("image/") -> "صور"
    mime.startsWith("video/") -> "فيديو"
    mime.startsWith("audio/") -> "صوت"
    name.substringAfterLast('.').lowercase() in listOf("zip", "rar", "7z") -> "مضغوطة"
    name.substringAfterLast('.').lowercase() in listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt") -> "مستندات"
    else -> "أخرى"
}
fun safe(s: String) = s.replace(Regex("[/\\\\\\u0000]"), "_").trimStart('.').takeLast(60).ifBlank { "file" }

class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val items = runCatching { read() }.getOrDefault(emptyList())
        if (items.isEmpty()) { toast("لا يوجد محتوى يمكن حفظه"); finish(); return }
        val pkg = referrer?.takeIf { it.scheme == "android-app" }?.host
        val label = pkg?.let { p -> runCatching { packageManager.getApplicationInfo(p, 0).loadLabel(packageManager).toString() }.getOrNull() }
        setContent {
            AppTheme {
                var source by remember { mutableStateOf(label ?: "مصدر غير معروف") }
                var toDownloads by remember { mutableStateOf(android.os.Build.VERSION.SDK_INT >= 29) }
                var busy by remember { mutableStateOf(false) }
                Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                    Text("حفظ في Save Me", style = MaterialTheme.typography.headlineSmall)
                    OutlinedTextField(source, { source = it }, Modifier.fillMaxWidth(), label = { Text("المصدر") })
                    LazyColumn(Modifier.weight(1f)) {
                        items(items) { f ->
                            ListItem(headlineContent = { Text(f.name) }, supportingContent = {
                                val c = categoryOf(f.mime, f.name)
                                Text("$c | ${f.mime} | ${if (f.size < 0) "حجمغيرمعروف" else sizeText(f.size)}\nالحفظ: ${safe(source)}/$c")
                            })
                        }
                    }
                    if (android.os.Build.VERSION.SDK_INT >= 29) Row { Checkbox(toDownloads, { toDownloads = it }); Text("حفظ نسخة في التنزيلات", Modifier.padding(top = 12.dp)) }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Row {
                        Button({ busy = true; save(items, source.ifBlank { "مصدر غير معروف" }, toDownloads) }, enabled = !busy) { Text("حفظ") }
                        TextButton({ finish() }) { Text("إلغاء") }
                    }
                }
            }
        }
    }

    private fun read(): List<Incoming> {
        val uris = if (intent.action == Intent.ACTION_SEND_MULTIPLE)
            IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        else listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        // Only foreign content URIs, so a sender cannot make us copy our private files
        val files = uris.filter { it.scheme == "content" && it.authority?.contains(packageName) == false }.map { u ->
            var name = "file"; var size = -1L
            contentResolver.query(u, null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: name }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
                }
            }
            Incoming(name, contentResolver.getType(u) ?: "application/octet-stream", size, u, null)
        }
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        return files.ifEmpty { if (uris.isEmpty() && text != null) listOf(Incoming("link_${System.currentTimeMillis()}.txt", "text/plain", text.toByteArray().size.toLong(), null, text)) else emptyList() }
    }

    private fun save(items: List<Incoming>, source: String, toDownloads: Boolean) = lifecycleScope.launch {
        var ok = 0; var failed = 0; var reason = ""; var notDownloaded = 0
        val dao = Db.get(this@ShareActivity).files()
        withContext(Dispatchers.IO) {
            for (f in items) {
                var tmp: File? = null
                try {
                    val category = categoryOf(f.mime, f.name)
                    val dir = File(filesDir, "saved/${safe(source)}/$category").apply { mkdirs() }
                    val t = File.createTempFile("tmp_", ".part", dir).also { tmp = it }
                    val md = MessageDigest.getInstance("SHA-256")
                    val input = f.text?.byteInputStream() ?: contentResolver.openInputStream(f.uri!!)!!
                    input.use { i -> t.outputStream().use { o ->
                        val b = ByteArray(65536)
                        while (true) { ensureActive(); val n = i.read(b); if (n < 0) break; md.update(b, 0, n); o.write(b, 0, n) }
                    } }
                    val hash = md.digest().joinToString("") { "%02x".format(it) }
                    val clean = safe(f.name)
                    val dot = clean.lastIndexOf('.').let { if (it > 0) it else clean.length }
                    var newName = clean; var n = 1
                    while (dao.countName(newName) > 0 || File(dir, newName).exists()) newName = "${clean.substring(0, dot)} (${n++})${clean.substring(dot)}"
                    val target = File(dir, newName)
                    check(t.renameTo(target))
                    dao.insert(SavedFile(name = newName, mime = f.mime, size = target.length(), path = target.absolutePath, source = source, category = category, hash = hash))
                    ok++
                    if (toDownloads && android.os.Build.VERSION.SDK_INT >= 29 && !copyToDownloads(this@ShareActivity, target, newName, f.mime)) notDownloaded++
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { failed++; reason = e.message ?: e.javaClass.simpleName }
                finally { tmp?.delete() }
            }
        }
        toast("حُفظ: $ok | فشل: $failed $reason" + if (notDownloaded > 0) " | لم ينسخ للتنزيلات: $notDownloaded" else ""); finish()
    }
    private fun toast(s: String) = Toast.makeText(applicationContext, s, Toast.LENGTH_LONG).show()
}
