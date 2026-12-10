package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.example.data.remote.ItunesSearchFilter
import com.example.data.remote.authStateFlow
import com.example.ui.components.AccountMenuSheet
import com.example.ui.components.AmbientMeshBackground
import com.example.ui.components.ArtistDetailSheet
import com.example.ui.components.ClassicBottomChrome
import com.example.ui.components.LiquidGlassNavChrome
import com.example.ui.components.ManualLyricsSheet
import com.example.ui.components.MaterialYouBottomChrome
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NavChromeStyle
import com.example.ui.components.NavChromeTab
import com.example.ui.components.NavScrollCollapseTracker
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.QueueSheet
import com.example.ui.components.ShareCardDialog
import com.example.ui.components.ShelfDetailSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.TrackEditorSheet
import com.example.ui.components.createNavScrollCollapseConnection
import com.example.ui.components.resolveNavChromeStyle
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListenNowScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.RadioScreen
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
const val ROUTE_RADIO = "radio"
const val ROUTE_LIBRARY = "library"
const val ROUTE_SEARCH = "search"
const val ROUTE_SETTINGS = "settings"

private fun buildAlunTabs(strings: AlunStrings): List<NavChromeTab> =
  listOf(
    NavChromeTab(ROUTE_LISTEN_NOW, strings.navListenNow, Icons.Filled.Home, Icons.Outlined.Home),
    NavChromeTab(ROUTE_SPOTIFY, strings.navExplore, Icons.Filled.GridView, Icons.Outlined.GridView),
    NavChromeTab(ROUTE_RADIO, strings.navRadio, Icons.Filled.Sensors, Icons.Outlined.Sensors),
    NavChromeTab(ROUTE_LIBRARY, strings.navLibrary, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    NavChromeTab(ROUTE_SEARCH, strings.navSearch, Icons.Filled.Search, Icons.Outlined.Search),
  )

@Composable
fun AlunApp(
  deepLinkUri: android.net.Uri? = null,
  viewModel: AlunViewModel = viewModel(),
) {
  val context = androidx.compose.ui.platform.LocalContext.current
  val allSongs by viewModel.allSongs.collectAsStateWithLifecycle()
  val favoriteSongs by viewModel.favoriteSongs.collectAsStateWithLifecycle()
  val recentlyPlayedSongs by viewModel.recentlyPlayedSongs.collectAsStateWithLifecycle()
  val topTracks by viewModel.topTracks.collectAsStateWithLifecycle()
  val playlists by viewModel.playlistsWithSongs.collectAsStateWithLifecycle()
  val appearanceStyle by viewModel.appearanceStyle.collectAsStateWithLifecycle()
  val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
  val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
  val glassBlurPercent by viewModel.glassBlurPercent.collectAsStateWithLifecycle()
  val gradientBackgroundEnabled by viewModel.gradientBackgroundEnabled.collectAsStateWithLifecycle()

  val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
  val queue by viewModel.queue.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val isBuffering by viewModel.isBuffering.collectAsStateWithLifecycle()
  val positionMs by viewModel.positionMs.collectAsStateWithLifecycle()
  val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
  val sleepTimerRemainingMs by viewModel.sleepTimerRemainingMs.collectAsStateWithLifecycle()
  val sleepTimerTotalMs by viewModel.sleepTimerTotalMs.collectAsStateWithLifecycle()
  val sleepTimerEndOfTrack by viewModel.sleepTimerEndOfTrack.collectAsStateWithLifecycle()
  val sleepTimerEvent by viewModel.sleepTimerEvent.collectAsStateWithLifecycle()
  val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
  val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
  val lyricLines by viewModel.currentLyrics.collectAsStateWithLifecycle()
  val activeLyricIndex by viewModel.activeLyricIndex.collectAsStateWithLifecycle()
  val lyricsRefreshing by viewModel.lyricsRefreshing.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val playerError by viewModel.playerError.collectAsStateWithLifecycle()
  val playbackErrorBanner by viewModel.playbackErrorBanner.collectAsStateWithLifecycle()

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
  val batchImportingIndonesia by viewModel.batchImportingIndonesia.collectAsStateWithLifecycle()
  val radioStations by viewModel.radioStations.collectAsStateWithLifecycle()
  val radioLoading by viewModel.radioLoading.collectAsStateWithLifecycle()
  val radioError by viewModel.radioError.collectAsStateWithLifecycle()

  val homeShelves by viewModel.homeShelves.collectAsStateWithLifecycle()
  val homeShelvesLoading by viewModel.homeShelvesLoading.collectAsStateWithLifecycle()
  val homeShelvesError by viewModel.homeShelvesError.collectAsStateWithLifecycle()
  val activeShelf by viewModel.activeShelf.collectAsStateWithLifecycle()

  val liveMarket by viewModel.liveMarket.collectAsStateWithLifecycle()
  val liveFilter by viewModel.liveFilter.collectAsStateWithLifecycle()
  val liveSearchTracks by viewModel.liveSearchTracks.collectAsStateWithLifecycle()
  val liveSearchArtists by viewModel.liveSearchArtists.collectAsStateWithLifecycle()
  val liveSearchLoading by viewModel.liveSearchLoading.collectAsStateWithLifecycle()
  val liveSearchLoadingMore by viewModel.liveSearchLoadingMore.collectAsStateWithLifecycle()
  val liveSearchHasMore by viewModel.liveSearchHasMore.collectAsStateWithLifecycle()
  val liveSearchError by viewModel.liveSearchError.collectAsStateWithLifecycle()
  val artistDetail by viewModel.artistDetail.collectAsStateWithLifecycle()

  LaunchedEffect(deepLinkUri) {
    if (deepLinkUri != null) {
      viewModel.handleSpotifyCallbackUri(deepLinkUri)
    }
  }

  var isNowPlayingOpen by remember { mutableStateOf(false) }
  var showAccountMenu by remember { mutableStateOf(false) }
  var showTrackEditor by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }
  var showSleepTimerSheet by remember { mutableStateOf(false) }
  var shareCardSong by remember { mutableStateOf<SongEntity?>(null) }
  var editingSong by remember { mutableStateOf<SongEntity?>(null) }
  var manualLyricsSong by remember { mutableStateOf<SongEntity?>(null) }
  var playlistPickerSong by remember { mutableStateOf<SongEntity?>(null) }

  val authFlow = remember { Firebase.auth.authStateFlow() }
  val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
  val localAccountSession by viewModel.localAccountSession.collectAsStateWithLifecycle()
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
    gradientBackgroundEnabled = gradientBackgroundEnabled,
  ) {
    val strings = LocalAlunStrings.current

    LaunchedEffect(sleepTimerEvent) {
      if (sleepTimerEvent != null) {
        snackbarHostState.showSnackbar(strings.sleepTimerStoppedPlaybackMsg)
        viewModel.clearSleepTimerEvent()
      }
    }
    val hasAuthenticatedAccount =
      currentUser != null || localAccountSession != null || spotifySignedIn || ytMusicConnected

    if (!hasAuthenticatedAccount && guestModeState == null) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AmbientMeshBackground(accentColor = dynamicAccent, intense = false, modifier = Modifier.fillMaxSize())
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
      }
      return@AlunTheme
    }

    if (!hasAuthenticatedAccount && guestModeState == false) {
      AuthScreen(
        isSpotifyConfigured = viewModel.isSpotifyClientIdConfigured,
        currentLanguage = appLanguage,
        onSelectLanguage = { viewModel.setAppLanguage(it) },
        onAuthSuccess = { session, successMsg ->
          viewModel.onAccountAuthenticated(session.toActiveAccountSession())
          scope.launch { snackbarHostState.showSnackbar(successMsg) }
        },
        onYtMusicAuthSuccess = { session, successMsg ->
          viewModel.onAccountAuthenticated(session.toActiveAccountSession())
          viewModel.setYtMusicConnected(true)
          scope.launch { snackbarHostState.showSnackbar(successMsg) }
        },
        onSpotifySignIn = launchSpotifyLogin,
        onContinueAsGuest = { viewModel.setGuestMode(true) },
      )
      return@AlunTheme
    }

    val activeUser = currentUser
    val isSignedInAccount = activeUser != null || localAccountSession != null
    val accountDisplayName =
      activeUser?.displayName?.takeIf { it.isNotBlank() }
        ?: localAccountSession?.displayName?.takeIf { it.isNotBlank() }
    val accountEmail =
      activeUser?.email?.takeIf { it.isNotBlank() }
        ?: localAccountSession?.email?.takeIf { it.isNotBlank() }
    val accountPhotoUrl = activeUser?.photoUrl?.toString() ?: localAccountSession?.photoUrl
    val sessionKey =
      activeUser?.uid
        ?: localAccountSession?.uid
        ?: if (spotifySignedIn) "spotify:${spotifyUserName ?: "user"}" else "guest"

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

      var isNavCollapsed by remember { mutableStateOf(false) }
      val navCollapseTracker = remember { NavScrollCollapseTracker(collapseThresholdPx = 28f) }
      val navScrollConnection = remember {
        createNavScrollCollapseConnection(
          tracker = navCollapseTracker,
          isCollapsed = { isNavCollapsed },
          onCollapsedChanged = { isNavCollapsed = it },
        )
      }

      LaunchedEffect(currentRoute, tokens.isGlass) {
        isNavCollapsed = false
        navCollapseTracker.reset()
      }

      val navigateToTab: (String) -> Unit = { route ->
        isNavCollapsed = false
        navCollapseTracker.reset()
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
              Modifier.fillMaxSize().then(
                if (tokens.isGlass) {
                  Modifier.drawWithContent {
                    backdropLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(backdropLayer)
                  }
                } else {
                  Modifier
                }
              )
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

                Box(
                  modifier =
                    Modifier.weight(1f)
                      .fillMaxSize()
                      .then(
                        if (tokens.isGlass) Modifier.nestedScroll(navScrollConnection)
                        else Modifier
                      )
                ) {
                  val contentBottomPadding =
                    when {
                      isOnSettings && currentSong != null -> 96.dp
                      isOnSettings -> 24.dp
                      useRail && currentSong != null -> 96.dp
                      useRail -> 20.dp
                      currentSong != null -> 160.dp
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
                        recentlyPlayedSongs = recentlyPlayedSongs,
                        topTracks = topTracks,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isSignedIn = isSignedInAccount,
                        isSpotifySignedIn = spotifySignedIn,
                        isYtMusicConnected = ytMusicConnected && activeUser != null,
                        accountDisplayName = accountDisplayName ?: accountEmail,
                        accountPhotoUrl = accountPhotoUrl,
                        bottomPadding = contentBottomPadding,
                        onPlaySong = { song, q -> viewModel.playSong(song, q) },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onEditSong = { song ->
                          if (song.isUserCreated) {
                            editingSong = song
                            showTrackEditor = true
                          } else {
                            scope.launch {
                              snackbarHostState.showSnackbar(strings.playerTools.cannotEditExternalSongMsg)
                            }
                          }
                        },
                        onEditLyrics = { song -> manualLyricsSong = song },
                        onAddSong = {
                          editingSong = null
                          showTrackEditor = true
                        },
                        onAddToPlaylist = { playlistPickerSong = it },
                        onDeleteSong = { song ->
                          viewModel.deleteSong(song)
                          scope.launch { snackbarHostState.showSnackbar("\"${song.title}\" ${strings.deleteLabel}") }
                        },
                        onPlayNext = { song ->
                          viewModel.playNext(song)
                          scope.launch { snackbarHostState.showSnackbar(strings.addedPlayNextMsg(song.title)) }
                        },
                        onAddToQueue = { song ->
                          viewModel.addToQueueEnd(song)
                          scope.launch { snackbarHostState.showSnackbar(strings.addedToQueueMsg(song.title)) }
                        },
                        onShareSong = { song -> shareCardSong = song },
                        onOpenSettings = openSettings,
                        onOpenAccountMenu = { showAccountMenu = true },
                        homeShelves = homeShelves,
                        homeShelvesLoading = homeShelvesLoading,
                        homeShelvesError = homeShelvesError,
                        onRefreshShelves = { viewModel.loadHomeShelves(forceRefresh = true) },
                        onOpenShelf = { shelf -> viewModel.openShelf(shelf.id) },
                        onPlayShelfTrack = { track, shelfTracks ->
                          viewModel.playOnlineTrackInList(track, shelfTracks)
                        },
                        onOpenArtist = { artistName, artistId, countryCode ->
                          viewModel.openArtistDetail(artistName, artistId, countryCode)
                        },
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
                        onPreviewFullTrack = { track -> viewModel.previewFullTrack(track, fullTracks) },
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
                        onPreviewTrack = { track -> viewModel.previewSpotifyTrack(track, spotifyTracks) },
                        onImportTrack = { track ->
                          viewModel.importSpotifyTrack(track, playAfterImport = true) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                        onImportSongsJson = { uri ->
                          viewModel.importSongsJsonUri(uri) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                        batchImportingIndonesia = batchImportingIndonesia,
                        onBatchImportIndonesia = {
                          viewModel.importIndonesianBatchToLibrary(50) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                        homeShelves = homeShelves,
                        homeShelvesLoading = homeShelvesLoading,
                        homeShelvesError = homeShelvesError,
                        currentSong = currentSong,
                        onRefreshShelves = { viewModel.loadHomeShelves(forceRefresh = true) },
                        onOpenShelf = { shelf -> viewModel.openShelf(shelf.id) },
                        onPlayShelfTrack = { track, shelfTracks ->
                          viewModel.playOnlineTrackInList(track, shelfTracks)
                        },
                        onOpenArtist = { artistName, artistId, countryCode ->
                          viewModel.openArtistDetail(artistName, artistId, countryCode)
                        },
                      )
                    }

                    composable(ROUTE_RADIO) {
                      RadioScreen(
                        selectedRegion = catalogRegion,
                        stations = radioStations,
                        isLoading = radioLoading,
                        errorMessage = radioError,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        bottomPadding = contentBottomPadding,
                        onSelectRegion = { viewModel.setCatalogRegion(it) },
                        onLoadStations = { force -> viewModel.loadRadioStations(force) },
                        onPlayStation = { station -> viewModel.playRadioStation(station) },
                        onTogglePlayPause = { viewModel.togglePlayPause() },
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
                        onEditSong = { song ->
                          if (song.isUserCreated) {
                            editingSong = song
                            showTrackEditor = true
                          } else {
                            scope.launch {
                              snackbarHostState.showSnackbar(strings.playerTools.cannotEditExternalSongMsg)
                            }
                          }
                        },
                        onEditLyrics = { song -> manualLyricsSong = song },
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
                        onPlayNext = { song ->
                          viewModel.playNext(song)
                          scope.launch { snackbarHostState.showSnackbar(strings.addedPlayNextMsg(song.title)) }
                        },
                        onAddToQueue = { song ->
                          viewModel.addToQueueEnd(song)
                          scope.launch { snackbarHostState.showSnackbar(strings.addedToQueueMsg(song.title)) }
                        },
                        onShareSong = { song -> shareCardSong = song },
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
                        onEditSong = { song ->
                          if (song.isUserCreated) {
                            editingSong = song
                            showTrackEditor = true
                          } else {
                            scope.launch {
                              snackbarHostState.showSnackbar(strings.playerTools.cannotEditExternalSongMsg)
                            }
                          }
                        },
                        onEditLyrics = { song -> manualLyricsSong = song },
                        onAddToPlaylist = { playlistPickerSong = it },
                        onDeleteSong = { song ->
                          viewModel.deleteSong(song)
                          scope.launch { snackbarHostState.showSnackbar("\"${song.title}\" ${strings.deleteLabel}") }
                        },
                        onSearchSpotifyCatalog = { q ->
                          viewModel.jumpSearchSpotify(q)
                          navigateToTab(ROUTE_SPOTIFY)
                        },
                        onPlayNext = { song ->
                          viewModel.playNext(song)
                          scope.launch { snackbarHostState.showSnackbar(strings.addedPlayNextMsg(song.title)) }
                        },
                        onAddToQueue = { song ->
                          viewModel.addToQueueEnd(song)
                          scope.launch { snackbarHostState.showSnackbar(strings.addedToQueueMsg(song.title)) }
                        },
                        onShareSong = { song -> shareCardSong = song },
                        liveMarket = liveMarket,
                        liveFilter = liveFilter,
                        liveTracks = liveSearchTracks,
                        liveArtists = liveSearchArtists,
                        liveLoading = liveSearchLoading,
                        liveLoadingMore = liveSearchLoadingMore,
                        liveHasMore = liveSearchHasMore,
                        liveError = liveSearchError,
                        homeShelves = homeShelves,
                        importingFullKey = importingFullKey,
                        importedTitleArtistKeys = importedTitleArtistKeys,
                        onSelectMarket = { viewModel.setLiveSearchMarket(it) },
                        onSelectFilter = { viewModel.setLiveSearchFilter(it) },
                        onSearchSubmit = { viewModel.triggerLiveSearchNow(it) },
                        onLoadMoreLive = { viewModel.loadMoreLiveSearch() },
                        onPlayLiveTrack = { track, list ->
                          viewModel.playOnlineTrackInList(track, list)
                        },
                        onSaveLiveTrack = { track ->
                          viewModel.importFullTrack(track, playAfterImport = false) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                          }
                        },
                        onOpenArtist = { artistName, artistId, countryCode ->
                          viewModel.openArtistDetail(artistName, artistId, countryCode)
                        },
                      )
                    }

                    composable(ROUTE_SETTINGS) {
                      SettingsScreen(
                        currentLanguage = appLanguage,
                        currentStyle = appearanceStyle,
                        currentThemeMode = themeMode,
                        glassBlurPercent = glassBlurPercent,
                        gradientBackgroundEnabled = gradientBackgroundEnabled,
                        isSignedIn = isSignedInAccount,
                        accountDisplayName = accountDisplayName ?: accountEmail,
                        isSpotifySignedIn = spotifySignedIn,
                        isYtMusicConnected = ytMusicConnected && activeUser != null,
                        bottomPadding = contentBottomPadding,
                        onSelectLanguage = { viewModel.setAppLanguage(it) },
                        onSelectStyle = { viewModel.setAppearanceStyle(it) },
                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                        onChangeGlassBlurPercent = { viewModel.setGlassBlurPercent(it) },
                        onToggleGradientBackground = { viewModel.setGradientBackgroundEnabled(it) },
                        onOpenAccountMenu = { showAccountMenu = true },
                        onBack = { navController.popBackStack() },
                      )
                    }
                  }
                }
              }
            }
          }

          // Bottom Chrome: Liquid Glass floating nav exclusive to LIQUID_GLASS; Classic & Material You use dedicated non-liquid bars
          val navChromeStyle = resolveNavChromeStyle(tokens.style)
          CompositionLocalProvider(LocalAlunBackdropLayer provides if (tokens.isGlass) backdropLayer else null) {
            Column(
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .fillMaxWidth()
                  .then(
                    when {
                      useRail -> Modifier.padding(start = 80.dp).navigationBarsPadding().padding(bottom = 10.dp)
                      isOnSettings -> Modifier.navigationBarsPadding().padding(bottom = 10.dp)
                      navChromeStyle == NavChromeStyle.LIQUID_GLASS ->
                        Modifier.navigationBarsPadding().padding(bottom = 10.dp)
                      else -> Modifier
                    }
                  ),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              when {
                !useRail && !isOnSettings -> {
                  when (navChromeStyle) {
                    NavChromeStyle.LIQUID_GLASS ->
                      LiquidGlassNavChrome(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        searchRoute = ROUTE_SEARCH,
                        isCollapsed = isNavCollapsed,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        onSelectRoute = navigateToTab,
                        onExpandNav = {
                          isNavCollapsed = false
                          navCollapseTracker.reset()
                        },
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onExpandPlayer = { isNowPlayingOpen = true },
                      )
                    NavChromeStyle.MATERIAL_YOU ->
                      MaterialYouBottomChrome(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        onSelectRoute = navigateToTab,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onExpandPlayer = { isNowPlayingOpen = true },
                      )
                    NavChromeStyle.CLASSIC ->
                      ClassicBottomChrome(
                        tabs = tabs,
                        currentRoute = currentRoute,
                        currentSong = currentSong,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        sleepTimerRemainingMs = sleepTimerRemainingMs,
                        onSelectRoute = navigateToTab,
                        onTogglePlayPause = { viewModel.togglePlayPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onExpandPlayer = { isNowPlayingOpen = true },
                      )
                  }
                }
                currentSong != null -> {
                  MiniPlayerBar(
                    song = currentSong!!,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onSkipNext = { viewModel.skipNext() },
                    onExpand = { isNowPlayingOpen = true },
                    modifier = Modifier.padding(horizontal = 14.dp),
                  )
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
              isBuffering = isBuffering,
              playbackError = playbackErrorBanner,
              sleepTimerRemainingMs = sleepTimerRemainingMs,
              sleepTimerEndOfTrack = sleepTimerEndOfTrack,
              queueCount = queue.size,
              onClose = { isNowPlayingOpen = false },
              onTogglePlayPause = { viewModel.togglePlayPause() },
              onSeekTo = { viewModel.seekTo(it) },
              onSkipNext = { viewModel.skipNext() },
              onSkipPrevious = { viewModel.skipPrevious() },
              onToggleShuffle = { viewModel.toggleShuffle() },
              onCycleRepeat = { viewModel.cycleRepeatMode() },
              onToggleFavorite = { viewModel.toggleFavorite(song) },
              onEditSong = {
                if (song.isUserCreated) {
                  editingSong = song
                  showTrackEditor = true
                } else {
                  scope.launch {
                    snackbarHostState.showSnackbar(strings.playerTools.cannotEditExternalSongMsg)
                  }
                }
              },
              onAddToPlaylist = { playlistPickerSong = song },
              onOpenQueue = { showQueueSheet = true },
              onOpenSleepTimer = { showSleepTimerSheet = true },
              onShareSong = { shareCardSong = song },
              onRetryPlayback = { viewModel.retryCurrentPlayback() },
              onDismissPlaybackError = { viewModel.dismissPlaybackError() },
              onOpenArtist = { artistName -> viewModel.openArtistDetail(artistName) },
              lyricsRefreshing = lyricsRefreshing,
              onEditManualLyrics = { manualLyricsSong = song },
              onRefreshLyrics = {
                viewModel.refreshLyricsForCurrentSong { found ->
                  if (!found) {
                    scope.launch {
                      snackbarHostState.showSnackbar(strings.playerTools.lyricsRefreshNotFoundMsg)
                    }
                  }
                }
              },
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
            viewModel.saveSong(
              song = saved,
              onSaved = { finalSong ->
                if (isNew) {
                  viewModel.playSong(finalSong)
                }
                scope.launch {
                  snackbarHostState.showSnackbar(
                    if (isNew) "\"${finalSong.title}\" ${strings.savedInLibrary}"
                    else "\"${finalSong.title}\" ${strings.updateSongBtn}"
                  )
                }
              },
              onRejected = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
              },
            )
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
          isSignedIn = isSignedInAccount,
          isCloudBacked = activeUser != null,
          displayName = accountDisplayName,
          email = accountEmail,
          photoUrl = accountPhotoUrl,
          cloudTracksCount = cloudTracksCount,
          isSyncing = isCloudSyncing,
          isSpotifySignedIn = spotifySignedIn,
          spotifyDisplayName = spotifyUserName,
          isSpotifyConfigured = viewModel.isSpotifyClientIdConfigured,
          isYtMusicConnected = ytMusicConnected,
          onAuthSuccess = { session, successMsg ->
            viewModel.onAccountAuthenticated(session.toActiveAccountSession())
            scope.launch { snackbarHostState.showSnackbar(successMsg) }
          },
          onYtMusicConnected = { session, successMsg ->
            viewModel.onAccountAuthenticated(session.toActiveAccountSession())
            viewModel.setYtMusicConnected(true)
            scope.launch { snackbarHostState.showSnackbar(successMsg) }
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
            viewModel.clearAccountSession()
            viewModel.setGuestMode(true)
            scope.launch { snackbarHostState.showSnackbar(strings.guestModeLabel) }
          },
          onOpenWelcomeAuth = { viewModel.setGuestMode(false) },
          onOpenSettings = openSettings,
          onSignOut = {
            viewModel.clearAccountSession()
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

      if (showQueueSheet) {
        QueueSheet(
          queue = queue,
          currentSong = currentSong,
          isPlaying = isPlaying,
          onPlaySong = { selected -> viewModel.playSong(selected) },
          onMoveItem = { fromIdx, toIdx -> viewModel.moveQueueItem(fromIdx, toIdx) },
          onRemoveItem = { idx -> viewModel.removeFromQueue(idx) },
          onClearUpcoming = { viewModel.clearUpcomingQueue() },
          onDismiss = { showQueueSheet = false },
        )
      }

      if (showSleepTimerSheet) {
        SleepTimerSheet(
          remainingMs = sleepTimerRemainingMs,
          totalMs = sleepTimerTotalMs,
          endOfTrackEnabled = sleepTimerEndOfTrack,
          onStartMinutes = { mins ->
            viewModel.startSleepTimer(mins)
            scope.launch { snackbarHostState.showSnackbar(strings.sleepTimerStartedMsg(mins)) }
          },
          onAddFiveMinutes = { viewModel.addSleepTimerMinutes(5) },
          onToggleEndOfTrack = { enabled -> viewModel.setSleepTimerEndOfTrack(enabled) },
          onCancelTimer = { viewModel.cancelSleepTimer() },
          onDismiss = { showSleepTimerSheet = false },
        )
      }

      shareCardSong?.let { songToShare ->
        ShareCardDialog(
          song = songToShare,
          onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
          onDismiss = { shareCardSong = null },
        )
      }

      activeShelf?.let { shelf ->
        ShelfDetailSheet(
          shelf = shelf,
          currentSong = currentSong,
          importingFullKey = importingFullKey,
          importedTitleArtistKeys = importedTitleArtistKeys,
          onPlayTrack = { track, list ->
            viewModel.playOnlineTrackInList(track, list, shuffleStart = false)
          },
          onShuffleShelf = { list ->
            list.firstOrNull()?.let { first ->
              viewModel.playOnlineTrackInList(first, list, shuffleStart = true)
            }
          },
          onSaveTrack = { track ->
            viewModel.importFullTrack(track, playAfterImport = false) { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            }
          },
          onLoadMore = { viewModel.loadMoreShelfTracks(shelf.id) },
          onOpenArtist = { artistName, artistId, countryCode ->
            viewModel.openArtistDetail(artistName, artistId, countryCode)
          },
          onDismiss = { viewModel.closeShelf() },
        )
      }

      artistDetail?.let { detail ->
        ArtistDetailSheet(
          detail = detail,
          currentSong = currentSong,
          importingFullKey = importingFullKey,
          importedTitleArtistKeys = importedTitleArtistKeys,
          onPlayTrack = { track, list ->
            viewModel.playOnlineTrackInList(track, list, shuffleStart = false)
          },
          onShuffleArtist = { list ->
            list.firstOrNull()?.let { first ->
              viewModel.playOnlineTrackInList(first, list, shuffleStart = true)
            }
          },
          onSaveTrack = { track ->
            viewModel.importFullTrack(track, playAfterImport = false) { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            }
          },
          onSelectRelatedArtist = { name, id ->
            viewModel.openArtistDetail(name, id, liveMarket.code)
          },
          onSearchAlbum = { albumTitle, artistName ->
            val albumQuery = "$albumTitle $artistName".trim()
            viewModel.closeArtistDetail()
            viewModel.closeShelf()
            isNowPlayingOpen = false
            viewModel.setLiveSearchFilter(ItunesSearchFilter.ALL)
            viewModel.updateSearchQuery(albumQuery)
            viewModel.triggerLiveSearchNow(albumQuery)
            navigateToTab(ROUTE_SEARCH)
          },
          onDismiss = { viewModel.closeArtistDetail() },
        )
      }

      manualLyricsSong?.let { target ->
        ManualLyricsSheet(
          song = target,
          currentPositionMs = positionMs,
          onSaveLyrics = { songToUpdate, rawLyrics ->
            viewModel.updateSongLyrics(songToUpdate, rawLyrics) {
              scope.launch {
                snackbarHostState.showSnackbar(strings.playerTools.lyricsSavedMsg(songToUpdate.title))
              }
            }
          },
          onDismiss = { manualLyricsSong = null },
        )
      }
    }
  }
}
