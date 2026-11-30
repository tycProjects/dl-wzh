package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.auth.signOutUser
import com.example.data.local.EthioTikDatabase
import com.example.data.remote.EthioTikRepository
import com.example.ui.navigation.Routes
import com.example.ui.screens.AdminModerationScreen
import com.example.ui.screens.AuthOnboardingScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CreateStudioScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.DiscoverSearchScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.HelpCenterScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.LiveHubScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsPrivacyScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.AddisGold
import com.example.ui.theme.EthioEmerald
import com.example.ui.theme.EthioTikTheme
import com.example.ui.theme.HabeshaCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.EthioTikViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EthioTikTheme {
                EthioTikRootApp()
            }
        }
    }
}

@Composable
fun EthioTikRootApp() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthOnboardingScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
        )
    } else {
        val uid = user.uid
        // Key composition and ViewModel by uid so signing out or switching accounts cleanly disposes Firestore listeners
        key(uid) {
            val viewModel: EthioTikViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(databaseId)
                        val localDb = EthioTikDatabase.getInstance(app)
                        val repo = EthioTikRepository(db = firestore, localDb = localDb)
                        EthioTikViewModel(
                            repository = repo,
                            currentUserId = uid,
                            currentUserEmail = user.email,
                            isEmailVerified = user.isEmailVerified,
                        )
                    }
                },
            )
            EthioTikMainShell(viewModel = viewModel)
        }
    }
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isCreate: Boolean = false,
)

@Composable
private fun EthioTikMainShell(
    viewModel: EthioTikViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val unreadNotifCount = remember(notifications) { notifications.count { it.unread } }
    var pendingSearchQuery by remember { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navItems = remember {
        listOf(
            TopNavItem(Routes.FEED, "Home", Icons.Filled.Home, Icons.Outlined.Home),
            TopNavItem(Routes.DISCOVER, "Discover", Icons.Filled.Explore, Icons.Outlined.Explore),
            TopNavItem(Routes.CREATE, "Create", Icons.Filled.AddBox, Icons.Outlined.AddBox, isCreate = true),
            TopNavItem(Routes.INBOX, "Inbox", Icons.Filled.Inbox, Icons.Outlined.Inbox),
            TopNavItem(Routes.PROFILE, "Profile", Icons.Filled.Person, Icons.Outlined.Person),
        )
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: Routes.FEED
    val showTopLevelNav = currentRoute in navItems.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 0.dp,
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    NavItemIcon(
                                        item = item,
                                        selected = selected,
                                        unreadCount = if (item.route == Routes.INBOX) unreadNotifCount else 0,
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EthioEmerald,
                                    selectedTextColor = EthioEmerald,
                                    indicatorColor = EthioEmerald.copy(alpha = 0.14f),
                                ),
                                modifier = Modifier.testTag("nav_${item.route}"),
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
                if (showTopLevelNav && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTopLevel(item.route) },
                                icon = {
                                    NavItemIcon(
                                        item = item,
                                        selected = selected,
                                        unreadCount = if (item.route == Routes.INBOX) unreadNotifCount else 0,
                                    )
                                },
                                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("rail_${item.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.FEED,
                    ) {
                        composable(Routes.FEED) {
                            FeedScreen(
                                viewModel = viewModel,
                                onNavigateCreate = { navigateTopLevel(Routes.CREATE) },
                                onNavigateSearch = { query ->
                                    pendingSearchQuery = query
                                    navigateTopLevel(Routes.DISCOVER)
                                },
                                onNavigateLive = { navController.navigate(Routes.LIVE_HUB) },
                                onOpenCreatorProfile = { creatorId ->
                                    viewModel.setViewingCreator(creatorId)
                                    navigateTopLevel(Routes.PROFILE)
                                },
                            )
                        }

                        composable(Routes.DISCOVER) {
                            DiscoverSearchScreen(
                                viewModel = viewModel,
                                initialQuery = pendingSearchQuery,
                                onOpenCreatorProfile = { creatorId ->
                                    viewModel.setViewingCreator(creatorId)
                                    navigateTopLevel(Routes.PROFILE)
                                },
                                onUseSoundInCreate = { sound ->
                                    viewModel.selectSoundForCreate(sound)
                                    navigateTopLevel(Routes.CREATE)
                                },
                                onNavigateLive = { navController.navigate(Routes.LIVE_HUB) },
                                onPlayVideoInFeed = { navigateTopLevel(Routes.FEED) },
                            )
                        }

                        composable(Routes.CREATE) {
                            CreateStudioScreen(
                                viewModel = viewModel,
                                onPublishedNavigateFeed = { navigateTopLevel(Routes.FEED) },
                            )
                        }

                        composable(Routes.INBOX) {
                            InboxScreen(
                                viewModel = viewModel,
                                onOpenChatThread = { convId ->
                                    navController.navigate(Routes.chatThread(convId))
                                },
                            )
                        }

                        composable(
                            route = Routes.CHAT_THREAD,
                            arguments = listOf(navArgument("conversationId") { type = NavType.StringType }),
                        ) { entry ->
                            val convId = entry.arguments?.getString("conversationId") ?: ""
                            ChatThreadScreen(
                                conversationId = convId,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.PROFILE) {
                            ProfileScreen(
                                viewModel = viewModel,
                                onNavigateCreatorStudio = { navController.navigate(Routes.CREATOR_STUDIO) },
                                onNavigateWallet = { navController.navigate(Routes.WALLET) },
                                onNavigateLive = { navController.navigate(Routes.LIVE_HUB) },
                                onNavigateSettings = { navController.navigate(Routes.SETTINGS) },
                                onNavigateHelp = { navController.navigate(Routes.HELP_CENTER) },
                                onNavigateAdmin = { navController.navigate(Routes.ADMIN_DASHBOARD) },
                                onOpenDraftInCreate = { navigateTopLevel(Routes.CREATE) },
                                onPlayVideoInFeed = { navigateTopLevel(Routes.FEED) },
                            )
                        }

                        composable(Routes.CREATOR_STUDIO) {
                            CreatorStudioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.WALLET) {
                            WalletScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.LIVE_HUB) {
                            LiveHubScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsPrivacyScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onSignOut = {
                                    signOutUser(credentialManager = credentialManager, scope = scope)
                                },
                            )
                        }

                        composable(Routes.HELP_CENTER) {
                            HelpCenterScreen(onBack = { navController.popBackStack() })
                        }

                        composable(Routes.ADMIN_DASHBOARD) {
                            AdminModerationScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItemIcon(
    item: TopNavItem,
    selected: Boolean,
    unreadCount: Int,
) {
    if (item.isCreate) {
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 28.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.horizontalGradient(listOf(EthioEmerald, AddisGold, HabeshaCrimson)))
                .padding(horizontal = 4.dp),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Icon(
                imageVector = item.selectedIcon,
                contentDescription = item.label,
                tint = Color.Black,
                modifier = Modifier.size(20.dp),
            )
        }
    } else if (unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = HabeshaCrimson) {
                    Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                }
            },
        ) {
            Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                contentDescription = item.label,
            )
        }
    } else {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.label,
        )
    }
}
