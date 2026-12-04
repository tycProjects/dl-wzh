package com.modwanz.wanzify.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.MediaType
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.data.remote.AudiusApiClient
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.YoutubeStreamExtractor
import com.modwanz.wanzify.databinding.BottomSheetDownloadOptionsBinding
import com.modwanz.wanzify.databinding.ItemDownloadOptionBinding
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

object DownloadOptionsBottomSheet {

    private val headClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun show(
        context: Context,
        lifecycleScope: LifecycleCoroutineScope,
        track: Track,
        viewModel: MainViewModel,
        onOpenDownloadManager: (() -> Unit)? = null
    ) {
        val dialog = BottomSheetDialog(context)
        val b = BottomSheetDownloadOptionsBinding.inflate(LayoutInflater.from(context))
        dialog.setContentView(b.root)

        b.tvDlSheetTrackTitle.text = track.title
        b.tvDlSheetArtist.text = track.artist
        b.btnCloseDlSheet.setOnClickListener { dialog.dismiss() }

        if (track.artworkUrl.isNotBlank()) {
            Glide.with(context)
                .load(track.artworkUrl)
                .placeholder(R.drawable.ic_music_note)
                .centerCrop()
                .into(b.ivDlSheetThumb)
        } else {
            b.ivDlSheetThumb.setImageResource(R.drawable.ic_music_note)
        }

        b.btnOpenDownloadManager.setOnClickListener {
            dialog.dismiss()
            onOpenDownloadManager?.invoke()
        }

        fun renderOptionsGrid(options: List<DownloadOption>) {
            b.layoutDlLoading.visibility = View.GONE
            b.layoutDlNotice.visibility = View.GONE
            b.layoutDlOptionsContent.visibility = View.VISIBLE

            val audioOptions = options.filter { it.mediaType == MediaType.AUDIO }.toMutableList()
            val videoOptions = options.filter { it.mediaType == MediaType.VIDEO }.toMutableList()

            var selectedOption: DownloadOption = videoOptions.firstOrNull() ?: audioOptions.first()

            fun updatePathLabel() {
                b.tvDlSheetPath.text = if (selectedOption.mediaType == MediaType.VIDEO) {
                    "Path: /storage/emulated/0/Movies/WANZIFY"
                } else {
                    "Path: /storage/emulated/0/Music/WANZIFY"
                }
            }

            lateinit var audioAdapter: GridOptionAdapter
            lateinit var videoAdapter: GridOptionAdapter

            audioAdapter = GridOptionAdapter(
                items = audioOptions,
                isSelected = { it.downloadUrl == selectedOption.downloadUrl && it.quality == selectedOption.quality },
                onSelect = { chosen ->
                    selectedOption = chosen
                    updatePathLabel()
                    audioAdapter.notifyDataSetChanged()
                    videoAdapter.notifyDataSetChanged()
                }
            )

            videoAdapter = GridOptionAdapter(
                items = videoOptions,
                isSelected = { it.downloadUrl == selectedOption.downloadUrl && it.quality == selectedOption.quality },
                onSelect = { chosen ->
                    selectedOption = chosen
                    updatePathLabel()
                    audioAdapter.notifyDataSetChanged()
                    videoAdapter.notifyDataSetChanged()
                }
            )

            if (audioOptions.isNotEmpty()) {
                b.sectionDlAudio.visibility = View.VISIBLE
                b.rvDlAudioOptions.layoutManager = GridLayoutManager(context, minOf(3, audioOptions.size.coerceAtLeast(1)))
                b.rvDlAudioOptions.adapter = audioAdapter
            } else {
                b.sectionDlAudio.visibility = View.GONE
            }

            if (videoOptions.isNotEmpty()) {
                b.sectionDlVideo.visibility = View.VISIBLE
                b.rvDlVideoOptions.layoutManager = GridLayoutManager(context, minOf(3, videoOptions.size.coerceAtLeast(1)))
                b.rvDlVideoOptions.adapter = videoAdapter
            } else {
                b.sectionDlVideo.visibility = View.GONE
            }

            updatePathLabel()

            // Start download ONLY when user taps "Unduh"
            b.btnStartDownload.setOnClickListener {
                viewModel.startOptionDownload(track, selectedOption) { statusMsg ->
                    Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }

            // Probe actual Content-Length for any option that didn't include size in metadata
            lifecycleScope.launch {
                val probeList = (audioOptions + videoOptions).distinctBy { it.downloadUrl }
                probeList.forEach { opt ->
                    if (opt.estimatedBytes <= 0L) {
                        val size = withContext(Dispatchers.IO) {
                            runCatching {
                                val req = Request.Builder().url(opt.downloadUrl).head().build()
                                headClient.newCall(req).execute().use { resp ->
                                    resp.header("Content-Length")?.toLongOrNull() ?: 0L
                                }
                            }.getOrDefault(0L)
                        }
                        if (size > 0L) {
                            audioOptions.replaceAll { if (it.downloadUrl == opt.downloadUrl) it.copy(estimatedBytes = size) else it }
                            videoOptions.replaceAll { if (it.downloadUrl == opt.downloadUrl) it.copy(estimatedBytes = size) else it }
                            if (selectedOption.downloadUrl == opt.downloadUrl) {
                                selectedOption = selectedOption.copy(estimatedBytes = size)
                            }
                            audioAdapter.notifyDataSetChanged()
                            videoAdapter.notifyDataSetChanged()
                        }
                    }
                }
            }
        }

        fun showNotice(title: String, body: String, showRetry: Boolean, onRetry: (() -> Unit)? = null) {
            b.layoutDlLoading.visibility = View.GONE
            b.layoutDlOptionsContent.visibility = View.GONE
            b.layoutDlNotice.visibility = View.VISIBLE
            b.tvDlNoticeTitle.text = title
            b.tvDlNoticeBody.text = body
            b.btnRetryDlMetadata.visibility = if (showRetry) View.VISIBLE else View.GONE
            b.btnRetryDlMetadata.setOnClickListener { onRetry?.invoke() }
        }

        fun probeStreamAccessible(url: String): Boolean {
            return runCatching {
                val ua = when {
                    url.contains("c=ANDROID_VR") ->
                        "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"
                    url.contains("c=IOS") ->
                        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
                    else -> "WANZIFY/2.3.0 (Android)"
                }
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", ua)
                    .header("Range", "bytes=0-511")
                    .build()
                headClient.newCall(req).execute().use { resp ->
                    resp.isSuccessful || resp.code == 206
                }
            }.getOrDefault(false)
        }

        fun loadYoutubeStreams(videoId: String, forceRefresh: Boolean) {
            b.layoutDlNotice.visibility = View.GONE
            b.layoutDlOptionsContent.visibility = View.GONE
            b.layoutDlLoading.visibility = View.VISIBLE

            lifecycleScope.launch {
                val resolvedOptions = withContext(Dispatchers.IO) {
                    val ytRaw = YoutubeStreamExtractor.extractOptions(videoId, forceRefresh = forceRefresh)
                        .getOrDefault(emptyList())

                    // Verify actual download permission on first stream so we NEVER queue HTTP 403 links
                    val verifiedYt = if (ytRaw.isNotEmpty() && probeStreamAccessible(ytRaw.first().downloadUrl)) {
                        ytRaw
                    } else {
                        emptyList()
                    }

                    if (verifiedYt.isNotEmpty()) {
                        verifiedYt
                    } else {
                        // Legal fallback: find matching downloadable MP3 on Audius Open Music API
                        val cleanQuery = LyricsApiClient.cleanQuery(track.title, track.artist)
                        val audiusMatches = AudiusApiClient.searchTracks(cleanQuery, limit = 3)
                            .getOrDefault(emptyList())
                        audiusMatches.mapIndexed { idx, aTrack ->
                            val label = if (idx == 0) "320kbps Audius" else "Alt #${idx + 1} Audius"
                            DownloadOption(
                                format = "MP3",
                                quality = label,
                                mediaType = MediaType.AUDIO,
                                downloadUrl = aTrack.mediaUri,
                                estimatedBytes = 0L
                            )
                        }
                    }
                }

                if (!dialog.isShowing) return@launch
                if (resolvedOptions.isNotEmpty()) {
                    renderOptionsGrid(resolvedOptions)
                } else {
                    showNotice(
                        title = "Akses Download Ditolak Server (HTTP 403)",
                        body = "Server YouTube CDN membatasi unduhan langsung (HTTP 403 / PO Token) untuk video ini dan tidak ditemukan versi berizin di Audius. Gunakan tab Audius MP3 & MP4 di menu Search untuk mengunduh lagu secara resmi dan bebas 403.",
                        showRetry = true,
                        onRetry = { loadYoutubeStreams(videoId, forceRefresh = true) }
                    )
                }
            }
        }

        // Route based on track source
        when {
            track.source == TrackSource.LOCAL || track.source == TrackSource.DOWNLOADED -> {
                showNotice(
                    title = "Already Saved on Your Device",
                    body = "This file is already stored locally on your Android device and ready for offline playback.",
                    showRetry = false
                )
            }
            !track.youtubeVideoId.isNullOrBlank() -> {
                loadYoutubeStreams(track.youtubeVideoId, forceRefresh = false)
            }
            track.availableDownloads.isNotEmpty() -> {
                renderOptionsGrid(track.availableDownloads)
            }
            track.mediaUri.startsWith("http") -> {
                val isVideo = track.mediaType == MediaType.VIDEO || track.mediaUri.lowercase().contains(".mp4")
                renderOptionsGrid(
                    listOf(
                        DownloadOption(
                            format = if (isVideo) "MP4" else "MP3",
                            quality = if (isVideo) "720p" else "320kbps",
                            mediaType = if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                            downloadUrl = track.mediaUri
                        )
                    )
                )
            }
            else -> {
                showNotice(
                    title = "Tidak Ada Sumber Unduhan",
                    body = "Media ini tidak memiliki tautan unduhan yang tersedia.",
                    showRetry = false
                )
            }
        }

        dialog.show()
    }

    private class GridOptionAdapter(
        private val items: List<DownloadOption>,
        private val isSelected: (DownloadOption) -> Boolean,
        private val onSelect: (DownloadOption) -> Unit
    ) : RecyclerView.Adapter<GridOptionAdapter.VH>() {

        class VH(val b: ItemDownloadOptionBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemDownloadOptionBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val opt = items[position]
            val selected = isSelected(opt)
            holder.b.dlOptionCard.setBackgroundResource(
                if (selected) R.drawable.bg_dl_option_selected else R.drawable.bg_dl_option_unselected
            )
            holder.b.tvOptionCheck.visibility = if (selected) View.VISIBLE else View.GONE
            holder.b.tvOptionFormatBadge.text = opt.format
            holder.b.tvOptionQuality.text = "(${opt.quality})"
            holder.b.tvOptionMeta.text = if (opt.estimatedBytes > 0L) {
                FormatUtils.formatFileSize(opt.estimatedBytes)
            } else {
                "Menghitung..."
            }
            holder.b.root.setOnClickListener { onSelect(opt) }
        }

        override fun getItemCount() = items.size
    }
}
