package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.configureAppCheck
import com.example.data.model.ThemeMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CanvasWorkspaceScreen
import com.example.ui.screens.CommandChatScreen
import com.example.ui.screens.EnginesDashboardScreen
import com.example.ui.screens.MemoryRagScreen
import com.example.ui.screens.StudioImageScreen
import com.example.ui.theme.NexusAiTheme
import com.example.ui.viewmodel.NexusViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class NexusDestination(
    val routeId: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    COMMAND("command_chat", "Command", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    STUDIO("studio_image", "Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    CANVAS("canvas_workspace", "Canvas", Icons.Filled.Code, Icons.Outlined.Code),
    MEMORY("memory_rag", "Memory", Icons.Filled.Memory, Icons.Outlined.Memory),
    ENGINES("engines_dashboard", "Engines", Icons.Filled.Tune, Icons.Outlined.Tune)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase ops.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            NexusRootApp()
        }
    }
}

@Composable
private fun NexusRootApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        NexusAiTheme(themeMode = ThemeMode.DARK) {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedNexusWorkspace(currentUserId = uid)
        }
    }
}

@Composable
private fun AuthenticatedNexusWorkspace(currentUserId: String) {
    val viewModel: NexusViewModel = viewModel(
        key = currentUserId,
        factory = NexusViewModel.provideFactory(currentUserId)
    )
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeDestination by rememberSaveable { mutableStateOf(NexusDestination.COMMAND) }

    if (activeDestination != NexusDestination.COMMAND) {
        BackHandler {
            activeDestination = NexusDestination.COMMAND
        }
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    NexusAiTheme(themeMode = settings.themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 680.dp

                if (useNavRail) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                NexusDestination.entries.forEach { dest ->
                                    val selected = activeDestination == dest
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { activeDestination = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag("nav_rail_${dest.routeId}")
                                    )
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                NexusScreenHost(
                                    destination = activeDestination,
                                    viewModel = viewModel,
                                    onNavigate = { activeDestination = it }
                                )
                            }
                        }
                    }
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                NexusDestination.entries.forEach { dest ->
                                    val selected = activeDestination == dest
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeDestination = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag("nav_bar_${dest.routeId}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            NexusScreenHost(
                                destination = activeDestination,
                                viewModel = viewModel,
                                onNavigate = { activeDestination = it }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NexusScreenHost(
    destination: NexusDestination,
    viewModel: NexusViewModel,
    onNavigate: (NexusDestination) -> Unit
) {
    when (destination) {
        NexusDestination.COMMAND -> CommandChatScreen(
            viewModel = viewModel,
            onNavigateToEngines = { onNavigate(NexusDestination.ENGINES) },
            onNavigateToCanvas = { onNavigate(NexusDestination.CANVAS) }
        )

        NexusDestination.STUDIO -> StudioImageScreen(viewModel = viewModel)
        NexusDestination.CANVAS -> CanvasWorkspaceScreen(viewModel = viewModel)
        NexusDestination.MEMORY -> MemoryRagScreen(viewModel = viewModel)
        NexusDestination.ENGINES -> EnginesDashboardScreen(viewModel = viewModel)
    }
}
