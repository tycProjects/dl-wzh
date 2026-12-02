package com.modwanz.wanzify.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.lifecycle.LifecycleCoroutineScope
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.databinding.BottomSheetLyricsBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object LyricsBottomSheetHelper {

    fun show(
        context: Context,
        lifecycleScope: LifecycleCoroutineScope,
        track: Track,
        preloadedLyrics: String? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val b = BottomSheetLyricsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED

        b.tvLyricsTrackTitle.text = track.title
        b.tvLyricsTrackArtist.text = track.artist
        b.btnCloseLyrics.setOnClickListener { dialog.dismiss() }

        val initialQuery = LyricsApiClient.cleanQuery(track.title, track.artist)
        b.etLyricsQuery.setText(initialQuery)

        fun renderOrFetchAutomatic() {
            val cached = preloadedLyrics ?: LyricsApiClient.getCached(track.id)
            if (!cached.isNullOrBlank()) {
                b.progressLyrics.visibility = View.GONE
                b.tvLyricsBody.text = cached
                return
            }

            b.progressLyrics.visibility = View.VISIBLE
            b.tvLyricsBody.text = ""
            lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) {
                    LyricsApiClient.fetchAutomaticLyrics(track)
                }
                b.progressLyrics.visibility = View.GONE
                b.tvLyricsBody.text = result
                    ?: "Lyrics not found automatically for \"$initialQuery\".\nTip: Edit the song title above (e.g. Artist - Title) and tap Search."
            }
        }

        fun fetchManual(query: String) {
            b.progressLyrics.visibility = View.VISIBLE
            b.tvLyricsBody.text = ""
            lifecycleScope.launch {
                val result = withContext(Dispatchers.IO) {
                    LyricsApiClient.fetchByManualQuery(query)
                }
                b.progressLyrics.visibility = View.GONE
                b.tvLyricsBody.text = result
                    ?: "No lyrics matched \"$query\". Try using just the song title."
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

        renderOrFetchAutomatic()
        dialog.show()
    }
}