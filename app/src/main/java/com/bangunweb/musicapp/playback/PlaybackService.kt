package com.bangunweb.musicapp.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.bangunweb.musicapp.ui.MainActivity

/**
 * Layanan musik di background. ExoPlayer menangani audio focus (LOSS pause, LOSS_TRANSIENT duck, GAIN resume).
 * Notifikasi media dibuat otomatis oleh MediaSessionService dengan channel bertingkat rendah.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var player: ExoPlayer? = null

    override fun onCreate() {
        super.onCreate()
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player = exo

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        session = MediaSession.Builder(this, exo)
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** Musik tetap jalan saat aplikasi di-swipe dari recents. Tidak ada stopSelf di sini. */
    override fun onTaskRemoved(rootIntent: Intent?) {
    }

    override fun onDestroy() {
        session?.run {
            player?.release()
            release()
        }
        session = null
        player = null
        super.onDestroy()
    }
}
