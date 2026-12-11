package com.faris.island.ui

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.content.pm.PackageManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.faris.island.service.CALL_PERMISSIONS
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.faris.island.IslandApplication
import com.faris.island.data.IslandSettings
import com.faris.island.core.IslandBus
import com.faris.island.core.IslandActivity
import com.faris.island.core.LyricLine
import com.faris.island.service.IslandAccessibilityService
import com.faris.island.service.WhatsAppNotificationListener
import com.faris.island.ui.screens.HomeScreen
import com.faris.island.ui.theme.DynamicIslandTheme
import com.faris.island.ui.theme.Ui
import com.faris.island.system.ShizukuRestart
import com.faris.island.system.ShizukuState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Izin panggilan diminta sekali saat aplikasi dibuka. Tanpa READ_PHONE_STATE, banner panggilan tidak muncul.
        val callPermLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
        val missingCallPerms = CALL_PERMISSIONS.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missingCallPerms.isNotEmpty()) callPermLauncher.launch(missingCallPerms.toTypedArray())
        val app = application as IslandApplication

        setContent {
            DynamicIslandTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Ui.Bg) {
                    var tick by remember { mutableIntStateOf(0) }

                    DisposableEffect(this@MainActivity) {
                        val observer = object : DefaultLifecycleObserver {
                            override fun onResume(owner: LifecycleOwner) {
                                tick++
                                ShizukuState.refresh()
                                // Permission just granted in system settings: bind the listener without a reboot.
                                if (isNotificationListenerEnabled()) {
                                    com.faris.island.service.WhatsAppNotificationListener.ensureConnected(this@MainActivity)
                                }
                            }
                        }
                        lifecycle.addObserver(observer)
                        onDispose { lifecycle.removeObserver(observer) }
                    }

                    var unlockedUi by remember { mutableStateOf(com.faris.island.security.AccessGate.isUnlocked()) }
                    var welcomed by remember { mutableStateOf(com.faris.island.ui.UiPrefs.welcomeDone(this@MainActivity)) }
                    // hand-off instead of an instant swap. One-shot, draw/layer phase only.
                    AnimatedContent(
                        targetState = unlockedUi,
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(tween(300, easing = androidx.compose.animation.core.FastOutSlowInEasing), initialScale = 0.97f)) togetherWith
                                fadeOut(tween(180))
                        },
                        label = "gateSwap"
                    ) { unlocked ->
                        if (!unlocked) {
                            com.faris.island.ui.screens.AccessScreen(onUnlocked = {
                                unlockedUi = true
                                IslandAccessibilityService.refreshOverlay()
                            })
                        } else if (!welcomed) {
                            val welcomeSettings by app.settingsRepository.settings.collectAsStateWithLifecycle(
                                initialValue = IslandSettings()
                            )
                            com.faris.island.ui.screens.WelcomeScreen(
                                english = welcomeSettings.appEnglish,
                                onToggleLanguage = {
                                    lifecycleScope.launch {
                                        app.settingsRepository.update { it.copy(appEnglish = !it.appEnglish) }
                                    }
                                },
                                onContinue = {
                                    com.faris.island.ui.UiPrefs.saveWelcomeDone(this@MainActivity)
                                    welcomed = true
                                },
                            )
                        } else key(tick) {
                        val settings by app.settingsRepository.settings.collectAsStateWithLifecycle(
                            initialValue = IslandSettings()
                        )
                        HomeScreen(
                            settings = settings,
                            onUpdateSettings = { transform ->
                                lifecycleScope.launch { app.settingsRepository.update(transform) }
                            },
                            onRequestAccessibility = { openAccessibility() },
                            onRequestNotificationListener = { openNotificationListener() },
                            onRequestShizuku = { ShizukuState.openOrRequest(this@MainActivity) },
                            onRestartIsland = { restartIsland(app) },
                            onLowEndToggle = { enabled ->
                                // Mode Low-End mengubah renderer: simpan dulu, lalu mulai ulang seperti Restart Island.
                                lifecycleScope.launch {
                                    app.settingsRepository.update { it.copy(lowEndMode = enabled) }
                                    restartIsland(app)
                                }
                            },
                            onDemoScenario = { scenario -> showDemo(scenario) },
                            onApplyRecommended = {
                                lifecycleScope.launch {
                                    app.settingsRepository.resetAll()
                                    com.faris.island.util.IslandDiagnostics.setEnabled(false)
                                }
                            },
                            hasAccessibility = isAccessibilityEnabled(),
                            hasNotifListener = isNotificationListenerEnabled()
                        )
                        }
                    }
                }
            }
        }
    }

    private var hardRestartStarted = false

    /** Force-stop + automatic accessibility re-grant + relaunch via Shizuku. False = not started. */
    private suspend fun hardRestart(app: IslandApplication): Boolean {
        if (hardRestartStarted || !isAccessibilityEnabled() || !com.faris.island.system.ShizukuShell.available()) return false
        if (!com.faris.island.system.ShizukuRestart.beginRestart()) return false
        hardRestartStarted = true
        // The process is about to be killed: persist the new mode (and its fast flag) first.
        app.settingsRepository.flush()
        android.widget.Toast.makeText(this, com.faris.island.core.Lang.t("Memulai ulang aplikasi…"), android.widget.Toast.LENGTH_SHORT).show()
        val started = withContext(Dispatchers.IO) {
            ShizukuRestart.forceStopRestoreAccessibilityAndRelaunch(
                packageName = packageName,
                userId = android.os.Process.myUid() / 100000,
                accessibility = ComponentName(this@MainActivity, IslandAccessibilityService::class.java),
                launcher = ComponentName(this@MainActivity, MainActivity::class.java)
            )
        }
        if (!started) {
            hardRestartStarted = false
            com.faris.island.system.ShizukuRestart.endRestart()
        }
        return started
    }

    private fun restartIsland(app: IslandApplication) {
        lifecycleScope.launch {
            if (hardRestart(app)) return@launch
            val wasEnabled = app.settingsRepository.settings.let { flow ->
                flow.first().enabled
            }
            if (!wasEnabled) return@launch
            app.settingsRepository.update { it.copy(enabled = false) }
            kotlinx.coroutines.delay(350)
            app.settingsRepository.update { it.copy(enabled = true) }
        }
    }

    private fun showDemo(scenario: String) {
        val media = IslandActivity.Media(
            id = "demo-media",
            title = com.faris.island.core.Lang.t("Midnight City (Demo)"),
            artist = "M83",
            album = "Hurry Up, We're Dreaming",
            isPlaying = true,
            position = 42_000L,
            duration = 240_000L,
            packageName = packageName,
            lyrics = listOf(
                LyricLine(0L, "Waiting in the car"),
                LyricLine(18_000L, "Waiting for the ride in the dark"),
                LyricLine(42_000L, "The city is my church")
            ),
            currentLyricIndex = 2
        )
        val pausedMedia = media.copy(isPlaying = false, position = 96_000L)
        fun makeChat(i: Int, name: String, text: String, group: Boolean = false) = IslandActivity.WhatsApp(
            id = "demo-wa-$i",
            senderName = name,
            message = text,
            isGroup = group,
            groupName = if (group) "Keluarga" else null,
            conversationKey = "demo-wa-$i"
        )
        val chatMain = makeChat(1, "Alex", com.faris.island.core.Lang.tr("Hai! Ini contoh preview notifikasi WhatsApp untuk Aether Island.", "Hi! This is a WhatsApp notification preview for Aether Island."))
        val longChat = makeChat(4, "Sinta", com.faris.island.core.Lang.tr("Ini pesan yang sengaja dibuat panjang supaya kita bisa melihat bagaimana banner memotong teks, lalu menampilkan sisanya saat kartu diperluas di layar.", "This intentionally long message shows how the banner truncates text, then reveals the rest when the card expands."))
        when (scenario) {
            "media" -> IslandBus.pushActivity(media)
            "media_paused" -> IslandBus.pushActivity(pausedMedia)
            "whatsapp" -> IslandBus.pushActivity(chatMain)
            "whatsapp_group" -> listOf(
                makeChat(1, "Alex", com.faris.island.core.Lang.tr("Sudah sampai?", "Have you arrived?")),
                makeChat(2, "Rina", "Foto tadi dikirim ya"),
                makeChat(3, "Keluarga", "Nanti malam kumpul", group = true)
            ).forEach { IslandBus.pushActivity(it) }
            "whatsapp_long" -> IslandBus.pushActivity(longChat)
            "both" -> { IslandBus.pushActivity(media); IslandBus.pushActivity(chatMain) }
            "stop" -> {
                IslandBus.clearWhatsApp()
                IslandBus.clearMedia()
            }
        }
    }

    private fun openAccessibility() {
        startActivity(
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun openNotificationListener() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(this, WhatsAppNotificationListener::class.java).flattenToString()
            )
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        runCatching {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = ComponentName(this, IslandAccessibilityService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
    }
}
