package com.modwanz.wanzify.ui.main

import android.annotation.SuppressLint
import android.app.PictureInPictureParams
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.MediaType
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.databinding.ActivityMainBinding
import com.modwanz.wanzify.player.OnlineBackgroundService
import com.modwanz.wanzify.ui.common.DownloadOptionsBottomSheet
import com.modwanz.wanzify.ui.common.LyricsBottomSheetHelper
import com.modwanz.wanzify.ui.common.LyricsLineAdapter
import com.modwanz.wanzify.ui.common.RelatedVideoAdapter
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.downloads.LocalVideoPlayerDialog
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
    private var isYtIframeReady: Boolean = false
    private lateinit var relatedAdapter: RelatedVideoAdapter
    private lateinit var ytInlineLyricsAdapter: LyricsLineAdapter

    private val uiHandler = Handler(Looper.getMainLooper())
    private var ytDurationSec: Double = 0.0
    private var ytCurrentSec: Double = 0.0
    private var lastNotifSyncMs: Long = 0L
    private var isYtSeeking = false
    private var isYtFullscreen = false
    private val playbackRates = floatArrayOf(1.0f, 1.25f, 1.5f, 2.0f, 0.75f)
    private var rateIndex = 0

    private val qualityLabels = arrayOf("Auto (HD)", "1080p", "720p", "480p", "360p")
    private val qualityValues = arrayOf("default", "hd1080", "hd720", "large", "medium")

    private val hideControlsRunnable = Runnable {
        if (viewModel.youtubeIsPlaying.value && !isYtSeeking) {
            binding.ytCustomControls.visibility = View.GONE
        }
    }

    private val revealVideoRunnable = Runnable { setCleanBackdropVisible(false) }

    private val onlineMediaControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.getStringExtra(OnlineBackgroundService.EXTRA_CONTROL_ACTION)) {
                OnlineBackgroundService.ACTION_PREV -> handleYoutubePrevious()
                OnlineBackgroundService.ACTION_PLAY_PAUSE -> toggleYoutubePlayPause()
                OnlineBackgroundService.ACTION_NEXT -> handleYoutubeNext()
                OnlineBackgroundService.ACTION_SEEK -> {
                    val posMs = intent.getLongExtra(OnlineBackgroundService.EXTRA_SEEK_POS_MS, -1L)
                    if (posMs >= 0L) seekYoutubeToMs(posMs)
                }
            }
        }
    }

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
        setupBottomNavigation()

        setupYoutubePlayerOverlay()
        setupMiniPlayer()
        setupBackNavigation()

        val filter = IntentFilter(OnlineBackgroundService.BROADCAST_CONTROL)
        ContextCompat.registerReceiver(
            this,
            onlineMediaControlReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isFullScreenPlayer = destination.id == R.id.nowPlayingFragment ||
                destination.id == R.id.onlinePlayerFragment
            binding.bottomNavigation.visibility = if (isFullScreenPlayer) View.GONE else View.VISIBLE
            binding.bottomNavigation.menu.findItem(destination.id)?.isChecked = true
            updateMiniPlayerUi()
        }

        observeStates()

        if (!PermissionHelper.hasAudioPermission(this)) {
            permissionLauncher.launch(PermissionHelper.requiredStartupPermissions())
        } else {
            viewModel.scanLocalMusic()
        }
    }

    private fun setupBottomNavigation() {
        val navOptions = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setPopUpTo(navController.graph.startDestinationId, false)
            .setEnterAnim(android.R.anim.fade_in)
            .setExitAnim(android.R.anim.fade_out)
            .build()

        binding.bottomNavigation.setOnItemSelectedListener { item ->
            if (binding.ytPlayerOverlay.visibility == View.VISIBLE) {
                minimizeYoutubePlayer()
            }

            if (navController.currentDestination?.id != item.itemId) {
                runCatching { navController.navigate(item.itemId, null, navOptions) }
            }
            true
        }

        binding.bottomNavigation.setOnItemReselectedListener { item ->
            if (binding.ytPlayerOverlay.visibility == View.VISIBLE) {
                minimizeYoutubePlayer()
            }
            navController.popBackStack(item.itemId, false)
        }
    }

    private fun openActiveLyricsSheet() {
        val ytTrack = viewModel.activeYoutubeTrack.value
        val localState = viewModel.playerController.state.value
        val localTrack = localState.currentTrack

        when {
            ytTrack != null && (viewModel.youtubeIsPlaying.value || localTrack == null) -> {
                LyricsBottomSheetHelper.show(
                    context = this,
                    lifecycleScope = lifecycleScope,
                    track = ytTrack,
                    preloadedLyrics = viewModel.currentYoutubeLyrics.value,
                    startFullScreen = true,
                    playbackBridge = LyricsBottomSheetHelper.PlaybackBridge(
                        positionMsFlow = viewModel.youtubePositionMs,
                        isPlayingFlow = viewModel.youtubeIsPlaying,
                        durationMsFlow = viewModel.youtubeDurationMs,
                        onPlayPause = { toggleYoutubePlayPause() },
                        onPrevious = { handleYoutubePrevious() },
                        onNext = { handleYoutubeNext() },
                        onSeekToMs = { targetMs ->
                            persistentWebView?.evaluateJavascript("window.wanzifySeekTo(${targetMs / 1000.0});", null)
                            viewModel.updateYoutubePositionMs(targetMs)
                        }
                    )
                )
            }
            localTrack != null -> {
                val posFlow = kotlinx.coroutines.flow.MutableStateFlow(localState.positionMs)
                val playingFlow = kotlinx.coroutines.flow.MutableStateFlow(localState.isPlaying)
                val syncJob = lifecycleScope.launch {
                    viewModel.playerController.state.collect { st ->
                        posFlow.value = st.positionMs
                        playingFlow.value = st.isPlaying
                    }
                }
                LyricsBottomSheetHelper.show(
                    context = this,
                    lifecycleScope = lifecycleScope,
                    track = localTrack,
                    startFullScreen = true,
                    playbackBridge = LyricsBottomSheetHelper.PlaybackBridge(
                        positionMsFlow = posFlow,
                        isPlayingFlow = playingFlow,
                        onPlayPause = { viewModel.playerController.togglePlayPause() },
                        onPrevious = { viewModel.playerController.skipPrevious() },
                        onNext = { viewModel.playerController.skipNext() },
                        onSeekToMs = { targetMs -> viewModel.playerController.seekTo(targetMs) }
                    )
                )
                lifecycleScope.launch {
                    kotlinx.coroutines.delay(180_000L)
                    syncJob.cancel()
                }
            }
            else -> {
                LyricsBottomSheetHelper.show(
                    context = this,
                    lifecycleScope = lifecycleScope,
                    track = null,
                    startFullScreen = false,
                    playbackBridge = null
                )
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isYtFullscreen) {
                    toggleYtFullscreen()
                    return
                }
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

        binding.btnMiniPrev.setOnClickListener {
            if (viewModel.activeYoutubeTrack.value != null) {
                handleYoutubePrevious()
            } else {
                viewModel.playerController.skipPrevious()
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
                handleYoutubeNext()
            } else {
                if (!viewModel.playerController.skipNext()) {
                    Toast.makeText(this, "End of queue", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupYoutubePlayerOverlay() {
        relatedAdapter = RelatedVideoAdapter(
            onClick = { nextTrack -> playYoutubeTrack(nextTrack) },
            onMoreClick = { track, anchor ->
                TrackActionHelper.showTrackMenu(this, anchor, track, viewModel)
            }
        )
        binding.rvYtRelated.layoutManager = LinearLayoutManager(this)
        binding.rvYtRelated.adapter = relatedAdapter

        // Synchronized Inline Lyrics RecyclerView
        ytInlineLyricsAdapter = LyricsLineAdapter(compactMode = true) { targetMs ->
            persistentWebView?.evaluateJavascript("window.wanzifySeekTo(${targetMs / 1000.0});", null)
        }
        binding.rvYtInlineLyrics.layoutManager = LinearLayoutManager(this)
        binding.rvYtInlineLyrics.itemAnimator = null
        binding.rvYtInlineLyrics.adapter = ytInlineLyricsAdapter
        binding.rvYtInlineLyrics.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    ytInlineLyricsAdapter.markUserScrolling()
                }
            }
        })

        // Drag-to-resize gesture for inline Lyrics height
        val density = resources.displayMetrics.density
        val minHeightPx = (110 * density).toInt()
        val maxHeightPx = (420 * density).toInt()
        var startY = 0f
        var startHeight = 0
        binding.ytLyricsResizeHandle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    startHeight = binding.rvYtInlineLyrics.layoutParams.height
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val delta = (event.rawY - startY).toInt()
                    val newHeight = (startHeight + delta).coerceIn(minHeightPx, maxHeightPx)
                    val lp = binding.rvYtInlineLyrics.layoutParams
                    lp.height = newHeight
                    binding.rvYtInlineLyrics.layoutParams = lp
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        // Tap video surface to show/hide clean controls
        binding.ytTouchLayer.setOnClickListener {
            if (binding.ytCustomControls.visibility == View.VISIBLE) {
                binding.ytCustomControls.visibility = View.GONE
            } else {
                showControlsTemporarily()
            }
        }
        binding.ytCustomControls.setOnClickListener {
            binding.ytCustomControls.visibility = View.GONE
        }

        binding.btnYtMinimize.setOnClickListener {
            if (isYtFullscreen) toggleYtFullscreen()
            minimizeYoutubePlayer()
        }

        binding.btnYtBackgroundAudio.setOnClickListener {
            minimizeYoutubePlayer()
            Toast.makeText(this, "Playing in background", Toast.LENGTH_SHORT).show()
        }

        // Download Options Bottom Sheet right next to Lyrics button
        binding.btnYtDownload.setOnClickListener {
            val track = viewModel.activeYoutubeTrack.value ?: return@setOnClickListener
            DownloadOptionsBottomSheet.show(
                context = this,
                lifecycleScope = lifecycleScope,
                track = track,
                viewModel = viewModel,
                onOpenDownloadManager = {
                    minimizeYoutubePlayer()
                    navController.navigate(R.id.downloadManagerFragment)
                }
            )
        }

        binding.btnYtPipTop.setOnClickListener { enterYoutubePipMode() }
        binding.btnYtFullscreen.setOnClickListener { toggleYtFullscreen() }

        // Quality selector dialog
        binding.tvYtQualityBadge.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Video Quality")
                .setItems(qualityLabels) { _, which ->
                    binding.tvYtQualityBadge.text = qualityLabels[which]
                    persistentWebView?.evaluateJavascript(
                        "window.wanzifySetQuality('${qualityValues[which]}');",
                        null
                    )
                }
                .show()
        }

        binding.btnYtSpeed.setOnClickListener {
            rateIndex = (rateIndex + 1) % playbackRates.size
            val rate = playbackRates[rateIndex]
            binding.btnYtSpeed.text = if (rate == 1.0f) "1x" else "${rate}x"
            persistentWebView?.evaluateJavascript("window.wanzifySetRate($rate);", null)
            showControlsTemporarily()
        }

        val playPauseAction = {
            toggleYoutubePlayPause()
            showControlsTemporarily()
        }
        binding.btnYtCenterPlayPause.setOnClickListener { playPauseAction() }
        binding.btnYtBottomPlayPause.setOnClickListener { playPauseAction() }

        // Previous & Next buttons (with 3-second restart rule!)
        binding.btnYtCenterPrevious.setOnClickListener {
            handleYoutubePrevious()
            showControlsTemporarily()
        }

        binding.btnYtCenterNext.setOnClickListener {
            handleYoutubeNext()
            showControlsTemporarily()
        }

        binding.seekBarYt.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser && ytDurationSec > 0) {
                    val targetSec = (progress / 1000.0) * ytDurationSec
                    binding.tvYtCurrentTime.text = FormatUtils.formatDuration((targetSec * 1000).toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isYtSeeking = true
                uiHandler.removeCallbacks(hideControlsRunnable)
        uiHandler.removeCallbacks(revealVideoRunnable)
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isYtSeeking = false
                if (seekBar != null && ytDurationSec > 0) {
                    val targetSec = (seekBar.progress / 1000.0) * ytDurationSec
                    persistentWebView?.evaluateJavascript("window.wanzifySeekTo($targetSec);", null)
                }
                showControlsTemporarily()
            }
        })

        binding.btnYtFavorite.setOnClickListener {
            val track = viewModel.activeYoutubeTrack.value ?: return@setOnClickListener
            viewModel.toggleFavorite(track) { isFav ->
                binding.btnYtFavorite.setImageResource(
                    if (isFav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
                )
            }
        }

        val openLyricsSheet = { fullScreen: Boolean ->
            val track = viewModel.activeYoutubeTrack.value
            if (track != null) {
                LyricsBottomSheetHelper.show(
                    context = this,
                    lifecycleScope = lifecycleScope,
                    track = track,
                    preloadedLyrics = viewModel.currentYoutubeLyrics.value,
                    startFullScreen = fullScreen,
                    playbackBridge = LyricsBottomSheetHelper.PlaybackBridge(
                        positionMsFlow = viewModel.youtubePositionMs,
                        isPlayingFlow = viewModel.youtubeIsPlaying,
                        durationMsFlow = viewModel.youtubeDurationMs,
                        onPlayPause = { toggleYoutubePlayPause() },
                        onPrevious = { handleYoutubePrevious() },
                        onNext = { handleYoutubeNext() },
                        onSeekToMs = { ms ->
                            persistentWebView?.evaluateJavascript("window.wanzifySeekTo(${ms / 1000.0});", null)
                        }
                    )
                )
            }
        }
        binding.btnYtLyricsPill.setOnClickListener { openLyricsSheet(false) }
        binding.btnYtLyricsFullScreen.setOnClickListener { openLyricsSheet(true) }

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

    /**
     * 3-second rule for YouTube Previous:
     * - If played > 3 seconds, restart current track from 00:00.
     * - Otherwise, switch to previous track in queue/history; if none, safely restart from 00:00.
     */
    private fun handleYoutubePrevious() {
        if (ytCurrentSec > 3.0) {
            persistentWebView?.evaluateJavascript("window.wanzifySeekTo(0);", null)
            ytCurrentSec = 0.0
            viewModel.updateYoutubePositionMs(0L)
            return
        }
        val prev = viewModel.getPreviousYoutubeTrack()
        if (prev != null) {
            playYoutubeTrack(prev)
        } else {
            persistentWebView?.evaluateJavascript("window.wanzifySeekTo(0);", null)
            Toast.makeText(this, "Start of queue", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleYoutubeNext() {
        val next = viewModel.getNextYoutubeTrack()
        if (next != null) {
            playYoutubeTrack(next)
        } else {
            Toast.makeText(this, "No next track available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setCleanBackdropVisible(show: Boolean) {
        if (show) {
            binding.ivYtCleanBackdrop.animate().cancel()
            binding.ivYtCleanBackdrop.visibility = View.VISIBLE
            binding.ivYtCleanBackdrop.alpha = 1f
        } else {
            binding.ivYtCleanBackdrop.animate()
                .alpha(0f)
                .setDuration(200L)
                .withEndAction { binding.ivYtCleanBackdrop.visibility = View.GONE }
                .start()
        }
    }

    private fun showControlsTemporarily() {
        if (viewModel.isInPipMode.value) return
        binding.ytCustomControls.visibility = View.VISIBLE
        uiHandler.removeCallbacks(hideControlsRunnable)
        uiHandler.postDelayed(hideControlsRunnable, 3500L)
    }

    private fun toggleYtFullscreen() {
        isYtFullscreen = !isYtFullscreen
        if (isYtFullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            binding.ytDetailsScroll.visibility = View.GONE
            val lp = binding.ytVideoFrame.layoutParams as LinearLayout.LayoutParams
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            binding.ytVideoFrame.layoutParams = lp
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            binding.ytDetailsScroll.visibility = View.VISIBLE
            val lp = binding.ytVideoFrame.layoutParams as LinearLayout.LayoutParams
            lp.height = (230 * resources.displayMetrics.density).toInt()
            binding.ytVideoFrame.layoutParams = lp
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
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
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
                    // 1 = PLAYING, 2 = PAUSED, 3 = BUFFERING, 0 = ENDED
                    runOnUiThread {
                        val activeTrack = viewModel.activeYoutubeTrack.value
                        when (state) {
                            1 -> {
                                viewModel.setYoutubePlaying(true)
                                ytInlineLyricsAdapter.setPlaying(true)
                                uiHandler.removeCallbacks(revealVideoRunnable)
                                uiHandler.postDelayed(revealVideoRunnable, 1100L)
                                binding.ytCustomControls.visibility = View.GONE
                                if (activeTrack != null) {
                                    OnlineBackgroundService.start(
                                        context = this@MainActivity,
                                        title = activeTrack.title,
                                        artist = activeTrack.artist,
                                        isPlaying = true,
                                        artworkUrl = activeTrack.artworkUrl,
                                        durationMs = (ytDurationSec * 1000.0).toLong().coerceAtLeast(activeTrack.durationMs),
                                        positionMs = (ytCurrentSec * 1000.0).toLong()
                                    )
                                }
                            }
                            2 -> {
                                viewModel.setYoutubePlaying(false)
                                ytInlineLyricsAdapter.setPlaying(false)
                                uiHandler.removeCallbacks(revealVideoRunnable)
                                setCleanBackdropVisible(true)
                                binding.ytCustomControls.visibility = View.VISIBLE
                                uiHandler.removeCallbacks(hideControlsRunnable)
        uiHandler.removeCallbacks(revealVideoRunnable)
                                if (activeTrack != null) {
                                    OnlineBackgroundService.start(
                                        context = this@MainActivity,
                                        title = activeTrack.title,
                                        artist = activeTrack.artist,
                                        isPlaying = false,
                                        artworkUrl = activeTrack.artworkUrl,
                                        durationMs = (ytDurationSec * 1000.0).toLong().coerceAtLeast(activeTrack.durationMs),
                                        positionMs = (ytCurrentSec * 1000.0).toLong()
                                    )
                                }
                            }
                            3, -1 -> {
                                uiHandler.removeCallbacks(revealVideoRunnable)
                                setCleanBackdropVisible(true)
                            }
                            0 -> {
                                viewModel.setYoutubePlaying(false)
                                ytInlineLyricsAdapter.setPlaying(false)
                                uiHandler.removeCallbacks(revealVideoRunnable)
                                setCleanBackdropVisible(true)
                                if (!viewModel.youtubeLoopEnabled.value) {
                                    handleYoutubeNext()
                                }
                            }
                        }
                    }
                }

                @JavascriptInterface
                fun onPlayerReady() {
                    runOnUiThread {
                        isYtIframeReady = true
                    }
                }

                @JavascriptInterface
                fun onTimeUpdate(currentSec: Double, durationSec: Double) {
                    runOnUiThread {
                        ytCurrentSec = currentSec
                        viewModel.updateYoutubePositionMs((currentSec * 1000.0).toLong())
                        // Failsafe: if video is actively advancing, ensure static thumbnail backdrop is hidden
                        if (viewModel.youtubeIsPlaying.value && currentSec > 1.25 && binding.ivYtCleanBackdrop.visibility == View.VISIBLE) {
                            setCleanBackdropVisible(false)
                        }
                        if (durationSec > 0) {
                            ytDurationSec = durationSec
                            val durMs = (durationSec * 1000).toLong()
                            viewModel.updateYoutubeDurationMs(durMs)
                            val posMs = (currentSec * 1000).toLong()
                            binding.tvYtDuration.text = FormatUtils.formatDuration(durMs)
                            val now = System.currentTimeMillis()
                            if (now - lastNotifSyncMs >= 2000L) {
                                lastNotifSyncMs = now
                                OnlineBackgroundService.syncProgress(
                                    this@MainActivity,
                                    positionMs = posMs,
                                    durationMs = durMs,
                                    isPlaying = viewModel.youtubeIsPlaying.value
                                )
                            }
                            if (!isYtSeeking) {
                                binding.tvYtCurrentTime.text = FormatUtils.formatDuration((currentSec * 1000).toLong())
                                val progress = ((currentSec / durationSec) * 1000.0).toInt().coerceIn(0, 1000)
                                binding.seekBarYt.progress = progress
                            }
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

        if (viewModel.playerController.state.value.isPlaying) {
            viewModel.playerController.togglePlayPause()
        }

        ytDurationSec = 0.0
        ytCurrentSec = 0.0
        binding.seekBarYt.progress = 0
        binding.tvYtCurrentTime.text = "00:00"
        binding.tvYtDuration.text = if (track.durationMs > 0) FormatUtils.formatDuration(track.durationMs) else "00:00"

        // Load high-res thumbnail into clean backdrop while video loads or pauses
        setCleanBackdropVisible(true)
        if (track.artworkUrl.isNotBlank()) {
            Glide.with(this)
                .load(track.artworkUrl)
                .centerCrop()
                .into(binding.ivYtCleanBackdrop)
        } else {
            binding.ivYtCleanBackdrop.setImageResource(R.drawable.ic_music_note)
        }

        viewModel.setActiveYoutubeTrack(track)
        expandYoutubePlayer()
        showControlsTemporarily()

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

        OnlineBackgroundService.start(
            context = this,
            title = track.title,
            artist = track.artist,
            isPlaying = true,
            artworkUrl = track.artworkUrl,
            durationMs = track.durationMs,
            positionMs = 0L
        )

        if (loadedYoutubeVideoId != videoId) {
            loadedYoutubeVideoId = videoId
            if (isYtIframeReady && persistentWebView != null) {
                persistentWebView?.evaluateJavascript("window.wanzifyLoadVideo('$videoId');", null)
            } else {
                loadYoutubeVideoHtml(videoId, viewModel.youtubeLoopEnabled.value)
            }
        } else if (viewModel.youtubeIsPlaying.value) {
            setCleanBackdropVisible(false)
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
                    body, html { margin: 0; padding: 0; background: #000; height: 100%; width: 100%; overflow: hidden; position: relative; }
                    #player {
                        position: absolute;
                        top: -72px;
                        left: 0;
                        width: 100%;
                        height: calc(100% + 144px);
                        pointer-events: none;
                        border: 0;
                    }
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
                            host: 'https://www.youtube-nocookie.com',
                            videoId: '$videoId',
                            playerVars: {
                                'autoplay': 1,
                                'controls': 0,
                                'modestbranding': 1,
                                'iv_load_policy': 3,
                                'fs': 0,
                                'disablekb': 1,
                                'playsinline': 1,
                                'rel': 0,
                                'showinfo': 0,
                                'enablejsapi': 1,
                                'origin': '$appOrigin'
                            },
                            events: {
                                'onReady': function(e) {
                                    if (window.WanzifyBridge && window.WanzifyBridge.onPlayerReady) {
                                        window.WanzifyBridge.onPlayerReady();
                                    }
                                    e.target.playVideo();
                                    setInterval(function() {
                                        if (player && player.getCurrentTime && player.getDuration && window.WanzifyBridge) {
                                            window.WanzifyBridge.onTimeUpdate(player.getCurrentTime(), player.getDuration());
                                        }
                                    }, 250);
                                },
                                'onStateChange': function(e) {
                                    if (window.WanzifyBridge) {
                                        window.WanzifyBridge.onPlayerStateChanged(e.data);
                                    }
                                    if (e.data === YT.PlayerState.ENDED && wanzifyLoop) {
                                        player.seekTo(0, true);
                                        player.playVideo();
                                    }
                                }
                            }
                        });
                    }

                    window.wanzifyLoadVideo = function(vid) { if (player && player.loadVideoById) { player.loadVideoById(vid); } };
                    window.wanzifyPlay = function() { if (player && player.playVideo) player.playVideo(); };
                    window.wanzifyPause = function() { if (player && player.pauseVideo) player.pauseVideo(); };
                    window.wanzifySeekTo = function(sec) { if (player && player.seekTo) player.seekTo(sec, true); };
                    window.wanzifySetRate = function(rate) { if (player && player.setPlaybackRate) player.setPlaybackRate(rate); };
                    window.wanzifySetQuality = function(q) { if (player && player.setPlaybackQuality) player.setPlaybackQuality(q); };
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
            uiHandler.removeCallbacks(revealVideoRunnable)
            setCleanBackdropVisible(true)
            ytInlineLyricsAdapter.setPlaying(false)
            persistentWebView?.evaluateJavascript("window.wanzifyPause();", null)
            viewModel.setYoutubePlaying(false)
        } else {
            ytInlineLyricsAdapter.setPlaying(true)
            persistentWebView?.evaluateJavascript("window.wanzifyPlay();", null)
            viewModel.setYoutubePlaying(true)
        }
    }

    private fun expandYoutubePlayer() {
        viewModel.setYoutubeExpanded(true)
        attachWebViewTo(binding.ytVideoHost)
        persistentWebView?.onResume()
        binding.ytPlayerOverlay.visibility = View.VISIBLE
        if (viewModel.youtubeIsPlaying.value) {
            setCleanBackdropVisible(false)
        }
        updateMiniPlayerUi()
    }

    fun setImmersiveLyricsFullscreen(fullscreen: Boolean) {
        binding.bottomNavigation.visibility = if (fullscreen) View.GONE else View.VISIBLE
    }

    fun triggerYoutubePlayPause() = toggleYoutubePlayPause()
    fun triggerYoutubePrevious() = handleYoutubePrevious()
    fun triggerYoutubeNext() = handleYoutubeNext()
    fun seekYoutubeToMs(targetMs: Long) {
        persistentWebView?.evaluateJavascript("window.wanzifySeekTo(${targetMs / 1000.0});", null)
        viewModel.updateYoutubePositionMs(targetMs)
    }

    private fun minimizeYoutubePlayer() {
        viewModel.setYoutubeExpanded(false)
        attachWebViewTo(binding.ytMinimizedDock)
        binding.ytPlayerOverlay.visibility = View.GONE
        updateMiniPlayerUi()
    }

    private fun stopYoutubePlayback() {
        loadedYoutubeVideoId = null
        isYtIframeReady = false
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
            binding.ytCustomControls.visibility = View.GONE
            binding.ytDetailsScroll.visibility = View.GONE
            val lp = binding.ytVideoFrame.layoutParams as LinearLayout.LayoutParams
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT
            binding.ytVideoFrame.layoutParams = lp
        } else {
            binding.ytDetailsScroll.visibility = if (isYtFullscreen) View.GONE else View.VISIBLE
            val lp = binding.ytVideoFrame.layoutParams as LinearLayout.LayoutParams
            lp.height = if (isYtFullscreen) ViewGroup.LayoutParams.MATCH_PARENT else (230 * resources.displayMetrics.density).toInt()
            binding.ytVideoFrame.layoutParams = lp
            showControlsTemporarily()
        }
        updateMiniPlayerUi()
    }

    fun handleTrackSelection(tracks: List<Track>, index: Int) {
        val selected = tracks.getOrNull(index) ?: return
        if (selected.source == TrackSource.YOUTUBE_OFFICIAL) {
            viewModel.recordYoutubeQueue(tracks, index)
            playYoutubeTrack(selected)
        } else if (selected.mediaType == MediaType.VIDEO) {
            if (viewModel.activeYoutubeTrack.value != null) {
                stopYoutubePlayback()
            }
            if (viewModel.playerController.state.value.isPlaying) {
                viewModel.playerController.togglePlayPause()
            }
            LocalVideoPlayerDialog.showTrack(this, selected)
        } else {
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
                    viewModel.youtubeIsPlaying.collect { playing ->
                        val icon = if (playing) R.drawable.ic_pause else R.drawable.ic_play
                        binding.btnYtCenterPlayPause.setImageResource(icon)
                        binding.btnYtBottomPlayPause.setImageResource(icon)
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
                            binding.tvYtLyricsModeBadge.visibility = View.GONE
                            binding.rvYtInlineLyrics.visibility = View.GONE
                            binding.tvYtLyricsSnippet.visibility = View.VISIBLE
                            binding.tvYtLyricsSnippet.text = "Searching lyrics automatically..."
                        }
                    }
                }
                launch {
                    viewModel.currentYoutubeLyrics.collect { result ->
                        if (!viewModel.youtubeLyricsLoading.value) {
                            if (result == null || result.lines.isEmpty()) {
                                binding.tvYtLyricsModeBadge.visibility = View.GONE
                                binding.rvYtInlineLyrics.visibility = View.GONE
                                binding.tvYtLyricsSnippet.visibility = View.VISIBLE
                                binding.tvYtLyricsSnippet.text = "Lyrics unavailable automatically. Tap Full Screen to search manually."
                            } else {
                                binding.tvYtLyricsSnippet.visibility = View.GONE
                                binding.rvYtInlineLyrics.visibility = View.VISIBLE
                                binding.tvYtLyricsModeBadge.visibility = View.VISIBLE
                                binding.tvYtLyricsModeBadge.text = if (result.isSynced) "SYNCED" else "PLAIN"
                                ytInlineLyricsAdapter.submitLyrics(result.lines, result.isSynced)
                            }
                        }
                    }
                }
                launch {
                    viewModel.youtubePositionMs.collect { posMs ->
                        val res = viewModel.currentYoutubeLyrics.value
                        if (res != null && res.isSynced) {
                            val idx = res.findActiveIndex(posMs)
                            if (idx >= 0) {
                                val activeYt = viewModel.activeYoutubeTrack.value
                                val liveDur = viewModel.youtubeDurationMs.value.takeIf { it > 0L } ?: (activeYt?.durationMs ?: 0L)
                                val autoOffset = if (res.sourceDurationMs > 0L && liveDur > res.sourceDurationMs + 3000L && liveDur - res.sourceDurationMs <= 60_000L) {
                                    liveDur - res.sourceDurationMs
                                } else 0L
                                val manualOffset = activeYt?.id?.let { viewModel.prefs.getLyricOffsetMs(it) } ?: 0L
                                ytInlineLyricsAdapter.updatePlaybackPosition((posMs - autoOffset + manualOffset).coerceAtLeast(0L), binding.rvYtInlineLyrics)
                            }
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
        runCatching { unregisterReceiver(onlineMediaControlReceiver) }
        uiHandler.removeCallbacksAndMessages(null)
        OnlineBackgroundService.stop(this)
        persistentWebView?.apply {
            keepPlayingInBackground = false
            destroy()
        }
        persistentWebView = null
        super.onDestroy()
    }
}
