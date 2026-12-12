package com.youchat

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

sealed interface Screen {
    data object Phone : Screen
    data class Code(val phone: String, val dev: String?) : Screen
    data object Chats : Screen
    data object Search : Screen
    data class Chat(val peer: Int, val name: String) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Api.init(this)
        setContent { YouTheme { App() } }
    }
}

@Composable
fun YouTheme(content: @Composable () -> Unit) {
    val c = LocalContext.current
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(c) else dynamicLightColorScheme(c)
    } else if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
fun App() {
    var screen by remember { mutableStateOf<Screen>(if (Api.token != null) Screen.Chats else Screen.Phone) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        when (val s = screen) {
            Screen.Phone -> PhoneScreen { phone, dev -> screen = Screen.Code(phone, dev) }
            is Screen.Code -> CodeScreen(s) { screen = Screen.Chats }
            Screen.Chats -> ChatsScreen(onOpen = { id, n -> screen = Screen.Chat(id, n) }, onNew = { screen = Screen.Search },
                onLogout = { Api.logout(); screen = Screen.Phone })
            Screen.Search -> SearchScreen(onBack = { screen = Screen.Chats }) { id, n -> screen = Screen.Chat(id, n) }
            is Screen.Chat -> ChatScreen(s) { screen = Screen.Chats }
        }
    }
}

@Composable
fun PhoneScreen(onSent: (String, String?) -> Unit) {
    var phone by remember { mutableStateOf("+") }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("You Chat", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text("Введи номер телефона, мы пришлём код", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(phone, { phone = it }, label = { Text("Номер") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp))
        if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            scope.launch { runCatching { Api.requestCode(phone) }.onSuccess { onSent(phone, it) }.onFailure { err = it.message ?: "Ошибка" } }
        }, Modifier.fillMaxWidth().height(56.dp)) { Text("Получить код") }
    }
}

@Composable
fun CodeScreen(s: Screen.Code, onDone: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("Код из SMS", style = MaterialTheme.typography.headlineMedium)
        s.dev?.let { Text("Тестовый режим, код: $it", color = MaterialTheme.colorScheme.tertiary) }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(name, { name = it }, label = { Text("Твоё имя") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp))
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(code, { code = it }, label = { Text("Код") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp))
        if (err.isNotEmpty()) Text(err, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            scope.launch { runCatching { Api.verify(s.phone, code, name) }.onSuccess { onDone() }.onFailure { err = it.message ?: "Ошибка" } }
        }, Modifier.fillMaxWidth().height(56.dp)) { Text("Войти") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(onOpen: (Int, String) -> Unit, onNew: () -> Unit, onLogout: () -> Unit) {
    var chats by remember { mutableStateOf(JSONArray()) }
    LaunchedEffect(Unit) {
        runCatching { chats = Api.chats() }
        val ws = Api.listen { }
        // обновляем список при новом сообщении
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Чаты") }, actions = { TextButton(onLogout) { Text("Выйти") } }) },
        floatingActionButton = { LargeFloatingActionButton(onNew) { Icon(Icons.Default.Add, "Новый чат") } }
    ) { pad ->
        LazyColumn(Modifier.padding(pad)) {
            items((0 until chats.length()).map { chats.getJSONObject(it) }) { c ->
                ListItem(
                    headlineContent = { Text(c.getString("name")) },
                    supportingContent = { Text(c.getString("text"), maxLines = 1) },
                    leadingContent = {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
                            Box(contentAlignment = Alignment.Center) { Text(c.getString("name").take(1).uppercase()) }
                        }
                    },
                    modifier = Modifier.clickableItem { onOpen(c.getInt("peer"), c.getString("name")) }
                )
            }
        }
    }
}

fun Modifier.clickableItem(f: () -> Unit) = this.then(Modifier.clickable { f() })

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(onBack: () -> Unit, onPick: (Int, String) -> Unit) {
    var q by remember { mutableStateOf("") }
    var res by remember { mutableStateOf(JSONArray()) }
    LaunchedEffect(q) { runCatching { res = Api.users(q) } }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Новый чат") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } })
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp)) {
            OutlinedTextField(q, { q = it }, label = { Text("Имя или номер") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp))
            LazyColumn {
                items((0 until res.length()).map { res.getJSONObject(it) }) { u ->
                    ListItem(headlineContent = { Text(u.getString("name")) }, supportingContent = { Text(u.getString("phone")) },
                        modifier = Modifier.clickableItem { onPick(u.getInt("id"), u.getString("name")) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(s: Screen.Chat, onBack: () -> Unit) {
    val msgs = remember { mutableStateListOf<JSONObject>() }
    var text by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(s.peer) {
        runCatching { Api.messages(s.peer).let { a -> (0 until a.length()).forEach { msgs.add(a.getJSONObject(it)) } } }
    }
    DisposableEffect(s.peer) {
        val ws = Api.listen { m ->
            val other = if (m.getInt("sender") == Api.myId) m.getInt("receiver") else m.getInt("sender")
            if (other == s.peer && msgs.none { it.getInt("id") == m.getInt("id") }) msgs.add(m)
        }
        onDispose { ws.close(1000, null) }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(s.name) }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } })
    }, bottomBar = {
        Row(Modifier.fillMaxWidth().padding(12.dp).navigationBarsPadding().imePadding(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("Сообщение") }, shape = RoundedCornerShape(28.dp))
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = {
                val t = text.trim(); if (t.isEmpty()) return@FilledIconButton
                text = ""
                scope.launch { runCatching { Api.send(s.peer, t) } }
            }, Modifier.size(56.dp)) { Icon(Icons.AutoMirrored.Filled.Send, "Отправить") }
        }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 12.dp), reverseLayout = false, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(msgs.toList()) { m ->
                val mine = m.getInt("sender") == Api.myId
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Surface(
                        shape = RoundedCornerShape(20.dp, 20.dp, if (mine) 4.dp else 20.dp, if (mine) 20.dp else 4.dp),
                        color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                    ) { Text(m.getString("text"), Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) }
                }
            }
        }
    }
}
