package com.bangunweb.musicapp.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bangunweb.musicapp.R
import com.bangunweb.musicapp.data.Favorites
import com.bangunweb.musicapp.data.Library
import com.bangunweb.musicapp.data.Recents
import com.bangunweb.musicapp.data.Track
import com.bangunweb.musicapp.playback.PlayerConnector
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    private companion object {
        const val TAB_HOME = 0
        const val TAB_SEARCH = 1
        const val TAB_LIBRARY = 2
        const val TAB_PROFILE = 3
        val TAB_LABELS = listOf("Beranda", "Cari", "Pustaka", "Kamu")
    }

    private lateinit var pages: FrameLayout
    private lateinit var bottomArea: LinearLayout
    private lateinit var homeBox: LinearLayout
    private lateinit var searchAdapter: TrackAdapter
    private lateinit var libraryAdapter: TrackAdapter
    private lateinit var libraryStatus: TextView
    private lateinit var profileCount: TextView
    private lateinit var profileSongs: TextView
    private val pageViews = mutableMapOf<Int, View>()
    private val navViews = mutableListOf<TextView>()

    private lateinit var miniBox: LinearLayout
    private lateinit var miniTitle: TextView
    private lateinit var miniArtist: TextView
    private lateinit var miniArt: ImageView
    private lateinit var miniPlay: ImageView
    private lateinit var miniHeart: ImageView
    private lateinit var miniBuffer: ProgressBar

    private var controller: MediaController? = null
    private var songs: List<Track> = emptyList()
    private var query = ""
    private var topInset = 0
    private var bottomInset = 0

    private val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            Library.scan(this)
            requestNotificationsIfNeeded()
        } else {
            Toast.makeText(this, "Izin musik ditolak. Gunakan Pilih File Manual.", Toast.LENGTH_LONG).show()
        }
    }

    private val notifLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    private val pickLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val tracks = Library.addManual(this, uris)
            if (tracks.isNotEmpty()) Playback.play(this, tracks, 0)
            Toast.makeText(this, "${tracks.size} file ditambahkan", Toast.LENGTH_SHORT).show()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refreshMini()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val item = mediaItem ?: return
            val track = trackFrom(item)
            Recents.add(this@MainActivity, track)
            if (Favorites.isLiked(track.id)) Favorites.countPlay(this@MainActivity, track.id)
            renderHome()
        }

        override fun onPlayerError(error: PlaybackException) {
            Toast.makeText(this@MainActivity, "Tidak bisa memutar file ini. Melewati lagu.", Toast.LENGTH_SHORT).show()
            controller?.let { if (it.hasNextMediaItem()) it.seekToNext() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Favorites.start(this)
        buildUi()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    Library.songs.collect { list ->
                        songs = list
                        applySearch()
                        libraryAdapter.submit(list, Favorites.ids.value)
                        refreshLibraryStatus()
                        renderHome()
                    }
                }
                launch {
                    Favorites.ids.collect { ids ->
                        searchAdapter.setLiked(ids)
                        libraryAdapter.setLiked(ids)
                        refreshMini()
                        renderHome()
                        renderProfile()
                    }
                }
            }
        }
        ensureScan()
    }

    override fun onStart() {
        super.onStart()
        if (controller == null) {
            PlayerConnector.get(this) { c ->
                controller = c
                c.addListener(playerListener)
                refreshMini()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        renderHome()
        renderProfile()
    }

    override fun onDestroy() {
        controller?.removeListener(playerListener)
        super.onDestroy()
    }

    private fun buildUi() {
        val c = this
        val root = FrameLayout(c).apply { setBackgroundColor(ContextCompat.getColor(c, R.color.page_bg)) }

        pages = FrameLayout(c)
        root.addView(pages, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        pageViews[TAB_HOME] = buildHome()
        pageViews[TAB_SEARCH] = buildSearch()
        pageViews[TAB_LIBRARY] = buildLibrary()
        pageViews[TAB_PROFILE] = buildProfile()
        for (v in pageViews.values) {
            pages.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        }

        bottomArea = Ui.column(c)
        miniBox = buildMini()
        bottomArea.addView(miniBox, Ui.matchWrap(c, 10))
        bottomArea.addView(buildNav())
        root.addView(bottomArea, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        setContentView(root)
        selectTab(TAB_HOME)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topInset = bars.top
            bottomInset = bars.bottom
            val side = Ui.dp(c, 20)
            pages.setPadding(side, topInset + Ui.dp(c, 12), side, 0)
            bottomArea.setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), bottomInset + Ui.dp(c, 8))
            insets
        }
    }

    private fun buildHome(): View {
        val c = this
        val sv = ScrollView(c).apply { clipToPadding = false }
        homeBox = Ui.column(c).apply { setPadding(0, 0, 0, Ui.dp(c, 220)) }
        sv.addView(homeBox)
        return sv
    }

    private fun renderHome() {
        if (!::homeBox.isInitialized) return
        val c = this
        homeBox.removeAllViews()
        homeBox.addView(Ui.text(c, Ui.greeting(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)), 15f,
            color = ContextCompat.getColor(c, R.color.ink_soft)), Ui.matchWrap(c, 0))
        homeBox.addView(Ui.text(c, "Musik kamu", 30f, bold = true), Ui.matchWrap(c, 16))
        homeBox.addView(buildMyPlaylistCard(), Ui.matchWrap(c, 22))

        val recent = Recents.load(c).ifEmpty { songs.take(4) }.take(4)
        homeBox.addView(Ui.text(c, "Terakhir diputar", 18f, bold = true), Ui.matchWrap(c, 10))
        if (recent.isEmpty()) {
            homeBox.addView(emptyLibraryCard(), Ui.matchWrap(c, 0))
            return
        }
        for (pair in recent.chunked(2)) {
            val rowView = Ui.row(c)
            pair.forEachIndexed { i, t ->
                rowView.addView(recentTile(t, recent, recent.indexOf(t)),
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (i == 0) rightMargin = Ui.dp(c, 10)
                        bottomMargin = Ui.dp(c, 10)
                    })
            }
            if (pair.size == 1) rowView.addView(View(c), LinearLayout.LayoutParams(0, 0, 1f))
            homeBox.addView(rowView, Ui.matchWrap(c, 0))
        }
    }

    private fun recentTile(t: Track, all: List<Track>, index: Int): View {
        val c = this
        val tile = Ui.row(c).apply {
            setBackgroundResource(R.drawable.bg_card_white)
            isClickable = true
            setOnClickListener { Playback.play(c, all, index) }
        }
        val art = ImageView(c).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
        }
        Art.load(c, t.uri, art)
        tile.addView(art, LinearLayout.LayoutParams(Ui.dp(c, 56), Ui.dp(c, 56)))
        val title = Ui.text(c, t.title, 14f, bold = true).apply {
            maxLines = 2
            setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 8), 0)
        }
        tile.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        return tile
    }

    private fun buildMyPlaylistCard(): View {
        val c = this
        val all = Favorites.all.value
        val card = Ui.column(c).apply {
            setBackgroundResource(R.drawable.bg_heart_gradient)
            val p = Ui.dp(c, 20)
            setPadding(p, p, p, p)
            isClickable = true
            setOnClickListener { startActivity(android.content.Intent(c, MyPlaylistActivity::class.java)) }
        }
        card.addView(ImageView(c).apply { setImageResource(R.drawable.ic_heart_white) },
            LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)).apply { bottomMargin = Ui.dp(c, 10) })
        val white = ContextCompat.getColor(c, android.R.color.white)
        card.addView(Ui.text(c, "MY PLAYLIST", 22f, bold = true, color = white), Ui.matchWrap(c, 2))
        card.addView(Ui.text(c, "Semua lagu yang kamu suka", 13f, color = white), Ui.matchWrap(c, 2))
        card.addView(Ui.text(c, "${all.size} lagu · ${Ui.formatHours(Favorites.totalDuration(all))}", 13f,
            bold = true, color = white), Ui.matchWrap(c, 14))
        val play = Ui.text(c, "Putar", 14f, bold = true, color = ContextCompat.getColor(c, R.color.ink)).apply {
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.bg_card_white)
            setPadding(Ui.dp(c, 18), Ui.dp(c, 10), Ui.dp(c, 18), Ui.dp(c, 10))
            setOnClickListener { e ->
                // Tombol Putar tidak meneruskan klik ke kartu.
                if (all.isEmpty()) {
                    Toast.makeText(c, "Belum ada lagu di My Playlist", Toast.LENGTH_SHORT).show()
                } else {
                    Playback.play(c, all.map { it.toTrack() }, 0)
                }
            }
        }
        card.addView(play, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END
        })
        return card
    }

    private fun emptyLibraryCard(): View {
        val c = this
        val card = Ui.card(c)
        card.addView(Ui.text(c, "Belum ada lagu terdeteksi", 16f, bold = true), Ui.matchWrap(c, 6))
        card.addView(Ui.text(c, "Izinkan akses musik untuk memindai perangkat, atau pilih file secara manual.", 13f,
            color = ContextCompat.getColor(c, R.color.ink_soft)), Ui.matchWrap(c, 12))
        val allow = actionButton("Izinkan akses musik", primary = true)
        allow.setOnClickListener { ensureScan() }
        card.addView(allow, Ui.matchWrap(c, 8))
        val pick = actionButton("Pilih File Manual", primary = false)
        pick.setOnClickListener { pickLauncher.launch(arrayOf("audio/*")) }
        card.addView(pick)
        return card
    }

    private fun buildSearch(): View {
        val c = this
        val col = Ui.column(c)
        col.addView(Ui.text(c, "Cari", 30f, bold = true), Ui.matchWrap(c, 12))
        val input = EditText(c).apply {
            hint = "Judul, artis, atau album"
            setSingleLine(true)
            setBackgroundResource(R.drawable.bg_card_white)
            setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, d: Int) {
                    query = s?.toString()?.trim() ?: ""
                    applySearch()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        col.addView(input, Ui.matchWrap(c, 12))
        searchAdapter = TrackAdapter(
            onPlay = { index, list -> Playback.play(c, list, index) },
            onLike = { t, _ -> toggleLike(t) }
        )
        col.addView(RecyclerView(c).apply {
            layoutManager = LinearLayoutManager(c)
            adapter = searchAdapter
            clipToPadding = false
            setPadding(0, 0, 0, Ui.dp(c, 220))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    private fun applySearch() {
        if (!::searchAdapter.isInitialized) return
        val filtered = if (query.isEmpty()) songs else songs.filter {
            it.title.contains(query, true) || it.artist.contains(query, true) || it.album.contains(query, true)
        }
        searchAdapter.submit(filtered, Favorites.ids.value)
    }

    private fun buildLibrary(): View {
        val c = this
        val col = Ui.column(c)
        col.addView(Ui.text(c, "Pustaka", 30f, bold = true), Ui.matchWrap(c, 12))

        val playlistRow = Ui.row(c).apply {
            setBackgroundResource(R.drawable.bg_card_white)
            val p = Ui.dp(c, 12)
            setPadding(p, p, p, p)
            isClickable = true
            setOnClickListener { startActivity(android.content.Intent(c, MyPlaylistActivity::class.java)) }
        }
        val heart = ImageView(c).apply { setImageResource(R.drawable.ic_heart_filled) }
        playlistRow.addView(heart, LinearLayout.LayoutParams(Ui.dp(c, 36), Ui.dp(c, 36)))
        val rowTexts = Ui.column(c).apply { setPadding(Ui.dp(c, 12), 0, 0, 0) }
        rowTexts.addView(Ui.text(c, "My Playlist", 15f, bold = true))
        val favSub = Ui.text(c, "", 12f, color = ContextCompat.getColor(c, R.color.ink_soft))
        rowTexts.addView(favSub)
        playlistRow.addView(rowTexts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val playBtn = ImageView(c).apply {
            setImageResource(android.R.drawable.ic_media_play)
            isClickable = true
            setOnClickListener { _ ->
                val all = Favorites.all.value
                if (all.isEmpty()) Toast.makeText(c, "Belum ada lagu di My Playlist", Toast.LENGTH_SHORT).show()
                else Playback.play(c, all.map { it.toTrack() }, 0)
            }
        }
        playlistRow.addView(playBtn, LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)))
        col.addView(playlistRow, Ui.matchWrap(c, 12))
        favoritesSubLabel = favSub

        val actions = Ui.row(c)
        val pick = actionButton("Pilih File Manual", primary = false)
        pick.setOnClickListener { pickLauncher.launch(arrayOf("audio/*")) }
        val scan = actionButton("Scan ulang", primary = false)
        scan.setOnClickListener { ensureScan() }
        actions.addView(pick, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = Ui.dp(c, 8) })
        actions.addView(scan, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        col.addView(actions, Ui.matchWrap(c, 10))

        libraryStatus = Ui.text(c, "", 13f, color = ContextCompat.getColor(c, R.color.ink_soft))
        col.addView(libraryStatus, Ui.matchWrap(c, 8))

        libraryAdapter = TrackAdapter(
            onPlay = { index, list -> Playback.play(c, list, index) },
            onLike = { t, _ -> toggleLike(t) }
        )
        col.addView(RecyclerView(c).apply {
            layoutManager = LinearLayoutManager(c)
            adapter = libraryAdapter
            clipToPadding = false
            setPadding(0, 0, 0, Ui.dp(c, 220))
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        return col
    }

    private var favoritesSubLabel: TextView? = null

    private fun buildProfile(): View {
        val c = this
        val col = Ui.column(c)
        col.addView(Ui.text(c, "Kamu", 30f, bold = true), Ui.matchWrap(c, 12))

        val fav = Ui.card(c)
        fav.isClickable = true
        fav.setOnClickListener { startActivity(android.content.Intent(c, MyPlaylistActivity::class.java)) }
        fav.addView(Ui.text(c, "Lagu Favorit", 16f, bold = true), Ui.matchWrap(c, 4))
        profileCount = Ui.text(c, "", 13f, color = ContextCompat.getColor(c, R.color.ink_soft))
        fav.addView(profileCount)
        col.addView(fav, Ui.matchWrap(c, 12))

        val info = Ui.card(c)
        profileSongs = Ui.text(c, "", 13f, color = ContextCompat.getColor(c, R.color.ink_soft))
        info.addView(profileSongs, Ui.matchWrap(c, 12))
        val scan = actionButton("Scan ulang musik", primary = false)
        scan.setOnClickListener { ensureScan() }
        info.addView(scan, Ui.matchWrap(c, 8))
        val pick = actionButton("Pilih File Manual", primary = false)
        pick.setOnClickListener { pickLauncher.launch(arrayOf("audio/*")) }
        info.addView(pick)
        col.addView(info)
        return col
    }

    private fun renderProfile() {
        if (!::profileCount.isInitialized) return
        val n = Favorites.all.value.size
        profileCount.text = "$n lagu disukai"
        profileSongs.text = "Lagu di perangkat: ${songs.count { it.id >= 0 }}"
    }

    private fun refreshLibraryStatus() {
        if (!::libraryStatus.isInitialized) return
        val n = songs.size
        libraryStatus.text = when {
            Library.scanning.value -> "Memindai musik..."
            n == 0 -> "Belum ada lagu. Izinkan akses musik atau pilih file manual."
            else -> "$n lagu"
        }
        favoritesSubLabel?.text = "${Favorites.all.value.size} lagu yang disukai"
    }

    private fun buildMini(): LinearLayout {
        val c = this
        val box = Ui.column(c).apply {
            setBackgroundResource(R.drawable.bg_glass_bar)
            visibility = View.GONE
            isClickable = true
            setOnClickListener { controller?.let { FullPlayer(c, it).show() } }
        }
        miniBuffer = ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = true
            visibility = View.GONE
        }
        box.addView(miniBuffer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(c, 3)))

        val row = Ui.row(c).apply {
            val p = Ui.dp(c, 10)
            setPadding(p, p, p, p)
        }
        miniArt = ImageView(c).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
        }
        row.addView(miniArt, LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)))
        val texts = Ui.column(c).apply { setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 8), 0) }
        miniTitle = Ui.text(c, "", 14f, bold = true).apply { maxLines = 1 }
        miniArtist = Ui.text(c, "", 12f, color = ContextCompat.getColor(c, R.color.ink_soft)).apply { maxLines = 1 }
        texts.addView(miniTitle)
        texts.addView(miniArtist)
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        miniHeart = ImageView(c).apply {
            val p = Ui.dp(c, 8)
            setPadding(p, p, p, p)
            isClickable = true
            setOnClickListener { v ->
                val item = controller?.currentMediaItem ?: return@setOnClickListener
                Ui.haptic(v)
                Ui.bounce(v)
                Favorites.toggle(c, trackFrom(item)) { }
            }
        }
        row.addView(miniHeart, LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)))
        miniPlay = ImageView(c).apply {
            setBackgroundResource(R.drawable.bg_card_white)
            val p = Ui.dp(c, 10)
            setPadding(p, p, p, p)
            isClickable = true
            setOnClickListener {
                val ctl = controller ?: return@setOnClickListener
                if (ctl.currentMediaItem == null) return@setOnClickListener
                if (ctl.isPlaying) ctl.pause() else ctl.play()
            }
        }
        row.addView(miniPlay, LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)))
        val next = ImageView(c).apply {
            setImageResource(android.R.drawable.ic_media_next)
            val p = Ui.dp(c, 10)
            setPadding(p, p, p, p)
            isClickable = true
            setOnClickListener { controller?.seekToNext() }
        }
        row.addView(next, LinearLayout.LayoutParams(Ui.dp(c, 44), Ui.dp(c, 44)))
        box.addView(row)
        return box
    }

    private fun buildNav(): LinearLayout {
        val c = this
        val bar = Ui.row(c).apply {
            setBackgroundResource(R.drawable.bg_glass_bar)
            val p = Ui.dp(c, 6)
            setPadding(p, p, p, p)
        }
        TAB_LABELS.forEachIndexed { index, label ->
            val tv = Ui.text(c, label, 13f, bold = true).apply {
                gravity = Gravity.CENTER
                val p = Ui.dp(c, 10)
                setPadding(p, p, p, p)
                isClickable = true
                setOnClickListener { selectTab(index) }
            }
            navViews.add(tv)
            bar.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        return bar
    }

    private fun selectTab(tab: Int) {
        for ((k, v) in pageViews) v.visibility = if (k == tab) View.VISIBLE else View.GONE
        navViews.forEachIndexed { i, tv ->
            tv.setTextColor(ContextCompat.getColor(this, if (i == tab) R.color.accent else R.color.ink_soft))
        }
    }

    private fun toggleLike(t: Track) {
        Favorites.toggle(this, t) { liked ->
            Toast.makeText(this, if (liked) "Ditambahkan ke My Playlist" else "Dihapus dari My Playlist", Toast.LENGTH_SHORT).show()
        }
    }

    private fun trackFrom(item: MediaItem): Track {
        val id = item.mediaId.toLongOrNull() ?: 0L
        val known = songs.firstOrNull { it.id == id }
        val meta = item.mediaMetadata
        val ctlDur = controller?.takeIf { it.currentMediaItem?.mediaId == item.mediaId }?.duration ?: C.TIME_UNSET
        return Track(
            id = id,
            title = meta.title?.toString() ?: known?.title ?: "Tanpa judul",
            artist = meta.artist?.toString() ?: known?.artist ?: "",
            album = meta.albumTitle?.toString() ?: known?.album ?: "",
            duration = known?.duration ?: if (ctlDur == C.TIME_UNSET || ctlDur < 0) 0L else ctlDur,
            uri = item.localConfiguration?.uri?.toString() ?: known?.uri ?: ""
        )
    }

    private fun refreshMini() {
        if (!::miniBox.isInitialized) return
        val c = controller
        val item = c?.currentMediaItem
        if (c == null || item == null) {
            miniBox.visibility = View.GONE
            return
        }
        miniBox.visibility = View.VISIBLE
        miniTitle.text = item.mediaMetadata.title ?: "Tanpa judul"
        miniArtist.text = item.mediaMetadata.artist ?: ""
        val uri = item.localConfiguration?.uri?.toString()
        if (uri != null && miniArt.tag != uri) { miniArt.tag = uri; Art.load(this, uri, miniArt) }
        miniPlay.setImageResource(if (c.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
        miniBuffer.visibility = if (c.playbackState == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
        val id = item.mediaId.toLongOrNull()
        miniHeart.setImageResource(if (id != null && Favorites.isLiked(id)) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
    }

    private fun ensureScan() {
        if (ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED) {
            Library.scan(this)
            requestNotificationsIfNeeded()
        } else {
            permLauncher.launch(audioPermission)
        }
    }

    private fun requestNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun actionButton(label: String, primary: Boolean): TextView =
        Ui.text(this, label, 14f, bold = true,
            color = ContextCompat.getColor(this, if (primary) android.R.color.white else R.color.ink)).apply {
            gravity = Gravity.CENTER
            setBackgroundResource(if (primary) R.drawable.bg_heart_gradient else R.drawable.bg_card_white)
            val ph = Ui.dp(this@MainActivity, 16)
            val pv = Ui.dp(this@MainActivity, 12)
            setPadding(ph, pv, ph, pv)
            isClickable = true
        }
}
