package com.modwanz.wanzify.ui.common

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.databinding.ItemTrackBinding
import com.modwanz.wanzify.util.FormatUtils

class TrackAdapter(
    private val onTrackClick: (Track, Int) -> Unit,
    private val onDownloadClick: ((Track) -> Unit)? = null,
    private val onMoreClick: ((Track, View) -> Unit)? = null
) : ListAdapter<Track, TrackAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemTrackBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemTrackBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val track = getItem(position)
        val b = holder.binding
        b.tvTrackTitle.text = track.title

        val dur = if (track.durationMs > 0) " • ${FormatUtils.formatDuration(track.durationMs)}" else ""
        val badge = when (track.source) {
            TrackSource.YOUTUBE_OFFICIAL -> "YouTube"
            TrackSource.FREE_STREAM -> "CC Stream"
            TrackSource.DOWNLOADED -> "Downloaded"
            TrackSource.LOCAL -> "Local"
        }
        b.tvTrackSubtitle.text = "${track.artist}$dur • $badge"

        if (track.artworkUrl.isNotBlank()) {
            Glide.with(b.ivTrackThumb)
                .load(track.artworkUrl)
                .placeholder(R.drawable.ic_music_note)
                .error(R.drawable.ic_music_note)
                .centerCrop()
                .into(b.ivTrackThumb)
        } else {
            b.ivTrackThumb.setImageResource(R.drawable.ic_music_note)
        }

        b.btnTrackDownload.visibility =
            if (track.isDownloadPermitted && onDownloadClick != null) View.VISIBLE else View.GONE

        b.btnTrackDownload.setOnClickListener { onDownloadClick?.invoke(track) }
        b.btnTrackMore.setOnClickListener { onMoreClick?.invoke(track, it) }
        b.root.setOnClickListener {
            val idx = holder.bindingAdapterPosition
            if (idx != RecyclerView.NO_POSITION) {
                onTrackClick(getItem(idx), idx)
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Track>() {
            override fun areItemsTheSame(oldItem: Track, newItem: Track) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Track, newItem: Track) = oldItem == newItem
        }
    }
}
