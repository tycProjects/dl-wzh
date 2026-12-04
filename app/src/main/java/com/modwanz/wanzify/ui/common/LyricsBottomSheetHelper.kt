package com.modwanz.wanzify.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.local.PrefsManager
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.LyricsResult
import com.modwanz.wanzify.databinding.BottomSheetLyricsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

object LyricsBottomSheetHelper {

    data class PlaybackBridge(
        val positionMsFlow: StateFlow<Long>,
        val isPlayingFlow: StateFlow<Boolean>,
        val onPlayPause: () -> Unit,
        val onPrevious: () -> Unit,
        val onNext: () -> Unit,
        val onSeekToMs: (Long) -> Unit,
        val durationMsFlow: StateFlow<Long>? = null
    )

    fun show(
        context: Context,
        lifecycleScope: LifecycleCoroutineScope,
        track: Track?,
        preloadedLyrics: LyricsResult? = null,
        startFullScreen: Boolean = false,
        playbackBridge: PlaybackBridge? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val b = BottomSheetLyricsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)

        val prefs = PrefsManager(context.applicationContext)
        val trackId = track?.id.orEmpty()
        var manualOffsetMs = prefs.getLyricOffsetMs(trackId)

        val screenHeight = context.resources.displayMetrics.heightPixels
        var isFullScreen = startFullScreen

        fun applySheetHeight(full: Boolean) {
            isFullScreen = full
            val targetHeight = if (full) screenHeight else (screenHeight * 0.72).toInt()
            b.lyricsSheetRoot.layoutParams = b.lyricsSheetRoot.layoutParams.apply {
                height = targetHeight
            }
            dialog.behavior.peekHeight = targetHeight
            dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            dialog.behavior.skipCollapsed = full
        }

        applySheetHeight(startFullScreen)

        b.tvLyricsTrackTitle.text = track?.title ?: "Search Lyrics"
        b.tvLyricsTrackArtist.text = track?.artist ?: "Play any song or search lyrics below"
        b.btnCloseLyrics.setOnClickListener { dialog.dismiss() }
        b.btnToggleFullScreenLyrics.setOnClickListener {
            applySheetHeight(!isFullScreen)
        }

        val initialQuery = if (track != null) LyricsApiClient.cleanQuery(track.title, track.artist) else ""
        b.etLyricsQuery.setText(initialQuery)

        var activeResult: LyricsResult? = null
        var syncJob: Job? = null

        fun computeEffectiveIntroOffsetMs(res: LyricsResult?): Long {
            if (res == null || !res.isSynced || res.sourceDurationMs <= 0L) return 0L
            val liveDur = playbackBridge?.durationMsFlow?.value ?: 0L
            val actualDur = if (liveDur > 0L) liveDur else (track?.durationMs ?: 0L)
            return if (actualDur > res.sourceDurationMs + 3000L && actualDur - res.sourceDurationMs <= 60_000L) {
                actualDur - res.sourceDurationMs
            } else 0L
        }

        fun updateOffsetLabel() {
            val autoMs = computeEffectiveIntroOffsetMs(activeResult)
            val totalSec = (manualOffsetMs - autoMs) / 1000.0
            b.tvSheetOffsetLabel.text = if (manualOffsetMs == 0L && autoMs == 0L) {
                "Sync: Auto"
            } else if (manualOffsetMs == 0L && autoMs > 0L) {
                String.format(Locale.US, "Auto -%.1fs", autoMs / 1000.0)
            } else {
                String.format(Locale.US, "Sync: %+.1fs", totalSec)
            }
        }

        lateinit var adapter: LyricsLineAdapter
        adapter = LyricsLineAdapter(compactMode = false) { targetMs ->
            val autoOffset = computeEffectiveIntroOffsetMs(activeResult)
            val seekTarget = (targetMs + autoOffset - manualOffsetMs).coerceAtLeast(0L)
            playbackBridge?.onSeekToMs?.invoke(seekTarget)
            adapter.updatePlaybackPosition(targetMs, b.rvLyricsLines, forceScroll = true)
        }
        b.rvLyricsLines.layoutManager = LinearLayoutManager(context)
        b.rvLyricsLines.itemAnimator = null
        b.rvLyricsLines.adapter = adapter
        b.rvLyricsLines.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    adapter.markUserScrolling()
                }
            }
        })

        fun applyPositionNow(posMs: Long, forceScroll: Boolean) {
            val res = activeResult ?: return
            if (!res.isSynced) return
            val autoIntroOffset = computeEffectiveIntroOffsetMs(res)
            val adjustedPos = (posMs - autoIntroOffset + manualOffsetMs).coerceAtLeast(0L)
            adapter.updatePlaybackPosition(adjustedPos, b.rvLyricsLines, forceScroll = forceScroll)
        }

        b.btnSheetOffsetMinus.setOnClickListener {
            manualOffsetMs = (manualOffsetMs - 500L).coerceIn(-60_000L, 60_000L)
            prefs.setLyricOffsetMs(trackId, manualOffsetMs)
            updateOffsetLabel()
            playbackBridge?.let { applyPositionNow(it.positionMsFlow.value, forceScroll = true) }
        }

        b.btnSheetOffsetPlus.setOnClickListener {
            manualOffsetMs = (manualOffsetMs + 500L).coerceIn(-60_000L, 60_000L)
            prefs.setLyricOffsetMs(trackId, manualOffsetMs)
            updateOffsetLabel()
            playbackBridge?.let { applyPositionNow(it.positionMsFlow.value, forceScroll = true) }
        }

        b.tvSheetOffsetLabel.setOnClickListener {
            manualOffsetMs = 0L
            prefs.setLyricOffsetMs(trackId, 0L)
            updateOffsetLabel()
            playbackBridge?.let { applyPositionNow(it.positionMsFlow.value, forceScroll = true) }
        }

        fun renderResult(res: LyricsResult?, queryLabel: String) {
            activeResult = res
            b.progressLyrics.visibility = View.GONE
            if (res == null || res.lines.isEmpty()) {
                b.tvLyricsSyncBadge.visibility = View.GONE
                b.layoutLyricsSyncOffset.visibility = View.GONE
                b.rvLyricsLines.visibility = View.GONE
                b.tvLyricsEmpty.visibility = View.VISIBLE
                b.tvLyricsEmpty.text = if (queryLabel.isBlank()) {
                    "No song is currently playing.\n\nType Artist - Song Title in the search bar above to view synced lyrics."
                } else {
                    "Lyrics not found for \"$queryLabel\".\n\nTip: Edit the search bar above (e.g. Artist - Title) and tap Search."
                }
            } else {
                b.tvLyricsEmpty.visibility = View.GONE
                b.rvLyricsLines.visibility = View.VISIBLE
                b.tvLyricsSyncBadge.visibility = View.VISIBLE
                b.tvLyricsSyncBadge.text = if (res.isSynced) "SYNCED" else "PLAIN"
                b.layoutLyricsSyncOffset.visibility = if (res.isSynced && playbackBridge != null) View.VISIBLE else View.GONE
                updateOffsetLabel()

                adapter.submitLyrics(res.lines, res.isSynced)
                adapter.setPlaying(playbackBridge?.isPlayingFlow?.value ?: false)

                if (res.isSynced && playbackBridge != null) {
                    applyPositionNow(playbackBridge.positionMsFlow.value, forceScroll = true)
                }
            }
        }

        if (playbackBridge != null) {
            b.layoutLyricsPlaybackControls.visibility = View.VISIBLE
            b.btnLyricsPlayPause.setOnClickListener { playbackBridge.onPlayPause() }
            b.btnLyricsPrev.setOnClickListener { playbackBridge.onPrevious() }
            b.btnLyricsNext.setOnClickListener { playbackBridge.onNext() }

            syncJob = lifecycleScope.launch {
                launch {
                    playbackBridge.isPlayingFlow.collect { playing ->
                        b.btnLyricsPlayPause.setImageResource(
                            if (playing) R.drawable.ic_pause else R.drawable.ic_play
                        )
                        adapter.setPlaying(playing)
                    }
                }
                launch {
                    var lastPosMs = -1L
                    playbackBridge.positionMsFlow.collect { posMs ->
                        val res = activeResult
                        if (res != null && res.isSynced) {
                            val jumped = lastPosMs >= 0L && kotlin.math.abs(posMs - lastPosMs) > 2500L
                            lastPosMs = posMs
                            applyPositionNow(posMs, forceScroll = jumped)
                        }
                    }
                }
            }
        } else {
            b.layoutLyricsPlaybackControls.visibility = View.GONE
        }

        dialog.setOnDismissListener {
            syncJob?.cancel()
        }

        fun fetchAutomatic() {
            if (track == null) {
                renderResult(null, "")
                return
            }
            val cached = preloadedLyrics ?: LyricsApiClient.getCached(track.id)
            if (cached != null) {
                renderResult(cached, initialQuery)
                return
            }
            b.progressLyrics.visibility = View.VISIBLE
            b.rvLyricsLines.visibility = View.GONE
            b.tvLyricsEmpty.visibility = View.GONE
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    LyricsApiClient.fetchAutomaticLyrics(track)
                }
                renderResult(res, initialQuery)
            }
        }

        fun fetchManual(query: String) {
            b.progressLyrics.visibility = View.VISIBLE
            b.rvLyricsLines.visibility = View.GONE
            b.tvLyricsEmpty.visibility = View.GONE
            lifecycleScope.launch {
                val dur = playbackBridge?.durationMsFlow?.value ?: track?.durationMs ?: 0L
                val res = withContext(Dispatchers.IO) {
                    LyricsApiClient.fetchByManualQuery(query, targetDurationMs = dur)
                }
                renderResult(res, query)
            }
        }

        b.btnSearchLyrics.setOnClickListener {
            val q = b.etLyricsQuery.text.toString().trim()
            if (q.isNotEmpty()) fetchManual(q)
        }

        b.etLyricsQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val q = b.etLyricsQuery.text.toString().trim()
                if (q.isNotEmpty()) fetchManual(q)
                true
            } else false
        }

        fetchAutomatic()
        dialog.show()
    }
}
