package com.droidstore.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.droidstore.app.DroidStoreApp
import com.droidstore.app.data.Session
import com.droidstore.app.ui.theme.DroidStoreTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        runCatching { Session.init(applicationContext) }
        handleDeepLink(intent)
        val lastCrash = runCatching { DroidStoreApp.crashFile().takeIf { it.exists() }?.readText() }.getOrNull()
        setContent {
            DroidStoreTheme {
                var crash by remember { mutableStateOf(lastCrash) }
                val text = crash
                var splashDone by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(1500)
                    splashDone = true
                }
                if (text != null) {
                    CrashReport(text) { crash = null }
                } else if (!splashDone) {
                    com.droidstore.app.ui.screens.SplashScreen()
                } else {
                    AppRoot()
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: android.content.Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme != "droidstore" || uri.host != "app") return
        uri.pathSegments.firstOrNull()?.toIntOrNull()?.let { com.droidstore.app.ui.DeepLink.pendingAppId = it }
    }
}
