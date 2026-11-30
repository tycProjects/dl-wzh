package com.mayaai.assistant.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.hilt.navigation.compose.hiltViewModel
import com.mayaai.assistant.commands.NavTarget
import com.mayaai.assistant.ui.screens.AboutScreen
import com.mayaai.assistant.ui.screens.ApiSettingsScreen
import com.mayaai.assistant.ui.screens.CameraVisionScreen
import com.mayaai.assistant.ui.screens.HistoryScreen
import com.mayaai.assistant.ui.screens.HomeScreen
import com.mayaai.assistant.ui.screens.MemoryScreen
import com.mayaai.assistant.ui.screens.PermissionsScreen
import com.mayaai.assistant.ui.screens.PhotoAnalysisScreen
import com.mayaai.assistant.voice.VoiceViewModel

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val MEMORY = "memory"
    const val PERMISSIONS = "permissions"
    const val PHOTO = "photo"
    const val CAMERA = "camera"
    const val ABOUT = "about"
}

private fun NavTarget.route() = when (this) {
    NavTarget.CAMERA -> Routes.CAMERA
    NavTarget.PHOTO -> Routes.PHOTO
    NavTarget.SETTINGS -> Routes.SETTINGS
    NavTarget.MEMORY -> Routes.MEMORY
    NavTarget.HISTORY -> Routes.HISTORY
}

@Composable
fun MayaNavHost(nav: NavHostController = rememberNavController()) {
    // One engine-backed ViewModel at the host level: voice commands such as "camera kholo" navigate from here.
    val voice: VoiceViewModel = hiltViewModel()
    LaunchedEffect(voice) {
        voice.navigation.collect { target ->
            nav.navigate(target.route()) { launchSingleTop = true }
        }
    }
    val back: () -> Unit = { nav.popBackStack() }
    val go: (String) -> Unit = { route -> nav.navigate(route) { launchSingleTop = true } }

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(onNavigate = go) }
        composable(Routes.HISTORY) { HistoryScreen(onBack = back) }
        composable(Routes.SETTINGS) { ApiSettingsScreen(onBack = back) }
        composable(Routes.MEMORY) { MemoryScreen(onBack = back) }
        composable(Routes.PERMISSIONS) { PermissionsScreen(onBack = back) }
        composable(Routes.PHOTO) { PhotoAnalysisScreen(onBack = back) }
        composable(Routes.CAMERA) { CameraVisionScreen(onBack = back) }
        composable(Routes.ABOUT) { AboutScreen(onBack = back) }
    }
}
