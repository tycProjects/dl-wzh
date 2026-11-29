package com.example.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AdminAccess
import com.example.data.model.AppLanguage
import com.example.data.model.AudienceType
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.MusicAndAdminRepository
import com.example.data.repository.SocialRepository
import com.example.ui.components.FloatingGlassBottomBar
import com.example.ui.components.FloatingMusicMiniPlayer
import com.example.ui.components.GlassButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassNavigationRail
import com.example.ui.components.GlassSkeletonCard
import com.example.ui.components.GlassTopBar
import com.example.ui.components.LocalOriginalMediaLoader
import com.example.ui.components.MainNavTab
import com.example.ui.components.MemoraBrandLogo
import com.example.ui.components.MeshGradientBackground
import com.example.ui.i18n.LocalStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FriendsAndAlbumsScreen
import com.example.ui.screens.GoogleSignInScreen
import com.example.ui.screens.HomeFeedScreen
import com.example.ui.screens.LanguagePickerScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.MusicLibraryScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingSlidesScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsernameSetupScreen
import com.example.ui.theme.LocalMemoraColors
import com.example.ui.theme.MemoraDanger
import com.example.ui.theme.MemoraOcean
import com.example.ui.theme.MemoraViEnTheme
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.CreateViewModel
import com.example.viewmodel.FeedViewModel
import com.example.viewmodel.MusicViewModel
import com.example.viewmodel.PreferencesViewModel
import com.example.viewmodel.SocialViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object ExploreRoute
@Serializable data object CreateRoute
@Serializable data object FriendsRoute
@Serializable data object ProfileRoute
@Serializable data object NotificationsRoute
@Serializable data object MessagesRoute
@Serializable data object SettingsRoute
@Serializable data object MusicRoute
@Serializable data object AdminRoute

@Composable
fun MemoraRootApp(
    pendingDeepLinkUri: String? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val prefsRepo = remember(appContext) { PreferencesRepository(appContext) }
    val authRepo = remember(appContext) { AuthRepository(appContext) }
    val socialRepo = remember(appContext) { SocialRepository(appContext) }
    val musicAndAdminRepo = remember(appContext) { MusicAndAdminRepository(appContext) }

    val prefsVm: PreferencesViewModel = viewModel(
        factory = remember(prefsRepo) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    PreferencesViewModel(prefsRepo) as T
            }
        }
    )

    val prefsOrNull by prefsVm.preferencesState.collectAsStateWithLifecycle()
    val effectivePrefs = prefsOrNull ?: AppPreferences()
    val firebaseUser by authRepo.authStateFlow().collectAsStateWithLifecycle(initialValue = null)

    var autoSignInChecked by remember { mutableStateOf(false) }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(prefsOrNull?.hasCompletedOnboarding, firebaseUser) {
        val loadedPrefs = prefsOrNull
        if (loadedPrefs != null && loadedPrefs.hasCompletedOnboarding && firebaseUser == null && !autoSignInChecked) {
            authRepo.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { autoSignInChecked = true },
                onUnauthenticated = { autoSignInChecked = true },
                scope = this
            )
        } else if (firebaseUser != null) {
            autoSignInChecked = true
        }
    }

    MemoraViEnTheme(themeMode = effectivePrefs.themeMode) {
        CompositionLocalProvider(LocalStrings provides stringsFor(effectivePrefs.language)) {
            MeshGradientBackground {
                when {
                    prefsOrNull == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MemoraBrandLogo(size = 64.dp)
                                Spacer(Modifier.height(16.dp))
                                CircularProgressIndicator(color = MemoraOcean)
                            }
                        }
                    }

                    !effectivePrefs.hasSelectedLanguage -> {
                        LanguagePickerScreen(
                            currentLanguage = effectivePrefs.language,
                            onSelectLanguage = { lang ->
                                prefsVm.setLanguage(lang, markSelected = false)
                            },
                            onContinue = {
                                prefsVm.setLanguage(effectivePrefs.language, markSelected = true)
                            }
                        )
                    }

                    !effectivePrefs.hasCompletedOnboarding -> {
                        OnboardingSlidesScreen(
                            language = effectivePrefs.language,
                            onToggleLanguage = { prefsVm.toggleLanguage() },
                            onComplete = { prefsVm.completeOnboarding() }
                        )
                    }

                    firebaseUser == null -> {
                        if (!autoSignInChecked) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    MemoraBrandLogo(size = 64.dp)
                                    Spacer(Modifier.height(16.dp))
                                    CircularProgressIndicator(color = MemoraOcean)
                                }
                            }
                        } else {
                            GoogleSignInScreen(
                                authRepo = authRepo,
                                language = effectivePrefs.language,
                                onToggleLanguage = { prefsVm.toggleLanguage() },
                                onAuthSuccess = { }
                            )
                        }
                    }

                    else -> {
                        val user = firebaseUser!!
                        key(user.uid) {
                            AuthenticatedMemoraEntry(
                                user = user,
                                prefs = effectivePrefs,
                                prefsVm = prefsVm,
                                authRepo = authRepo,
                                socialRepo = socialRepo,
                                musicAndAdminRepo = musicAndAdminRepo,
                                pendingDeepLinkUri = pendingDeepLinkUri,
                                onConsumeDeepLink = onConsumeDeepLink
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedMemoraEntry(
    user: FirebaseUser,
    prefs: AppPreferences,
    prefsVm: PreferencesViewModel,
    authRepo: AuthRepository,
    socialRepo: SocialRepository,
    musicAndAdminRepo: MusicAndAdminRepository,
    pendingDeepLinkUri: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val palette = LocalMemoraColors.current
    val s = LocalStrings.current
    val isAdmin = AdminAccess.isAdminEmail(user.email)

    val authVm: AuthViewModel = viewModel(
        key = "auth_${user.uid}",
        factory = remember(authRepo, user.uid) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AuthViewModel(authRepo, user.uid) as T
            }
        }
    )

    val accountState by authVm.accountState.collectAsStateWithLifecycle()
    val isBusy by authVm.busy.collectAsStateWithLifecycle()
    val actionError by authVm.actionError.collectAsStateWithLifecycle()

    when (val state = accountState) {
        UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GlassSkeletonCard()
                    GlassSkeletonCard()
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                    strongSurface = true
                ) {
                    Text(
                        text = state.message,
                        color = MemoraDanger,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(16.dp))
                    GlassButton(
                        text = s.logOut,
                        onClick = { authVm.signOut(credentialManager) },
                        isPrimary = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        is UiState.Success -> {
            val account = state.data
            if (account == null) {
                UsernameSetupScreen(
                    suggestedName = user.displayName.orEmpty(),
                    language = prefs.language,
                    onToggleLanguage = { prefsVm.toggleLanguage() },
                    isBusy = isBusy,
                    errorText = actionError,
                    onClaim = { username, displayName, bio ->
                        authVm.claimProfile(
                            username = username,
                            displayName = displayName,
                            bio = bio,
                            onInvalidUsername = s.usernameInvalidError,
                            onUsernameTaken = s.usernameTakenError,
                            onInvalidDisplayName = s.displayNameError
                        )
                    }
                )
            } else if (account.suspended && !isAdmin) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GlassCard(
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                        strongSurface = true
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = MemoraDanger,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = s.accountSuspendedTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MemoraDanger,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = s.accountSuspendedDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(18.dp))
                            GlassButton(
                                text = s.logOut,
                                onClick = { authVm.signOut(credentialManager) },
                                isPrimary = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            } else {
                MemoraMainShell(
                    uid = user.uid,
                    googleEmail = user.email,
                    currentUser = account,
                    prefs = prefs,
                    prefsVm = prefsVm,
                    authVm = authVm,
                    socialRepo = socialRepo,
                    musicAndAdminRepo = musicAndAdminRepo,
                    pendingDeepLinkUri = pendingDeepLinkUri,
                    onConsumeDeepLink = onConsumeDeepLink
                )
            }
        }
    }
}

@Composable
private fun MemoraMainShell(
    uid: String,
    googleEmail: String?,
    currentUser: UserAccount,
    prefs: AppPreferences,
    prefsVm: PreferencesViewModel,
    authVm: AuthViewModel,
    socialRepo: SocialRepository,
    musicAndAdminRepo: MusicAndAdminRepository,
    pendingDeepLinkUri: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val s = LocalStrings.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val isAdmin = remember(googleEmail) { AdminAccess.isAdminEmail(googleEmail) }

    val feedVm: FeedViewModel = viewModel(
        key = "feed_$uid",
        factory = remember(socialRepo, uid) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FeedViewModel(socialRepo, uid) as T
            }
        }
    )

    val createVm: CreateViewModel = viewModel(
        key = "create_$uid",
        factory = remember(socialRepo, uid) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CreateViewModel(socialRepo) as T
            }
        }
    )

    val socialVm: SocialViewModel = viewModel(
        key = "social_$uid",
        factory = remember(socialRepo, uid) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SocialViewModel(socialRepo, uid) as T
            }
        }
    )

    val musicVm: MusicViewModel = viewModel(
        key = "music_$uid",
        factory = remember(appContext, musicAndAdminRepo, uid) {
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    MusicViewModel(appContext, musicAndAdminRepo, uid) as T
            }
        }
    )

    val adminVm: AdminViewModel? = if (isAdmin) {
        viewModel(
            key = "admin_$uid",
            factory = remember(musicAndAdminRepo, uid) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T =
                        AdminViewModel(musicAndAdminRepo, uid) as T
                }
            }
        )
    } else null

    LaunchedEffect(currentUser.defaultAudience) {
        createVm.setDefaultAudience(AudienceType.fromRaw(currentUser.defaultAudience))
    }

    val postsState by feedVm.postsState.collectAsStateWithLifecycle()
    val storiesState by feedVm.storiesState.collectAsStateWithLifecycle()
    val savedPostIds by feedVm.savedPostIds.collectAsStateWithLifecycle()
    val myReactions by feedVm.myReactionsCache.collectAsStateWithLifecycle()
    val activeCommentPost by feedVm.activePost.collectAsStateWithLifecycle()
    val activePostComments by feedVm.activePostComments.collectAsStateWithLifecycle()
    val exploreQuery by feedVm.exploreQuery.collectAsStateWithLifecycle()
    val exploreFilter by feedVm.exploreFilter.collectAsStateWithLifecycle()
    val feedFeedback by feedVm.feedbackMessage.collectAsStateWithLifecycle()

    val createState by createVm.state.collectAsStateWithLifecycle()

    val publicProfiles by socialVm.publicProfiles.collectAsStateWithLifecycle()
    val friendshipsState by socialVm.friendshipsState.collectAsStateWithLifecycle()
    val sharedInboxState by socialVm.sharedInboxState.collectAsStateWithLifecycle()
    val albumsState by socialVm.albumsState.collectAsStateWithLifecycle()
    val selectedAlbum by socialVm.selectedAlbum.collectAsStateWithLifecycle()
    val selectedAlbumItems by socialVm.selectedAlbumItems.collectAsStateWithLifecycle()
    val notificationsState by socialVm.notificationsState.collectAsStateWithLifecycle()
    val conversationsState by socialVm.conversationsState.collectAsStateWithLifecycle()
    val activeThreadId by socialVm.activeThreadId.collectAsStateWithLifecycle()
    val activeMessagesState by socialVm.activeMessages.collectAsStateWithLifecycle()
    val socialFeedback by socialVm.feedback.collectAsStateWithLifecycle()
    val isAddingAlbumMedia by socialVm.isAddingAlbumMedia.collectAsStateWithLifecycle()
    val albumUploadError by socialVm.albumUploadError.collectAsStateWithLifecycle()
    val inviteBusy by socialVm.inviteBusy.collectAsStateWithLifecycle()
    val inviteError by socialVm.inviteError.collectAsStateWithLifecycle()
    val lookupInvite by socialVm.lookupInvite.collectAsStateWithLifecycle()
    val joinBusy by socialVm.joinBusy.collectAsStateWithLifecycle()
    val joinErrorCode by socialVm.joinErrorCode.collectAsStateWithLifecycle()
    val joinErrorText by socialVm.joinErrorText.collectAsStateWithLifecycle()
    val isAuthBusy by authVm.busy.collectAsStateWithLifecycle()
    val authFeedback by authVm.actionError.collectAsStateWithLifecycle()

    val tracksState by musicVm.tracksState.collectAsStateWithLifecycle()
    val playerState by musicVm.playerState.collectAsStateWithLifecycle()
    val pendingMp3Upload by musicVm.pendingUpload.collectAsStateWithLifecycle()
    val isUploadingMp3 by musicVm.isUploading.collectAsStateWithLifecycle()
    val mp3UploadProgress by musicVm.uploadProgress.collectAsStateWithLifecycle()
    val musicUploadError by musicVm.uploadError.collectAsStateWithLifecycle()
    val musicFeedback by musicVm.feedback.collectAsStateWithLifecycle()

    val adminFeedbackState = adminVm?.feedback?.collectAsStateWithLifecycle()
    val adminFeedback = adminFeedbackState?.value

    LaunchedEffect(feedFeedback) {
        feedFeedback?.let {
            snackbarHostState.showSnackbar(it)
            feedVm.clearFeedback()
        }
    }
    LaunchedEffect(socialFeedback) {
        socialFeedback?.let {
            snackbarHostState.showSnackbar(it)
            socialVm.clearFeedback()
        }
    }
    LaunchedEffect(authFeedback) {
        authFeedback?.let {
            snackbarHostState.showSnackbar(it)
            authVm.clearError()
        }
    }
    LaunchedEffect(musicFeedback) {
        musicFeedback?.let {
            snackbarHostState.showSnackbar(it)
            musicVm.clearFeedback()
        }
    }
    LaunchedEffect(adminFeedback) {
        adminFeedback?.let {
            snackbarHostState.showSnackbar(it)
            adminVm?.clearFeedback()
        }
    }

    val friendships = (friendshipsState as? UiState.Success)?.data.orEmpty()
    val acceptedFriendUids = remember(friendships, currentUser.uid, currentUser.blockedUids) {
        val blocked = currentUser.blockedUids.toSet()
        friendships.filter { it.status == "ACCEPTED" }
            .mapNotNull { fs -> fs.uids.firstOrNull { it != currentUser.uid } }
            .filter { it !in blocked }
            .distinct()
    }
    val profileByUid = remember(publicProfiles) { publicProfiles.associateBy { it.uid } }
    val friendsProfiles = remember(acceptedFriendUids, profileByUid) {
        acceptedFriendUids.mapNotNull { profileByUid[it] }
    }

    val unreadNotifications = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val dest = backStackEntry?.destination

    val selectedTab = when {
        dest?.hasRoute<ExploreRoute>() == true -> MainNavTab.EXPLORE
        dest?.hasRoute<CreateRoute>() == true -> MainNavTab.CREATE
        dest?.hasRoute<FriendsRoute>() == true -> MainNavTab.FRIENDS
        dest?.hasRoute<ProfileRoute>() == true -> MainNavTab.PROFILE
        else -> MainNavTab.HOME
    }

    val isMainTab = dest?.hasRoute<NotificationsRoute>() != true &&
        dest?.hasRoute<MessagesRoute>() != true &&
        dest?.hasRoute<SettingsRoute>() != true &&
        dest?.hasRoute<MusicRoute>() != true &&
        dest?.hasRoute<AdminRoute>() != true

    fun navigateToTab(tab: MainNavTab) {
        val route: Any = when (tab) {
            MainNavTab.HOME -> HomeRoute
            MainNavTab.EXPLORE -> ExploreRoute
            MainNavTab.CREATE -> CreateRoute
            MainNavTab.FRIENDS -> FriendsRoute
            MainNavTab.PROFILE -> ProfileRoute
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    var pendingJoinAlbumCode by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingDeepLinkUri) {
        val raw = pendingDeepLinkUri ?: return@LaunchedEffect
        val extracted = socialVm.extractInviteCode(raw)
        if (extracted.isNotBlank()) {
            pendingJoinAlbumCode = extracted
            navigateToTab(MainNavTab.FRIENDS)
        }
        onConsumeDeepLink()
    }

    val originalMediaLoader = remember(socialRepo, appContext) {
        val loader: suspend (String) -> java.io.File? = { assetId ->
            socialRepo.resolveOriginalMediaFile(appContext, assetId)
        }
        loader
    }

    CompositionLocalProvider(LocalOriginalMediaLoader provides originalMediaLoader) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWide && isMainTab) {
                GlassNavigationRail(
                    selectedTab = selectedTab,
                    onSelectTab = ::navigateToTab
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (isMainTab) {
                        GlassTopBar(
                            language = prefs.language,
                            unreadNotifications = unreadNotifications,
                            isAdmin = isAdmin,
                            onToggleLanguage = { prefsVm.toggleLanguage() },
                            onOpenMusic = {
                                navController.navigate(MusicRoute) { launchSingleTop = true }
                            },
                            onOpenAdmin = {
                                if (isAdmin) {
                                    navController.navigate(AdminRoute) { launchSingleTop = true }
                                }
                            },
                            onOpenNotifications = {
                                navController.navigate(NotificationsRoute) { launchSingleTop = true }
                            },
                            onOpenMessages = {
                                socialVm.openConversationById(null)
                                navController.navigate(MessagesRoute) { launchSingleTop = true }
                            }
                        )
                    }
                },
                bottomBar = {
                    if (isMainTab) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            FloatingMusicMiniPlayer(
                                playerState = playerState,
                                onTogglePlayPause = musicVm::togglePlayPause,
                                onNextTrack = musicVm::playNext,
                                onToggleShuffle = musicVm::toggleShuffle,
                                onCycleRepeatMode = musicVm::cycleRepeatMode,
                                onOpenLibrary = {
                                    navController.navigate(MusicRoute) { launchSingleTop = true }
                                },
                                onDismiss = musicVm::closeMiniPlayer,
                                modifier = if (isWide) {
                                    Modifier.navigationBarsPadding().padding(bottom = 8.dp)
                                } else Modifier
                            )
                            if (!isWide) {
                                FloatingGlassBottomBar(
                                    selectedTab = selectedTab,
                                    onSelectTab = ::navigateToTab
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<HomeRoute> {
                        HomeFeedScreen(
                            currentUser = currentUser,
                            postsState = postsState,
                            storiesState = storiesState,
                            savedPostIds = savedPostIds,
                            myReactions = myReactions,
                            friendsProfiles = friendsProfiles,
                            activePostComments = activePostComments,
                            activeCommentPost = activeCommentPost,
                            onCreateMomentClick = {
                                createVm.setStoryMode(false)
                                navigateToTab(MainNavTab.CREATE)
                            },
                            onCreateStoryClick = {
                                createVm.setStoryMode(true)
                                navigateToTab(MainNavTab.CREATE)
                            },
                            onToggleReaction = { post, reaction ->
                                feedVm.toggleReaction(post, reaction, currentUser)
                            },
                            onToggleSave = { post ->
                                feedVm.toggleSave(post.id, s.savedToast, s.unsavedToast)
                            },
                            onDeletePost = { post ->
                                feedVm.deletePost(post.id, s.postDeleted)
                            },
                            onDeletePostPhoto = { post, photoIdx ->
                                feedVm.deletePostPhotoAt(post, photoIdx, s.photoDeleted)
                            },
                            onOpenComments = { post ->
                                feedVm.openPostComments(post)
                            },
                            onAddComment = { post, text, parentId, mentions, onDone ->
                                feedVm.addComment(post, currentUser, text, parentId, mentions, onDone)
                            },
                            onShareToFriend = { recipientUid, post, note, onDone ->
                                feedVm.sharePostToFriend(
                                    recipientUid = recipientUid,
                                    post = post,
                                    note = note,
                                    sender = currentUser,
                                    successText = s.sharedSuccess,
                                    onDone = onDone
                                )
                            },
                            onLinkCopied = {
                                scope.launch { snackbarHostState.showSnackbar(s.linkCopied) }
                            },
                            contentPadding = innerPadding
                        )
                    }

                    composable<ExploreRoute> {
                        ExploreScreen(
                            currentUser = currentUser,
                            postsState = postsState,
                            query = exploreQuery,
                            filter = exploreFilter,
                            onQueryChange = feedVm::setExploreQuery,
                            onFilterChange = feedVm::setExploreFilter,
                            onCreateClick = {
                                createVm.setStoryMode(false)
                                navigateToTab(MainNavTab.CREATE)
                            },
                            onDeletePostPhoto = { post, photoIdx ->
                                feedVm.deletePostPhotoAt(post, photoIdx, s.photoDeleted)
                            },
                            contentPadding = innerPadding
                        )
                    }

                    composable<CreateRoute> {
                        val albums = (albumsState as? UiState.Success)?.data.orEmpty()
                        CreateScreen(
                            currentUser = currentUser,
                            state = createState,
                            drafts = prefs.drafts,
                            friendsProfiles = friendsProfiles,
                            albums = albums,
                            onToggleStoryMode = createVm::setStoryMode,
                            onAddPickedUris = { uris -> createVm.addPickedUris(uris, context) },
                            onAddCapturedUri = { uri -> createVm.addCapturedMedia(uri, isVideo = false) },
                            onSelectIndex = createVm::selectIndex,
                            onRemoveAt = createVm::removeMediaAt,
                            onUpdateFilter = createVm::updateFilter,
                            onRotate90 = createVm::rotateSelected90,
                            onUpdateAspect = createVm::updateAspect,
                            onUpdateTrim = createVm::updateTrim,
                            onCaptionChange = createVm::updateCaption,
                            onHashtagsChange = createVm::updateHashtags,
                            onLocationChange = createVm::updateLocation,
                            onAudienceChange = createVm::updateAudience,
                            onToggleSpecificFriend = createVm::toggleSpecificFriend,
                            onSelectAlbumId = createVm::selectAlbumId,
                            onQuickCreateAlbum = { title, invitedUids, onCreated ->
                                socialVm.createAlbum(title, "", invitedUids, onCreated)
                            },
                            onSaveDraft = {
                                prefsVm.saveDraft(createVm.buildDraft())
                                scope.launch { snackbarHostState.showSnackbar(s.draftSaved) }
                            },
                            onLoadDraft = createVm::loadDraft,
                            onDeleteDraft = prefsVm::deleteDraft,
                            onPublish = {
                                val targetAlbum = albums.firstOrNull { it.id == createState.selectedAlbumId }
                                createVm.publish(
                                    context = context,
                                    author = currentUser,
                                    allFriendUids = acceptedFriendUids,
                                    selectedAlbum = targetAlbum,
                                    timeoutErrorMsg = s.uploadTimeoutError,
                                    mediaErrorMsg = s.uploadFailedRetryHint,
                                    onSuccess = {
                                        scope.launch { snackbarHostState.showSnackbar(s.publishedSuccess) }
                                        navigateToTab(MainNavTab.HOME)
                                    }
                                )
                            },
                            contentPadding = innerPadding
                        )
                    }

                    composable<FriendsRoute> {
                        FriendsAndAlbumsScreen(
                            currentUser = currentUser,
                            publicProfiles = publicProfiles,
                            friendshipsState = friendshipsState,
                            sharedInboxState = sharedInboxState,
                            albumsState = albumsState,
                            selectedAlbum = selectedAlbum,
                            selectedAlbumItems = selectedAlbumItems,
                            isAddingAlbumMedia = isAddingAlbumMedia,
                            albumUploadError = albumUploadError,
                            pendingJoinCode = pendingJoinAlbumCode,
                            inviteBusy = inviteBusy,
                            inviteError = inviteError,
                            lookupInvite = lookupInvite,
                            joinBusy = joinBusy,
                            joinErrorCode = joinErrorCode,
                            joinErrorText = joinErrorText,
                            buildInviteLink = socialVm::buildInviteLink,
                            onConsumePendingJoinCode = { pendingJoinAlbumCode = null },
                            onClearAlbumUploadError = socialVm::clearAlbumUploadError,
                            onEnsureAlbumInvite = { album ->
                                socialVm.ensureAlbumInvite(album, timeoutMsg = s.uploadTimeoutError)
                            },
                            onUpdateAlbumInviteSettings = { album, enabled, newPass, clearPass, regen, onDone ->
                                socialVm.updateAlbumInviteSettings(
                                    album = album,
                                    inviteEnabled = enabled,
                                    newPassword = newPass,
                                    clearPassword = clearPass,
                                    regenerateCode = regen,
                                    savedMsg = s.inviteSettingsSaved,
                                    timeoutMsg = s.uploadTimeoutError,
                                    onUpdated = onDone
                                )
                            },
                            onLookupInvite = socialVm::lookupAlbumInvite,
                            onJoinAlbum = { codeOrLink, password, onJoined ->
                                socialVm.joinAlbumByInvite(codeOrLink, password, s.albumJoinedSuccess, onJoined)
                            },
                            onClearJoinState = socialVm::clearJoinState,
                            onClearInviteError = socialVm::clearInviteError,
                            onInviteCopiedFeedback = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onSendFriendRequest = { targetUid ->
                                socialVm.sendFriendRequest(targetUid, currentUser)
                            },
                            onAcceptRequest = { fs ->
                                socialVm.acceptFriendRequest(fs, currentUser)
                            },
                            onRemoveFriendship = { fsId ->
                                socialVm.removeFriendship(fsId)
                            },
                            onBlockUser = { targetUid ->
                                socialVm.blockUser(targetUid)
                            },
                            onReportUser = { targetUid, reason ->
                                socialVm.reportUser(targetUid, reason, s.reportSubmitted)
                            },
                            onOpenChat = { profile ->
                                socialVm.openConversationWith(profile.uid)
                                navController.navigate(MessagesRoute) { launchSingleTop = true }
                            },
                            onSelectAlbum = socialVm::selectAlbum,
                            onCreateAlbum = socialVm::createAlbum,
                            onAddAlbumMedia = { album, uri, caption ->
                                socialVm.addMediaToAlbum(
                                    context = context,
                                    album = album,
                                    uploader = currentUser,
                                    uri = uri,
                                    caption = caption,
                                    timeoutMsg = s.uploadTimeoutError,
                                    readErrorMsg = s.uploadFailedRetryHint
                                )
                            },
                            onDeleteAlbumItem = { album, item ->
                                socialVm.deleteAlbumItem(album, item, s.photoDeleted)
                            },
                            contentPadding = innerPadding
                        )
                    }

                    composable<ProfileRoute> {
                        val albums = (albumsState as? UiState.Success)?.data.orEmpty()
                        ProfileScreen(
                            currentUser = currentUser,
                            postsState = postsState,
                            savedPostIds = savedPostIds,
                            friendsCount = friendsProfiles.size,
                            albums = albums,
                            isSavingProfile = isAuthBusy,
                            onUpdateProfile = { displayName, bio, avatarUri, coverUri, onDone ->
                                authVm.updateProfile(context, displayName, bio, avatarUri, coverUri, onDone)
                            },
                            onOpenSettings = {
                                navController.navigate(SettingsRoute) { launchSingleTop = true }
                            },
                            onCreateClick = {
                                createVm.setStoryMode(false)
                                navigateToTab(MainNavTab.CREATE)
                            },
                            onOpenAlbum = { album ->
                                socialVm.selectAlbum(album)
                                navigateToTab(MainNavTab.FRIENDS)
                            },
                            onDeletePostPhoto = { post, photoIdx ->
                                feedVm.deletePostPhotoAt(post, photoIdx, s.photoDeleted)
                            },
                            contentPadding = innerPadding
                        )
                    }

                    composable<NotificationsRoute> {
                        NotificationsScreen(
                            language = prefs.language,
                            onToggleLanguage = { prefsVm.toggleLanguage() },
                            notificationsState = notificationsState,
                            onMarkAllRead = socialVm::markAllNotificationsRead,
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<MessagesRoute> {
                        MessagesScreen(
                            language = prefs.language,
                            onToggleLanguage = { prefsVm.toggleLanguage() },
                            currentUser = currentUser,
                            friendsProfiles = friendsProfiles,
                            allProfiles = publicProfiles,
                            conversationsState = conversationsState,
                            activeThreadId = activeThreadId,
                            activeMessagesState = activeMessagesState,
                            onOpenThread = socialVm::openConversationById,
                            onStartChatWithFriend = { profile ->
                                socialVm.openConversationWith(profile.uid)
                            },
                            onSendMessage = { recipient, text, onSent ->
                                socialVm.sendMessage(recipient, currentUser, text, onSent)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            currentUser = currentUser,
                            googleEmail = googleEmail,
                            currentLanguage = prefs.language,
                            currentThemeMode = prefs.themeMode,
                            publicProfiles = publicProfiles,
                            isBusy = isAuthBusy,
                            onSelectLanguage = { lang -> prefsVm.setLanguage(lang, markSelected = true) },
                            onSelectThemeMode = prefsVm::setThemeMode,
                            onUpdateSettings = authVm::updateSettings,
                            onUnblockUser = socialVm::unblockUser,
                            onLogOut = { authVm.signOut(credentialManager) },
                            onDeleteAccount = {
                                authVm.deleteAccount(currentUser.username, credentialManager)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<MusicRoute> {
                        MusicLibraryScreen(
                            isAdmin = isAdmin,
                            language = prefs.language,
                            onToggleLanguage = { prefsVm.toggleLanguage() },
                            tracksState = tracksState,
                            playerState = playerState,
                            pendingUpload = pendingMp3Upload,
                            isUploading = isUploadingMp3,
                            uploadProgress = mp3UploadProgress,
                            uploadError = musicUploadError,
                            onPickMp3Uri = { uri ->
                                musicVm.prepareMp3Uri(context, uri, s.mp3TooLargeError, s.mp3ReadError)
                            },
                            onCancelUpload = musicVm::cancelPendingUpload,
                            onConfirmUpload = { title, artist ->
                                musicVm.confirmUpload(
                                    title = title,
                                    artist = artist,
                                    successMsg = s.mp3Uploaded,
                                    timeoutMsg = s.uploadTimeoutError,
                                    genericFailMsg = s.uploadFailedRetryHint
                                )
                            },
                            onPlayTrack = musicVm::playTrack,
                            onTogglePlayPause = musicVm::togglePlayPause,
                            onSeekTo = musicVm::seekTo,
                            onPrevious = musicVm::playPrevious,
                            onNext = musicVm::playNext,
                            onToggleShuffle = musicVm::toggleShuffle,
                            onCycleRepeatMode = musicVm::cycleRepeatMode,
                            onDeleteTrack = { track ->
                                musicVm.deleteTrack(track, s.mp3Deleted)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<AdminRoute> {
                        if (isAdmin && adminVm != null) {
                            val adminUsersState by adminVm.usersState.collectAsStateWithLifecycle()
                            val adminPostsState by adminVm.postsState.collectAsStateWithLifecycle()
                            val adminStoriesState by adminVm.storiesState.collectAsStateWithLifecycle()
                            val adminReportsState by adminVm.reportsState.collectAsStateWithLifecycle()
                            val adminBusy by adminVm.busy.collectAsStateWithLifecycle()

                            AdminPanelScreen(
                                currentUserId = uid,
                                language = prefs.language,
                                onToggleLanguage = { prefsVm.toggleLanguage() },
                                usersState = adminUsersState,
                                postsState = adminPostsState,
                                storiesState = adminStoriesState,
                                tracksState = tracksState,
                                reportsState = adminReportsState,
                                playerState = playerState,
                                pendingUpload = pendingMp3Upload,
                                isUploading = isUploadingMp3,
                                uploadProgress = mp3UploadProgress,
                                uploadError = musicUploadError,
                                isBusy = adminBusy,
                                onToggleSuspendUser = adminVm::toggleSuspendUser,
                                onDeleteUser = adminVm::deleteUser,
                                onDeletePost = adminVm::deletePost,
                                onDeleteStory = adminVm::deleteStory,
                                onDismissReport = adminVm::dismissReport,
                                onPickMp3Uri = { uri ->
                                    musicVm.prepareMp3Uri(context, uri, s.mp3TooLargeError, s.mp3ReadError)
                                },
                                onCancelUpload = musicVm::cancelPendingUpload,
                                onConfirmUpload = { title, artist ->
                                    musicVm.confirmUpload(
                                        title = title,
                                        artist = artist,
                                        successMsg = s.mp3Uploaded,
                                        timeoutMsg = s.uploadTimeoutError,
                                        genericFailMsg = s.uploadFailedRetryHint
                                    )
                                },
                                onPlayTrack = musicVm::playTrack,
                                onDeleteTrack = { track ->
                                    musicVm.deleteTrack(track, s.mp3Deleted)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        } else {
                            LaunchedEffect(Unit) {
                                navController.popBackStack()
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
