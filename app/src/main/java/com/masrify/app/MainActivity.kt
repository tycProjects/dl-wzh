package com.masrify.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.masrify.app.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent {
            var tab by rememberSaveable { mutableIntStateOf(0) }
            var full by remember { mutableStateOf(false) }
            var rewrap by remember { mutableStateOf(false) }
            val ps = rememberPlayerState(fast = full)
            BackHandler(full || rewrap) { full = false; rewrap = false }
            Box(Modifier.fillMaxSize().background(Ink)) {
                when (tab) {
                    0 -> HomeScreen { rewrap = true }
                    1 -> SearchScreen()
                    2 -> LibraryScreen()
                    else -> ProfileScreen { rewrap = true }
                }
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ps.track != null) MiniPlayer(ps) { full = true }
                    GlassNavBar(tab) { tab = it }
                }
                AnimatedVisibility(full, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                    FullPlayer(ps) { full = false }
                }
                if (rewrap) RewrapDialog { rewrap = false }
            }
        }
    }
}
