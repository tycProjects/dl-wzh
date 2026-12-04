package com.masrify.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.masrify.app.data.Store
import com.masrify.app.data.Track
import com.masrify.app.data.YtMusic
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

class App : Application() {
    companion object {
        lateinit var i: App; private set
    }
    lateinit var store: Store
    lateinit var player: ExoPlayer
    /** videoId -> info stream yang sudah di-resolve (URL + format). */
    val streams = ConcurrentHashMap<String, StreamResolver.Resolved>()
    val tracks = ConcurrentHashMap<String, Track>()

    override fun onCreate() {
        super.onCreate()
        i = this
        store = Store(this)
        StreamResolver.init()
        val http = OkHttpClient()
        val resolving = ResolvingDataSource.Factory(
            DefaultDataSource.Factory(this, OkHttpDataSource.Factory(http))
        ) { spec ->
            val id = spec.uri.host ?: return@Factory spec
            val r = streams.getOrPut(id) { StreamResolver.resolve(id) }
            spec.withUri(android.net.Uri.parse(r.url))
        }
        // Buffer kecil = hemat RAM
        val load = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 40_000, 1_500, 3_000).build()
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(resolving))
            .setLoadControl(load)
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        // statistik waktu dengar + riwayat
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
                item?.mediaId?.let { tracks[it] }?.let(store::onPlay)
                if (item != null && player.mediaItemCount - player.currentMediaItemIndex <= 2) queueMore(item.mediaId)
            }
        })
        Handler(Looper.getMainLooper()).post(object : Runnable {
            override fun run() {
                if (player.isPlaying) store.addListened(5_000)
                Handler(Looper.getMainLooper()).postDelayed(this, 5_000)
            }
        })
    }

    @Volatile private var loadingMore = false
    /** Autoplay: tambahkan lagu berikutnya dari getUpNexts bila antrean hampir habis. */
    private fun queueMore(videoId: String) {
        if (loadingMore) return; loadingMore = true
        kotlin.concurrent.thread(name = "upnext") {
            val more = runCatching { YtMusic.upNexts(videoId) }.getOrDefault(emptyList())
            Handler(Looper.getMainLooper()).post {
                val have = (0 until player.mediaItemCount).map { player.getMediaItemAt(it).mediaId }.toSet()
                more.filter { it.id !in have }.take(20).forEach { player.addMediaItem(mediaItem(it)) }
                loadingMore = false
            }
        }
    }

    fun mediaItem(t: Track): MediaItem {
        tracks[t.id] = t
        return MediaItem.Builder().setMediaId(t.id).setUri("masrify://${t.id}")
            .setMediaMetadata(MediaMetadata.Builder().setTitle(t.title).setArtist(t.artist)
                .setAlbumTitle(t.album).setArtworkUri(android.net.Uri.parse(t.thumb)).build()).build()
    }

    /** Putar [list] mulai dari indeks [index]. */
    fun play(list: List<Track>, index: Int) {
        player.setMediaItems(list.map(::mediaItem), index, 0)
        player.prepare(); player.play()
        startService(android.content.Intent(this, PlaybackService::class.java))
    }
}
