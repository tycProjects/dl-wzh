package com.modwanz.wanzify.ui.common

import android.graphics.Color
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.remote.LyricLine

/**
 * Premium Spotify / Apple Music style synchronized lyrics adapter (NO chat bubbles).
 * Smooth vertical auto-scrolling with soft glow, crisp highlight, scale, and opacity transitions.
 */
class LyricsLineAdapter(
    private val compactMode: Boolean = false,
    private val onLineClick: ((Long) -> Unit)? = null
) : RecyclerView.Adapter<LyricsLineAdapter.VH>() {

    private var lines: List<LyricLine> = emptyList()
    private var isSynced: Boolean = false
    private var activeIndex: Int = -1
    private var isPlaying: Boolean = true
    private var fontScale: Float = 1.0f
    private var glowAccentColor: Int = Color.parseColor("#C4B5FD")
    private var userInteractingUntilMs: Long = 0L

    class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

    fun submitLyrics(newLines: List<LyricLine>, synced: Boolean) {
        lines = newLines
        isSynced = synced
        activeIndex = -1
        notifyDataSetChanged()
    }

    fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.8f, 1.45f)
        if (clamped == fontScale) return
        fontScale = clamped
        notifyDataSetChanged()
    }

    fun setAccentColor(color: Int) {
        glowAccentColor = color
        if (activeIndex in lines.indices) {
            notifyItemChanged(activeIndex, PAYLOAD_HIGHLIGHT)
        }
    }

    fun markUserScrolling() {
        userInteractingUntilMs = System.currentTimeMillis() + 3500L
    }

    fun setPlaying(playing: Boolean) {
        isPlaying = playing
    }

    fun updatePlaybackPosition(positionMs: Long, recyclerView: RecyclerView?, forceScroll: Boolean = false) {
        if (!isSynced || lines.isEmpty()) return

        // Before first vocal line (instrumental intro): keep lyrics still & unhighlighted
        if (positionMs < lines.first().timeMs) {
            if (activeIndex != -1) {
                val prev = activeIndex
                activeIndex = -1
                if (prev in lines.indices) notifyItemChanged(prev, PAYLOAD_HIGHLIGHT)
                recyclerView?.smoothScrollToPosition(0)
            }
            return
        }

        var newIndex = -1
        var low = 0
        var high = lines.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                newIndex = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        updateActiveIndex(newIndex, recyclerView, forceScroll)
    }

    fun updateActiveIndex(newIndex: Int, recyclerView: RecyclerView?, forceScroll: Boolean = false) {
        if (!isSynced) return
        if (newIndex == activeIndex && !forceScroll) return

        val previousIndex = activeIndex
        activeIndex = newIndex

        if (previousIndex in lines.indices && previousIndex != activeIndex) {
            notifyItemChanged(previousIndex, PAYLOAD_HIGHLIGHT)
        }
        if (activeIndex in lines.indices) {
            notifyItemChanged(activeIndex, PAYLOAD_HIGHLIGHT)
            if (recyclerView != null && (forceScroll || System.currentTimeMillis() > userInteractingUntilMs)) {
                smoothCenterScroll(recyclerView, activeIndex)
            }
        }
    }

    private fun smoothCenterScroll(recyclerView: RecyclerView, targetPos: Int) {
        val lm = recyclerView.layoutManager as? LinearLayoutManager ?: return
        val scroller = object : LinearSmoothScroller(recyclerView.context) {
            override fun calculateDtToFit(
                viewStart: Int,
                viewEnd: Int,
                boxStart: Int,
                boxEnd: Int,
                snapPreference: Int
            ): Int {
                return (boxStart + ((boxEnd - boxStart) * 0.36f).toInt()) - (viewStart + (viewEnd - viewStart) / 2)
            }

            override fun calculateSpeedPerPixel(displayMetrics: DisplayMetrics): Float {
                return 105f / displayMetrics.densityDpi
            }
        }
        scroller.targetPosition = targetPos
        lm.startSmoothScroll(scroller)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val tv = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_lyric_line, parent, false) as TextView
        return VH(tv)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val line = lines[position]
        val baseSize = if (compactMode) 16f else 21f
        holder.tv.textSize = baseSize * fontScale
        holder.tv.text = line.text
        applyVisualState(holder.tv, position, animate = false)

        holder.tv.setOnClickListener {
            if (isSynced && line.timeMs >= 0L) {
                userInteractingUntilMs = 0L
                onLineClick?.invoke(line.timeMs)
            }
        }
    }

    override fun onBindViewHolder(holder: VH, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_HIGHLIGHT)) {
            applyVisualState(holder.tv, position, animate = true)
        } else {
            super.onBindViewHolder(holder, position, payloads)
        }
    }

    private fun applyVisualState(tv: TextView, position: Int, animate: Boolean) {
        val isActive = isSynced && position == activeIndex
        val targetAlpha: Float
        val targetScale: Float
        val targetColor: Int

        if (!isSynced) {
            targetAlpha = 0.92f
            targetScale = 1.0f
            targetColor = Color.parseColor("#F8FAFC")
            tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
        } else if (isActive) {
            targetAlpha = 1.0f
            targetScale = if (compactMode) 1.04f else 1.06f
            targetColor = Color.WHITE
            tv.setShadowLayer(16f, 0f, 0f, glowAccentColor)
        } else {
            tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
            if (position < activeIndex) {
                targetAlpha = 0.34f
                targetScale = 0.96f
                targetColor = Color.parseColor("#CBD5E1")
            } else {
                targetAlpha = 0.56f
                targetScale = 0.98f
                targetColor = Color.parseColor("#E2E8F0")
            }
        }

        tv.setTextColor(targetColor)
        tv.pivotX = 0f
        tv.pivotY = tv.height / 2f

        if (animate) {
            tv.animate().cancel()
            tv.animate()
                .alpha(targetAlpha)
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(260L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        } else {
            tv.animate().cancel()
            tv.alpha = targetAlpha
            tv.scaleX = targetScale
            tv.scaleY = targetScale
        }
    }

    override fun getItemCount(): Int = lines.size

    companion object {
        private const val PAYLOAD_HIGHLIGHT = "highlight"
    }
}
