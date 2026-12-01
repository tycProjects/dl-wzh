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
import java.io.File

object LyricsBottomSheetHelper {

    fun show(
        context: Context,
        lifecycleScope: LifecycleCoroutineScope,
        track: Track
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

        fun fetchLyrics(query: String, checkLocalLrc: Boolean) {
            b.progressLyrics.visibility = View.VISIBLE
            b.tvLyricsBody.text = ""

            lifecycleScope.launch {
                val resultText = withContext(Dispatchers.IO) {
                    // 1. Check local .lrc file if playing a file path
                    if (checkLocalLrc && track.mediaUri.startsWith("/")) {
                        val lrcFile = File(track.mediaUri.substringBeforeLast('.') + ".lrc")
                        if (lrcFile.exists()) {
                            return@withContext LyricsApiClient.stripTimestamps(lrcFile.readText())
                        }
                    }

                    // 2. Query LRCLIB open lyrics API
                    runCatching {
                        val list = LyricsApiClient.service.searchLyrics(query)
                        val best = list.firstOrNull { !it.plainLyrics.isNullOrBlank() || !it.syncedLyrics.isNullOrBlank() }
                        when {
                            best == null -> """Lyrics not found for "$query".

Try editing the song title in the search bar above."""
                            !best.plainLyrics.isNullOrBlank() -> best.plainLyrics
                            !best.syncedLyrics.isNullOrBlank() -> LyricsApiClient.stripTimestamps(best.syncedLyrics)
                            else -> "Instrumental / No lyrics available."
                        }
                    }.getOrElse {
                        "Unable to load lyrics right now. Check your internet connection and try again."
                    }
                }

                b.progressLyrics.visibility = View.GONE
                b.tvLyricsBody.text = resultText
            }
        }

        b.btnSearchLyrics.setOnClickListener {
            val q = b.etLyricsQuery.text.toString().trim()
            if (q.isNotEmpty()) fetchLyrics(q, checkLocalLrc = false)
        }

        b.etLyricsQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                val q = b.etLyricsQuery.text.toString().trim()
                if (q.isNotEmpty()) fetchLyrics(q, checkLocalLrc = false)
                true
            } else false
        }

        fetchLyrics(initialQuery, checkLocalLrc = true)
        dialog.show()
    }
}
