package com.faris.island.ui

import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
                    // STAGE169: unlocking is a real screen change, so it gets a soft fade+scale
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
                        } else key(tick) {
                        val settings by app.settingsRepository.settings.collectAsStateWithLifecycle(
                            initialValue = IslandSettings()
                        )
                        HomeScreen(
                            settings = settings,
                            onUpdateSettings = { transform ->
                                lifecycleScope.launch {
                                    restartIfModeChanged(app) { app.settingsRepository.update(transform) }
                                }
                            },
                            onRequestAccessibility = { openAccessibility() },
                            onRequestNotificationListener = { openNotificationListener() },
                            onRequestShizuku = { ShizukuState.openOrRequest(this@MainActivity) },
                            onRestartIsland = { restartIsland(app) },
                            onConnectionVerified = {
                                // Same path as a Low-End switch: restart, re-grant accessibility via Shizuku.
                                lifecycleScope.launch { hardRestart(app) }
                            },
                            onDemoScenario = { scenario -> showDemo(scenario) },
                            onApplyRecommended = {
                                lifecycleScope.launch {
                                    restartIfModeChanged(app) {
                                        app.settingsRepository.resetAll()
                                        com.faris.island.util.IslandDiagnostics.setEnabled(false)
                                    }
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

    /**
     * Runs [change]; if it switched Low-End/Normal mode, restarts the app through Shizuku — but only
     * when accessibility was already enabled before the change and Shizuku is ready (otherwise the
     * mode simply applies live, as before).
     */
    private suspend fun restartIfModeChanged(app: IslandApplication, change: suspend () -> Unit) {
        val repo = app.settingsRepository
        val accessibilityWasOn = isAccessibilityEnabled()
        val before = repo.settings.first().lowEndMode
        change()
        if (repo.settings.first().lowEndMode != before && accessibilityWasOn) hardRestart(app)
    }

    /** Force-stop + automatic accessibility re-grant + relaunch via Shizuku. False = not started. */
    private suspend fun hardRestart(app: IslandApplication): Boolean {
        if (hardRestartStarted || !isAccessibilityEnabled() || !com.faris.island.system.ShizukuShell.available()) return false
        if (!com.faris.island.system.ShizukuRestart.beginRestart()) return false
        hardRestartStarted = true
        // The process is about to be killed: persist the new mode (and its fast flag) first.
        app.settingsRepository.flush()
        android.widget.Toast.makeText(this, "Memulai ulang aplikasi…", android.widget.Toast.LENGTH_SHORT).show()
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
        val chatMain = makeChat(1, "Alex", "Hai! Ini contoh preview notifikasi WhatsApp untuk Aether Island.")
        val longChat = makeChat(4, "Sinta", "Ini pesan yang sengaja dibuat panjang supaya kita bisa melihat bagaimana banner memotong teks, lalu menampilkan sisanya saat kartu diperluas di layar.")
        when (scenario) {
            "media" -> IslandBus.pushActivity(media)
            "media_paused" -> IslandBus.pushActivity(pausedMedia)
            "whatsapp" -> IslandBus.pushActivity(chatMain)
            "whatsapp_group" -> listOf(
                makeChat(1, "Alex", "Sudah sampai?"),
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

    override fun onResume() {
        super.onResume()
        val app = application as IslandApplication
        lifecycleScope.launch { restartOnInstallOrBoot(app) }
    }

    /**
     * Setup is complete when Akses notifikasi is on, Shizuku is READY or not installed, and accessibility is
     * on, or Shizuku is READY so accessibility can be granted automatically.
     */
    private suspend fun setupComplete(): Boolean = withContext(Dispatchers.IO) {
        com.faris.island.system.ShizukuState.refresh()
        val shizuku = com.faris.island.system.ShizukuState.status.value
        val shizukuOk = shizuku == com.faris.island.system.ShizukuStatus.READY ||
            shizuku == com.faris.island.system.ShizukuStatus.NOT_INSTALLED
        isNotificationListenerEnabled() && shizukuOk &&
            (isAccessibilityEnabled() || shizuku == com.faris.island.system.ShizukuStatus.READY)
    }

    /**
     * Restart after a fresh install or the first open after a device reboot. The trigger waits until
     * setup is complete, so the restart never happens in the middle of permission setup. Procedure, in order:
     *  1. This process is not already restarting.
     *  2. A trigger exists: a fresh install, or a reboot since the last open. Otherwise only the boot time is
     *     refreshed, so slow clock drift is never read as a reboot.
     *  3. Setup is complete. If not, nothing is saved and the trigger stays pending for the next open.
     *  4. The markers save. A failed save skips the restart, so it cannot repeat on every open.
     *  5. Shizuku is not READY: plain relaunch, the only path for phones without Shizuku.
     *  6. Shizuku is READY: accessibility is enabled (granted now if it is off). A failed grant stops here.
     *  7. Shizuku hard restart starts. If it does not start, nothing else runs.
     */
    private suspend fun restartOnInstallOrBoot(app: IslandApplication) {
        // 1
        if (hardRestartStarted) return
        val prefs = getSharedPreferences(RESTART_PREFS, MODE_PRIVATE)
        val freshInstall = !prefs.getBoolean(KEY_INSTALLED, false)
        // Wall-clock boot time: changes by the length of the downtime after a restart, and stays put otherwise.
        val bootTime = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()
        val rebooted = kotlin.math.abs(bootTime - prefs.getLong(KEY_BOOT_TIME, 0L)) > BOOT_TOLERANCE_MS
        // 2
        if (!freshInstall && !rebooted) {
            prefs.edit().putLong(KEY_BOOT_TIME, bootTime).apply()
            return
        }
        // 3
        if (!setupComplete()) return
        // 4
        val saved = prefs.edit().putBoolean(KEY_INSTALLED, true).putLong(KEY_BOOT_TIME, bootTime).commit()
        if (!saved) return
        // 5
        val shizukuReady = withContext(Dispatchers.IO) {
            com.faris.island.system.ShizukuShell.available()
        }
        if (!shizukuReady) {
            relaunchApp()
            return
        }
        // 6
        val svc = ComponentName(this, IslandAccessibilityService::class.java).flattenToString()
        val accessibilityOn = isAccessibilityEnabled() || withContext(Dispatchers.IO) {
            com.faris.island.system.ShizukuRestart.grantAccessibility(
                svc, userId = android.os.Process.myUid() / 100000
            )
        }
        if (!accessibilityOn) return
        // 7
        hardRestart(app)
    }

    /**
     * Plain relaunch for phones without a usable Shizuku. Safe order: the launch is registered with AlarmManager
     * first, and only then is this process ended. If the launch cannot be registered (no launch intent, no
     * AlarmManager, or a system refusal), nothing is killed, so the app keeps running.
     */
    private fun relaunchApp() {
        try {
            val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            val pending = android.app.PendingIntent.getActivity(
                this, 0, launch,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_CANCEL_CURRENT
            )
            val alarm = getSystemService(android.content.Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
            alarm.set(android.app.AlarmManager.RTC, System.currentTimeMillis() + RELAUNCH_DELAY_MS, pending)
        } catch (error: Exception) {
            com.faris.island.util.IslandDiagnostics.recordError("MainActivity", "relaunch", error, "")
            return
        }
        // End the process after this callback has returned, not in the middle of it.
        window?.decorView?.postDelayed({ android.os.Process.killProcess(android.os.Process.myPid()) }, RELAUNCH_DELAY_MS / 2)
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

private const val RESTART_PREFS = "island_restart"
private const val KEY_INSTALLED = "installed_once"
private const val KEY_BOOT_TIME = "boot_time_ms"
private const val BOOT_TOLERANCE_MS = 5_000L
private const val RELAUNCH_DELAY_MS = 500L
