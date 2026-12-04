package com.modwanz.wanzify.ui.lyrics

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.LyricsResult
import com.modwanz.wanzify.databinding.FragmentLyricsBinding
import com.modwanz.wanzify.ui.common.LyricsLineAdapter
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.main.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

class LyricsFragment : Fragment() {

    private var _binding: FragmentLyricsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()

    private lateinit var adapter: LyricsLineAdapter
    private var currentTrackId: String? = null
    private var activeResult: LyricsResult? = null
    private var lastSyncedPosMs: Long = -1L
    private var isFullScreen: Boolean = false
    private var fontScale: Float = 1.0f
    private var heightMode: Int = 1 // 0=Top/Compact, 1=Mid/Standard, 2=Low/Tall
    private var manualOffsetMs: Long = 0L

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentLyricsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        fontScale = viewModel.prefs.getLyricsFontScale()
        heightMode = viewModel.prefs.getLyricsHeightMode()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.ivFragLyricsArtBlur.setRenderEffect(
                RenderEffect.createBlurEffect(42f, 42f, Shader.TileMode.CLAMP)
            )
        }

        adapter = LyricsLineAdapter(compactMode = false) { targetMs ->
            val autoOffset = computeAutoIntroOffsetMs(activeResult)
            val seekTarget = (targetMs + autoOffset - manualOffsetMs).coerceAtLeast(0L)
            val main = activity as? MainActivity
            if (isUsingYoutubeSource()) {
                main?.seekYoutubeToMs(seekTarget)
            } else {
                viewModel.playerController.seekTo(seekTarget)
            }
            adapter.updatePlaybackPosition(targetMs, binding.rvFragLyricsLines, forceScroll = true)
        }
        adapter.setFontScale(fontScale)

        binding.rvFragLyricsLines.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFragLyricsLines.itemAnimator = null
        binding.rvFragLyricsLines.adapter = adapter
        binding.rvFragLyricsLines.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    adapter.markUserScrolling()
                }
            }
        })

        applyHeightMode(heightMode)

        binding.btnLyricsSizeDown.setOnClickListener {
            fontScale = (fontScale - 0.1f).coerceIn(0.8f, 1.45f)
            viewModel.prefs.setLyricsFontScale(fontScale)
            adapter.setFontScale(fontScale)
        }

        binding.btnLyricsSizeUp.setOnClickListener {
            fontScale = (fontScale + 0.1f).coerceIn(0.8f, 1.45f)
            viewModel.prefs.setLyricsFontScale(fontScale)
            adapter.setFontScale(fontScale)
        }

        binding.btnLyricsHeightMode.setOnClickListener {
            heightMode = (heightMode + 1) % 3
            viewModel.prefs.setLyricsHeightMode(heightMode)
            applyHeightMode(heightMode)
        }

        binding.btnFragLyricsFullScreen.setOnClickListener {
            isFullScreen = !isFullScreen
            binding.layoutFragLyricsSearch.visibility = if (isFullScreen) View.GONE else View.VISIBLE
            (activity as? MainActivity)?.setImmersiveLyricsFullscreen(isFullScreen)
        }

        binding.btnFragOffsetMinus.setOnClickListener {
            manualOffsetMs = (manualOffsetMs - 500L).coerceIn(-60_000L, 60_000L)
            currentTrackId?.let { viewModel.prefs.setLyricOffsetMs(it, manualOffsetMs) }
            updateOffsetLabel()
            val posMs = if (isUsingYoutubeSource()) viewModel.youtubePositionMs.value else viewModel.playerController.state.value.positionMs
            syncLyricsToPosition(posMs, forceScroll = true)
        }

        binding.btnFragOffsetPlus.setOnClickListener {
            manualOffsetMs = (manualOffsetMs + 500L).coerceIn(-60_000L, 60_000L)
            currentTrackId?.let { viewModel.prefs.setLyricOffsetMs(it, manualOffsetMs) }
            updateOffsetLabel()
            val posMs = if (isUsingYoutubeSource()) viewModel.youtubePositionMs.value else viewModel.playerController.state.value.positionMs
            syncLyricsToPosition(posMs, forceScroll = true)
        }

        binding.tvFragOffsetLabel.setOnClickListener {
            manualOffsetMs = 0L
            currentTrackId?.let { viewModel.prefs.setLyricOffsetMs(it, 0L) }
            updateOffsetLabel()
            val posMs = if (isUsingYoutubeSource()) viewModel.youtubePositionMs.value else viewModel.playerController.state.value.positionMs
            syncLyricsToPosition(posMs, forceScroll = true)
        }

        binding.btnFragSearchLyrics.setOnClickListener {
            val q = binding.etFragLyricsQuery.text.toString().trim()
            if (q.isNotEmpty()) fetchManual(q)
        }

        binding.etFragLyricsQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val q = binding.etFragLyricsQuery.text.toString().trim()
                if (q.isNotEmpty()) fetchManual(q)
                true
            } else false
        }

        binding.btnFragLyricsPlayPause.setOnClickListener {
            val main = activity as? MainActivity
            if (isUsingYoutubeSource()) {
                main?.triggerYoutubePlayPause()
            } else {
                viewModel.playerController.togglePlayPause()
            }
        }

        binding.btnFragLyricsPrev.setOnClickListener {
            val main = activity as? MainActivity
            if (isUsingYoutubeSource()) {
                main?.triggerYoutubePrevious()
            } else {
                viewModel.playerController.skipPrevious()
            }
        }

        binding.btnFragLyricsNext.setOnClickListener {
            val main = activity as? MainActivity
            if (isUsingYoutubeSource()) {
                main?.triggerYoutubeNext()
            } else {
                viewModel.playerController.skipNext()
            }
        }

        observePlaybackAndLyrics()
    }

    private fun applyHeightMode(mode: Int) {
        val d = resources.displayMetrics.density
        when (mode) {
            0 -> {
                binding.btnLyricsHeightMode.text = "Top"
                binding.rvFragLyricsLines.setPadding(0, (12 * d).toInt(), 0, (120 * d).toInt())
            }
            1 -> {
                binding.btnLyricsHeightMode.text = "Mid"
                binding.rvFragLyricsLines.setPadding(0, (44 * d).toInt(), 0, (96 * d).toInt())
            }
            else -> {
                binding.btnLyricsHeightMode.text = "Low"
                binding.rvFragLyricsLines.setPadding(0, (108 * d).toInt(), 0, (64 * d).toInt())
            }
        }
    }

    private fun isUsingYoutubeSource(): Boolean {
        val ytTrack = viewModel.activeYoutubeTrack.value
        val localTrack = viewModel.playerController.state.value.currentTrack
        return ytTrack != null && (viewModel.youtubeIsPlaying.value || localTrack == null)
    }

    private fun resolveActiveTrack(): Track? {
        return if (isUsingYoutubeSource()) {
            viewModel.activeYoutubeTrack.value
        } else {
            viewModel.playerController.state.value.currentTrack ?: viewModel.activeYoutubeTrack.value
        }
    }

    private fun observePlaybackAndLyrics() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.activeYoutubeTrack.collect {
                        bindActiveTrackIfChanged()
                    }
                }
                launch {
                    viewModel.currentYoutubeLyrics.collect { res ->
                        if (isUsingYoutubeSource() && res != null) {
                            val track = viewModel.activeYoutubeTrack.value
                            if (track != null) {
                                applyUniqueSongVisuals(track)
                                currentTrackId = track.id
                                binding.tvFragLyricsTitle.text = track.title
                                binding.tvFragLyricsArtist.text = track.artist
                                binding.layoutFragLyricsControls.visibility = View.VISIBLE
                                renderResult(res, LyricsApiClient.cleanQuery(track.title, track.artist))
                            }
                        }
                    }
                }
                launch {
                    viewModel.youtubeIsPlaying.collect { playing ->
                        if (isUsingYoutubeSource()) {
                            binding.btnFragLyricsPlayPause.setImageResource(
                                if (playing) R.drawable.ic_pause else R.drawable.ic_play
                            )
                            adapter.setPlaying(playing)
                            binding.lyricsDynamicBg.setPlaying(playing)
                        }
                    }
                }
                launch {
                    viewModel.youtubePositionMs.collect { posMs ->
                        if (isUsingYoutubeSource()) {
                            syncLyricsToPosition(posMs)
                        }
                    }
                }
                launch {
                    viewModel.playerController.state.collect { st ->
                        if (!isUsingYoutubeSource()) {
                            bindActiveTrackIfChanged()
                            binding.btnFragLyricsPlayPause.setImageResource(
                                if (st.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                            )
                            adapter.setPlaying(st.isPlaying)
                            binding.lyricsDynamicBg.setPlaying(st.isPlaying)
                            syncLyricsToPosition(st.positionMs)
                        }
                    }
                }
            }
        }
    }

    private fun applyUniqueSongVisuals(track: Track) {
        val accentColor = binding.lyricsDynamicBg.applyTrack(track.id, track.title, track.artist)
        adapter.setAccentColor(accentColor)
        if (track.artworkUrl.isNotBlank()) {
            Glide.with(this)
                .load(track.artworkUrl)
                .centerCrop()
                .into(binding.ivFragLyricsArtBlur)
        } else {
            binding.ivFragLyricsArtBlur.setImageDrawable(null)
        }
    }

    private fun computeAutoIntroOffsetMs(res: LyricsResult?): Long {
        if (res == null || !res.isSynced || res.sourceDurationMs <= 0L) return 0L
        val liveDur = if (isUsingYoutubeSource()) {
            viewModel.youtubeDurationMs.value.takeIf { it > 0L } ?: (resolveActiveTrack()?.durationMs ?: 0L)
        } else {
            viewModel.playerController.state.value.durationMs.takeIf { it > 0L } ?: (resolveActiveTrack()?.durationMs ?: 0L)
        }
        return if (liveDur > res.sourceDurationMs + 3000L && liveDur - res.sourceDurationMs <= 60_000L) {
            liveDur - res.sourceDurationMs
        } else 0L
    }

    private fun updateOffsetLabel() {
        val autoMs = computeAutoIntroOffsetMs(activeResult)
        val totalSec = (manualOffsetMs - autoMs) / 1000.0
        binding.tvFragOffsetLabel.text = if (manualOffsetMs == 0L && autoMs == 0L) {
            "Sync: Auto"
        } else if (manualOffsetMs == 0L && autoMs > 0L) {
            String.format(Locale.US, "Auto -%.1fs", autoMs / 1000.0)
        } else {
            String.format(Locale.US, "Sync: %+.1fs", totalSec)
        }
    }

    private fun syncLyricsToPosition(posMs: Long, forceScroll: Boolean = false) {
        val res = activeResult ?: return
        if (!res.isSynced) return
        val jumped = forceScroll || (lastSyncedPosMs >= 0L && abs(posMs - lastSyncedPosMs) > 2500L)
        lastSyncedPosMs = posMs
        val introOffsetMs = computeAutoIntroOffsetMs(res)
        adapter.updatePlaybackPosition((posMs - introOffsetMs + manualOffsetMs).coerceAtLeast(0L), binding.rvFragLyricsLines, forceScroll = jumped)
    }

    private fun bindActiveTrackIfChanged() {
        val track = resolveActiveTrack()
        if (track == null) {
            currentTrackId = null
            binding.tvFragLyricsTitle.text = "Lyrics"
            binding.tvFragLyricsArtist.text = "Play any song or search lyrics below"
            binding.layoutFragLyricsControls.visibility = View.GONE
            if (activeResult == null) {
                renderResult(null, "")
            }
            return
        }

        binding.layoutFragLyricsControls.visibility = View.VISIBLE
        if (track.id == currentTrackId) return
        currentTrackId = track.id
        manualOffsetMs = viewModel.prefs.getLyricOffsetMs(track.id)
        lastSyncedPosMs = -1L

        applyUniqueSongVisuals(track)

        binding.tvFragLyricsTitle.text = track.title
        binding.tvFragLyricsArtist.text = track.artist
        val query = LyricsApiClient.cleanQuery(track.title, track.artist)
        binding.etFragLyricsQuery.setText(query)

        val preloaded = if (isUsingYoutubeSource()) viewModel.currentYoutubeLyrics.value else null
        val cached = preloaded ?: LyricsApiClient.getCached(track.id)
        if (cached != null) {
            renderResult(cached, query)
            return
        }

        binding.progressFragLyrics.visibility = View.VISIBLE
        binding.rvFragLyricsLines.visibility = View.GONE
        binding.tvFragLyricsEmpty.visibility = View.GONE
        viewLifecycleOwner.lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                LyricsApiClient.fetchAutomaticLyrics(track)
            }
            if (_binding != null && currentTrackId == track.id) {
                renderResult(res, query)
            }
        }
    }

    private fun fetchManual(query: String) {
        binding.progressFragLyrics.visibility = View.VISIBLE
        binding.rvFragLyricsLines.visibility = View.GONE
        binding.tvFragLyricsEmpty.visibility = View.GONE
        val accent = binding.lyricsDynamicBg.applyTrack("manual_$query", query, "")
        adapter.setAccentColor(accent)
        viewLifecycleOwner.lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                LyricsApiClient.fetchByManualQuery(query)
            }
            if (_binding != null) {
                renderResult(res, query)
            }
        }
    }

    private fun renderResult(res: LyricsResult?, queryLabel: String) {
        activeResult = res
        binding.progressFragLyrics.visibility = View.GONE
        if (res == null || res.lines.isEmpty()) {
            binding.tvFragLyricsBadge.visibility = View.GONE
            binding.layoutFragSyncOffset.visibility = View.GONE
            binding.rvFragLyricsLines.visibility = View.GONE
            binding.tvFragLyricsEmpty.visibility = View.VISIBLE
            binding.tvFragLyricsEmpty.text = if (queryLabel.isBlank()) {
                "No song is currently playing.\n\nPlay a track or type Artist - Song Title above to load synchronized lyrics."
            } else {
                "Lyrics not found for \"$queryLabel\".\n\nTip: Edit the search bar above (e.g. Artist - Title) and tap Search."
            }
        } else {
            binding.tvFragLyricsEmpty.visibility = View.GONE
            binding.rvFragLyricsLines.visibility = View.VISIBLE
            binding.tvFragLyricsBadge.visibility = View.VISIBLE
            binding.tvFragLyricsBadge.text = if (res.isSynced) "SYNCED" else "PLAIN"
            binding.layoutFragSyncOffset.visibility = if (res.isSynced) View.VISIBLE else View.GONE
            updateOffsetLabel()
            adapter.submitLyrics(res.lines, res.isSynced)
            val isPlayingNow = if (isUsingYoutubeSource()) {
                viewModel.youtubeIsPlaying.value
            } else {
                viewModel.playerController.state.value.isPlaying
            }
            adapter.setPlaying(isPlayingNow)
            binding.lyricsDynamicBg.setPlaying(isPlayingNow)

            if (res.isSynced) {
                val posMs = if (isUsingYoutubeSource()) {
                    viewModel.youtubePositionMs.value
                } else {
                    viewModel.playerController.state.value.positionMs
                }
                syncLyricsToPosition(posMs, forceScroll = true)
            }
        }
    }

    override fun onDestroyView() {
        if (isFullScreen) {
            (activity as? MainActivity)?.setImmersiveLyricsFullscreen(false)
        }
        super.onDestroyView()
        _binding = null
    }
}
