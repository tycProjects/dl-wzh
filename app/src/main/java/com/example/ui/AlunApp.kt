package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.local.SongEntity
import com.example.data.remote.AlunCloudRepository
import com.example.data.remote.authStateFlow
import com.example.ui.components.AccountMenuSheet
import com.example.ui.components.AmbientMeshBackground
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.TrackEditorSheet
import com.example.ui.components.bouncyTap
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListenNowScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpotifyScreen
import com.example.ui.theme.AlunCrimson
import com.example.ui.theme.AlunStrings
import com.example.ui.theme.AlunTheme
import com.example.ui.theme.LocalAlunBackdropLayer
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_LISTEN_NOW = "listen_now"
const val ROUTE_SPOTIFY = "spotify"
const val ROUTE_LIBRARY = "library"
const val ROUTE_SEARCH = "search"
const val ROUTE_SETTINGS = "settings"

private data class AlunTab(
  val route: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private fun buildAlunTabs(strings: AlunStrings): List<AlunTab> =
  listOf(
    AlunTab(ROUTE_LISTEN_NOW, strings.navListenNow, Icons.Filled.Home, Icons.Outlined.Home),
    AlunTab(ROUTE_SPOTIFY, strings.navExplore, Icons.Filled.Explore, Icons.Outlined.Explore),
    AlunTab(ROUTE_LIBRARY, strings.navLibrary, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    AlunTab(ROUTE_SEARCH, strings.navSearch, Icons.Filled.Search, Icons.Outlined.Search),
  )

@Composable
fun AlunApp(
  deepLinkUri: android.net.Uri? = null,
  viewModel: AlunViewModel = viewModel(),
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val allSongs by viewModel.allSongs.collectAsStateWithLifecycle()
  val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
  val playlists by viewModel.playlistsWithSongs.collectAsStateWithLifecycle()
  val appearanceStyle by viewModel.appearanceStyle.collectAsStateWithLifecycle()
  val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
  val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
  val glassBlurPercent by viewModel.glassBlurPercent.collectAsStateWithLifecycle()

  val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val isBuffering by viewModel.isBuffering.collectAsStateWithLifecycle()
  val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
  val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
  val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
  val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
  val lyricLines by viewModel.currentLyrics.collectAsStateWithLifecycle()
  val activeLyricIndex by viewModel.activeLyricIndex.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val playerError by viewModel.playerError.collectAsStateWithLifecycle()

  val catalogRegion by viewModel.catalogRegion.collectAsStateWithLifecycle()
  val fullQuery by viewModel.fullQuery.collectAsStateWithLifecycle()
  val fullTracks by viewModel.fullTracks.collectAsStateWithLifecycle()
  val fullArtists by viewModel.fullArtists.collectAsStateWithLifecycle()
  val fullLoading by viewModel.fullLoading.collectAsStateWithLifecycle()
  val fullLoadingMore by viewModel.fullLoadingMore.collectAsStateWithLifecycle()
  val fullHasMore by viewModel.fullHasMore.collectAsStateWithLifecycle()
  val fullError by viewModel.fullError.collectAsStateWithLifecycle()
  val importingFullKey by viewModel.importingFullKey.collectAsStateWithLifecycle()
  val importedTitleArtistKeys by viewModel.importedTitleArtistKeys.collectAsStateWithLifecycle()

  val spotifyQuery by viewModel.spotifyQuery.collectAsStateWithLifecycle()
  val spotifyTracks by viewModel.spotifyTracks.collectAsStateWithLifecycle()
  val spotifyArtists by viewModel.spotifyArtists.collectAsStateWithLifecycle()
  val spotifyLoading by viewModel.spotifyLoading.collectAsStateWithLifecycle()
  val spotifyLoadingMore by viewModel.spotifyLoadingMore.collectAsStateWithLifecycle()
  val spotifyHasMore by viewModel.spotifyHasMore.collectAsStateWithLifecycle()
  val spotifyTotalMatches by viewModel.spotifyTotalMatches.collectAsStateWithLifecycle()
  val spotifyError by viewModel.spotifyError.collectAsStateWithLifecycle()
  val spotifySignedIn by viewModel.spotifySignedIn.collectAsStateWithLifecycle()
  val spotifyUserName by viewModel.spotifyUserName.collectAsStateWithLifecycle()
  val importedSpotifyIds by viewModel.importedSpotifyIds.collectAsStateWithLifecycle()
  val importingSpotifyId by viewModel.importingSpotifyId.collectAsStateWithLifecycle()

  LaunchedEffect(deepLinkUri) {
    if (deepLinkUri != null) {
      viewModel.handleSpotifyCallbackUri(deepLinkUri)
    }
  }

  var isNowPlayingOpen by remember { mutableStateOf(false) }
  var showAccountMenu by remember { mutableStateOf(false) }
  var showTrackEditor by remember { mutableStateOf(false) }
  var editingSong by remember { mutableStateOf<SongEntity?>(null) }
  var playlistPickerSong by remember { mutableStateOf<SongEntity?>(null) }

  val authFlow = remember { Firebase.auth.authStateFlow() }
  val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
  val guestModeState by viewModel.isGuestModeFlow.collectAsStateWithLifecycle(initialValue = null)
  val ytMusicConnected by viewModel.ytMusicConnectedFlow.collectAsStateWithLifecycle(initialValue = false)

  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val launchSpotifyLogin: (String?) -> Unit = { customClientId ->
    if (!customClientId.isNullOrBlank()) {
      viewModel.setCustomSpotifyClientId(customClientId)
    }
    val intent = viewModel.createSpotifySignInIntent()
    if (intent != null) {
      context.startActivity(intent)
    } else {
      scope.launch {
        snackbarHostState.showSnackbar(
          "Set SPOTIFY_CLIENT_ID di Secrets AI Studio atau masukkan Client ID Spotify"
        )
      }
    }
  }

  LaunchedEffect(playerError) {
    if (playerError != null) {
      snackbarHostState.showSnackbar(playerError!!)
      viewModel.clearPlayerError()
    }
  }

  val dynamicAccent = currentSong?.let { Color(it.accentHex) } ?: AlunCrimson

  AlunTheme(
    appearanceStyle = appearanceStyle,
    themeMode = themeMode,
    appLanguage = appLanguage,
    dynamicAccent = dynamicAccent,
    glassBlurPercent = glassBlurPercent,
  ) {
    val strings = LocalAlunStrings.current

    if (currentUser == null && !spotifySignedIn && !ytMusicConnected && guestModeState == null) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AmbientMeshBackground(accentColor = dynamicAccent, intense = false, modifier = Modifier.fillMaxSize())
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
      }
      return@AlunTheme
    }

    if (currentUser == null && !spotifySignedIn && !ytMusicConnected && guestModeState == false) {
      AuthScreen(
        isSpotifyConfigured = viewModel.isSpotifyClientIdConfigured,
        currentLanguage = appLanguage,
        onSelectLanguage = { viewModel.setAppLanguage(it) },
        onAuthSuccess = { viewModel.setGuestMode(false) },
        onYtMusicAuthSuccess = {
          viewModel.setYtMusicConnected(true)
          viewModel.setGuestMode(false)
        },
        onSpotifySignIn = launchSpotifyLogin,
        onContinueAsGuest = { viewModel.setGuestMode(true) },
      )
      return@AlunTheme
    }

    val activeUser = currentUser
    val sessionKey = activeUser?.uid ?: if (spotifySignedIn) "spotify:${spotifyUserName ?: "user"}" else "guest"

    LaunchedEffect(sessionKey) {
      viewModel.syncSessionFavoriteOwner(sessionKey)
    }

    key(sessionKey) {
      val cloudSyncViewModel: CloudSyncViewModel? =
        if (activeUser != null) {
          viewModel(
            key = activeUser.uid,
            factory =
              viewModelFactory {
                initializer {
                  val app = checkNotNull(this[APPLICATION_KEY])
                  val dbId = app.getString(R.string.firestore_database_id)
                  val firestore = FirebaseFirestore.getInstance(dbId)
                  CloudSyncViewModel(AlunCloudRepository(firestore), activeUser.uid)
                }
              },
          )
        } else {
          null
        }

      if (activeUser != null && cloudSyncViewModel != null) {
        LaunchedEffect(activeUser.uid) {
          cloudSyncViewModel.ensureProfile(
            displayName = activeUser.displayName ?: strings.accountUserFallback,
            email = activeUser.email,
            photoUrl = activeUser.photoUrl?.toString(),
            preferredStyle = appearanceStyle,
          )
        }
        LaunchedEffect(activeUser.uid, appearanceStyle) {
          cloudSyncViewModel.updatePreferredStyle(appearanceStyle)
        }
      }

      val cloudTracksState =
        cloudSyncViewModel?.cloudTracks?.collectAsStateWithLifecycle()?.value
      val cloudTracksCount = (cloudTracksState as? CloudUiState.Success)?.data?.size ?: 0
      val isCloudSyncing =
        cloudSyncViewModel?.isSyncing?.collectAsStateWithLifecycle()?.value ?: false

      val tokens = LocalAlunTokens.current
      val tabs = remember(strings) { buildAlunTabs(strings) }
      val backdropLayer = rememberGraphicsLayer()
      val navController = rememberNavController()
      val backStackEntry by navController.currentBackStackEntryAsState()
      val currentRoute = backStackEntry?.destination?.route ?: ROUTE_LISTEN_NOW
      val isOnSettings = currentRoute == ROUTE_SETTINGS

      val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
          popUpTo(navController.graph.findStartDestination().id) { saveState = true }
          launchSingleTop = true
          restoreState = true
        }
      }

      val openSettings: () -> Unit = {
        navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
      }

      Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
          val useRail = maxWidth >= 680.dp

          Box(
            modifier =
              Modifier.fillMaxSize().drawWithContent {
                backdropLayer.record { this@drawWithContent.drawContent() }
                drawLayer(backdropLayer)
              }
          ) {
            AmbientMeshBackground(
              accentColor = dynamicAccent,
              intense = false,
              modifier = Modifier.fillMaxSize(),
            )

            Scaffold(
              containerColor = Color.Transparent,
              contentWindowInsets = WindowInsets(0, 0, 0, 0),
              snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            ) { _ ->
              Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                  NavigationRail(
                    containerColor =
                      if (tokens.isGlass) MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                      else MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                  ) {
                    Spacer(modifier = Modifier.height(18.dp))
                    tabs.forEach { tab ->
                      val selected = currentRoute == tab.route
                      NavigationRailItem(
                        selected = selected,
                        onClick = { navigateToTab(tab.route) },
                        icon = {
                          Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                          )
                        },
                        label = { Text(tab.label) },
                      )
                    }
                  }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                  val contentBottomPadding =
                    when {
                      isOnSettings && currentSong != null -> 96.dp
                      isOnSettings -> 24.dp
                      useRail && currentSong != null -> 96.dp
                      useRail -> 20.dp
                      currentSong != null -> 168.dp
                      else -> 98.dp
                    }

                  NavHost(
                    navController = navController,
                    startDestination = ROUTE_LISTEN_NOW,
                    modifier = Modifier.fillMaxSize(),
                  ) {
                    composable(ROUTE_LISTEN_NOW) {
                      ListenNowScreen(
                        songs = allSongs,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isSignedIn = activeUser != null,
                        isSpotifySignedIn = spotifySignedIn,
                        isYtMusicConnected = ytMusicConnected && activeUser != null,
                        accountDisplayName = activeUser?.displayName,
                        accountPhotoUrl = activeUser?.photoUrl?.toString(),
                        bottomPadding = contentBottomPadding,
                        onPlaySong = { song, q -> viewModel.playSong(song, q) },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onEditSong = {
                          editingSong = it
                          showTrackEditor = true
                        },
                        onAddSong = {
                          editingSong = null
                          showTrackEditor = true
                        },
                        onAddToPlaylist = { playlistPickerSong = it },
                        onDeleteSong = { song ->
                          viewModel.deleteSong(song)
                          scope.launch { snackbarHostState.showSnackbar("\"${song.title}\" ${strings.deleteLabel}") }
                        },
                        onOpenSettings = openSettings,
                        onOpenAccountMenu = { showAccountMenu = true },
                      )
                    }

                    composable(ROUTE_SPOTIFY) {
                      SpotifyScreen(
                        selectedRegion = catalogRegion,
                        onSelectRegion = { viewModel.setCatalogRegion(it) },
                        fullQuery = fullQuery,
                        fullTracks = fullTracks,
                        fullArtists = fullArtists,
                        fullLoading = fullLoading,
                        fullLoadingMore = fullLoadingMore,
                        fullHasMore = fullHasMore,
                        fullError = fullError,
                        importingFullKey = importingFullKey,
                        importedTitleArtistKeys = importedTitleArtistKeys,
                        onFullQueryChange = { viewModel.updateFullQuery(it) },
                        onSearchFull = { viewModel.searchFullLengthCatalog(it) },
                        onLoadMoreFull = { viewModel.loadMoreFullLengthCatalog() },
                        onPreviewFullTrack = { track -> viewModel.previewFullTrack(track) },
                        onImportFullTrack = { track ->
                          viewModel.importFullTrack(track, playAfterImport = true) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                        query = spotifyQuery,
                        tracks = spotifyTracks,
                        artists = spotifyArtists,
                        isLoading = spotifyLoading,
                        isLoadingMore = spotifyLoadingMore,
                        hasMore = spotifyHasMore,
                        totalMatches = spotifyTotalMatches,
                        errorMessage = spotifyError,
                        isSignedIn = spotifySignedIn,
                        userDisplayName = spotifyUserName,
                        isClientIdConfigured = viewModel.isSpotifyClientIdConfigured,
                        isYtMusicConnected = ytMusicConnected && activeUser != null,
                        importedSpotifyIds = importedSpotifyIds,
                        importingId = importingSpotifyId,
                        bottomPadding = contentBottomPadding,
                        onQueryChange = { viewModel.updateSpotifyQuery(it) },
                        onSearch = { viewModel.searchSpotify() },
                        onLoadMore = { viewModel.loadMoreSpotify() },
                        onLoadSavedTracks = { viewModel.loadSpotifySavedTracks() },
                        onSignInClick = launchSpotifyLogin,
                        onSignOutClick = { viewModel.signOutSpotify() },
                        onOpenAccountMenu = { showAccountMenu = true },
                        onPreviewTrack = { track ->
                          viewModel.previewSpotifyTrack(track) { url ->
                            context.startActivity(
                              android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                            )
                          }
                        },
                        onImportTrack = { track ->
                          viewModel.importSpotifyTrack(track, playAfterImport = true) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                      )
                    }

                    composable(ROUTE_LIBRARY) {
                      LibraryScreen(
                        songs = allSongs,
                        favoriteSongs = favoriteSongs,
                        playlists = playlists,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        bottomPadding = contentBottomPadding,
                        onPlaySong = { song, q -> viewModel.playSong(song, q) },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onAddSong = {
                          editingSong = null
                          showTrackEditor = true
                        },
                        onEditSong = {
                          editingSong = it
                          showTrackEditor = true
                        },
                        onDeleteSong = { song ->
                          viewModel.deleteSong(song)
                          scope.launch { snackbarHostState.showSnackbar("\"${song.title}\" ${strings.deleteLabel}") }
                        },
                        onAddToPlaylist = { playlistPickerSong = it },
                        onCreatePlaylist = { name, desc, cover ->
                          viewModel.createPlaylist(name, desc, cover)
                          scope.launch { snackbarHostState.showSnackbar("Playlist \"$name\"") }
                        },
                        onRenamePlaylist = { pl, name, desc -> viewModel.renamePlaylist(pl, name, desc) },
                        onDeletePlaylist = { id ->
                          viewModel.deletePlaylist(id)
                          scope.launch { snackbarHostState.showSnackbar(strings.deletePlaylistTitle) }
                        },
                        onRemoveSongFromPlaylist = { plId, songId ->
                          viewModel.removeSongFromPlaylist(plId, songId)
                        },
                        onImportLocalAudio = { uri ->
                          viewModel.importLocalAudioUri(uri) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                      )
                    }

                    composable(ROUTE_SEARCH) {
                      SearchScreen(
                        query = searchQuery,
                        results = searchResults,
                        allSongs = allSongs,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        bottomPadding = contentBottomPadding,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onPlaySong = { song, q -> viewModel.playSong(song, q) },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onEditSong = {
                          editingSong = it
                          showTrackEditor = true
                        },
                        onAddToPlaylist = { playlistPickerSong = it },
                        onDeleteSong = { song ->
                          viewModel.deleteSong(song)
                          scope.launch { snackbarHostState.showSnackbar("\"${song.title}\" ${strings.deleteLabel}") }
                        },
                        onSearchSpotifyCatalog = { q ->
                          viewModel.jumpSearchSpotify(q)
                          navigateToTab(ROUTE_SPOTIFY)
                        },
                      )
                    }

                    composable(ROUTE_SETTINGS) {
                      SettingsScreen(
                        currentLanguage = appLanguage,
                        currentStyle = appearanceStyle,
                        currentThemeMode = themeMode,
                        glassBlurPercent = glassBlurPercent,
                        isSignedIn = activeUser != null,
                        accountDisplayName = activeUser?.displayName ?: activeUser?.email,
                        isSpotifySignedIn = spotifySignedIn,
                        isYtMusicConnected = ytMusicConnected && activeUser != null,
                        bottomPadding = contentBottomPadding,
                        onSelectLanguage = { viewModel.setAppLanguage(it) },
                        onSelectStyle = { viewModel.setAppearanceStyle(it) },
                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                        onChangeGlassBlurPercent = { viewModel.setGlassBlurPercent(it) },
                        onOpenAccountMenu = { showAccountMenu = true },
                        onBack = { navController.popBackStack() },
                      )
                    }
                  }
                }
              }
            }
          }

          // Floating MiniPlayer + Adaptive Bottom Navigation
          CompositionLocalProvider(LocalAlunBackdropLayer provides backdropLayer) {
            Column(
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .fillMaxWidth()
                  .then(if (useRail) Modifier.padding(start = 80.dp).navigationBarsPadding() else Modifier),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (currentSong != null) {
                MiniPlayerBar(
                  song = currentSong!!,
                  isPlaying = isPlaying,
                  isBuffering = isBuffering,
                  positionMs = positionMs,
                  durationMs = durationMs,
                  onTogglePlayPause = { viewModel.togglePlayPause() },
                  onSkipNext = { viewModel.skipNext() },
                  onExpand = { isNowPlayingOpen = true },
                  modifier = Modifier.padding(horizontal = 14.dp),
                )
              }

              if (!useRail && !isOnSettings) {
                if (tokens.isGlass) {
                  LiquidGlassBottomBar(
                    tabs = tabs,
                    currentRoute = currentRoute,
                    onSelectRoute = navigateToTab,
                    modifier =
                      Modifier.padding(horizontal = 18.dp)
                        .padding(bottom = 10.dp)
                        .windowInsetsPadding(WindowInsets.navigationBars),
                  )
                } else {
                  NavigationBar(
                    containerColor =
                      if (tokens.isClassic) MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                      else MaterialTheme.colorScheme.surfaceContainer,
                    windowInsets = WindowInsets.navigationBars,
                  ) {
                    tabs.forEach { tab ->
                      val selected = currentRoute == tab.route
                      NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(tab.route) },
                        icon = {
                          Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                          )
                        },
                        label = { Text(tab.label) },
                        colors =
                          NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                          ),
                        modifier = Modifier.testTag("nav_${tab.route}"),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Full-screen Now Playing modal overlay
        AnimatedVisibility(
          visible = isNowPlayingOpen && currentSong != null,
          enter =
            slideInVertically(
              initialOffsetY = { it },
              animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
            ) + fadeIn(),
          exit =
            slideOutVertically(
              targetOffsetY = { it },
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
            ) + fadeOut(),
        ) {
          currentSong?.let { song ->
            NowPlayingScreen(
              song = song,
              isPlaying = isPlaying,
              positionMs = positionMs,
              durationMs = durationMs,
              shuffleEnabled = shuffleEnabled,
              repeatMode = repeatMode,
              lyricLines = lyricLines,
              activeLyricIndex = activeLyricIndex,
              onClose = { isNowPlayingOpen = false },
              onTogglePlayPause = { viewModel.togglePlayPause() },
              onSeekTo = { viewModel.seekTo(it) },
              onSkipNext = { viewModel.skipNext() },
              onSkipPrevious = { viewModel.skipPrevious() },
              onToggleShuffle = { viewModel.toggleShuffle() },
              onCycleRepeat = { viewModel.cycleRepeatMode() },
              onToggleFavorite = { viewModel.toggleFavorite(song) },
              onEditSong = {
                editingSong = song
                showTrackEditor = true
              },
              onAddToPlaylist = { playlistPickerSong = song },
            )
          }
        }
      }

      if (showTrackEditor) {
        TrackEditorSheet(
          existingSong = editingSong,
          currentPositionMs = positionMs,
          onSave = { saved ->
            val isNew = editingSong == null
            viewModel.saveSong(saved) { finalSong ->
              if (isNew) {
                viewModel.playSong(finalSong)
              }
            }
            scope.launch {
              snackbarHostState.showSnackbar(
                if (editingSong == null) "\"${saved.title}\" ${strings.savedInLibrary}"
                else "\"${saved.title}\" ${strings.updateSongBtn}"
              )
            }
          },
          onDelete = { toDelete ->
            viewModel.deleteSong(toDelete)
            scope.launch { snackbarHostState.showSnackbar("\"${toDelete.title}\" ${strings.deleteLabel}") }
          },
          onDismiss = { showTrackEditor = false },
        )
      }

      if (showAccountMenu) {
        AccountMenuSheet(
          isSignedIn = activeUser != null,
          displayName = activeUser?.displayName,
          email = activeUser?.email,
          photoUrl = activeUser?.photoUrl?.toString(),
          cloudTracksCount = cloudTracksCount,
          isSyncing = isCloudSyncing,
          isSpotifySignedIn = spotifySignedIn,
          spotifyDisplayName = spotifyUserName,
          isSpotifyConfigured = viewModel.isSpotifyClientIdConfigured,
          isYtMusicConnected = ytMusicConnected,
          onAuthSuccess = {
            viewModel.setGuestMode(false)
            scope.launch { snackbarHostState.showSnackbar(strings.accountConnectedViaGoogle) }
          },
          onYtMusicConnected = {
            viewModel.setYtMusicConnected(true)
            viewModel.setGuestMode(false)
            scope.launch { snackbarHostState.showSnackbar(strings.ytConnectedLabel) }
          },
          onDisconnectYtMusic = {
            viewModel.setYtMusicConnected(false)
            scope.launch { snackbarHostState.showSnackbar(strings.accountDisconnect) }
          },
          onConnectSpotify = launchSpotifyLogin,
          onDisconnectSpotify = {
            viewModel.signOutSpotify()
            scope.launch { snackbarHostState.showSnackbar(strings.accountDisconnect) }
          },
          onSyncLibrary = {
            cloudSyncViewModel?.syncLibrary(allSongs) { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            }
          },
          onSwitchToGuest = {
            viewModel.setGuestMode(true)
            scope.launch { snackbarHostState.showSnackbar(strings.guestModeLabel) }
          },
          onOpenWelcomeAuth = { viewModel.setGuestMode(false) },
          onOpenSettings = openSettings,
          onSignOut = {
            viewModel.setYtMusicConnected(false)
            viewModel.signOutSpotify()
            viewModel.resetFavoritesOnSignOut()
            viewModel.setGuestMode(false)
          },
          onDismiss = { showAccountMenu = false },
        )
      }

      playlistPickerSong?.let { song ->
        PlaylistPickerDialog(
          song = song,
          playlists = playlists,
          onAddToPlaylist = { plId, sId ->
            viewModel.addSongToPlaylist(plId, sId)
            scope.launch { snackbarHostState.showSnackbar(strings.addToPlaylistMenu) }
          },
          onCreatePlaylist = { name, desc, cover -> viewModel.createPlaylist(name, desc, cover) },
          onDismiss = { playlistPickerSong = null },
        )
      }
    }
  }
}

@Composable
private fun LiquidGlassBottomBar(
  tabs: List<AlunTab>,
  currentRoute: String,
  onSelectRoute: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  val pillShape = RoundedCornerShape(32.dp)

  Box(modifier = modifier.fillMaxWidth().clip(pillShape)) {
    LiquidGlassBackdrop(shape = pillShape, modifier = Modifier.matchParentSize())

    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      tabs.forEach { tab ->
        val selected = currentRoute == tab.route
        Column(
          modifier =
            Modifier.weight(1f)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(24.dp))
              .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.24f else 0.14f)
                else Color.Transparent
              )
              .bouncyTap(scaleDown = 0.93f) { onSelectRoute(tab.route) }
              .padding(vertical = 6.dp, horizontal = 4.dp)
              .testTag("nav_${tab.route}"),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = tab.label,
            tint =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = tab.label,
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
              ),
            color =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }
      }
    }
  }
}
