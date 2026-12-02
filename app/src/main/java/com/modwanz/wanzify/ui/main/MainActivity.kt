package com.modwanz.wanzify.ui.main

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.databinding.ActivityMainBinding
import com.modwanz.wanzify.player.OnlineBackgroundService
import com.modwanz.wanzify.ui.common.LyricsBottomSheetHelper
import com.modwanz.wanzify.ui.common.RelatedVideoAdapter
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.onlineplayer.BackgroundWebView
import com.modwanz.wanzify.util.FormatUtils
import com.modwanz.wanzify.util.PermissionHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    lateinit var binding: ActivityMainBinding
    val viewModel: MainViewModel by viewModels()
    lateinit var navController: NavController

    private var persistentWebView: BackgroundWebView? = null
    private var loadedYoutubeVideoId: String? = null
    private lateinit var relatedAdapter: RelatedVideoAdapter

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[PermissionHelper.audioPermission()] == true) {
            viewModel.scanLocalMusic()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHost = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
        navController = navHost.navController
        binding.bottomNavigation.setupWithNavController(navController)

        setupYoutubePlayerOverlay()
        setupMiniPlayer()
        setupBackNavigation()

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isFullScreenPlayer = destination.id == R.id.nowPlayingFragment ||
                destination.id == R.id.onlinePlayerFragment
            binding.bottomNavigation.visibility = if (isFullScreenPlayer) View.GONE else View.VISIBLE
            updateMiniPlayerUi()
        }

        observeStates()

        if (!PermissionHelper.hasAudioPermission(this)) {
            permissionLauncher.launch(PermissionHelper.requiredStartupPermissions())
        } else {
            viewModel.scanLocalMusic()
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // If YouTube player is expanded, minimize to background Mini Player (NEVER stop music!)
                if (viewModel.youtubeExpanded.value) {
                    minimizeYoutubePlayer()
                    return
                }
                if (!navController.navigateUp()) {
                    moveTaskToBack(true)
                }
            }
        })
    }

    private fun setupMiniPlayer() {
        binding.miniPlayerContainer.setOnClickListener {
            if (viewModel.activeYoutubeTrack.value != null) {
                expandYoutubePlayer()
            } else if (navController.currentDestination?.id != R.id.nowPlayingFragment) {
                navController.navigate(R.id.nowPlayingFragment)
            }
        }

        binding.btnMiniPlayPause.setOnClickListener {
            if (viewModel.activeYoutubeTrack.value != null) {
                toggleYoutubePlayPause()
            } else {
                viewModel.playerController.togglePlayPause()
            }
        }

        binding.btnMiniNext.setOnClickListener {
            if (viewModel.activeYoutubeTrack.value != null) {
                stopYoutubePlayback()
            } else {
                viewModel.playerController.skipNext()
            }
        }
    }

    private fun setupYoutubePlayerOverlay() {
        relatedAdapter = RelatedVideoAdapter(
            onClick = { nextTrack ->
                playYoutubeTrack(nextTrack)
            },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(this, anchor, track, viewModel)
            }
        )

        binding.rvYtRelated.layoutManager = LinearLayoutManager(this)
        binding.rvYtRelated.adapter = relatedAdapter

        binding.btnYtMinimize.setOnClickListener { minimizeYoutubePlayer() }
        binding.btnYtBackgroundAudio.setOnClickListener {
            minimizeYoutubePlayer()
            Toast.makeText(this, "Playing in background", Toast.LENGTH_SHORT).show()
        }
        binding.btnYtPipTop.setOnClickListener { enterYoutubePipMode() }

        binding.btnYtFavorite.setOnClickListener {
            val track = viewModel.activeYoutubeTrack.value ?: return@setOnClickListener
            viewModel.toggleFavorite(track) { isFav ->
                binding.btnYtFavorite.setImageResource(
                    if (isFav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
                )
            }
        }

        val openFullLyrics = {
            val track = viewModel.activeYoutubeTrack.value
            if (track != null) {
                LyricsBottomSheetHelper.show(
                    context = this,
                    lifecycleScope = lifecycleScope,
                    track = track,
                    preloadedLyrics = viewModel.currentYoutubeLyrics.value
                )
            }
        }
        binding.btnYtLyricsPill.setOnClickListener { openFullLyrics() }
        binding.cardYtLyricsPreview.setOnClickListener { openFullLyrics() }

        binding.btnYtLoop.setOnClickListener {
            val looping = viewModel.toggleYoutubeLoop()
            val color = ContextCompat.getColor(
                this,
                if (looping) R.color.accent_purple else R.color.text_secondary
            )
            binding.btnYtLoop.setColorFilter(color)
            persistentWebView?.evaluateJavascript("window.setWanzifyLoop($looping);", null)
            Toast.makeText(
                this,
                if (looping) "Repeat enabled" else "Repeat off",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun ensurePersistentWebView(): BackgroundWebView {
        persistentWebView?.let { return it }

        val webView = BackgroundWebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            keepPlayingInBackground = true
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    if (url.startsWith("https://www.youtube.com/watch") || url.startsWith("https://youtu.be/")) {
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                        return true
                    }
                    return false
                }
            }
            addJavascriptInterface(object {
                @JavascriptInterface
                fun onPlayerStateChanged(state: Int) {
                    // 1 = PLAYING, 2 = PAUSED, 0 = ENDED
                    runOnUiThread {
                        when (state) {
                            1 -> viewModel.setYoutubePlaying(true)
                            2, 0 -> viewModel.setYoutubePlaying(false)
                        }
                    }
                }
            }, "WanzifyBridge")
        }

        persistentWebView = webView
        return webView
    }

    private fun attachWebViewTo(container: ViewGroup) {
        val webView = ensurePersistentWebView()
        val currentParent = webView.parent as? ViewGroup
        if (currentParent !== container) {
            currentParent?.removeView(webView)
            container.addView(webView)
        }
    }

    fun playYoutubeTrack(track: Track) {
        val videoId = track.youtubeVideoId ?: return

        // Pause local ExoPlayer if playing so audio never overlaps
        if (viewModel.playerController.state.value.isPlaying) {
            viewModel.playerController.togglePlayPause()
        }

        viewModel.setActiveYoutubeTrack(track)
        expandYoutubePlayer()

        binding.tvYtTitle.text = track.title
        val dur = if (track.durationMs > 0L) " • ${FormatUtils.formatDuration(track.durationMs)}" else ""
        binding.tvYtMeta.text = "YouTube Music$dur"
        binding.tvYtChannel.text = track.artist
        binding.ytDetailsScroll.scrollTo(0, 0)

        lifecycleScope.launch {
            val fav = viewModel.repository.isFavorite(track.id)
            binding.btnYtFavorite.setImageResource(
                if (fav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
            )
        }

        // Start Foreground Service to keep YouTube audio alive in background
        OnlineBackgroundService.start(this, track.title, track.artist)

        if (loadedYoutubeVideoId != videoId) {
            loadedYoutubeVideoId = videoId
            loadYoutubeVideoHtml(videoId, viewModel.youtubeLoopEnabled.value)
        }
    }

    private fun loadYoutubeVideoHtml(videoId: String, loopEnabled: Boolean) {
        val webView = ensurePersistentWebView()
        val appOrigin = "https://com.modwanz.wanzify"
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <style>
                    body, html { margin: 0; padding: 0; background: #000; height: 100%; width: 100%; overflow: hidden; }
                    #player { width: 100%; height: 100%; }
                </style>
            </head>
            <body>
                <div id="player"></div>
                <script src="https://www.youtube.com/iframe_api"></script>
                <script>
                    var player;
                    var wanzifyLoop = $loopEnabled;

                    function onYouTubeIframeAPIReady() {
                        player = new YT.Player('player', {
                            width: '100%',
                            height: '100%',
                            videoId: '$videoId',
                            playerVars: {
                                'autoplay': 1,
                                'playsinline': 1,
                                'rel': 0,
                                'enablejsapi': 1,
                                'origin': '$appOrigin'
                            },
                            events: {
                                'onReady': function(e) { e.target.playVideo(); },
                                'onStateChange': function(e) {
                                    if (window.WanzifyBridge) {
                                        window.WanzifyBridge.onPlayerStateChanged(e.data);
                                    }
                                    if (e.data === YT.PlayerState.ENDED && wanzifyLoop) {
                                        player.seekTo(0);
                                        player.playVideo();
                                    }
                                }
                            }
                        });
                    }

                    window.wanzifyPlay = function() { if (player && player.playVideo) player.playVideo(); };
                    window.wanzifyPause = function() { if (player && player.pauseVideo) player.pauseVideo(); };
                    window.setWanzifyLoop = function(val) { wanzifyLoop = !!val; };
                </script>
            </body>
            </html>
        """.trimIndent()
        webView.loadDataWithBaseURL(appOrigin, html, "text/html", "utf-8", null)
    }

    private fun toggleYoutubePlayPause() {
        val playing = viewModel.youtubeIsPlaying.value
        if (playing) {
            persistentWebView?.evaluateJavascript("window.wanzifyPause();", null)
            viewModel.setYoutubePlaying(false)
        } else {
            persistentWebView?.evaluateJavascript("window.wanzifyPlay();", null)
            viewModel.setYoutubePlaying(true)
        }
    }

    private fun expandYoutubePlayer() {
        viewModel.setYoutubeExpanded(true)
        attachWebViewTo(binding.ytVideoHost)
        binding.ytPlayerOverlay.visibility = View.VISIBLE
        updateMiniPlayerUi()
    }

    private fun minimizeYoutubePlayer() {
        viewModel.setYoutubeExpanded(false)
        // Move WebView into the 1dp VISIBLE dock BEFORE hiding overlay so Chromium NEVER pauses audio!
        attachWebViewTo(binding.ytMinimizedDock)
        binding.ytPlayerOverlay.visibility = View.GONE
        updateMiniPlayerUi()
    }

    private fun stopYoutubePlayback() {
        loadedYoutubeVideoId = null
        persistentWebView?.loadUrl("about:blank")
        OnlineBackgroundService.stop(this)
        viewModel.setActiveYoutubeTrack(null)
        binding.ytPlayerOverlay.visibility = View.GONE
        updateMiniPlayerUi()
    }

    fun enterYoutubePipMode() {
        if (viewModel.activeYoutubeTrack.value == null) return
        if (!viewModel.youtubeExpanded.value) {
            expandYoutubePlayer()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.youtubeExpanded.value && viewModel.activeYoutubeTrack.value != null) {
            enterYoutubePipMode()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        viewModel.setPipMode(isInPictureInPictureMode)

        if (isInPictureInPictureMode) {
            binding.ytTopBar.visibility = View.GONE
            binding.ytDetailsScroll.visibility = View.GONE
            val lp = binding.ytVideoHost.layoutParams as LinearLayout.LayoutParams
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            binding.ytVideoHost.layoutParams = lp
        } else {
            binding.ytTopBar.visibility = View.VISIBLE
            binding.ytDetailsScroll.visibility = View.VISIBLE
            val lp = binding.ytVideoHost.layoutParams as LinearLayout.LayoutParams
            lp.height = (225 * resources.displayMetrics.density).toInt()
            binding.ytVideoHost.layoutParams = lp
        }
        updateMiniPlayerUi()
    }

    fun handleTrackSelection(tracks: List<Track>, index: Int) {
        val selected = tracks.getOrNull(index) ?: return
        if (selected.source == TrackSource.YOUTUBE_OFFICIAL) {
            playYoutubeTrack(selected)
        } else {
            // Stop YouTube background stream when switching to local/offline music
            if (viewModel.activeYoutubeTrack.value != null) {
                stopYoutubePlayback()
            }
            viewModel.playExoTrack(tracks, index)
        }
    }

    private fun observeStates() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.isOnline.collect { online ->
                        if (!viewModel.isInPipMode.value) {
                            binding.tvOfflineBanner.visibility = if (online) View.GONE else View.VISIBLE
                        }
                    }
                }
                launch {
                    viewModel.playerController.state.collect {
                        updateMiniPlayerUi()
                    }
                }
                launch {
                    viewModel.activeYoutubeTrack.collect {
                        updateMiniPlayerUi()
                    }
                }
                launch {
                    viewModel.youtubeIsPlaying.collect {
                        updateMiniPlayerUi()
                    }
                }
                launch {
                    viewModel.relatedYoutubeTracks.collect { list ->
                        relatedAdapter.submitList(list)
                    }
                }
                launch {
                    viewModel.youtubeLyricsLoading.collect { loading ->
                        if (loading) {
                            binding.tvYtLyricsSnippet.text = "Searching lyrics automatically..."
                        }
                    }
                }
                launch {
                    viewModel.currentYoutubeLyrics.collect { lyrics ->
                        if (!viewModel.youtubeLyricsLoading.value) {
                            binding.tvYtLyricsSnippet.text = lyrics
                                ?: "Lyrics unavailable automatically. Tap here to search manually."
                        }
                    }
                }
            }
        }
    }

    private fun updateMiniPlayerUi() {
        val inPip = viewModel.isInPipMode.value
        val ytTrack = viewModel.activeYoutubeTrack.value
        val ytExpanded = viewModel.youtubeExpanded.value
        val isNowPlaying = navController.currentDestination?.id == R.id.nowPlayingFragment

        if (inPip || ytExpanded || isNowPlaying) {
            binding.miniPlayerContainer.visibility = View.GONE
            return
        }

        if (ytTrack != null) {
            binding.miniPlayerContainer.visibility = View.VISIBLE
            binding.tvMiniTitle.text = ytTrack.title
            binding.tvMiniArtist.text = "${ytTrack.artist} • YouTube"
            binding.btnMiniPlayPause.setImageResource(
                if (viewModel.youtubeIsPlaying.value) R.drawable.ic_pause else R.drawable.ic_play
            )
            binding.btnMiniNext.setImageResource(R.drawable.ic_close)
            loadMiniArt(ytTrack.artworkUrl)
            return
        }

        val exoState = viewModel.playerController.state.value
        val exoTrack = exoState.currentTrack
        if (exoTrack != null) {
            binding.miniPlayerContainer.visibility = View.VISIBLE
            binding.tvMiniTitle.text = exoTrack.title
            binding.tvMiniArtist.text = exoTrack.artist
            binding.btnMiniPlayPause.setImageResource(
                if (exoState.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
            )
            binding.btnMiniNext.setImageResource(R.drawable.ic_skip_next)
            loadMiniArt(exoTrack.artworkUrl)
        } else {
            binding.miniPlayerContainer.visibility = View.GONE
        }
    }

    private fun loadMiniArt(url: String) {
        if (url.isNotBlank()) {
            Glide.with(this)
                .load(url)
                .placeholder(R.drawable.ic_music_note)
                .centerCrop()
                .into(binding.ivMiniArt)
        } else {
            binding.ivMiniArt.setImageResource(R.drawable.ic_music_note)
        }
    }

    override fun onDestroy() {
        OnlineBackgroundService.stop(this)
        persistentWebView?.apply {
            keepPlayingInBackground = false
            destroy()
        }
        persistentWebView = null
        super.onDestroy()
    }
}
