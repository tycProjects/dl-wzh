package com.nexplay.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.nexplay.launcher.MainVM
import com.nexplay.launcher.Screen
import com.nexplay.launcher.Sfx

@Composable
fun NexApp(vm: MainVM) {
    val prefs by vm.prefs.collectAsState()
    val p = prefs
    if (p == null) { // cargando DataStore: pantalla oscura, sin bloquear el hilo principal
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0B1A)))
        return
    }
    LaunchedEffect(p.sound) { Sfx.enabled = p.sound }
    NexTheme(p.theme) {
        Box(Modifier.fillMaxSize()) {
            Background(p.bg)
            val target: Screen? = if (!p.setupDone) null else vm.screen
            // Como launcher: Atrás en Home no hace nada; en otras pantallas vuelve a Home
            BackHandler(enabled = target != null) { vm.back() }
            AnimatedContent(
                target,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "nav",
            ) { s ->
                when (s) {
                    null -> SetupScreen(vm, p)
                    Screen.Home -> HomeScreen(vm, p)
                    Screen.Android -> AndroidScreen(vm, p)
                    Screen.Settings -> SettingsScreen(vm, p)
                    Screen.Play -> PlayScreen(vm, p)
                    Screen.Handheld -> HandheldScreen(vm, p)
                }
            }
        }
    }
}
