package com.faris.island.ai

import androidx.activity.ComponentActivity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.faris.island.IslandApplication
import com.faris.island.core.IslandBus
import com.faris.island.service.IslandAccessibilityService
import com.faris.island.ui.MainActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Transparent one-shot entry point used to summon the AI island.
 *
 * This is the target of the "tekan ganda tombol power" trigger: on One UI set
 * Settings > Advanced features > Side button > Double press > Open app > "AI Island".
 * It is also a regular launcher alias entry in the app drawer.
 *
 * This is a one-shot Activity launcher only; AI interaction is text-based through the keyboard chat panel.
 */
class AiLauncherActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!com.faris.island.security.AccessGate.isUnlocked()) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
            return
        }
        val app = application as? IslandApplication
        if (app == null) {
            finishWithoutAnimation()
            return
        }
        // DataStore is read asynchronously and remains tied to this one-shot Activity.
        // No detached scope, latch, or main-thread wait is needed.
        lifecycleScope.launch {
            val aiEnabled = withContext(Dispatchers.IO) {
                runCatching { app.settingsRepository.settings.firstOrNull()?.aiEnabled ?: false }
                    .getOrDefault(false)
            }
            if (isFinishing || isDestroyed) return@launch
            when {
                !IslandAccessibilityService.isRunning -> {
                    Toast.makeText(
                        this@AiLauncherActivity,
                        com.faris.island.core.Lang.t("Aktifkan Accessibility “Aether Island” dulu agar kapsul bisa muncul."),
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(Intent(this@AiLauncherActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                !aiEnabled -> {
                    Toast.makeText(
                        this@AiLauncherActivity,
                        com.faris.island.core.Lang.t("Aktifkan dulu “Asisten AI” di pengaturan Aether Island."),
                        Toast.LENGTH_LONG
                    ).show()
                    startActivity(Intent(this@AiLauncherActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                else -> {
                    // One event-driven summon; no background watcher is started here.
                    com.faris.island.core.ScreenState.refresh(this@AiLauncherActivity)
                    IslandBus.requestAiSummon()
                    IslandAccessibilityService.refreshOverlay()
                }
            }
            finishWithoutAnimation()
        }
    }

    private fun finishWithoutAnimation() {
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
