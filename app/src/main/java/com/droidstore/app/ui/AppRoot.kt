package com.droidstore.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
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
import com.droidstore.app.data.Session
import com.droidstore.app.ui.components.FloatingNavBar
import com.droidstore.app.ui.theme.ThemeSettings
import com.droidstore.app.ui.components.NavItem
import com.droidstore.app.ui.screens.AdminScreen
import com.droidstore.app.ui.screens.AppDetailScreen
import com.droidstore.app.ui.screens.AppEditorScreen
import com.droidstore.app.ui.screens.CatalogScreen
import com.droidstore.app.ui.screens.LoginScreen
import com.droidstore.app.ui.screens.ProfileScreen
import com.droidstore.app.ui.screens.StudioScreen
import com.droidstore.app.ui.screens.TutorialScreen
import kotlinx.coroutines.launch

/** Экраны приложения. Переходы между ними анимируются в AnimatedContent. */
sealed interface Screen {
    data object Catalog : Screen
    data object Studio : Screen
    data object Profile : Screen
    data object Admin : Screen
    data object Messages : Screen
    data object Notifications : Screen
    data object Helper : Screen
    data object Favorites : Screen
    data object Settings : Screen
    data class Support(val peerId: String) : Screen
    data class Detail(val appId: Int) : Screen
    data class PublicStudio(val studioId: Int, val name: String) : Screen
    data class Editor(val studioId: Int, val appId: Int?) : Screen
}

@Composable
fun AppRoot() {
    val scope = rememberCoroutineScope()
    var loggedIn by remember { mutableStateOf(Session.isLoggedIn) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
        return
    }

    // Туториал показывается при первом запуске и по пункту меню
    var showTutorial by remember { mutableStateOf(!Session.tutorialSeen) }
    if (showTutorial) {
        TutorialScreen(onDone = {
            Session.markTutorialSeen()
            showTutorial = false
        })
        return
    }

    // Роль нужна, чтобы показать админку только модераторам и администраторам
    var role by remember { mutableStateOf("user") }
    LaunchedEffect(Unit) {
        runCatching { role = Api.me().role }
    }
    val isStaff = role in listOf("moderator", "admin", "owner")

    var screen by remember { mutableStateOf<Screen>(Screen.Catalog) }
    LaunchedEffect(Unit) {
        com.droidstore.app.data.Api.onSessionExpired = {
            com.droidstore.app.data.Session.clear()
            loggedIn = false
        }
    }
    var maintenanceBlocked by remember { mutableStateOf(false) }
    var banned by remember { mutableStateOf(false) }
    val notifContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) {
        try {
            val latest = com.droidstore.app.data.Api.latestUpdate()
            val current = com.droidstore.app.data.Config.APP_VERSION.substringBefore(" ")
            if (latest != null && latest.first != current) {
                val prefs = notifContext.getSharedPreferences("droidstore_update", android.content.Context.MODE_PRIVATE)
                if (prefs.getString("notified", "") != latest.first) {
                    prefs.edit().putString("notified", latest.first).apply()
                    com.droidstore.app.push.Push.showLocal(
                        notifContext,
                        "Доступно обновление " + latest.first,
                        "Откройте профиль и нажмите «Проверить обновление».",
                    )
                }
            }
        } catch (e: Exception) {
            // нет сети или версия не задана: ничего не показываем
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            // Отметка «был в сети» отдельно: её сбой не должен мешать уведомлениям
            runCatching { com.droidstore.app.data.Api.touchLastSeen() }
            try {
                val fresh = com.droidstore.app.data.Api.unreadNotifications()
                if (fresh.isNotEmpty()) {
                    fresh.forEach { n ->
                        com.droidstore.app.push.Push.showLocal(notifContext, n.optString("title"), n.optString("body"))
                    }
                    com.droidstore.app.data.Api.markNotificationsRead()
                }
            } catch (e: Exception) {
                // нет сети: проверим в следующий раз
            }
            kotlinx.coroutines.delay(60_000)
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            try {
                if (com.droidstore.app.data.Api.isBlocked()) banned = true
            } catch (e: Exception) {
                // нет сети: повторим позже
            }
            kotlinx.coroutines.delay(30_000)
        }
    }
    var maintenanceMessage by remember { mutableStateOf("") }
    var maintenanceTick by remember { mutableStateOf(0) }
    LaunchedEffect(maintenanceTick, role, MaintenancePreview.asUser) {
        try {
            val (enabled, message) = com.droidstore.app.data.Api.maintenance()
            maintenanceMessage = message
            maintenanceBlocked = enabled && ((role != "admin" && role != "owner") || MaintenancePreview.asUser)
        } catch (e: Exception) {
            maintenanceBlocked = false
        }
    }
    val pushContext = androidx.compose.ui.platform.LocalContext.current
    val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        com.droidstore.app.push.Push.ensureChannel(pushContext)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(pushContext, android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        com.droidstore.app.push.Push.registerToken(pushContext)
    }
    LaunchedEffect(com.droidstore.app.ui.DeepLink.pendingAppId) {
        com.droidstore.app.ui.DeepLink.pendingAppId?.let {
            screen = Screen.Detail(it)
            com.droidstore.app.ui.DeepLink.pendingAppId = null
        }
    }
    val tab: Screen? = when (screen) {
        is Screen.Catalog, is Screen.Studio, is Screen.Messages, is Screen.Profile, is Screen.Admin -> screen
        else -> null
    }
    // Системная кнопка «Назад» возвращает к каталогу из вложенных экранов
    BackHandler(enabled = tab == null) { screen = Screen.Catalog }

    if (banned) {
        com.droidstore.app.ui.screens.BannedScreen()
    } else if (maintenanceBlocked) {
        com.droidstore.app.ui.screens.MaintenanceScreen(
            message = maintenanceMessage,
            onRetry = { maintenanceTick++ },
            onAdminExit = if (role == "admin" || role == "owner") ({ MaintenancePreview.asUser = false }) else null,
        )
    } else {
    Box(Modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize().background(com.droidstore.app.ui.theme.backgroundBrush()))
    com.droidstore.app.ui.components.DecorBackground()
    com.droidstore.app.ui.components.ShapesLayer()
    if (com.droidstore.app.ui.theme.ThemeSettings.winter) com.droidstore.app.ui.components.SnowLayer()
    if (com.droidstore.app.ui.theme.ThemeSettings.newYear) com.droidstore.app.ui.components.SnowLayer(color = androidx.compose.ui.graphics.Color(0xFFFFD166))
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            if (tab != null) {
                AppHeader(
                    onTutorial = { showTutorial = true },
                    onProfile = { screen = Screen.Profile },
                    onTheme = {
                        ThemeSettings.mode = (ThemeSettings.mode + 1) % 3
                        Session.saveTheme()
                    },
                    onDynamic = {
                        ThemeSettings.dynamic = !ThemeSettings.dynamic
                        Session.saveTheme()
                    },
                    onGlass = {
                        ThemeSettings.glass = !ThemeSettings.glass
                        Session.saveTheme()
                    },
                    onLogout = {
                        scope.launch {
                            runCatching { Api.logout() }
                            Session.clear()
                            loggedIn = false
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (tab != null) {
                val items = listOf(
                    Triple(Screen.Catalog, t("catalog"), Icons.Filled.Home),
                    Triple(Screen.Studio, t("studio"), Icons.Filled.Create),
                    Triple(Screen.Messages, t("chats"), Icons.Filled.Email),
                    Triple(Screen.Profile, t("profile"), Icons.Filled.Person),
                ).let { base ->
                    if (isStaff) base + Triple(Screen.Admin, t("admin"), Icons.Filled.Settings) else base
                }
                // Резиновая панель (RubberDock): два края индикатора движутся пружинами из tokens.css
                val dockItems = items.map { (_, label, icon) -> com.droidstore.app.ui.motion.DockItem(label, icon) }
                val selectedIndex = items.indexOfFirst { it.first == screen }.coerceAtLeast(0)
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    com.droidstore.app.ui.motion.RubberDock(
                        items = dockItems,
                        selected = selectedIndex,
                        onSelect = { i -> screen = items[i].first },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        },
    ) { padding ->
        AnimatedContent(
            targetState = screen,
            modifier = Modifier.padding(padding),
            transitionSpec = {
                // Вложенные экраны выезжают справа, вкладки плавно сменяют друг друга
                val nested = targetState is Screen.Detail || targetState is Screen.Editor
                if (nested) {
                    (slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it / 6 } + fadeOut(tween(200)))
                } else {
                    fadeIn(tween(250)) togetherWith fadeOut(tween(150))
                }
            },
            label = "screen",
        ) { current ->
            when (current) {
                Screen.Catalog -> CatalogScreen(onOpenApp = { screen = Screen.Detail(it) })
                Screen.Studio -> StudioScreen(onOpenEditor = { studioId, appId -> screen = Screen.Editor(studioId, appId) })
                Screen.Notifications -> com.droidstore.app.ui.screens.NotificationsScreen(onBack = { screen = Screen.Profile })
                Screen.Helper -> com.droidstore.app.ui.screens.HelperScreen(onBack = { screen = Screen.Profile })
                Screen.Settings -> com.droidstore.app.ui.screens.SettingsScreen(
                    onBack = { screen = Screen.Profile },
                    onOpenNotifications = { screen = Screen.Notifications },
                    onOpenFavorites = { screen = Screen.Favorites },
                    onOpenHelper = { screen = Screen.Helper },
                    onSupport = { screen = Screen.Support(it) },
                    onLoggedOut = { loggedIn = false },
                )
                Screen.Favorites -> com.droidstore.app.ui.screens.FavoritesScreen(
                    onBack = { screen = Screen.Profile },
                    onOpenApp = { screen = Screen.Detail(it) },
                )
                Screen.Profile -> ProfileScreen(
                    onLoggedOut = { loggedIn = false },
                    onSupport = { screen = Screen.Support(it) },
                    onOpenNotifications = { screen = Screen.Notifications },
                    onOpenHelper = { screen = Screen.Helper },
                    onOpenFavorites = { screen = Screen.Favorites },
                    onOpenSettings = { screen = Screen.Settings },
                )
                is Screen.Support -> com.droidstore.app.ui.screens.ChatScreen(peerId = current.peerId, peerName = "Поддержка", onBack = { screen = Screen.Profile })
                Screen.Admin -> AdminScreen(role = role)
                Screen.Messages -> com.droidstore.app.ui.screens.MessagesScreen()
                is Screen.Detail -> AppDetailScreen(
                    appId = current.appId,
                    onBack = { screen = Screen.Catalog },
                    onOpenStudio = { id, name -> screen = Screen.PublicStudio(id, name) },
                )
                is Screen.PublicStudio -> com.droidstore.app.ui.screens.StudioPageScreen(
                    studioId = current.studioId,
                    studioName = current.name,
                    onBack = { screen = Screen.Catalog },
                    onOpenApp = { screen = Screen.Detail(it) },
                )
                is Screen.Editor -> AppEditorScreen(studioId = current.studioId, appId = current.appId, onDone = { screen = Screen.Studio })
            }
        }
    }
    }
    }
}

/** Шапка с меню: туториал, профиль, выход. */
@Composable
private fun AppHeader(onTutorial: () -> Unit, onProfile: () -> Unit, onLogout: () -> Unit, onTheme: () -> Unit, onDynamic: () -> Unit, onGlass: () -> Unit) {
    val themeLabel = when (ThemeSettings.mode) { 1 -> "светлая"; 2 -> "тёмная"; else -> "как в системе" }
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.droidstore.app.R.drawable.ic_brand_logo),
                contentDescription = null,
                modifier = Modifier.size(36.dp),
            )
            Text("DroidStore", style = MaterialTheme.typography.headlineMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
        }
        Box {
            androidx.compose.material3.FilledTonalButton(onClick = { open = true }) { Text("Меню") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                DropdownMenuItem(text = { Text("Туториал") }, onClick = { open = false; onTutorial() })
                DropdownMenuItem(text = { Text("Профиль") }, onClick = { open = false; onProfile() })
                DropdownMenuItem(text = { Text("Тема: $themeLabel") }, onClick = { open = false; onTheme() })
                DropdownMenuItem(
                    text = { Text(if (ThemeSettings.dynamic) "Цвета из обоев: вкл" else "Цвета из обоев: выкл") },
                    onClick = { open = false; onDynamic() },
                )
                DropdownMenuItem(
                    text = { Text(if (ThemeSettings.glass) "Liquid Glass: вкл" else "Liquid Glass: выкл") },
                    onClick = { open = false; onGlass() },
                )
                DropdownMenuItem(text = { Text("Выйти") }, onClick = { open = false; onLogout() })
            }
        }
    }
}
