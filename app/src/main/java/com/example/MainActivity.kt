package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.HomeProjectsScreen
import com.example.ui.SplashScreen
import com.example.ui.VideoEditorScreen
import com.example.ui.theme.CutCraftTheme
import com.example.viewmodel.StudioViewModel
import kotlinx.serialization.Serializable

@Serializable
data object RouteSplash

@Serializable
data object RouteHome

@Serializable
data class RouteEditor(val projectId: String, val initialTab: String? = null)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val studioViewModel: StudioViewModel = viewModel()
            val settings by studioViewModel.appSettings.collectAsStateWithLifecycle()
            CutCraftTheme(darkTheme = settings.isDarkTheme) {
                DeshiEditApp(studioViewModel = studioViewModel)
            }
        }
    }
}

@Composable
fun DeshiEditApp(
    studioViewModel: StudioViewModel
) {
    val navController = rememberNavController()
    val projects by studioViewModel.allProjects.collectAsStateWithLifecycle()
    val settings by studioViewModel.appSettings.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = RouteSplash
    ) {
        composable<RouteSplash> {
            SplashScreen(
                onFinished = {
                    navController.navigate(RouteHome) {
                        popUpTo<RouteSplash> { inclusive = true }
                    }
                }
            )
        }

        composable<RouteHome> {
            HomeProjectsScreen(
                projects = projects,
                settings = settings,
                onCreateProject = { title, ratio, initialTab ->
                    studioViewModel.createNewProject(title, ratio, initialTab) { projectId ->
                        navController.navigate(RouteEditor(projectId, initialTab.name))
                    }
                },
                onCreateFromTemplate = { template ->
                    studioViewModel.createProjectFromTemplate(template) { projectId ->
                        navController.navigate(RouteEditor(projectId))
                    }
                },
                onOpenProject = { projectId ->
                    navController.navigate(RouteEditor(projectId))
                },
                onDeleteProject = { projectId ->
                    studioViewModel.deleteProject(projectId)
                },
                onToggleTheme = { studioViewModel.toggleTheme() },
                onToggleLanguage = { studioViewModel.toggleLanguage() },
                onClearCache = { studioViewModel.clearExportCache() }
            )
        }

        composable<RouteEditor> { backStackEntry ->
            val route = backStackEntry.toRoute<RouteEditor>()
            VideoEditorScreen(
                projectId = route.projectId,
                initialTabName = route.initialTab,
                viewModel = studioViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
