package com.cloudbox.app

import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.Executors

private const val BASE_URL = "http://127.0.0.1:8765"
private val client = OkHttpClient.Builder().build()
private val executor = Executors.newSingleThreadExecutor()

data class CloudItem(val name: String, val type: String, val size: Long)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CloudBoxApp() }
    }
}

@Composable
fun CloudBoxApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var connected by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Conecta el teléfono por USB y activa ADB Reverse en Windows.") }
    var currentPath by remember { mutableStateOf("") }
    var items by remember { mutableStateOf(listOf<CloudItem>()) }
    var busy by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        busy = true
        executor.execute {
            try {
                val url = "$BASE_URL/api/files?path=${enc(currentPath)}"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                    val json = JSONObject(response.body?.string() ?: "{}")
                    val array = json.getJSONArray("items")
                    val parsed = mutableListOf<CloudItem>()
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        parsed.add(CloudItem(obj.getString("name"), obj.getString("type"), obj.optLong("size")))
                    }
                    (context as? ComponentActivity)?.runOnUiThread {
                        items = parsed
                        connected = true
                        status = "Conectado · ${parsed.size} elementos"
                        busy = false
                    }
                }
            } catch (e: Exception) {
                (context as? ComponentActivity)?.runOnUiThread {
                    connected = false
                    status = "Sin conexión: ${e.message ?: "comprueba el servidor y ADB"}"
                    busy = false
                }
            }
        }
    }

    val uploadPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            busy = true
            executor.execute {
                try {
                    val name = queryDisplayName(context, uri) ?: "archivo"
                    val body = object : RequestBody() {
                        override fun contentType() = "application/octet-stream".toMediaType()
                        override fun writeTo(sink: okio.BufferedSink) {
                            context.contentResolver.openInputStream(uri).use { input ->
                                requireNotNull(input) { "No se pudo abrir el archivo" }
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    sink.write(buffer, 0, count)
                                }
                            }
                        }
                    }
                    val multipart = MultipartBody.Builder().setType(MultipartBody.FORM)
                        .addFormDataPart("file", name, body).build()
                    val url = "$BASE_URL/api/upload?path=${enc(currentPath)}"
                    val request = Request.Builder().url(url).post(multipart).build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) throw IOException(response.body?.string() ?: "HTTP ${response.code}")
                    }
                    (context as? ComponentActivity)?.runOnUiThread {
                        status = "Archivo subido: $name"
                        refresh()
                    }
                } catch (e: Exception) {
                    (context as? ComponentActivity)?.runOnUiThread {
                        status = "Error al subir: ${e.message}"
                        busy = false
                    }
                }
            }
        }
    }

    val downloadPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val remotePath = pendingDownload
        if (uri != null && remotePath != null) {
            busy = true
            executor.execute {
                try {
                    val request = Request.Builder()
                        .url("$BASE_URL/api/download?path=${enc(remotePath)}")
                        .get().build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                        context.contentResolver.openOutputStream(uri).use { output ->
                            requireNotNull(output) { "No se pudo guardar en el teléfono" }
                            response.body?.byteStream()?.use { input -> input.copyTo(output, 64 * 1024) }
                        }
                    }
                    (context as? ComponentActivity)?.runOnUiThread {
                        status = "Descarga completada"
                        busy = false
                    }
                } catch (e: Exception) {
                    (context as? ComponentActivity)?.runOnUiThread {
                        status = "Error al descargar: ${e.message}"
                        busy = false
                    }
                }
            }
        }
        pendingDownload = null
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Color(0xFF70D6FF),
        secondary = Color(0xFF9B8CFF),
        background = Color(0xFF090D16),
        surface = Color(0xFF121A29)
    )) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF090D16)) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Cloud, contentDescription = null, tint = Color(0xFF70D6FF), modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("CLOUD BOX", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("PERSONAL CLOUD · v0.1", style = MaterialTheme.typography.labelSmall, color = Color(0xFF91A4C2))
                    }
                }
                Spacer(Modifier.height(18.dp))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF121A29)), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(if (connected) "SERVIDOR EN LÍNEA" else "SERVIDOR", color = if (connected) Color(0xFF70D6A5) else Color(0xFFFFC078), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(status, color = Color(0xFFCBD5E1), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { refresh() }, enabled = !busy) {
                                Icon(Icons.Default.Refresh, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Conectar / actualizar")
                            }
                            OutlinedButton(onClick = { uploadPicker.launch(arrayOf("*/*")) }, enabled = !busy) {
                                Icon(Icons.Default.Upload, null)
                                Spacer(Modifier.width(5.dp))
                                Text("Subir")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("ALMACENAMIENTO", color = Color(0xFF91A4C2), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.weight(1f))
                    Text(if (currentPath.isBlank()) "/ " else "/$currentPath", color = Color.White, style = MaterialTheme.typography.bodySmall)
                }
                if (currentPath.isNotBlank()) {
                    TextButton(onClick = {
                        currentPath = currentPath.substringBeforeLast("/", "")
                        refresh()
                    }) { Text("⬆  Carpeta anterior") }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(items) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF121A29)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (item.type == "folder") Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (item.type == "folder") Color(0xFFFFC078) else Color(0xFF70D6FF)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f).then(if (item.type == "folder") Modifier.clickable {
                                    currentPath = listOf(currentPath, item.name).filter { it.isNotBlank() }.joinToString("/")
                                    refresh()
                                } else Modifier)) {
                                    Text(item.name, color = Color.White, fontWeight = FontWeight.Medium)
                                    Text(if (item.type == "folder") "Carpeta" else formatSize(item.size), color = Color(0xFF91A4C2), style = MaterialTheme.typography.labelSmall)
                                }
                                if (item.type == "file") {
                                    IconButton(onClick = {
                                        pendingDownload = listOf(currentPath, item.name).filter { it.isNotBlank() }.joinToString("/")
                                        downloadPicker.launch(item.name)
                                    }) {
                                        Icon(Icons.Default.Download, contentDescription = "Descargar", tint = Color(0xFF70D6FF))
                                    }
                                }
                            }
                        }
                    }
                    if (!busy && items.isEmpty()) {
                        item { Text("Esta carpeta está vacía.", color = Color(0xFF91A4C2), modifier = Modifier.padding(12.dp)) }
                    }
                }
                Text("Conexión inicial: USB + ADB Reverse · Los archivos quedan en tu PC.", color = Color(0xFF71829D), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) return cursor.getString(0)
    }
    return uri.lastPathSegment
}

private fun formatSize(size: Long): String {
    if (size < 1024) return "$size B"
    val kb = size / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    return String.format("%.2f GB", mb / 1024.0)
}
