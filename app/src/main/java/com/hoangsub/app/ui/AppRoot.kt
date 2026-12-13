package com.hoangsub.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hoangsub.app.data.AppContainer
import com.hoangsub.app.ui.ai.AiScreen
import com.hoangsub.app.ui.projects.ProjectScreen
import com.hoangsub.app.ui.projects.ProjectsScreen
import com.hoangsub.app.ui.projects.TranslateScreen
import com.hoangsub.app.ui.settings.SettingsScreen
import com.hoangsub.app.ui.srt.SrtEditorScreen
import com.hoangsub.app.ui.tools.VideoToolsScreen
import com.hoangsub.app.ui.tts.TtsScreen

@Composable
fun AppRoot(container: AppContainer, initialProjectId: String?) {
    val nav = rememberNavController()

    LaunchedEffect(Unit) {
        if (!initialProjectId.isNullOrBlank()) {
            nav.navigate(Routes.project(initialProjectId))
        }
    }

    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(container, onNavigate = { route -> nav.navigate(route) })
        }
        composable(Routes.TRANSLATE) {
            TranslateScreen(
                container = container,
                onOpenProject = { id -> nav.navigate(Routes.project(id)) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            route = "project/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
        ) { entry ->
            val id = entry.arguments?.getString("projectId").orEmpty()
            ProjectScreen(
                container = container,
                projectId = id,
                onBack = { nav.popBackStack() },
                onEditSubtitles = { nav.navigate(Routes.srt(id)) },
                onOpenTools = { nav.navigate(Routes.tools(id)) },
                onOpenTts = { nav.navigate(Routes.TTS) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            route = "srt?projectId={projectId}",
            arguments = listOf(navArgument("projectId") {
                type = NavType.StringType
                defaultValue = ""
            }),
        ) { entry ->
            SrtEditorScreen(
                container = container,
                projectId = entry.arguments?.getString("projectId").orEmpty(),
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.TTS) {
            TtsScreen(container = container, onBack = { nav.popBackStack() })
        }
        composable(
            route = "tools?projectId={projectId}",
            arguments = listOf(navArgument("projectId") {
                type = NavType.StringType
                defaultValue = ""
            }),
        ) { entry ->
            VideoToolsScreen(
                container = container,
                projectId = entry.arguments?.getString("projectId").orEmpty(),
                onBack = { nav.popBackStack() },
                onOpenProject = { id -> nav.navigate(Routes.project(id)) },
            )
        }
        composable(Routes.AI) {
            AiScreen(
                container = container,
                onBack = { nav.popBackStack() },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.PROJECTS) {
            ProjectsScreen(
                container = container,
                onOpenProject = { id -> nav.navigate(Routes.project(id)) },
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(container = container, onBack = { nav.popBackStack() })
        }
    }
}
