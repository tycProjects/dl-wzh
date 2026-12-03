package com.modwanz.wanzify.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.MediaType
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.databinding.BottomSheetDownloadOptionsBinding
import com.modwanz.wanzify.databinding.ItemDownloadOptionBinding
import com.modwanz.wanzify.ui.main.MainViewModel
import com.modwanz.wanzify.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

object DownloadOptionsBottomSheet {

    private val headClient = OkHttpClient()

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

        b.tvDlSheetTrackTitle.text = "${track.title} • ${track.artist}"

        // Build list of actually available options from permitted sources
        val options: List<DownloadOption> = when {
            !track.isDownloadPermitted || track.source == TrackSource.YOUTUBE_OFFICIAL -> emptyList()
            track.availableDownloads.isNotEmpty() -> track.availableDownloads
            track.mediaUri.startsWith("http") -> {
                val isVideo = track.mediaType == MediaType.VIDEO ||
                    track.mediaUri.lowercase().contains(".mp4")
                listOf(
                    DownloadOption(
                        format = if (isVideo) "MP4" else "MP3",
                        quality = if (isVideo) "Best Available Video" else "Best Available Audio",
                        mediaType = if (isVideo) MediaType.VIDEO else MediaType.AUDIO,
                        downloadUrl = track.mediaUri
                    )
                )
            }
            else -> emptyList()
        }

        if (options.isEmpty()) {
            b.rvDownloadOptions.visibility = View.GONE
            b.layoutDlNotice.visibility = View.VISIBLE
            if (track.source == TrackSource.LOCAL || track.source == TrackSource.DOWNLOADED) {
                b.tvDlNoticeTitle.text = "Already Saved on Your Device"
                b.tvDlNoticeBody.text = "This file is already stored locally on your Android device and ready for offline playback."
            }
            b.btnOpenDownloadManager.setOnClickListener {
                dialog.dismiss()
                onOpenDownloadManager?.invoke()
            }
        } else {
            b.layoutDlNotice.visibility = View.GONE
            b.rvDownloadOptions.visibility = View.VISIBLE

            val mutableOptions = options.toMutableList()
            val adapter = OptionAdapter(mutableOptions) { chosen ->
                viewModel.startOptionDownload(track, chosen) { statusMsg ->
                    Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            b.rvDownloadOptions.layoutManager = LinearLayoutManager(context)
            b.rvDownloadOptions.adapter = adapter

            // Probe actual file size via HTTP HEAD in background
            lifecycleScope.launch {
                mutableOptions.forEachIndexed { idx, opt ->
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
                            mutableOptions[idx] = opt.copy(estimatedBytes = size)
                            adapter.notifyItemChanged(idx)
                        }
                    }
                }
            }
        }

        dialog.show()
    }

    private class OptionAdapter(
        private val items: List<DownloadOption>,
        private val onClick: (DownloadOption) -> Unit
    ) : RecyclerView.Adapter<OptionAdapter.VH>() {

        class VH(val b: ItemDownloadOptionBinding) : RecyclerView.ViewHolder(b.root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(ItemDownloadOptionBinding.inflate(LayoutInflater.from(parent.context), parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val opt = items[position]
            holder.b.tvOptionFormatBadge.text = opt.format
            holder.b.tvOptionQuality.text = opt.quality
            val typeStr = if (opt.mediaType == MediaType.VIDEO) "Video" else "Audio"
            val sizeStr = if (opt.estimatedBytes > 0L) " • ${FormatUtils.formatFileSize(opt.estimatedBytes)}" else ""
            holder.b.tvOptionMeta.text = "$typeStr (${opt.format})$sizeStr"
            holder.b.root.setOnClickListener { onClick(opt) }
        }

        override fun getItemCount() = items.size
    }
}
