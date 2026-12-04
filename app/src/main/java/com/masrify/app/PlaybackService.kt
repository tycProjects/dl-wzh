package com.masrify.app

import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

/** Notifikasi & kontrol lockscreen/Bluetooth. Memakai player singleton dari App. */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() { super.onCreate(); session = MediaSession.Builder(this, App.i.player).build() }
    override fun onGetSession(c: MediaSession.ControllerInfo) = session
    override fun onTaskRemoved(rootIntent: android.content.Intent?) {
        if (!App.i.player.playWhenReady) stopSelf()
    }
    override fun onDestroy() { session?.release(); session = null; super.onDestroy() }
}
