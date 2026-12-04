package com.droidstore.app.ui.screens

import com.droidstore.app.ui.components.AnimatedFilledTonalButton
import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedButton
import com.droidstore.app.ui.components.AnimatedOutlinedButton

import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.togetherWith
import androidx.compose.material3.FilterChip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import com.droidstore.app.ui.components.glassCardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.data.AppItem
import com.droidstore.app.data.STATUS_LABELS
import com.droidstore.app.data.BADGE_LABELS
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.SecurityNotice
import kotlinx.coroutines.launch
import org.json.JSONObject

private val ADMIN_TABS: List<String>
    get() = listOf(tr("Обзор"), tr("Модерация"), tr("Галочки"), tr("Жалобы"), tr("Люди"), tr("События"), tr("Журнал"))
private val ADMIN_ICONS = listOf(
    Icons.Filled.Home,
    Icons.Filled.Done,
    Icons.Filled.Star,
    Icons.Filled.Warning,
    Icons.Filled.Person,
    Icons.Filled.Create,
    Icons.Filled.List,
)
private val ROLES = listOf("user", "developer", "moderator", "admin")
private val REPORT_STATUSES = listOf(
    "under_investigation" to tr("В работе"),
    "confirmed" to tr("Подтвердить"),
    "rejected" to tr("Отклонить"),
    "resolved" to tr("Решено"),
)

/** Админка: доступна модераторам и администраторам. Все действия проверяются в базе. */
@Composable
fun AdminScreen(role: String) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        androidx.compose.material3.ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 12.dp,
        ) {
            ADMIN_TABS.forEachIndexed { i, title ->
                val selectedTab = tab == i
                val tabIconScale by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (selectedTab) 1.2f else 1f,
                    animationSpec = com.droidstore.app.ui.motion.MotionSprings.pop(),
                    label = "tabIcon$i",
                )
                Tab(
                    selected = selectedTab,
                    onClick = { tab = i },
                    icon = {
                        androidx.compose.material3.Icon(
                            ADMIN_ICONS[i],
                            contentDescription = title,
                            modifier = Modifier.size(20.dp).graphicsLayer { scaleX = tabIconScale; scaleY = tabIconScale },
                        )
                    },
                    text = { Text(title, maxLines = 1) },
                )
            }
        }
        androidx.compose.animation.AnimatedContent(
            targetState = tab,
            transitionSpec = {
                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.spring(dampingRatio = 0.8f)) { it / 6 } +
                    androidx.compose.animation.fadeIn()) togetherWith
                    (androidx.compose.animation.slideOutHorizontally { -it / 6 } + androidx.compose.animation.fadeOut())
            },
            label = "adminTab",
        ) { current ->
            when (current) {
                0 -> DashboardTab(onNavigate = { tab = it })
                1 -> ModerationTab()
                2 -> BadgesTab()
                3 -> ReportsTab()
                4 -> PeopleTab(role)
                5 -> EventsAdminTab()
                else -> JournalTab()
            }
        }
    }
}

@Composable
private fun StatCard(title: String, value: Int) {
    Card(
        colors = glassCardColors(),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            com.droidstore.app.ui.components.AnimatedCount(value, MaterialTheme.typography.displaySmall, MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun DashboardTab(onNavigate: (Int) -> Unit = {}) {
    val scope = rememberCoroutineScope()
    var journal by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var members by remember { mutableStateOf<List<JSONObject>?>(null) }
    var reports by remember { mutableStateOf<List<JSONObject>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        scope.launch {
            try {
                apps = Api.allApps()
                members = Api.members()
                reports = Api.reports()
                journal = Api.auditLog().take(5)
            } catch (e: Exception) { error = e.message }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { EnterAnimation(0) { MaintenanceAdminCard() } }
        item { EnterAnimation(8) { PolicyAdminCard() } }
        item { ErrorText(error) }
        item { EnterAnimation(1) { StatCard(tr("Пользователи"), members?.size ?: 0) } }
        item { EnterAnimation(2) { StatCard(tr("Приложения"), apps?.size ?: 0) } }
        item { EnterAnimation(3) { StatCard(tr("Опубликовано"), apps?.count { it.status == "published" } ?: 0) } }
        item { EnterAnimation(4) { StatCard(tr("Ждут модерации"), apps?.count { it.status == "pending_review" } ?: 0) } }
        item { EnterAnimation(5) { StatCard(tr("Новые жалобы"), reports?.count { it.optString("status") == "new_report" } ?: 0) } }
        item { EnterAnimation(9) { StatCard(tr("Всего скачиваний"), apps?.sumOf { it.downloads } ?: 0) } }
        item {
            EnterAnimation(10) {
                var days by remember { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
                LaunchedEffect(Unit) { days = runCatching { Api.downloadsByDay(14) }.getOrDefault(emptyList()) }
                androidx.compose.material3.Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Скачивания за 14 дней"), style = MaterialTheme.typography.titleMedium)
                        if (days.isEmpty()) {
                            Text(tr("Данных пока нет."), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            com.droidstore.app.ui.components.DownloadsChart(days)
                        }
                    }
                }
            }
        }
        item {
            EnterAnimation(6) {
                androidx.compose.material3.Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr("Быстрые действия"), style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.FilledTonalButton(onClick = { onNavigate(1) }, shape = CircleShape) { Text(tr("Модерация")) }
                            androidx.compose.material3.FilledTonalButton(onClick = { onNavigate(3) }, shape = CircleShape) { Text(tr("Жалобы")) }
                            androidx.compose.material3.FilledTonalButton(onClick = { onNavigate(5) }, shape = CircleShape) { Text(tr("События")) }
                        }
                    }
                }
            }
        }
        item {
            EnterAnimation(7) {
                androidx.compose.material3.Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("Последние действия"), style = MaterialTheme.typography.titleMedium)
                        if (journal.isEmpty()) {
                            Text(tr("Действий пока нет."), style = MaterialTheme.typography.bodyMedium)
                        }
                        journal.forEach { e ->
                            Text(
                                "${e.optString("action")} · ${e.optString("created_at").take(16).replace("T", " ")}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
        item { StatCard(tr("Заблокировано"), members?.count { it.optBoolean("blocked", false) } ?: 0) }
        item { StatCard(tr("Отмечены как «Скам»"), apps?.count { it.badges.contains("scam") } ?: 0) }
        item { StatCard(tr("Нужна проверка кода"), apps?.count { it.status == "security_scan" } ?: 0) }
    }
}

@Composable
private fun ModerationTab() {
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var askFor by remember { mutableStateOf<Pair<AppItem, String>?>(null) }
    var askRemove by remember { mutableStateOf<AppItem?>(null) }
    var askSuspend by remember { mutableStateOf<AppItem?>(null) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }

    fun load() {
        scope.launch {
            try { apps = Api.adminApps("pending_review") + Api.adminApps("approved") + Api.adminApps("published") + Api.adminApps("suspended") } catch (e: Exception) { error = e.message }
        }
    }
    fun act(app: AppItem, action: String, reason: String?) {
        scope.launch {
            try { Api.moderate(app.id, action, reason); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
        }
    }
    fun badge(app: AppItem, name: String) {
        scope.launch {
            try { Api.setBadge("app", app.id, name, !app.badges.contains(name)); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
        }
    }
    LaunchedEffect(Unit) { load() }
    val shown = apps.filter { a ->
        (filter == "all" || a.status == filter) &&
            (query.isBlank() || a.title.contains(query, true) || (a.studioName ?: "").contains(query, true))
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ErrorText(error) }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(tr("Поиск по названию или студии")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("all" to tr("Все"), "pending_review" to tr("Ждут проверки"), "approved" to tr("Одобрено"), "published" to tr("Опубликовано"), "suspended" to tr("Ограничено")).forEach { (key, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = filter == key,
                        onClick = { filter = key },
                        label = { Text(label) },
                    )
                }
            }
        }
        item { Text("Найдено: ${shown.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (shown.isEmpty()) item { Text(tr("Нет приложений, ожидающих решения."), style = MaterialTheme.typography.bodyMedium) }
        items(shown, key = { it.id }) { app ->
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(app.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${app.studioName ?: "—"} · ${STATUS_LABELS[app.status] ?: app.status} · v${app.versionName ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    SecurityNotice(app.securityStatus, app.securityScore, app.securityLimitations)
                    if (app.status == "pending_review") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimatedButton(onClick = { act(app, "approve", null) }) { Text(tr("Одобрить")) }
                            AnimatedOutlinedButton(onClick = { askFor = app to "request_changes" }) { Text(tr("Доработка")) }
                            AnimatedOutlinedButton(onClick = { askFor = app to "reject" }) { Text(tr("Отклонить")) }
                        }
                    }
                    if (app.status == "approved") {
                        AnimatedButton(onClick = { act(app, "publish", null) }) { Text(tr("Опубликовать")) }
                    }
                    AnimatedOutlinedButton(onClick = {
                        if (app.status == "suspended") {
                            scope.launch { try { Api.setAppSuspended(app.id, false, null); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                        } else {
                            askSuspend = app
                        }
                    }) { Text(if (app.status == "suspended") tr("Вернуть в каталог") else tr("Приостановить")) }
                    AnimatedOutlinedButton(onClick = { askRemove = app }) { Text(tr("Удалить приложение")) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val featured = app.badges.contains("featured")
                        AnimatedOutlinedButton(onClick = { badge(app, "featured") }) {
                            Text(if (featured) tr("Снять Featured") else "Featured")
                        }
                        AnimatedOutlinedButton(onClick = { badge(app, "official_app") }) {
                            Text(if (app.badges.contains("official_app")) tr("Снять Official") else "Official")
                        }
                    }
                }
            }
        }
    }

    askSuspend?.let { app ->
        ReasonDialog(
            title = "Приостановить «${app.title}»? Причина необязательна",
            onDismiss = { askSuspend = null },
            onConfirm = { reason ->
                askSuspend = null
                scope.launch {
                    try { Api.setAppSuspended(app.id, true, reason.ifBlank { null }); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                }
            },
            required = false,
        )
    }
    askRemove?.let { app ->
        ReasonDialog(
            title = "Удалить «${app.title}»? Причина необязательна",
            onDismiss = { askRemove = null },
            onConfirm = { reason ->
                askRemove = null
                scope.launch {
                    try { Api.removeApp(app.id, reason.ifBlank { null }); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                }
            },
            required = false,
        )
    }

    askFor?.let { (app, action) ->
        ReasonDialog(
            title = if (action == "reject") tr("Причина отклонения") else tr("Что нужно исправить"),
            onDismiss = { askFor = null },
            onConfirm = { reason ->
                askFor = null
                act(app, action, reason)
            },
        )
    }
}

@Composable
private fun ReportsTab() {
    val scope = rememberCoroutineScope()
    var reports by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    fun load() {
        scope.launch {
            try { reports = Api.reports() } catch (e: Exception) { error = e.message }
        }
    }
    LaunchedEffect(Unit) { load() }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ErrorText(error) }
        if (reports.isEmpty()) item { Text(tr("Жалоб пока нет."), style = MaterialTheme.typography.bodyMedium) }
        items(reports, key = { it.optInt("id") }) { r ->
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Приложение #${r.optInt("app_id")} · ${r.optString("reason")}", style = MaterialTheme.typography.titleSmall)
                    Text(r.optString("description"), style = MaterialTheme.typography.bodyMedium)
                    Text("Статус: ${r.optString("status")}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        REPORT_STATUSES.forEach { (value, label) ->
                            AnimatedOutlinedButton(onClick = {
                                scope.launch {
                                    try { Api.setReportStatus(r.optInt("id"), value); load() } catch (e: Exception) { error = e.message }
                                }
                            }) { Text(label) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeopleTab(role: String) {
    val scope = rememberCoroutineScope()
    var people by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var studios by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    val shownPeople = people.filter { p -> query.isBlank() || p.optString("name").contains(query, true) }
    var askBlockUid by remember { mutableStateOf<String?>(null) }
    var askDeleteUser by remember { mutableStateOf<String?>(null) }
    fun load() {
        scope.launch {
            try {
                people = Api.members()
                studios = Api.allStudios()
            } catch (e: Exception) { error = e.message }
        }
    }
    LaunchedEffect(Unit) { load() }

    askBlockUid?.let { targetId ->
        ReasonDialog(
            title = tr("Причина блокировки"),
            onDismiss = { askBlockUid = null },
            onConfirm = { reason ->
                askBlockUid = null
                scope.launch {
                    try { Api.setBlock(targetId, true, reason); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                }
            },
        )
    }
    askDeleteUser?.let { uid ->
        AlertDialog(
            onDismissRequest = { askDeleteUser = null },
            title = { Text(tr("Удалить аккаунт?")) },
            text = { Text(tr("Аккаунт и все его данные будут удалены. Это нельзя отменить.")) },
            confirmButton = {
                TextButton(onClick = {
                    askDeleteUser = null
                    scope.launch {
                        try { Api.adminDeleteUser(uid); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                    }
                }) { Text(tr("Удалить")) }
            },
            dismissButton = { TextButton(onClick = { askDeleteUser = null }) { Text(tr("Отмена")) } },
        )
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ErrorText(error) }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(tr("Поиск по имени")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(shownPeople, key = { it.optString("id") }) { p ->
            val uid = p.optString("id")
            val pRole = p.optString("role")
            val blocked = p.optBoolean("blocked")
            var menuOpen by remember(uid) { mutableStateOf(false) }
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimatedOutlinedButton(onClick = { askDeleteUser = p.optString("id") }) { Text(tr("Удалить аккаунт")) }
                    Text(p.optString("name").ifEmpty { tr("Без имени") }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        tr("Регистрация") + ": " + p.optString("created_at").take(16).replace("T", " ") +
                            " · " + tr("Был") + ": " + (if (p.isNull("last_seen")) "—" else p.optString("last_seen").take(16).replace("T", " ")),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Роль: $pRole" + if (blocked) " · заблокирован" else "",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val badges = p.optJSONArray("badges")
                        val verified = (0 until (badges?.length() ?: 0)).any { badges!!.getString(it) == "verified_developer" }
                        AnimatedOutlinedButton(onClick = {
                            scope.launch { try { Api.setPersonBadge(uid, "verified_developer", !verified); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                        }) { Text(if (verified) tr("Снять галочку") else tr("Галочка")) }
                        (1..5).forEach { n ->
                            AnimatedOutlinedButton(onClick = {
                                scope.launch { try { Api.setEntityRating("person", uid, n); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                            }) { Text("$n") }
                        }
                    }
                    if (pRole != "owner") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimatedOutlinedButton(onClick = {
                                if (blocked) {
                                    scope.launch {
                                        try { Api.setBlock(uid, false, null); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                                    }
                                } else {
                                    askBlockUid = uid
                                }
                            }) { Text(if (blocked) tr("Разблокировать") else tr("Заблокировать")) }
                            if (role == "owner" || role == "admin") {
                                AnimatedButton(onClick = { menuOpen = true }) { Text(tr("Роль")) }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    ROLES.forEach { r ->
                                        DropdownMenuItem(
                                            text = { Text(r) },
                                            onClick = {
                                                menuOpen = false
                                                scope.launch {
                                                    try { Api.setMember(uid, r, blocked); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Text(tr("Студии"), style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold) }
        items(studios, key = { it.optString("id") }) { st ->
            val sid = st.optInt("id")
            val badges = st.optJSONArray("badges")
            val verified = (0 until (badges?.length() ?: 0)).any { badges!!.getString(it) == "verified_studio" }
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(st.optString("name"), style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnimatedOutlinedButton(onClick = {
                            scope.launch { try { Api.setBadge("studio", sid, "verified_studio", !verified); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                        }) { Text(if (verified) tr("Снять галочку") else tr("Галочка")) }
                        (1..5).forEach { n ->
                            AnimatedOutlinedButton(onClick = {
                                scope.launch { try { Api.setEntityRating("studio", sid.toString(), n); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                            }) { Text("$n") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalTab() {
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        scope.launch {
            try { entries = Api.auditLog() } catch (e: Exception) { error = e.message }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { ErrorText(error) }
        if (entries.isEmpty()) item { Text(tr("Журнал пуст."), style = MaterialTheme.typography.bodyMedium) }
        items(entries, key = { it.optInt("id") }) { e ->
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(e.optString("action"), style = MaterialTheme.typography.titleSmall)
                    Text("${e.optString("target")} · ${e.optString("created_at").take(19).replace('T', ' ')}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ReasonDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit, required: Boolean = true, suggestions: List<String> = emptyList()) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(tr("Причина")) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (suggestions.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.take(3).forEach { s ->
                            androidx.compose.material3.AssistChip(onClick = { text = s }, label = { Text(s) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            AnimatedButton(enabled = !required || text.isNotBlank(), onClick = { onConfirm(text.trim()) }) { Text(tr("Подтвердить")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Отмена")) } },
    )
}

/** Сезонные кубки: быстрые названия при выдаче. */
private val SEASONAL_TROPHIES = listOf("Летний кубок 2026", "Зимний кубок 2026", "Кубок года")

private val STUDIO_BADGES = listOf("verified_studio", "beta", "scam")
private val PERSON_BADGES = listOf("verified_developer", "beta", "scam")
private val APP_BADGES = listOf("featured", "official_app", "beta", "scam")

/** Галочки и бейджи: студии, люди и приложения. Выдаёт только администратор. */
@Composable
private fun BadgesTab() {
    val scope = rememberCoroutineScope()
    var studios by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var people by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingVerify by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    LaunchedEffect(Unit) {
        pendingVerify = runCatching { Api.pendingVerifications() }.getOrDefault(emptyList())
    }
    var askTrophy by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var listTrophy by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var versionsOf by remember { mutableStateOf<Int?>(null) }

    fun load() {
        scope.launch {
            try {
                studios = Api.allStudios()
                people = Api.members()
                apps = Api.allApps()
                error = null
            } catch (e: Exception) {
                error = tr("Не удалось загрузить список. Проверьте интернет.")
            }
        }
    }
    LaunchedEffect(Unit) { load() }

    fun hasBadge(arr: org.json.JSONArray?, badge: String): Boolean =
        (0 until (arr?.length() ?: 0)).any { arr!!.getString(it) == badge }

    fun badgeButton(label: String, on: Boolean, onToggle: (Boolean) -> Unit) {
        // Вспомогательная функция не используется напрямую, кнопки строятся ниже
    }

    versionsOf?.let { appId ->
        VersionListDialog(appId = appId, onDismiss = { versionsOf = null })
    }
    listTrophy?.let { (kind, targetId) ->
        TrophyListDialog(kind = kind, targetId = targetId, onDismiss = { listTrophy = null })
    }
    askTrophy?.let { (kind, targetId) ->
        ReasonDialog(
            title = tr("Название кубка"),
            suggestions = SEASONAL_TROPHIES,
            onDismiss = { askTrophy = null },
            onConfirm = { title ->
                askTrophy = null
                scope.launch {
                    try { Api.addTrophy(kind, targetId, title) } catch (e: Exception) { error = "Ошибка: ${e.message}" }
                }
            },
        )
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(tr("Галочки и бейджи"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            Text(
                tr("Галочки выдаёт только администратор. Они видны всем рядом с названием студии, человека или приложения."),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        item { ErrorText(error) }
        item {
            Card(colors = glassCardColors(MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("Как выдать бейдж"), style = MaterialTheme.typography.titleMedium)
                    Text(tr("Включите переключатель рядом с студией, человеком или приложением. Выключите — бейдж снимется."), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Заявки на галочку"), style = MaterialTheme.typography.titleMedium)
                if (pendingVerify.isEmpty()) {
                    Text(tr("Новых заявок нет."), style = MaterialTheme.typography.bodyMedium)
                }
                pendingVerify.forEach { req ->
                    Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${if (req.optString("kind") == "studio") tr("Студия") else tr("Человек")} · ${req.optString("created_at").take(10)}",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(req.optString("message"), style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnimatedFilledTonalButton(onClick = {
                                    scope.launch {
                                        try { Api.decideVerification(req.optLong("id"), true); pendingVerify = Api.pendingVerifications() }
                                        catch (e: Exception) { error = "Ошибка: ${e.message}" }
                                    }
                                }, shape = CircleShape) { Text(tr("Одобрить")) }
                                AnimatedOutlinedButton(onClick = {
                                    scope.launch {
                                        try { Api.decideVerification(req.optLong("id"), false); pendingVerify = Api.pendingVerifications() }
                                        catch (e: Exception) { error = "Ошибка: ${e.message}" }
                                    }
                                }, shape = CircleShape) { Text(tr("Отклонить")) }
                            }
                        }
                    }
                }
            }
        }

        item { Text(tr("Студии"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
        if (studios.isEmpty()) item { Text(tr("Студий пока нет. Когда разработчик создаст студию, она появится здесь."), style = MaterialTheme.typography.bodyMedium) }
        items(studios, key = { "s" + it.optInt("id") }) { st ->
            val sid = st.optInt("id")
            val badges = st.optJSONArray("badges")
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(st.optString("name"), style = MaterialTheme.typography.titleMedium)
                    AnimatedOutlinedButton(onClick = { askTrophy = "studio" to sid }) { Text(tr("Кубок")) }
                    AnimatedOutlinedButton(onClick = { listTrophy = "studio" to sid }) { Text(tr("Кубки")) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        STUDIO_BADGES.forEach { b ->
                            val on = hasBadge(badges, b)
                            AnimatedOutlinedButton(onClick = {
                                scope.launch { try { Api.setBadge("studio", sid, b, !on); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                            }) { Text((BADGE_LABELS[b] ?: b) + (if (on) " · выдано" else "")) }
                        }
                    }
                }
            }
        }

        item { Text(tr("Люди"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
        if (people.isEmpty()) item { Text(tr("Пользователей пока нет."), style = MaterialTheme.typography.bodyMedium) }
        items(people, key = { "p" + it.optString("id") }) { p ->
            val uid = p.optString("id")
            val badges = p.optJSONArray("badges")
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(p.optString("name").ifEmpty { tr("Без имени") }, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PERSON_BADGES.forEach { b ->
                            val on = hasBadge(badges, b)
                            AnimatedOutlinedButton(onClick = {
                                scope.launch { try { Api.setPersonBadge(uid, b, !on); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                            }) { Text((BADGE_LABELS[b] ?: b) + (if (on) " · выдано" else "")) }
                        }
                    }
                }
            }
        }

        item { Text(tr("Приложения"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
        if (apps.isEmpty()) item { Text(tr("Приложений пока нет."), style = MaterialTheme.typography.bodyMedium) }
        items(apps, key = { "a" + it.id }) { app ->
            Card(colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(app.title, style = MaterialTheme.typography.titleMedium)
                    AnimatedOutlinedButton(onClick = { askTrophy = "app" to app.id }) { Text(tr("Кубок")) }
                    AnimatedOutlinedButton(onClick = { listTrophy = "app" to app.id }) { Text(tr("Кубки")) }
                    AnimatedOutlinedButton(onClick = { versionsOf = app.id }) { Text(tr("Версии")) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        APP_BADGES.forEach { b ->
                            val on = app.badges.contains(b)
                            AnimatedOutlinedButton(onClick = {
                                scope.launch { try { Api.setBadge("app", app.id, b, !on); load() } catch (e: Exception) { error = "Ошибка: ${e.message}" } }
                            }) { Text((BADGE_LABELS[b] ?: b) + (if (on) " · выдано" else "")) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}


/** Список кубков приложения или студии с удалением (только администратор). */
@Composable
private fun TrophyListDialog(kind: String, targetId: Int, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var info by remember { mutableStateOf<String?>(null) }
    fun reload() {
        scope.launch {
            rows = runCatching { Api.trophyRows(kind, targetId) }.getOrDefault(emptyList())
        }
    }
    LaunchedEffect(kind, targetId) { reload() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Кубки")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (rows.isEmpty()) {
                    Text(tr("Кубков пока нет."), style = MaterialTheme.typography.bodyMedium)
                }
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.optString("title"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        AnimatedOutlinedButton(onClick = {
                            scope.launch {
                                try {
                                    Api.deleteTrophy(row.optLong("id"))
                                    info = tr("Кубок удалён.")
                                    reload()
                                } catch (e: Exception) {
                                    info = tr("Не удалось удалить кубок.")
                                }
                            }
                        }, shape = CircleShape) { Text(tr("Удалить")) }
                    }
                }
                info?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr("Закрыть")) }
        },
    )
}


/** Версии приложения: закрыть или открыть (только администратор). */
@Composable
private fun VersionListDialog(appId: Int, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var info by remember { mutableStateOf<String?>(null) }
    var reasonFor by remember { mutableStateOf<Long?>(null) }
    var reason by remember { mutableStateOf("") }
    fun reload() {
        scope.launch { rows = runCatching { Api.appVersions(appId) }.getOrDefault(emptyList()) }
    }
    LaunchedEffect(appId) { reload() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Версии")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (rows.isEmpty()) Text(tr("Версий пока нет."), style = MaterialTheme.typography.bodyMedium)
                rows.forEach { row ->
                    val id = row.optLong("id")
                    val closed = row.optBoolean("closed")
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${row.optString("version_name")} (${row.optInt("version_code")})" +
                                if (closed) " · " + tr("закрыта") + (row.optString("closed_reason").takeIf { it.isNotBlank() }?.let { ": $it" } ?: "") else "",
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (reasonFor == id) {
                            OutlinedTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = { Text(tr("Причина (необязательно)")) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        AnimatedOutlinedButton(onClick = {
                            if (!closed && reasonFor != id) {
                                reasonFor = id
                                reason = ""
                            } else {
                                scope.launch {
                                    try {
                                        Api.setVersionClosed(id, !closed, if (closed) null else reason.ifBlank { null })
                                        info = if (closed) tr("Версия открыта.") else tr("Версия закрыта.")
                                        reasonFor = null
                                        reload()
                                    } catch (e: Exception) {
                                        info = tr("Не удалось изменить версию.")
                                    }
                                }
                            }
                        }, shape = CircleShape) {
                            Text(
                                when {
                                    closed -> tr("Открыть версию")
                                    reasonFor == id -> tr("Подтвердить закрытие")
                                    else -> tr("Закрыть версию")
                                },
                            )
                        }
                    }
                }
                info?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Закрыть")) } },
    )
}
