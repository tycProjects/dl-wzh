package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import com.droidstore.app.ui.components.glassCardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.ui.components.BadgeChip
import com.droidstore.app.ui.components.ErrorText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Чаты: список диалогов и переписка. Обновляются раз в несколько секунд. */
@Composable
fun MessagesScreen() {
    var openPeer by remember { mutableStateOf<Pair<String, String>?>(null) }
    var profileUid by remember { mutableStateOf<String?>(null) }
    val peer = openPeer
    val shownProfile = profileUid
    when {
        shownProfile != null -> PublicProfileScreen(userId = shownProfile, onBack = { profileUid = null })
        peer == null -> Inbox(onOpen = { id, name -> openPeer = id to name })
        else -> ChatScreen(peerId = peer.first, peerName = peer.second, onBack = { openPeer = null }, onOpenProfile = { profileUid = it })
    }
}

@Composable
private fun Inbox(onOpen: (String, String) -> Unit) {
    val scope = rememberCoroutineScope()
    var me by remember { mutableStateOf<String?>(null) }
    var conversations by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var lastText by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var names by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        try {
            val uid = Api.userId ?: return
            me = uid
            val msgs = Api.myMessages()
            val order = mutableListOf<String>()
            val last = mutableMapOf<String, String>()
            for (m in msgs) {
                val other = if (m.getString("sender") == uid) m.getString("recipient") else m.getString("sender")
                if (other !in last) {
                    order += other
                    last[other] = m.getString("body")
                }
            }
            lastText = last
            conversations = order.map { it to "" }
            names = Api.profileNames(order)
            error = null
        } catch (e: Exception) {
            error = tr("Не удалось загрузить чаты. Проверьте интернет.")
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            load()
            delay(5000)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(tr("Чаты"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            AnimatedOutlinedButton(onClick = { scope.launch { load() } }, shape = androidx.compose.foundation.shape.CircleShape) {
                Text(tr("Проверить новые сообщения"))
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(tr("Найти пользователя по имени")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                AnimatedButton(
                    onClick = {
                        scope.launch {
                            try {
                                found = Api.searchProfiles(query)
                                error = null
                            } catch (e: Exception) {
                                error = tr("Поиск не удался. Проверьте интернет.")
                            }
                        }
                    },
                    shape = CircleShape,
                ) { Text(tr("Найти")) }
            }
        }
        if (found.isNotEmpty()) {
            items(found, key = { it.optString("id") }) { p ->
                Card(colors = glassCardColors(MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(p.optString("name"), modifier = Modifier.weight(1f))
                        AnimatedOutlinedButton(onClick = { onOpen(p.optString("id"), p.optString("name")) }, shape = CircleShape) { Text(tr("Написать")) }
                    }
                }
            }
        }
        item { ErrorText(error) }
        if (conversations.isEmpty()) {
            item { Text(tr("Переписки пока нет. Найдите пользователя и напишите ему."), style = MaterialTheme.typography.bodyMedium) }
        }
        items(conversations, key = { it.first }) { (peerId, _) ->
            Card(colors = glassCardColors(MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(names[peerId].orEmpty().ifBlank { tr("Пользователь") }, style = MaterialTheme.typography.titleMedium)
                    Text(lastText[peerId].orEmpty(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { onOpen(peerId, names[peerId].orEmpty()) }) { Text("Открыть") }
                }
            }
        }
    }
}

@Composable
fun ChatScreen(peerId: String, peerName: String, onBack: () -> Unit, onOpenProfile: (String) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val me = Api.userId

    suspend fun load() {
        try {
            messages = Api.thread(peerId)
            error = null
        } catch (e: Exception) {
            error = tr("Не удалось обновить переписку.")
        }
    }

    LaunchedEffect(peerId) {
        while (true) {
            load()
            delay(4000)
        }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(tr("Чаты")) }
            Text(peerName.ifBlank { tr("Чат") }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { onOpenProfile(peerId) }) { Text(tr("Профиль")) }
        }
        ErrorText(error)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.optLong("id") }) { m ->
                val mine = m.optString("sender") == me
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Text(m.optString("body"), modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { if (it.length <= 2000) text = it },
                placeholder = { Text(tr("Сообщение")) },
                modifier = Modifier.weight(1f),
                maxLines = 4,
            )
            AnimatedButton(
                enabled = text.isNotBlank(),
                shape = CircleShape,
                onClick = {
                    val body = text.trim()
                    text = ""
                    scope.launch {
                        try {
                            Api.sendMessage(peerId, body)
                            load()
                        } catch (e: Exception) {
                            error = "Сообщение не отправлено: ${e.message ?: tr("неизвестнаяошибка")}"
                            text = body
                        }
                    }
                },
            ) { Text(tr("Отправить")) }
        }
    }
}
