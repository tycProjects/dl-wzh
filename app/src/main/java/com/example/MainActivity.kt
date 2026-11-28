package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.ui.navigation.MemoraRootApp

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLinkState.value = intent?.dataString
        setContent {
            MemoraRootApp(
                pendingDeepLinkUri = pendingDeepLinkState.value,
                onConsumeDeepLink = { pendingDeepLinkState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let { uriStr ->
            pendingDeepLinkState.value = uriStr
        }
    }
}
