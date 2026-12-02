package com.modwanz.wanzify.ui.nowplaying

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.databinding.BottomSheetQueueBinding
import com.modwanz.wanzify.databinding.FragmentNowPlayingBinding
import com.modwanz.wanzify.ui.common.LyricsBottomSheetHelper
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NowPlayingFragment : Fragment() {

    private var _binding: FragmentNowPlayingBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()
    private var isSeeking = false
    private var lastLyricsTrackId: String? = null
    private var loadedLyricsText: String? = null
    private var lyricsJob: Job? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNowPlayingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnPlayPause.setOnClickListener { viewModel.playerController.togglePlayPause() }
        binding.btnNext.setOnClickListener { viewModel.playerController.skipNext() }
        binding.btnPrevious.setOnClickListener { viewModel.playerController.skipPrevious() }
        binding.btnShuffle.setOnClickListener { viewModel.playerController.toggleShuffle() }
        binding.btnRepeat.setOnClickListener { viewModel.playerController.cycleRepeatMode() }
        binding.btnQueue.setOnClickListener { showQueueBottomSheet() }

        binding.btnFavorite.setOnClickListener {
            val current = viewModel.playerController.state.value.currentTrack ?: return@setOnClickListener
            viewModel.toggleFavorite(current) { isFav ->
                binding.btnFavorite.setImageResource(
                    if (isFav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
                )
            }
        }

        binding.btnAddToPlaylist.setOnClickListener {
            val current = viewModel.playerController.state.value.currentTrack ?: return@setOnClickListener
            TrackActionHelper.showAddToPlaylistDialog(requireContext(), current, viewModel)
        }

        val openLyrics = {
            val current = viewModel.playerController.state.value.currentTrack
            if (current != null) {
                LyricsBottomSheetHelper.show(
                    context = requireContext(),
                    lifecycleScope = viewLifecycleOwner.lifecycleScope,
                    track = current,
                    preloadedLyrics = loadedLyricsText
                )
            }
        }
        binding.btnLyricsNowPlaying.setOnClickListener { openLyrics() }
        binding.cardNowPlayingLyrics.setOnClickListener { openLyrics() }

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.tvCurrentTime.text = FormatUtils.formatDuration(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isSeeking = false
                seekBar?.let { viewModel.playerController.seekTo(it.progress.toLong()) }
            }
        })

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.playerController.state.collect { state ->
                    val track = state.currentTrack
                    if (track != null) {
                        binding.tvTrackTitle.text = track.title
                        binding.tvTrackArtist.text = track.artist
                        if (track.artworkUrl.isNotBlank()) {
                            Glide.with(this@NowPlayingFragment)
                                .load(track.artworkUrl)
                                .placeholder(R.drawable.ic_music_note)
                                .centerCrop()
                                .into(binding.ivCoverArt)
                        } else {
                            binding.ivCoverArt.setImageResource(R.drawable.ic_music_note)
                        }
                        val fav = viewModel.repository.isFavorite(track.id)
                        binding.btnFavorite.setImageResource(
                            if (fav) R.drawable.ic_favorite_filled else R.drawable.ic_favorite_border
                        )

                        if (lastLyricsTrackId != track.id) {
                            lastLyricsTrackId = track.id
                            autoLoadLyrics(track)
                        }
                    }

                    binding.btnPlayPause.setImageResource(
                        if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                    )

                    val activeColor = ContextCompat.getColor(requireContext(), R.color.accent_purple)
                    val inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_secondary)
                    binding.btnShuffle.setColorFilter(if (state.shuffleEnabled) activeColor else inactiveColor)

                    when (state.repeatMode) {
                        Player.REPEAT_MODE_ONE -> {
                            binding.btnRepeat.setImageResource(R.drawable.ic_repeat_one)
                            binding.btnRepeat.setColorFilter(activeColor)
                        }
                        Player.REPEAT_MODE_ALL -> {
                            binding.btnRepeat.setImageResource(R.drawable.ic_repeat)
                            binding.btnRepeat.setColorFilter(activeColor)
                        }
                        else -> {
                            binding.btnRepeat.setImageResource(R.drawable.ic_repeat)
                            binding.btnRepeat.setColorFilter(inactiveColor)
                        }
                    }

                    if (!isSeeking) {
                        val dur = state.durationMs.coerceAtLeast(1L).toInt()
                        binding.seekBar.max = dur
                        binding.seekBar.progress = state.positionMs.toInt().coerceIn(0, dur)
                        binding.tvCurrentTime.text = FormatUtils.formatDuration(state.positionMs)
                        binding.tvTotalTime.text = FormatUtils.formatDuration(state.durationMs)
                    }
                }
            }
        }
    }

    private fun autoLoadLyrics(track: Track) {
        lyricsJob?.cancel()
        loadedLyricsText = null
        binding.tvNowPlayingLyricsPreview.text = "Searching lyrics automatically..."
        lyricsJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                LyricsApiClient.fetchAutomaticLyrics(track)
            }
            loadedLyricsText = result
            if (_binding != null) {
                binding.tvNowPlayingLyricsPreview.text = result
                    ?: "Lyrics unavailable automatically. Tap here to search manually."
            }
        }
    }

    private fun showQueueBottomSheet() {
        val dialog = BottomSheetDialog(requireContext())
        val sheetBinding = BottomSheetQueueBinding.inflate(layoutInflater)
        dialog.setContentView(sheetBinding.root)

        val queue = viewModel.playerController.state.value.queue
        val adapter = TrackAdapter(
            onTrackClick = { _, index ->
                viewModel.playerController.playQueueIndex(index)
                dialog.dismiss()
            }
        )
        sheetBinding.rvQueue.layoutManager = LinearLayoutManager(requireContext())
        sheetBinding.rvQueue.adapter = adapter
        adapter.submitList(queue)
        dialog.show()
    }

    override fun onDestroyView() {
        lyricsJob?.cancel()
        super.onDestroyView()
        _binding = null
    }
}
