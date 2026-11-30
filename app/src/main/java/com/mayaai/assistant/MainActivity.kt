package com.mayaai.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mayaai.assistant.ui.navigation.MayaNavHost
import com.mayaai.assistant.ui.theme.MayaTheme
import com.mayaai.assistant.voice.VoiceViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val voice: VoiceViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MayaTheme { MayaNavHost() }
        }
    }

    /**
     * Android only allows microphone use while the app is visible (no foreground service is declared), so the
     * hands-free loop is stopped when the app leaves the foreground instead of silently failing.
     */
    override fun onStop() {
        if (!isChangingConfigurations) voice.stop()
        super.onStop()
    }
}
