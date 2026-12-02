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
import com.modwanz.wanzify.databinding.ItemYoutubeRelatedBinding
import com.modwanz.wanzify.util.FormatUtils

class RelatedVideoAdapter(
    private val onClick: (Track) -> Unit,
    private val onMoreClick: (Track, View) -> Unit
) : ListAdapter<Track, RelatedVideoAdapter.VH>(DIFF) {

    inner class VH(val b: ItemYoutubeRelatedBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        return VH(ItemYoutubeRelatedBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val track = getItem(position)
        val b = holder.b

        b.tvRelatedTitle.text = track.title
        val dur = if (track.durationMs > 0L) FormatUtils.formatDuration(track.durationMs) else ""
        b.tvRelatedDuration.visibility = if (dur.isNotBlank()) View.VISIBLE else View.GONE
        b.tvRelatedDuration.text = dur
        b.tvRelatedMeta.text = "${track.artist} • YouTube Music"

        if (track.artworkUrl.isNotBlank()) {
            Glide.with(b.ivRelatedThumb)
                .load(track.artworkUrl)
                .placeholder(R.drawable.ic_music_note)
                .error(R.drawable.ic_music_note)
                .centerCrop()
                .into(b.ivRelatedThumb)
        } else {
            b.ivRelatedThumb.setImageResource(R.drawable.ic_music_note)
        }

        b.root.setOnClickListener { onClick(track) }
        b.btnRelatedMore.setOnClickListener { onMoreClick(track, it) }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Track>() {
            override fun areItemsTheSame(oldItem: Track, newItem: Track) = oldItem.id == newItem.id
            override fun areContentsTheSame(oldItem: Track, newItem: Track) = oldItem == newItem
        }
    }
}
