package com.bangunweb.musicapp.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bangunweb.musicapp.R
import com.bangunweb.musicapp.data.Favorites
import com.bangunweb.musicapp.data.db.FavoriteSong
import kotlinx.coroutines.launch

/** Detail My Playlist: putar semua, acak, cari, urutkan, dan daftar lagu yang disukai. */
class MyPlaylistActivity : AppCompatActivity() {

    private enum class Sort(val label: String) {
        RECENT("Terbaru"),
        OLDEST("Terlama"),
        TITLE("Judul A-Z"),
        ARTIST("Artis A-Z"),
        DURATION("Durasi"),
        PLAYS("Paling diputar")
    }

    private var sort = Sort.RECENT
    private var query = ""
    private var source: List<FavoriteSong> = emptyList()
    private lateinit var adapter: TrackAdapter
    private lateinit var summary: TextView
    private lateinit var sortBtn: TextView
    private lateinit var emptyBox: LinearLayout
    private lateinit var list: RecyclerView
    private var shown: List<FavoriteSong> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Favorites.start(this)
        val c = this
        val root = Ui.column(c).apply {
            setBackgroundColor(ContextCompat.getColor(c, R.color.page_bg))
            val p = Ui.dp(c, 20)
            setPadding(p, Ui.dp(c, 40), p, 0)
        }

        val header = Ui.row(c)
        val back = Ui.text(c, "Kembali", 14f, bold = true, color = ContextCompat.getColor(c, R.color.accent))
        back.setOnClickListener { finish() }
        header.addView(back)
        root.addView(header, Ui.matchWrap(c, 12))

        val hero = Ui.column(c).apply {
            setBackgroundResource(R.drawable.bg_heart_gradient)
            val p = Ui.dp(c, 20)
            setPadding(p, p, p, p)
        }
        hero.addView(ImageView(c).apply { setImageResource(R.drawable.ic_heart_white) },
            LinearLayout.LayoutParams(Ui.dp(c, 48), Ui.dp(c, 48)))
        hero.addView(Ui.text(c, "MY PLAYLIST", 22f, bold = true, color = ContextCompat.getColor(c, android.R.color.white)),
            Ui.matchWrap(c, 2))
        summary = Ui.text(c, "", 14f, color = ContextCompat.getColor(c, android.R.color.white))
        hero.addView(summary, Ui.matchWrap(c, 14))
        val actions = Ui.row(c)
        val playAll = pillButton("Putar semua")
        playAll.setOnClickListener { playFrom(shuffle = false) }
        val shuffle = pillButton("Acak")
        shuffle.setOnClickListener { playFrom(shuffle = true) }
        actions.addView(playAll, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = Ui.dp(c, 8) })
        actions.addView(shuffle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        hero.addView(actions)
        root.addView(hero, Ui.matchWrap(c, 14))

        val controls = Ui.row(c)
        sortBtn = Ui.text(c, "", 13f, bold = true, color = ContextCompat.getColor(c, R.color.accent)).apply {
            setPadding(Ui.dp(c, 12), Ui.dp(c, 8), Ui.dp(c, 12), Ui.dp(c, 8))
            setBackgroundResource(R.drawable.bg_pill)
            setOnClickListener {
                val all = Sort.values()
                sort = all[(sort.ordinal + 1) % all.size]
                render()
            }
        }
        controls.addView(sortBtn)
        root.addView(controls, Ui.matchWrap(c, 10))

        val search = EditText(c).apply {
            hint = "Cari di My Playlist"
            setSingleLine(true)
            setBackgroundResource(R.drawable.bg_card_white)
            setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {
                    query = s?.toString()?.trim() ?: ""
                    render()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        root.addView(search, Ui.matchWrap(c, 12))

        emptyBox = Ui.column(c).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, Ui.dp(c, 40), 0, 0)
        }
        emptyBox.addView(ImageView(c).apply { setImageResource(R.drawable.ic_heart_outline) },
            LinearLayout.LayoutParams(Ui.dp(c, 56), Ui.dp(c, 56)))
        emptyBox.addView(Ui.text(c, "Belum ada lagu yang disukai", 17f, bold = true).apply { gravity = Gravity.CENTER }, Ui.matchWrap(c, 6))
        emptyBox.addView(Ui.text(c, "Tap tombol hati di lagu untuk menambahkannya ke My Playlist", 13f,
            color = ContextCompat.getColor(c, R.color.ink_soft)).apply { gravity = Gravity.CENTER }, Ui.matchWrap(c, 16))
        val explore = pillButton("Jelajahi Lagu")
        explore.setOnClickListener { finish() }
        emptyBox.addView(explore)
        root.addView(emptyBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        adapter = TrackAdapter(
            onPlay = { index, _ -> playIndex(index) },
            onLike = { t, _ ->
                Favorites.toggle(c, t) { liked ->
                    Toast.makeText(c, if (liked) "Ditambahkan ke My Playlist" else "Dihapus dari My Playlist", Toast.LENGTH_SHORT).show()
                }
            }
        )
        list = RecyclerView(c).apply {
            layoutManager = LinearLayoutManager(c)
            adapter = this@MyPlaylistActivity.adapter
            clipToPadding = false
            setPadding(0, 0, 0, Ui.dp(c, 40))
        }
        root.addView(list, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                Favorites.all.collect { items ->
                    source = items
                    render()
                }
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                Favorites.ids.collect { ids -> adapter.setLiked(ids) }
            }
        }
    }

    private fun sorted(items: List<FavoriteSong>): List<FavoriteSong> = when (sort) {
        Sort.RECENT -> items.sortedByDescending { it.likedAt }
        Sort.OLDEST -> items.sortedBy { it.likedAt }
        Sort.TITLE -> items.sortedBy { it.title.lowercase() }
        Sort.ARTIST -> items.sortedBy { it.artist.lowercase() }
        Sort.DURATION -> items.sortedByDescending { it.duration }
        Sort.PLAYS -> items.sortedByDescending { it.playCount }
    }

    private fun render() {
        sortBtn.text = "Urutkan: ${sort.label}"
        val total = Favorites.totalDuration(source)
        summary.text = "${source.size} lagu · ${Ui.formatHours(total)}"
        shown = sorted(source.filter {
            query.isEmpty() ||
                it.title.contains(query, ignoreCase = true) ||
                it.artist.contains(query, ignoreCase = true) ||
                it.album.contains(query, ignoreCase = true)
        })
        adapter.submit(shown.map { it.toTrack() }, Favorites.ids.value)
        val empty = source.isEmpty()
        emptyBox.visibility = if (empty) View.VISIBLE else View.GONE
        list.visibility = if (empty) View.GONE else View.VISIBLE
    }

    private fun playFrom(shuffle: Boolean) {
        if (shown.isEmpty()) {
            Toast.makeText(this, "Belum ada lagu di My Playlist", Toast.LENGTH_SHORT).show()
            return
        }
        val index = if (shuffle) (shown.indices).random() else 0
        Playback.play(this, shown.map { it.toTrack() }, index, shuffle)
    }

    private fun playIndex(index: Int) {
        Playback.play(this, shown.map { it.toTrack() }, index, false)
    }

    private fun pillButton(label: String): TextView =
        Ui.text(this, label, 14f, bold = true, color = ContextCompat.getColor(this, R.color.ink)).apply {
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_card_white)
            setPadding(Ui.dp(this@MyPlaylistActivity, 14), Ui.dp(this@MyPlaylistActivity, 12),
                Ui.dp(this@MyPlaylistActivity, 14), Ui.dp(this@MyPlaylistActivity, 12))
            isClickable = true
        }
}
