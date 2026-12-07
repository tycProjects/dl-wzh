package com.bangunweb.musicapp.playback

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/** Satu koneksi MediaController untuk seluruh UI. Callback menunggu sampai koneksi siap. */
object PlayerConnector {

    private val main = Handler(Looper.getMainLooper())
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null
    private val waiting = mutableListOf<(MediaController) -> Unit>()
    private var failed = false

    fun get(context: Context, onReady: (MediaController) -> Unit) {
        val ready = controller
        if (ready != null) {
            onReady(ready)
            return
        }
        synchronized(waiting) { waiting.add(onReady) }
        if (future != null) return
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        future = f
        f.addListener({
            try {
                val c = f.get()
                controller = c
                val pending = synchronized(waiting) { waiting.toList().also { waiting.clear() } }
                main.post { pending.forEach { it(c) } }
            } catch (e: Exception) {
                failed = true
                future = null
                synchronized(waiting) { waiting.clear() }
            }
        }, ContextCompat.getMainExecutor(app))
    }

    fun isFailed(): Boolean = failed
}
