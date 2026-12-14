package com.universal.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import com.universal.app.data.InputBridge
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.universal.app.data.SharedFiles
import com.universal.app.ui.LibraryViewModel
import com.universal.app.ui.ControlPrefs
import com.universal.app.ui.UniversalApp
import com.universal.app.ui.UniversalTheme

class MainActivity : ComponentActivity() {
    // Même instance que celle de l'interface (portée Activity) : les fichiers reçus arrivent dans la bibliothèque.
    private val library: LibraryViewModel by viewModels()

    private fun handleIncoming(intent: Intent?) {
        val uris = SharedFiles.urisFrom(intent)
        if (uris.isNotEmpty()) library.importShared(uris)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncoming(intent)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (InputBridge.onKeyEvent(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (InputBridge.onMotionEvent(event)) return true
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onPause() {
        super.onPause()
        // Aucune touche ne doit rester « enfoncée » quand l'app quitte l'écran.
        InputBridge.releaseAll()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ControlPrefs.load(this)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent { UniversalTheme { UniversalApp() } }
        // Seulement au premier démarrage : après une recréation, le même fichier ne doit pas être réimporté.
        if (savedInstanceState == null) handleIncoming(intent)
    }
}
