package com.example.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.JarvisContainer
import com.example.data.JarvisViewModelFactory
import com.example.ui.components.HudBackground
import com.example.ui.navigation.JarvisRoute
import com.example.ui.navigation.TopLevelDestination
import com.example.ui.screens.agent.AgentScreen
import com.example.ui.screens.agent.AgentViewModel
import com.example.ui.screens.agent.AgentWorkspaceMode
import com.example.ui.screens.chat.ChatScreen
import com.example.ui.screens.chat.ChatViewModel
import com.example.ui.screens.history.HistoryScreen
import com.example.ui.screens.history.HistoryViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.theme.JarvisTheme
import com.example.ui.theme.LocalJarvisColors
import kotlinx.coroutines.launch

@Composable
fun JarvisApp(
    container: JarvisContainer,
    navController: NavHostController = rememberNavController(),
    darkThemeOverride: Boolean? = null,
) {
    val settingsFactory = remember(container) { JarvisViewModelFactory(container) }
    val settingsViewModel: SettingsViewModel = viewModel(factory = settingsFactory)
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    val isDarkTheme = darkThemeOverride ?: settingsUiState.settings.darkThemeEnabled

    JarvisTheme(darkTheme = isDarkTheme) {
        val jarvisColors = LocalJarvisColors.current
        val snackbarHostState = remember { SnackbarHostState() }
        val coroutineScope = rememberCoroutineScope()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        fun navigateTopLevel(route: JarvisRoute) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        HudBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = jarvisColors.glassSurfaceElevated.copy(alpha = 0.94f),
                                contentColor = jarvisColors.textPrimary,
                                windowInsets = WindowInsets.navigationBars,
                                modifier = Modifier.testTag("bottom_navigation_bar"),
                            ) {
                                TopLevelDestination.entries.forEach { dest ->
                                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = jarvisColors.electricAccent,
                                            selectedTextColor = jarvisColors.electricAccent,
                                            indicatorColor = jarvisColors.electricAccent.copy(alpha = 0.16f),
                                            unselectedIconColor = jarvisColors.textSecondary,
                                            unselectedTextColor = jarvisColors.textSecondary,
                                        ),
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = jarvisColors.glassSurfaceElevated.copy(alpha = 0.94f),
                                contentColor = jarvisColors.textPrimary,
                                modifier = Modifier.testTag("navigation_rail"),
                            ) {
                                TopLevelDestination.entries.forEach { dest ->
                                    val selected = currentDestination?.hasRoute(dest.route::class) == true
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label,
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall,
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = jarvisColors.electricAccent,
                                            selectedTextColor = jarvisColors.electricAccent,
                                            indicatorColor = jarvisColors.electricAccent.copy(alpha = 0.16f),
                                            unselectedIconColor = jarvisColors.textSecondary,
                                            unselectedTextColor = jarvisColors.textSecondary,
                                        ),
                                        modifier = Modifier.testTag(dest.testTag),
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = JarvisRoute.Home,
                                enterTransition = { fadeIn(animationSpec = tween(220)) },
                                exitTransition = { fadeOut(animationSpec = tween(180)) },
                            ) {
                                composable<JarvisRoute.Home> {
                                    val factory = remember(container) { JarvisViewModelFactory(container) }
                                    val homeViewModel: HomeViewModel = viewModel(factory = factory)
                                    val homeUiState by homeViewModel.uiState.collectAsStateWithLifecycle()

                                    HomeScreen(
                                        uiState = homeUiState,
                                        onSelectAiStatus = { status ->
                                            homeViewModel.setAiCoreStatus(status)
                                        },
                                        onOpenVoiceCommand = {
                                            homeViewModel.openVoiceSheet()
                                        },
                                        onDismissVoiceSheet = {
                                            homeViewModel.closeVoiceSheet()
                                        },
                                        onSubmitVoiceCommand = { command ->
                                            homeViewModel.submitVoiceCommand(command)
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Logged voice command: $command")
                                            }
                                        },
                                        onNavigateToChat = {
                                            navigateTopLevel(JarvisRoute.Chat)
                                        },
                                        onNavigateToScreenAssistant = {
                                            navController.navigate(
                                                JarvisRoute.Agent(initialTab = JarvisRoute.Agent.TAB_SCREEN_ASSISTANT),
                                            ) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                            }
                                        },
                                        onNavigateToAgent = {
                                            navigateTopLevel(JarvisRoute.Agent())
                                        },
                                        onNavigateToSettings = {
                                            navigateTopLevel(JarvisRoute.Settings)
                                        },
                                        onLaunchShortcut = { shortcut ->
                                            val launched = homeViewModel.launchAppShortcut(shortcut)
                                            if (!launched) {
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        "No app handler installed for ${shortcut.label}",
                                                    )
                                                }
                                            }
                                        },
                                        onEmergencyStop = {
                                            homeViewModel.triggerEmergencyStop()
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("EMERGENCY STOP: AI Core halted.")
                                            }
                                        },
                                        onResumeSystem = {
                                            homeViewModel.resumeSystem()
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("J.A.R.V.I.S. AI Core resumed.")
                                            }
                                        },
                                    )
                                }

                                composable<JarvisRoute.Chat> {
                                    val factory = remember(container) { JarvisViewModelFactory(container) }
                                    val chatViewModel: ChatViewModel = viewModel(factory = factory)
                                    val chatUiState by chatViewModel.uiState.collectAsStateWithLifecycle()

                                    ChatScreen(
                                        uiState = chatUiState,
                                        onInputChange = chatViewModel::onInputChange,
                                        onSendMessage = { chatViewModel.sendMessage() },
                                        onQuickPrompt = { prompt -> chatViewModel.sendMessage(prompt) },
                                        onSpeakMessage = chatViewModel::speakMessage,
                                        onStopSpeaking = chatViewModel::stopSpeaking,
                                        onOpenApiSettings = { navigateTopLevel(JarvisRoute.Settings) },
                                        onClearChat = chatViewModel::clearChat,
                                    )
                                }

                                composable<JarvisRoute.Agent> { backStackEntry ->
                                    val routeArgs = backStackEntry.toRoute<JarvisRoute.Agent>()
                                    val requestedMode = if (routeArgs.initialTab == JarvisRoute.Agent.TAB_SCREEN_ASSISTANT) {
                                        AgentWorkspaceMode.SCREEN_ASSISTANT
                                    } else {
                                        AgentWorkspaceMode.AGENT
                                    }
                                    val factory = remember(container) {
                                        JarvisViewModelFactory(container, initialAgentMode = requestedMode)
                                    }
                                    val agentViewModel: AgentViewModel = viewModel(factory = factory)
                                    LaunchedEffect(requestedMode) {
                                        agentViewModel.selectMode(requestedMode)
                                    }
                                    val agentUiState by agentViewModel.uiState.collectAsStateWithLifecycle()

                                    AgentScreen(
                                        uiState = agentUiState,
                                        onSelectMode = agentViewModel::selectMode,
                                        onNewTaskTitleChange = agentViewModel::onNewTaskTitleChange,
                                        onNewTaskDescriptionChange = agentViewModel::onNewTaskDescriptionChange,
                                        onCreateTask = agentViewModel::createTask,
                                        onAdvanceTask = agentViewModel::advanceTask,
                                        onCancelTask = agentViewModel::cancelTask,
                                        onEmergencyStop = agentViewModel::triggerEmergencyStop,
                                        onResumeSystem = agentViewModel::resumeSystem,
                                    )
                                }

                                composable<JarvisRoute.History> {
                                    val factory = remember(container) { JarvisViewModelFactory(container) }
                                    val historyViewModel: HistoryViewModel = viewModel(factory = factory)
                                    val historyUiState by historyViewModel.uiState.collectAsStateWithLifecycle()

                                    HistoryScreen(
                                        uiState = historyUiState,
                                        onSelectCategory = historyViewModel::selectCategory,
                                        onClearHistory = historyViewModel::clearHistory,
                                    )
                                }

                                composable<JarvisRoute.Settings> {
                                    SettingsScreen(
                                        uiState = settingsUiState,
                                        onGeminiKeyChange = settingsViewModel::onGeminiKeyDraftChange,
                                        onGeminiModelChange = settingsViewModel::onGeminiModelDraftChange,
                                        onSaveGeminiConfig = settingsViewModel::saveGeminiConfig,
                                        onTestGeminiConnection = settingsViewModel::testGeminiConnection,
                                        onClearGeminiConfig = settingsViewModel::clearGeminiConfig,
                                        onElevenLabsKeyChange = settingsViewModel::onElevenLabsKeyDraftChange,
                                        onElevenLabsVoiceIdChange = settingsViewModel::onElevenLabsVoiceIdDraftChange,
                                        onSaveElevenLabsConfig = settingsViewModel::saveElevenLabsConfig,
                                        onTestElevenLabsConnection = settingsViewModel::testElevenLabsConnection,
                                        onTestElevenLabsSpeak = settingsViewModel::testElevenLabsVoiceSpeak,
                                        onClearElevenLabsConfig = settingsViewModel::clearElevenLabsConfig,
                                        onToggleDarkTheme = settingsViewModel::setDarkThemeEnabled,
                                        onToggleVoiceFeedback = settingsViewModel::setVoiceFeedbackEnabled,
                                        onToggleHudAnimations = settingsViewModel::setHudAnimationsEnabled,
                                        onToggleConfirmBeforeActions = settingsViewModel::setConfirmBeforeActions,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
