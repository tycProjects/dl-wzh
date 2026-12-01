package com.modwanz.wanzify.ui.main

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.databinding.ActivityMainBinding
import com.modwanz.wanzify.util.PermissionHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    lateinit var binding: ActivityMainBinding
    val viewModel: MainViewModel by viewModels()
    lateinit var navController: NavController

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

        // Hide bottom bar & mini player on full-screen player screens
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isFullScreenPlayer = destination.id == R.id.nowPlayingFragment ||
                destination.id == R.id.onlinePlayerFragment
            binding.bottomNavigation.visibility = if (isFullScreenPlayer) View.GONE else View.VISIBLE
            updateMiniPlayerVisibility(isFullScreenPlayer)
        }

        // Mini player controls
        binding.miniPlayerContainer.setOnClickListener {
            if (navController.currentDestination?.id != R.id.nowPlayingFragment) {
                navController.navigate(R.id.nowPlayingFragment)
            }
        }
        binding.btnMiniPlayPause.setOnClickListener {
            viewModel.playerController.togglePlayPause()
        }
        binding.btnMiniNext.setOnClickListener {
            viewModel.playerController.skipNext()
        }

        observeStates()

        if (!PermissionHelper.hasAudioPermission(this)) {
            permissionLauncher.launch(PermissionHelper.requiredStartupPermissions())
        } else {
            viewModel.scanLocalMusic()
        }
    }

    fun enterYoutubePipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (navController.currentDestination?.id == R.id.onlinePlayerFragment &&
            viewModel.activeYoutubeTrack.value != null
        ) {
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
            binding.tvOfflineBanner.visibility = View.GONE
            binding.bottomNavigation.visibility = View.GONE
            binding.miniPlayerContainer.visibility = View.GONE
        } else {
            val isFullPlayer = navController.currentDestination?.id == R.id.nowPlayingFragment ||
                navController.currentDestination?.id == R.id.onlinePlayerFragment
            binding.bottomNavigation.visibility = if (isFullPlayer) View.GONE else View.VISIBLE
            updateMiniPlayerVisibility(isFullPlayer)
        }
    }

    fun handleTrackSelection(tracks: List<Track>, index: Int) {
        val selected = tracks.getOrNull(index) ?: return
        if (selected.source == TrackSource.YOUTUBE_OFFICIAL) {
            viewModel.setActiveYoutubeTrack(selected)
            navController.navigate(R.id.onlinePlayerFragment)
        } else {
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
                    viewModel.playerController.state.collect { state ->
                        val track = state.currentTrack
                        val isFullPlayer = navController.currentDestination?.id == R.id.nowPlayingFragment ||
                            navController.currentDestination?.id == R.id.onlinePlayerFragment
                        if (track != null) {
                            binding.tvMiniTitle.text = track.title
                            binding.tvMiniArtist.text = track.artist
                            binding.btnMiniPlayPause.setImageResource(
                                if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                            )
                            if (track.artworkUrl.isNotBlank()) {
                                Glide.with(this@MainActivity)
                                    .load(track.artworkUrl)
                                    .placeholder(R.drawable.ic_music_note)
                                    .centerCrop()
                                    .into(binding.ivMiniArt)
                            } else {
                                binding.ivMiniArt.setImageResource(R.drawable.ic_music_note)
                            }
                        }
                        updateMiniPlayerVisibility(isFullPlayer)
                    }
                }
            }
        }
    }

    private fun updateMiniPlayerVisibility(isFullScreenPlayer: Boolean) {
        val hasTrack = viewModel.playerController.state.value.currentTrack != null
        val inPip = viewModel.isInPipMode.value
        binding.miniPlayerContainer.visibility =
            if (!isFullScreenPlayer && !inPip && hasTrack) View.VISIBLE else View.GONE
    }
}
