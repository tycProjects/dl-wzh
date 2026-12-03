package com.modwanz.wanzify.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.LyricsResult
import com.modwanz.wanzify.databinding.BottomSheetLyricsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object LyricsBottomSheetHelper {

    data class PlaybackBridge(
        val positionMsFlow: StateFlow<Long>,
        val isPlayingFlow: StateFlow<Boolean>,
        val onPlayPause: () -> Unit,
        val onPrevious: () -> Unit,
        val onNext: () -> Unit,
        val onSeekToMs: (Long) -> Unit
    )

    fun show(
        context: Context,
        lifecycleScope: LifecycleCoroutineScope,
        track: Track,
        preloadedLyrics: LyricsResult? = null,
        startFullScreen: Boolean = false,
        playbackBridge: PlaybackBridge? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val b = BottomSheetLyricsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)

        val screenHeight = context.resources.displayMetrics.heightPixels
        var isFullScreen = startFullScreen

        fun applySheetHeight(full: Boolean) {
            isFullScreen = full
            val targetHeight = if (full) screenHeight else (screenHeight * 0.68).toInt()
            b.lyricsSheetRoot.layoutParams = b.lyricsSheetRoot.layoutParams.apply {
                height = targetHeight
            }
            dialog.behavior.peekHeight = targetHeight
            dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            dialog.behavior.skipCollapsed = full
        }

        applySheetHeight(startFullScreen)

        b.tvLyricsTrackTitle.text = track.title
        b.tvLyricsTrackArtist.text = track.artist
        b.btnCloseLyrics.setOnClickListener { dialog.dismiss() }
        b.btnToggleFullScreenLyrics.setOnClickListener {
            applySheetHeight(!isFullScreen)
        }

        val initialQuery = LyricsApiClient.cleanQuery(track.title, track.artist)
        b.etLyricsQuery.setText(initialQuery)

        val adapter = LyricsLineAdapter(compactMode = false) { targetMs ->
            playbackBridge?.onSeekToMs?.invoke(targetMs)
        }
        b.rvLyricsLines.layoutManager = LinearLayoutManager(context)
        b.rvLyricsLines.adapter = adapter
        b.rvLyricsLines.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    adapter.markUserScrolling()
                }
            }
        })

        var activeResult: LyricsResult? = null
        var syncJob: Job? = null

        fun renderResult(res: LyricsResult?, queryLabel: String) {
            activeResult = res
            b.progressLyrics.visibility = View.GONE
            if (res == null || res.lines.isEmpty()) {
                b.tvLyricsSyncBadge.visibility = View.GONE
                b.rvLyricsLines.visibility = View.GONE
                b.tvLyricsEmpty.visibility = View.VISIBLE
                b.tvLyricsEmpty.text = "Lyrics not found for "$queryLabel".

Tip: Edit the search bar above (e.g. Artist - Title) and tap Search."
            } else {
                b.tvLyricsEmpty.visibility = View.GONE
                b.rvLyricsLines.visibility = View.VISIBLE
                b.tvLyricsSyncBadge.visibility = View.VISIBLE
                b.tvLyricsSyncBadge.text = if (res.isSynced) "SYNCED" else "PLAIN"
                adapter.submitLyrics(res.lines, res.isSynced)

                if (res.isSynced && playbackBridge != null) {
                    val idx = res.findActiveIndex(playbackBridge.positionMsFlow.value)
                    if (idx >= 0) adapter.updateActiveIndex(idx, b.rvLyricsLines)
                }
            }
        }

        // Bind playback controls & live timestamp sync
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
                    }
                }
                launch {
                    playbackBridge.positionMsFlow.collect { posMs ->
                        val res = activeResult
                        if (res != null && res.isSynced) {
                            val idx = res.findActiveIndex(posMs)
                            if (idx >= 0) adapter.updateActiveIndex(idx, b.rvLyricsLines)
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
                val res = withContext(Dispatchers.IO) {
                    LyricsApiClient.fetchByManualQuery(query)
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
