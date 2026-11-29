package com.example.simplekeyboard

import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class EmojiAdapter(
    private val emojis: List<String>,
    private val onEmojiClick: (String) -> Unit
) : RecyclerView.Adapter<EmojiAdapter.EmojiHolder>() {

    class EmojiHolder(val label: TextView) : RecyclerView.ViewHolder(label)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): EmojiHolder {
        val density = parent.resources.displayMetrics.density
        val label = TextView(parent.context).apply {
            gravity = Gravity.CENTER
            textSize = 26f
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (48 * density).toInt()
            )
        }
        return EmojiHolder(label)
    }

    override fun onBindViewHolder(holder: EmojiHolder, position: Int) {
        val emoji = emojis[position]
        holder.label.text = emoji
        holder.label.setOnClickListener { onEmojiClick(emoji) }
    }

    override fun getItemCount(): Int = emojis.size
}
