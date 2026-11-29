package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.LocalStudioStrings
import com.example.core.stringsFor
import com.example.ui.ai.AiStudioScreen
import com.example.ui.camera.CameraCaptureScreen
import com.example.ui.editor.EditorScreen
import com.example.ui.exports.ExportsScreen
import com.example.ui.home.HomeScreen
import com.example.ui.settings.SettingsDialog
import com.example.ui.templates.TemplatesScreen
import com.example.ui.theme.VeloCutTheme
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.StudioViewModel

private const val ROUTE_HOME = "home"
private const val ROUTE_TEMPLATES = "templates"
private const val ROUTE_AI_LAB = "ai_lab"
private const val ROUTE_EXPORTS = "exports"
private const val ROUTE_EDITOR = "editor/{projectId}"
private const val ROUTE_CAMERA = "camera/{targetMode}"
private const val ROUTE_EDITOR_AI = "editor_ai"

@Composable
fun VeloCutApp(
    studioViewModel: StudioViewModel = viewModel(),
    editorViewModel: EditorViewModel = viewModel(),
    aiStudioViewModel: AiStudioViewModel = viewModel()
) {
    val settings by studioViewModel.settings.collectAsStateWithLifecycle()
    val projects by studioViewModel.projects.collectAsStateWithLifecycle()
    val exports by studioViewModel.exports.collectAsStateWithLifecycle()
    val searchQuery by studioViewModel.searchQuery.collectAsStateWithLifecycle()
    val isCreating by studioViewModel.isCreatingProject.collectAsStateWithLifecycle()
    val cacheSizeBytes by studioViewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    val strings = remember(settings.language) { stringsFor(settings.language) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME

    val showMainChrome = currentRoute in setOf(ROUTE_HOME, ROUTE_TEMPLATES, ROUTE_AI_LAB, ROUTE_EXPORTS)

    CompositionLocalProvider(LocalStudioStrings provides strings) {
        VeloCutTheme(darkTheme = settings.darkTheme) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 700.dp

                val navItems = listOf(
                    Triple(ROUTE_HOME, strings.studioTab, Icons.Outlined.MovieCreation to Icons.Rounded.MovieCreation),
                    Triple(ROUTE_TEMPLATES, strings.templatesTab, Icons.Outlined.Style to Icons.Rounded.Style),
                    Triple(ROUTE_AI_LAB, strings.aiLabTab, Icons.Outlined.AutoAwesome to Icons.Rounded.AutoAwesome),
                    Triple(ROUTE_EXPORTS, strings.exportsTab, Icons.Outlined.VideoLibrary to Icons.Rounded.VideoLibrary)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    if (showMainChrome && useNavigationRail) {
                        NavigationRail {
                            navItems.forEach { (route, label, icons) ->
                                val selected = currentRoute == route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            navController.navigate(route) {
                                                popUpTo(ROUTE_HOME) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    icon = { Icon(if (selected) icons.second else icons.first, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_$route")
                                )
                            }
                        }
                    }

                    Scaffold(
                        contentWindowInsets = if (showMainChrome) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (showMainChrome && !useNavigationRail) {
                                NavigationBar {
                                    navItems.forEach { (route, label, icons) ->
                                        val selected = currentRoute == route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = {
                                                if (!selected) {
                                                    navController.navigate(route) {
                                                        popUpTo(ROUTE_HOME) { saveState = true }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            },
                                            icon = { Icon(if (selected) icons.second else icons.first, contentDescription = label) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("nav_$route")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = ROUTE_HOME,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            composable(ROUTE_HOME) {
                                HomeScreen(
                                    projects = projects,
                                    searchQuery = searchQuery,
                                    isCreating = isCreating,
                                    onSearchChange = studioViewModel::updateSearchQuery,
                                    onImportMediaForNewProject = { uris, autoCut ->
                                        studioViewModel.createProjectFromUris(uris, autoCut) { newId ->
                                            navController.navigate("editor/$newId")
                                        }
                                    },
                                    onCreateBlankProject = {
                                        studioViewModel.createBlankProject { newId ->
                                            navController.navigate("editor/$newId")
                                        }
                                    },
                                    onOpenProject = { id -> navController.navigate("editor/$id") },
                                    onDuplicateProject = studioViewModel::duplicateProject,
                                    onRenameProject = studioViewModel::renameProject,
                                    onDeleteProject = studioViewModel::deleteProject,
                                    onOpenCamera = { navController.navigate("camera/new_project") },
                                    onOpenTemplates = {
                                        navController.navigate(ROUTE_TEMPLATES) {
                                            popUpTo(ROUTE_HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenAiLab = {
                                        navController.navigate(ROUTE_AI_LAB) {
                                            popUpTo(ROUTE_HOME) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenSettings = {
                                        studioViewModel.refreshCacheSize()
                                        showSettingsDialog = true
                                    }
                                )
                            }

                            composable(ROUTE_TEMPLATES) {
                                TemplatesScreen(
                                    templates = studioViewModel.templates,
                                    onUseTemplate = { template ->
                                        studioViewModel.createProjectFromTemplate(template) { newId ->
                                            navController.navigate("editor/$newId")
                                        }
                                    }
                                )
                            }

                            composable(ROUTE_AI_LAB) {
                                AiStudioScreen(
                                    viewModel = aiStudioViewModel,
                                    hasActiveEditorProject = false,
                                    onInsertAudioToTimeline = { file, label ->
                                        studioViewModel.createBlankProject { newId ->
                                            editorViewModel.loadProject(newId)
                                            editorViewModel.addLocalAudioFile(file, label)
                                            navController.navigate("editor/$newId")
                                        }
                                    },
                                    onInsertMediaToTimeline = { file, _, _ ->
                                        studioViewModel.createProjectFromUris(listOf(Uri.fromFile(file)), false) { newId ->
                                            navController.navigate("editor/$newId")
                                        }
                                    },
                                    onApplyColorGradeToTimeline = {},
                                    onInsertSubtitlesToTimeline = {}
                                )
                            }

                            composable(ROUTE_EXPORTS) {
                                ExportsScreen(
                                    exports = exports,
                                    onDeleteExport = studioViewModel::deleteExport
                                )
                            }

                            composable(
                                route = ROUTE_EDITOR,
                                arguments = listOf(navArgument("projectId") { type = NavType.StringType })
                            ) { entry ->
                                val projectId = entry.arguments?.getString("projectId") ?: ""
                                EditorScreen(
                                    projectId = projectId,
                                    viewModel = editorViewModel,
                                    onOpenCamera = { navController.navigate("camera/append_editor") },
                                    onOpenAiTools = { navController.navigate(ROUTE_EDITOR_AI) },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(ROUTE_EDITOR_AI) {
                                AiStudioScreen(
                                    viewModel = aiStudioViewModel,
                                    hasActiveEditorProject = true,
                                    onInsertAudioToTimeline = { file, label ->
                                        editorViewModel.addLocalAudioFile(file, label)
                                        navController.popBackStack()
                                    },
                                    onInsertMediaToTimeline = { file, isImage, label ->
                                        editorViewModel.addLocalMediaFile(file, isImage, label)
                                        navController.popBackStack()
                                    },
                                    onApplyColorGradeToTimeline = { grading ->
                                        editorViewModel.applyAiRecommendedGrading(grading)
                                        navController.popBackStack()
                                    },
                                    onInsertSubtitlesToTimeline = { segments ->
                                        editorViewModel.addSubtitleSegments(segments)
                                        navController.popBackStack()
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(
                                route = ROUTE_CAMERA,
                                arguments = listOf(navArgument("targetMode") { type = NavType.StringType })
                            ) { entry ->
                                val mode = entry.arguments?.getString("targetMode") ?: "new_project"
                                CameraCaptureScreen(
                                    onCapturedMedia = { uri, _ ->
                                        if (mode == "append_editor") {
                                            editorViewModel.addVisualMedia(listOf(uri))
                                            navController.popBackStack()
                                        } else {
                                            studioViewModel.createProjectFromUris(listOf(uri), false) { newId ->
                                                navController.popBackStack()
                                                navController.navigate("editor/$newId")
                                            }
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }
                    }
                }

                if (showSettingsDialog) {
                    SettingsDialog(
                        settings = settings,
                        cacheSizeBytes = cacheSizeBytes,
                        onLanguageChange = studioViewModel::setLanguage,
                        onDarkThemeChange = studioViewModel::setDarkTheme,
                        onResolutionChange = studioViewModel::setDefaultResolution,
                        onFpsChange = studioViewModel::setDefaultFps,
                        onClearCache = studioViewModel::clearCache,
                        onDismiss = { showSettingsDialog = false }
                    )
                }
            }
        }
    }
}
