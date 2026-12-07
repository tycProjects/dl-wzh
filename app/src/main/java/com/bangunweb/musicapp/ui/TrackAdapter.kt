package com.bangunweb.musicapp.ui

import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.bangunweb.musicapp.R
import com.bangunweb.musicapp.data.Track

/** Daftar lagu dengan artwork, status suka, dan tap untuk memutar. */
class TrackAdapter(
    private val onPlay: (Int, List<Track>) -> Unit,
    private val onLike: (Track, android.view.View) -> Unit,
) : RecyclerView.Adapter<TrackAdapter.VH>() {

    private val items = mutableListOf<Track>()
    private var liked: Set<Long> = emptySet()

    fun submit(list: List<Track>, likedIds: Set<Long>) {
        items.clear()
        items.addAll(list)
        liked = likedIds
        notifyDataSetChanged()
    }

    fun setLiked(ids: Set<Long>) {
        liked = ids
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val c = parent.context
        val row = Ui.row(c).apply {
            val p = Ui.dp(c, 12)
            setPadding(p, p, p, p)
            setBackgroundResource(R.drawable.bg_card_white)
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = Ui.dp(c, 8) }
        }
        val art = ImageView(c).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundResource(R.drawable.bg_pill)
            clipToOutline = true
        }
        row.addView(art, LinearLayout.LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)))
        val texts = Ui.column(c).apply { setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0) }
        val title = Ui.text(c, "", 15f, bold = true)
        title.maxLines = 1
        title.ellipsize = android.text.TextUtils.TruncateAt.END
        val sub = Ui.text(c, "", 12f, color = ContextCompat.getColor(c, R.color.ink_soft))
        sub.maxLines = 1
        sub.ellipsize = android.text.TextUtils.TruncateAt.END
        texts.addView(title)
        texts.addView(sub)
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val heart = ImageView(c).apply {
            val p = Ui.dp(c, 8)
            setPadding(p, p, p, p)
            isClickable = true
            isFocusable = true
        }
        row.addView(heart, LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)))
        return VH(row, art, title, sub, heart)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val t = items[position]
        h.title.text = t.title
        h.sub.text = listOf(t.artist, Ui.formatMs(t.duration)).filter { it.isNotBlank() }.joinToString(" · ")
        Art.load(h.itemView.context, t.uri, h.art)
        val isLiked = liked.contains(t.id)
        h.heart.setImageResource(if (isLiked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
        h.heart.setOnClickListener { v ->
            Ui.haptic(v)
            Ui.bounce(v)
            onLike(t, v)
        }
        h.itemView.setOnClickListener { onPlay(position, items.toList()) }
        h.itemView.setOnLongClickListener {
            onLike(t, it)
            true
        }
    }

    override fun getItemCount(): Int = items.size

    class VH(
        view: android.view.View,
        val art: ImageView,
        val title: TextView,
        val sub: TextView,
        val heart: ImageView,
    ) : RecyclerView.ViewHolder(view)
}
