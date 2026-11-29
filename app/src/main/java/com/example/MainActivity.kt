package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.AppDestination
import com.example.ui.components.NavigationDrawerContent
import com.example.ui.screens.ApiSettingsScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ImageStudioScreen
import com.example.ui.screens.ToolWorkspaceScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.UserSettingsScreen
import com.example.ui.theme.IqEditTheme
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IqEditAppRoot()
        }
    }
}

@Composable
fun IqEditAppRoot() {
    val context = LocalContext.current.applicationContext
    val viewModel: MainViewModel = viewModel(
        factory = MainViewModel.provideFactory(context)
    )

    val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()

    IqEditTheme(themeMode = userPreferences.themeMode) {
        val destination by viewModel.destination.collectAsStateWithLifecycle()
        val activeTool by viewModel.activeTool.collectAsStateWithLifecycle()
        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
        val conversations by viewModel.conversations.collectAsStateWithLifecycle()
        val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
        val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
        val isGeneratingChat by viewModel.isGeneratingChat.collectAsStateWithLifecycle()
        val streamingText by viewModel.streamingAssistantText.collectAsStateWithLifecycle()
        val chatError by viewModel.chatError.collectAsStateWithLifecycle()
        val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()

        val toolOutputText by viewModel.toolOutputText.collectAsStateWithLifecycle()
        val toolIsPlaceholder by viewModel.toolIsPlaceholder.collectAsStateWithLifecycle()
        val isGeneratingTool by viewModel.isGeneratingTool.collectAsStateWithLifecycle()
        val toolError by viewModel.toolError.collectAsStateWithLifecycle()

        val imageStudioState by viewModel.imageStudioState.collectAsStateWithLifecycle()
        val imageHistory by viewModel.imageHistory.collectAsStateWithLifecycle()

        val apiConfig by viewModel.apiConfig.collectAsStateWithLifecycle()
        val connectionStatus by viewModel.connectionStatus.collectAsStateWithLifecycle()

        val snackbarHostState = remember { SnackbarHostState() }
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        val extra = LocalIqEditColors.current

        LaunchedEffect(Unit) {
            viewModel.toastEvents.collect { msg ->
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 840.dp

            val drawerContent: @Composable () -> Unit = {
                NavigationDrawerContent(
                    currentDestination = destination,
                    activeConversationId = activeConversationId,
                    conversations = conversations,
                    searchQuery = searchQuery,
                    connectionStatus = connectionStatus,
                    onSearchChange = viewModel::updateSearchQuery,
                    onNewChat = {
                        viewModel.startNewChat()
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    },
                    onSelectConversation = { id ->
                        viewModel.selectConversation(id)
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    },
                    onRenameConversation = viewModel::renameConversation,
                    onDeleteConversation = viewModel::deleteConversation,
                    onNavigate = { dest ->
                        viewModel.navigateTo(dest)
                        if (!isWideScreen) scope.launch { drawerState.close() }
                    }
                )
            }

            val mainContent: @Composable () -> Unit = {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = destination,
                        transitionSpec = {
                            (fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 28 }) togetherWith
                                fadeOut(tween(180))
                        },
                        label = "destination_transition"
                    ) { currentDest ->
                        when (currentDest) {
                            AppDestination.CHAT -> ChatScreen(
                                messages = activeMessages,
                                isGenerating = isGeneratingChat,
                                streamingText = streamingText,
                                chatError = chatError,
                                editingMessage = editingMessage,
                                apiConfig = apiConfig,
                                showDrawerButton = !isWideScreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onNewChat = viewModel::startNewChat,
                                onSendMessage = viewModel::sendMessage,
                                onEditMessage = viewModel::startEditingMessage,
                                onCancelEdit = viewModel::cancelEditingMessage,
                                onRegenerate = viewModel::regenerateLastResponse,
                                onOpenApiSettings = { viewModel.navigateTo(AppDestination.API_SETTINGS) },
                                onCopyFeedback = viewModel::showToast
                            )

                            AppDestination.TOOLS -> ToolsScreen(
                                showDrawerButton = !isWideScreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onSelectTool = viewModel::openTool,
                                onBack = { viewModel.navigateTo(AppDestination.CHAT) }
                            )

                            AppDestination.TOOL_WORKSPACE -> ToolWorkspaceScreen(
                                tool = activeTool,
                                outputText = toolOutputText,
                                isPlaceholder = toolIsPlaceholder,
                                isGenerating = isGeneratingTool,
                                errorMessage = toolError,
                                apiConfig = apiConfig,
                                onBack = { viewModel.navigateTo(AppDestination.TOOLS) },
                                onRunTool = { option, input ->
                                    viewModel.executeTool(activeTool, option, input)
                                },
                                onContinueInChat = { prompt, output, isPlaceholder ->
                                    viewModel.continueToolResultInChat(activeTool, prompt, output, isPlaceholder)
                                },
                                onCopyFeedback = viewModel::showToast
                            )

                            AppDestination.IMAGE_STUDIO -> ImageStudioScreen(
                                uiState = imageStudioState,
                                history = imageHistory,
                                apiConfig = apiConfig,
                                showDrawerButton = !isWideScreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onGenerate = viewModel::generateImage,
                                onDownloadImage = viewModel::saveImageToGallery,
                                onSelectHistoryImage = viewModel::selectHistoryImage,
                                onDeleteHistoryImage = viewModel::deleteHistoryImage,
                                onOpenApiSettings = { viewModel.navigateTo(AppDestination.API_SETTINGS) },
                                onBack = { viewModel.navigateTo(AppDestination.CHAT) }
                            )

                            AppDestination.API_SETTINGS -> ApiSettingsScreen(
                                apiConfig = apiConfig,
                                connectionStatus = connectionStatus,
                                showDrawerButton = !isWideScreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onSaveConfig = viewModel::saveApiConfiguration,
                                onTestConnection = viewModel::testApiConnection,
                                onRemoveKey = viewModel::removeApiKey,
                                onBack = { viewModel.navigateTo(AppDestination.CHAT) }
                            )

                            AppDestination.USER_SETTINGS -> UserSettingsScreen(
                                preferences = userPreferences,
                                showDrawerButton = !isWideScreen,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                onSavePreferences = viewModel::updateUserPreferences,
                                onClearChatHistory = viewModel::clearAllChatHistory,
                                onClearImageHistory = viewModel::clearAllImageHistory,
                                onBack = { viewModel.navigateTo(AppDestination.CHAT) }
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 76.dp, start = 16.dp, end = 16.dp)
                    )
                }
            }

            if (isWideScreen) {
                PermanentNavigationDrawer(
                    drawerContent = {
                        PermanentDrawerSheet(
                            modifier = Modifier.width(300.dp),
                            drawerContainerColor = extra.sidebarBackground
                        ) {
                            drawerContent()
                        }
                    },
                    content = mainContent
                )
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(304.dp),
                            drawerContainerColor = extra.sidebarBackground
                        ) {
                            drawerContent()
                        }
                    },
                    content = mainContent
                )
            }
        }
    }
}
