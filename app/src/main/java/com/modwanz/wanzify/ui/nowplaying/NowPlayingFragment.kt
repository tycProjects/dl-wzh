package com.modwanz.wanzify.ui.nowplaying

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.Player
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.LyricsResult
import com.modwanz.wanzify.databinding.BottomSheetQueueBinding
import com.modwanz.wanzify.databinding.FragmentNowPlayingBinding
import com.modwanz.wanzify.ui.common.DownloadOptionsBottomSheet
import com.modwanz.wanzify.ui.common.LyricsBottomSheetHelper
import com.modwanz.wanzify.ui.common.LyricsLineAdapter
import com.modwanz.wanzify.ui.common.TrackActionHelper
import com.modwanz.wanzify.ui.common.TrackAdapter
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NowPlayingFragment : Fragment() {

    private var _binding: FragmentNowPlayingBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()
    private var isSeeking = false
    private var lastLyricsTrackId: String? = null
    private var loadedLyricsResult: LyricsResult? = null
    private var lyricsJob: Job? = null

    private lateinit var inlineLyricsAdapter: LyricsLineAdapter
    private val localPosFlow = MutableStateFlow(0L)
    private val localPlayingFlow = MutableStateFlow(false)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentNowPlayingBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnPlayPause.setOnClickListener { viewModel.playerController.togglePlayPause() }
        binding.btnNext.setOnClickListener {
            if (!viewModel.playerController.skipNext()) {
                Toast.makeText(requireContext(), "End of queue", Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnPrevious.setOnClickListener {
            if (!viewModel.playerController.skipPrevious()) {
                Toast.makeText(requireContext(), "Start of queue", Toast.LENGTH_SHORT).show()
            }
        }
        binding.btnShuffle.setOnClickListener { viewModel.playerController.toggleShuffle() }
        binding.btnRepeat.setOnClickListener { viewModel.playerController.cycleRepeatMode() }
        binding.btnQueue.setOnClickListener { showQueueBottomSheet() }

        binding.btnNpDownload.setOnClickListener {
            val current = viewModel.playerController.state.value.currentTrack ?: return@setOnClickListener
            DownloadOptionsBottomSheet.show(
                context = requireContext(),
                lifecycleScope = viewLifecycleOwner.lifecycleScope,
                track = current,
                viewModel = viewModel,
                onOpenDownloadManager = {
                    findNavController().navigate(R.id.downloadManagerFragment)
                }
            )
        }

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

        // Inline Synchronized Lyrics RecyclerView
        inlineLyricsAdapter = LyricsLineAdapter(compactMode = true) { targetMs ->
            viewModel.playerController.seekTo(targetMs)
        }
        binding.rvNpInlineLyrics.layoutManager = LinearLayoutManager(requireContext())
        binding.rvNpInlineLyrics.itemAnimator = null
        binding.rvNpInlineLyrics.adapter = inlineLyricsAdapter
        binding.rvNpInlineLyrics.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    inlineLyricsAdapter.markUserScrolling()
                }
            }
        })

        // Drag-to-resize handle for NowPlaying Lyrics card
        val density = resources.displayMetrics.density
        val minHeightPx = (110 * density).toInt()
        val maxHeightPx = (420 * density).toInt()
        var startY = 0f
        var startHeight = 0
        binding.npLyricsResizeHandle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.rawY
                    startHeight = binding.rvNpInlineLyrics.layoutParams.height
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val delta = (event.rawY - startY).toInt()
                    val newHeight = (startHeight + delta).coerceIn(minHeightPx, maxHeightPx)
                    val lp = binding.rvNpInlineLyrics.layoutParams
                    lp.height = newHeight
                    binding.rvNpInlineLyrics.layoutParams = lp
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }

        binding.btnLyricsNowPlaying.setOnClickListener {
            val current = viewModel.playerController.state.value.currentTrack ?: return@setOnClickListener
            LyricsBottomSheetHelper.show(
                context = requireContext(),
                lifecycleScope = viewLifecycleOwner.lifecycleScope,
                track = current,
                preloadedLyrics = loadedLyricsResult,
                startFullScreen = true,
                playbackBridge = LyricsBottomSheetHelper.PlaybackBridge(
                    positionMsFlow = localPosFlow,
                    isPlayingFlow = localPlayingFlow,
                    onPlayPause = { viewModel.playerController.togglePlayPause() },
                    onPrevious = { viewModel.playerController.skipPrevious() },
                    onNext = { viewModel.playerController.skipNext() },
                    onSeekToMs = { ms -> viewModel.playerController.seekTo(ms) }
                )
            )
        }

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
                    localPosFlow.value = state.positionMs
                    localPlayingFlow.value = state.isPlaying
                        inlineLyricsAdapter.setPlaying(state.isPlaying)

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

                        val res = loadedLyricsResult
                        if (res != null && res.isSynced) {
                            val idx = res.findActiveIndex(state.positionMs)
                            if (idx >= 0) {
                                inlineLyricsAdapter.updatePlaybackPosition(state.positionMs, binding.rvNpInlineLyrics)
                            }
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
        loadedLyricsResult = null
        binding.tvNpLyricsModeBadge.visibility = View.GONE
        binding.rvNpInlineLyrics.visibility = View.GONE
        binding.tvNowPlayingLyricsPreview.visibility = View.VISIBLE
        binding.tvNowPlayingLyricsPreview.text = "Searching lyrics automatically..."

        lyricsJob = viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                LyricsApiClient.fetchAutomaticLyrics(track)
            }
            loadedLyricsResult = result
            if (_binding != null) {
                if (result == null || result.lines.isEmpty()) {
                    binding.tvNpLyricsModeBadge.visibility = View.GONE
                    binding.rvNpInlineLyrics.visibility = View.GONE
                    binding.tvNowPlayingLyricsPreview.visibility = View.VISIBLE
                    binding.tvNowPlayingLyricsPreview.text = "Lyrics unavailable automatically. Tap Full Screen to search manually."
                } else {
                    binding.tvNowPlayingLyricsPreview.visibility = View.GONE
                    binding.rvNpInlineLyrics.visibility = View.VISIBLE
                    binding.tvNpLyricsModeBadge.visibility = View.VISIBLE
                    binding.tvNpLyricsModeBadge.text = if (result.isSynced) "SYNCED" else "PLAIN"
                    inlineLyricsAdapter.submitLyrics(result.lines, result.isSynced)
                }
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
