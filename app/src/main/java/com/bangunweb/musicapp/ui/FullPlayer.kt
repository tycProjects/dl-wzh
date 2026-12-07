package com.bangunweb.musicapp.ui

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import com.bangunweb.musicapp.R
import com.bangunweb.musicapp.data.Favorites
import com.bangunweb.musicapp.data.Track
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Pemutar penuh dalam bottom sheet. Semua kontrol langsung ke MediaController. */
class FullPlayer(private val activity: Activity, private val controller: MediaController) {

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var likeJob: Job? = null

    fun show() {
        val c = activity
        val sheet = BottomSheetDialog(c)
        val root = Ui.column(c).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            val p = Ui.dp(c, 24)
            setPadding(p, Ui.dp(c, 16), p, p)
        }

        val cover = ImageView(c).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundResource(R.drawable.bg_card_white)
            clipToOutline = true
        }
        root.addView(cover, LinearLayout.LayoutParams(Ui.dp(c, 260), Ui.dp(c, 260)).apply {
            bottomMargin = Ui.dp(c, 20)
        })

        val title = Ui.text(c, "", 22f, bold = true)
        title.gravity = Gravity.CENTER_HORIZONTAL
        title.maxLines = 1
        title.ellipsize = android.text.TextUtils.TruncateAt.END
        root.addView(title)
        val artist = Ui.text(c, "", 14f, color = ContextCompat.getColor(c, R.color.ink_soft))
        artist.gravity = Gravity.CENTER_HORIZONTAL
        artist.maxLines = 1
        root.addView(artist, Ui.matchWrap(c, 16))

        val seek = SeekBar(c)
        root.addView(seek, Ui.matchWrap(c, 4))
        val times = Ui.row(c).apply { gravity = Gravity.CENTER_VERTICAL }
        val pos = Ui.text(c, "0:00", 12f, color = ContextCompat.getColor(c, R.color.ink_soft))
        val dur = Ui.text(c, "0:00", 12f, color = ContextCompat.getColor(c, R.color.ink_soft))
        times.addView(pos, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        times.addView(dur)
        root.addView(times, Ui.matchWrap(c, 16))

        val controls = Ui.row(c).apply { gravity = Gravity.CENTER }
        val shuffle = Ui.text(c, "Acak", 13f, bold = true)
        val prev = ImageView(c).apply { setImageResource(android.R.drawable.ic_media_previous); setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), 0) }
        val play = ImageView(c).apply { setBackgroundResource(R.drawable.bg_card_white); setPadding(Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16), Ui.dp(c, 16)) }
        val next = ImageView(c).apply { setImageResource(android.R.drawable.ic_media_next); setPadding(Ui.dp(c, 12), 0, Ui.dp(c, 12), 0) }
        val repeat = Ui.text(c, "Ulang", 13f, bold = true)
        controls.addView(shuffle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        controls.addView(prev, LinearLayout.LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)))
        controls.addView(play, LinearLayout.LayoutParams(Ui.dp(c, 72), Ui.dp(c, 72)))
        controls.addView(next, LinearLayout.LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)))
        controls.addView(repeat, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(controls, Ui.matchWrap(c, 20))

        val heart = ImageView(c).apply {
            val p = Ui.dp(c, 10)
            setPadding(p, p, p, p)
            isClickable = true
        }
        root.addView(heart, LinearLayout.LayoutParams(Ui.dp(c, 52), Ui.dp(c, 52)))

        sheet.setContentView(root)

        fun currentTrack(): Track? {
            val item = controller.currentMediaItem ?: return null
            val id = item.mediaId.toLongOrNull() ?: return null
            val meta = item.mediaMetadata
            return Track(
                id,
                meta.title?.toString() ?: "Tanpa judul",
                meta.artist?.toString() ?: "",
                meta.albumTitle?.toString() ?: "",
                controller.duration.let { if (it == C.TIME_UNSET || it < 0) 0L else it },
                item.localConfiguration?.uri?.toString() ?: ""
            )
        }

        fun refresh() {
            val t = currentTrack()
            title.text = t?.title ?: "Belum ada lagu"
            artist.text = t?.artist ?: ""
            if (t != null) Art.load(c, t.uri, cover)
            play.setImageResource(if (controller.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play)
            val d = controller.duration
            val known = d != C.TIME_UNSET && d > 0
            seek.max = if (known) d.toInt() else 0
            seek.isEnabled = known
            dur.text = Ui.formatMs(if (known) d else 0)
            shuffle.alpha = if (controller.shuffleModeEnabled) 1f else 0.4f
            shuffle.setTextColor(ContextCompat.getColor(c, if (controller.shuffleModeEnabled) R.color.accent else R.color.ink))
            val repeatOn = controller.repeatMode != Player.REPEAT_MODE_OFF
            repeat.text = if (controller.repeatMode == Player.REPEAT_MODE_ONE) "Ulang 1" else "Ulang"
            repeat.setTextColor(ContextCompat.getColor(c, if (repeatOn) R.color.accent else R.color.ink))
            val liked = t != null && Favorites.isLiked(t.id)
            heart.setImageResource(if (liked) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline)
        }

        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                refresh()
            }
        }
        controller.addListener(listener)

        val tick = object : Runnable {
            override fun run() {
                val p = controller.currentPosition.coerceAtLeast(0L)
                pos.text = Ui.formatMs(p)
                if (seek.isEnabled && !seek.isPressed) seek.progress = p.coerceAtMost(seek.max.toLong()).toInt()
                handler.postDelayed(this, 500)
            }
        }
        handler.post(tick)

        play.setOnClickListener {
            if (controller.currentMediaItem == null) return@setOnClickListener
            if (controller.isPlaying) controller.pause() else controller.play()
        }
        prev.setOnClickListener { controller.seekToPrevious() }
        next.setOnClickListener { controller.seekToNext() }
        shuffle.setOnClickListener { controller.shuffleModeEnabled = !controller.shuffleModeEnabled }
        repeat.setOnClickListener {
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                if (fromUser) pos.text = Ui.formatMs(p.toLong())
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {
                controller.seekTo(s.progress.toLong())
            }
        })
        heart.setOnClickListener { v ->
            val t = currentTrack() ?: return@setOnClickListener
            Ui.haptic(v)
            Ui.bounce(v)
            Favorites.toggle(c, t) { nowLiked ->
                android.widget.Toast.makeText(
                    c,
                    if (nowLiked) "Ditambahkan ke My Playlist" else "Dihapus dari My Playlist",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                refresh()
            }
        }

        likeJob = scope.launch {
            Favorites.ids.collect { refresh() }
        }

        sheet.setOnDismissListener {
            controller.removeListener(listener)
            handler.removeCallbacksAndMessages(null)
            likeJob?.cancel()
        }
        refresh()
        sheet.show()
    }
}
