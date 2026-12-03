package com.modwanz.wanzify.ui.common

import android.graphics.Color
import android.util.DisplayMetrics
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSmoothScroller
import androidx.recyclerview.widget.RecyclerView
import com.modwanz.wanzify.R
import com.modwanz.wanzify.data.remote.LyricLine

/**
 * Spotify-style synchronized lyrics RecyclerView adapter.
 * Smoothly emphasizes the active line, dims past lines, keeps upcoming lines readable,
 * and auto-scrolls smoothly to keep the active line centered.
 */
class LyricsLineAdapter(
    private val compactMode: Boolean = false,
    private val onLineClick: ((Long) -> Unit)? = null
) : RecyclerView.Adapter<LyricsLineAdapter.VH>() {

    private var lines: List<LyricLine> = emptyList()
    private var isSynced: Boolean = false
    private var activeIndex: Int = -1
    private var userInteractingUntilMs: Long = 0L

    class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

    fun submitLyrics(newLines: List<LyricLine>, synced: Boolean) {
        lines = newLines
        isSynced = synced
        activeIndex = -1
        notifyDataSetChanged()
    }

    fun markUserScrolling() {
        userInteractingUntilMs = System.currentTimeMillis() + 4000L
    }

    /**
     * Updates the active line index and smoothly scrolls [recyclerView] if the active line changed.
     */
    fun updateActiveIndex(newIndex: Int, recyclerView: RecyclerView?) {
        if (!isSynced || newIndex == activeIndex) return
        val previousIndex = activeIndex
        activeIndex = newIndex

        if (previousIndex in lines.indices) {
            notifyItemChanged(previousIndex, PAYLOAD_HIGHLIGHT)
        }
        if (activeIndex in lines.indices) {
            notifyItemChanged(activeIndex, PAYLOAD_HIGHLIGHT)
            if (recyclerView != null && System.currentTimeMillis() > userInteractingUntilMs) {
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
                return (boxStart + (boxEnd - boxStart) / 2) - (viewStart + (viewEnd - viewStart) / 2)
            }

            override fun calculateSpeedPerPixel(displayMetrics: DisplayMetrics): Float {
                // Smooth, natural scroll speed (~120ms per inch)
                return 120f / displayMetrics.densityDpi
            }
        }
        scroller.targetPosition = targetPos
        lm.startSmoothScroll(scroller)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val tv = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_lyric_line, parent, false) as TextView
        if (compactMode) {
            tv.textSize = 16f
            val padV = (6 * parent.resources.displayMetrics.density).toInt()
            tv.setPadding(tv.paddingLeft, padV, tv.paddingRight, padV)
        }
        return VH(tv)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val line = lines[position]
        holder.tv.text = line.text
        applyVisualState(holder.tv, position, animate = false)
        holder.tv.setOnClickListener {
            if (isSynced && line.timeMs >= 0L) {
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
        val targetAlpha: Float
        val targetScale: Float
        val targetColor: Int

        if (!isSynced) {
            // Plain lyrics fallback: clean readable white text
            targetAlpha = 0.92f
            targetScale = 1.0f
            targetColor = Color.parseColor("#F8FAFC")
        } else {
            when {
                position == activeIndex -> {
                    targetAlpha = 1.0f
                    targetScale = if (compactMode) 1.03f else 1.05f
                    targetColor = Color.WHITE
                }
                position < activeIndex -> {
                    targetAlpha = 0.42f
                    targetScale = 0.97f
                    targetColor = Color.parseColor("#CBD5E1")
                }
                else -> {
                    targetAlpha = 0.68f
                    targetScale = 0.99f
                    targetColor = Color.parseColor("#E2E8F0")
                }
            }
        }

        tv.setTextColor(targetColor)
        tv.pivotX = 0f
        tv.pivotY = tv.height / 2f

        if (animate) {
            tv.animate()
                .alpha(targetAlpha)
                .scaleX(targetScale)
                .scaleY(targetScale)
                .setDuration(240L)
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
