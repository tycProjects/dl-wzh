package com.andjailbreak.claudeultra

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream

private val Pink = Color(0xFFFFD9EC)
private val PinkDeep = Color(0xFFB83F83)
private val Blue = Color(0xFF75BFFF)
private val Ink = Color(0xFF25213A)

data class Attachment(val name: String, val mime: String, val bytes: ByteArray)
data class ChatMessage(val role: String, val text: String, val attachments: List<Attachment> = emptyList())

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ClaudeUltraApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClaudeUltraApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("claude_ultra", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var dark by remember { mutableStateOf(prefs.getBoolean("dark", true)) }
    var showSettings by remember { mutableStateOf(false) }
    var apiKey by remember { mutableStateOf("") } // deliberately memory-only; don't ship a secret in the APK
    var model by remember { mutableStateOf("claude-sonnet-4-5") }
    var models by remember { mutableStateOf(listOf("claude-sonnet-4-5", "claude-opus-4-1", "claude-haiku-4-5")) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf(listOf<Attachment>()) }
    var messages by remember { mutableStateOf(loadHistory(prefs)) }
    var modelMenu by remember { mutableStateOf(false) }

    val bg = if (dark) Color(0xFF11121B) else Color(0xFFFFF7FB)
    val panel = if (dark) Color(0xFF202231) else Color.White
    val fg = if (dark) Color(0xFFF7F0F7) else Ink

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val loaded = uris.mapNotNull { readAttachment(context, it) }
        pending = (pending + loaded).take(4)
        if (uris.size > loaded.size) error = "Alguns arquivos não puderam ser lidos."
    }

    fun persist() {
        saveHistory(prefs, messages)
    }

    suspend fun refreshModels() {
        if (apiKey.isBlank()) return
        try {
            val result = withContext(Dispatchers.IO) {
                apiRequest("GET", "https://api.anthropic.com/v1/models", apiKey, null)
            }
            val arr = result.optJSONArray("data") ?: JSONArray()
            val fetched = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optString("id") }
            if (fetched.isNotEmpty()) {
                models = fetched
                if (models.contains(model).not()) model = models.first()
            }
        } catch (e: Exception) {
            error = "Não foi possível atualizar os modelos: ${e.message}"
        }
    }

    suspend fun sendMessage() {
        if (busy) return
        if (apiKey.isBlank()) { showSettings = true; error = "Adicione sua chave de API nas configurações."; return }
        if (draft.isBlank() && pending.isEmpty()) return
        val userText = draft.trim().ifBlank { "Analise o arquivo anexado." }
        val userMsg = ChatMessage("user", userText, pending)
        val outgoing = messages + userMsg
        messages = outgoing
        draft = ""
        pending = emptyList()
        persist()
        busy = true
        error = ""
        try {
            val content = JSONArray()
            userMsg.attachments.forEach { a ->
                val encoded = Base64.encodeToString(a.bytes, Base64.NO_WRAP)
                when {
                    a.mime.startsWith("image/") -> content.put(JSONObject()
                        .put("type", "image")
                        .put("source", JSONObject().put("type", "base64").put("media_type", a.mime).put("data", encoded)))
                    a.mime == "application/pdf" -> content.put(JSONObject()
                        .put("type", "document")
                        .put("source", JSONObject().put("type", "base64").put("media_type", "application/pdf").put("data", encoded)))
                    a.mime.startsWith("text/") || a.name.endsWith(".md", true) || a.name.endsWith(".csv", true) -> {
                        val text = a.bytes.toString(Charsets.UTF_8).take(100_000)
                        content.put(JSONObject().put("type", "text").put("text", "Arquivo ${a.name}:\n$text"))
                    }
                    else -> content.put(JSONObject().put("type", "text").put("text", "Arquivo ${a.name} (${a.mime}) não é enviado como conteúdo analisável por esta versão."))
                }
            }
            content.put(JSONObject().put("type", "text").put("text", userText))
            val apiMessages = JSONArray()
            outgoing.forEachIndexed { index, msg ->
                val blocks = if (index == outgoing.lastIndex) content else JSONArray().put(JSONObject().put("type", "text").put("text", msg.text))
                apiMessages.put(JSONObject().put("role", msg.role).put("content", blocks))
            }
            val body = JSONObject()
                .put("model", model)
                .put("max_tokens", 4096)
                .put("messages", apiMessages)
            val response = withContext(Dispatchers.IO) {
                apiRequest("POST", "https://api.anthropic.com/v1/messages", apiKey, body)
            }
            val blocks = response.optJSONArray("content") ?: JSONArray()
            val answer = buildString {
                for (i in 0 until blocks.length()) {
                    val block = blocks.optJSONObject(i) ?: continue
                    if (block.optString("type") == "text") append(block.optString("text"))
                }
            }.ifBlank { "A API retornou uma resposta sem texto." }
            messages = messages + ChatMessage("assistant", answer)
            persist()
        } catch (e: Exception) {
            error = e.message ?: "Erro ao contactar a API."
        } finally {
            busy = false
        }
    }

    MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Blue, secondary = Pink, background = bg, surface = panel) else lightColorScheme(primary = PinkDeep, secondary = Blue, background = bg, surface = panel)) {
        Scaffold(
            containerColor = bg,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("Claude Ultra ♡", fontWeight = FontWeight.Bold, color = fg)
                            Text("Assistente de IA • API oficial", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = .65f))
                        }
                    },
                    actions = {
                        IconButton(onClick = { dark = !dark; prefs.edit().putBoolean("dark", dark).apply() }) {
                            Icon(Icons.Default.DarkMode, contentDescription = "Alternar tema", tint = fg)
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Configurações", tint = fg)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = panel)
                )
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        OutlinedButton(onClick = { modelMenu = true }, shape = CircleShape) {
                            Text(model, maxLines = 1)
                        }
                        DropdownMenu(expanded = modelMenu, onDismissRequest = { modelMenu = false }) {
                            models.forEach { m ->
                                DropdownMenuItem(text = { Text(m) }, onClick = { model = m; modelMenu = false })
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        messages = emptyList(); persist(); error = ""
                    }) {
                        Icon(Icons.Default.Delete, null)
                        Text(" Limpar")
                    }
                }
                if (messages.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                    Text("Olá! Eu sou o Claude Ultra ✨", style = MaterialTheme.typography.headlineSmall, color = fg, fontWeight = FontWeight.Bold)
                    Text("Pergunte, envie imagens ou anexe documentos para analisar.", color = fg.copy(alpha = .7f))
                    Spacer(Modifier.weight(1f))
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(messages) { msg ->
                            val isUser = msg.role == "user"
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
                                Surface(
                                    color = if (isUser) (if (dark) Color(0xFF334B70) else Pink) else panel,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth(.90f)
                                ) {
                                    Column(Modifier.padding(13.dp)) {
                                        Text(if (isUser) "Você" else "Claude", style = MaterialTheme.typography.labelMedium, color = if (isUser && !dark) PinkDeep else Blue, fontWeight = FontWeight.Bold)
                                        if (msg.attachments.isNotEmpty()) {
                                            Text("📎 " + msg.attachments.joinToString { it.name }, color = fg.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall)
                                        }
                                        Text(msg.text, color = fg)
                                    }
                                }
                            }
                        }
                        if (busy) item { Text("Claude está pensando…", color = fg.copy(alpha = .7f)) }
                    }
                }
                if (pending.isNotEmpty()) {
                    Text("Anexos: " + pending.joinToString { it.name }, color = fg.copy(alpha = .7f), style = MaterialTheme.typography.labelSmall)
                }
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Surface(color = panel, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(8.dp)) {
                        OutlinedTextField(
                            value = draft, onValueChange = { draft = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Escreva sua mensagem…") },
                            minLines = 1, maxLines = 5,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { scope.launch { sendMessage() } })
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { picker.launch(arrayOf("*/*")) }) {
                                Icon(Icons.Default.AttachFile, contentDescription = "Anexar arquivo", tint = Blue)
                            }
                            Text("Imagem, PDF ou texto", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = .6f))
                            Spacer(Modifier.weight(1f))
                            FilledIconButton(onClick = { scope.launch { sendMessage() } }, enabled = !busy) {
                                Icon(Icons.Default.Send, contentDescription = "Enviar")
                            }
                        }
                    }
                }
                Text("O uso da API pode gerar cobranças conforme seu consumo.", style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = .5f), modifier = Modifier.padding(top = 6.dp))
            }
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("Configurações da API") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cole sua chave da Anthropic Console. Ela fica somente na memória desta sessão e não é incluída no APK.")
                        var keyInput by remember { mutableStateOf(apiKey) }
                        OutlinedTextField(
                            value = keyInput, onValueChange = { keyInput = it },
                            label = { Text("Anthropic API key") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                        Text("Para maior segurança, use um backend privado em vez de distribuir uma chave dentro do aplicativo.", style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = { scope.launch { apiKey = keyInput.trim(); refreshModels() } }) {
                            Text("Validar chave e carregar modelos")
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Fechar") } }
            )
        }
    }
}

private fun readAttachment(context: Context, uri: Uri): Attachment? {
    return try {
        val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else "arquivo"
        } ?: "arquivo"
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                require(total <= 10 * 1024 * 1024) { "Arquivo maior que 10 MB: $name" }
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        } ?: return null
        if (!(mime.startsWith("image/") || mime == "application/pdf" || mime.startsWith("text/") || name.endsWith(".md", true) || name.endsWith(".csv", true))) {
            return Attachment(name, mime, bytes)
        }
        Attachment(name, mime, bytes)
    } catch (_: Exception) { null }
}

private fun apiRequest(method: String, endpoint: String, key: String, body: JSONObject?): JSONObject {
    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 30_000
        readTimeout = 120_000
        setRequestProperty("x-api-key", key)
        setRequestProperty("anthropic-version", "2023-06-01")
        setRequestProperty("content-type", "application/json")
        if (body != null) {
            doOutput = true
            outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
    }
    val code = connection.responseCode
    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
    val text = stream.bufferedReader().use { it.readText() }
    connection.disconnect()
    val json = JSONObject(text)
    if (code !in 200..299) {
        val message = json.optJSONObject("error")?.optString("message") ?: "HTTP $code"
        throw IllegalStateException(message)
    }
    return json
}

private fun loadHistory(prefs: android.content.SharedPreferences): List<ChatMessage> {
    return try {
        val arr = JSONArray(prefs.getString("history", "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ChatMessage(o.optString("role"), o.optString("text"))
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveHistory(prefs: android.content.SharedPreferences, messages: List<ChatMessage>) {
    val arr = JSONArray()
    messages.takeLast(100).forEach { arr.put(JSONObject().put("role", it.role).put("text", it.text)) }
    prefs.edit().putString("history", arr.toString()).apply()
}
