package com.faris.island.service

import kotlinx.coroutines.sync.withPermit
import com.faris.island.util.IslandDiagnostics

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.Color
import com.faris.island.core.Controls
import com.faris.island.core.IslandActivity
import com.faris.island.core.WaHistory
import com.faris.island.core.IslandBus
import com.faris.island.media.LyricsProvider
import com.faris.island.media.ArtStore
import kotlinx.coroutines.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.abs

class WhatsAppNotificationListener : NotificationListenerService() {

    companion object {
        /** Window in which an identical timestamp-less notification counts as a repost, not a new message. */
        private const val TIMELESS_DEDUPE_MS = 60_000L
        private const val MAX_LYRIC_AUTO_RETRIES = 1
        /** Aksen bila sampul tanpa warna (hitam/putih/abu) atau gagal dibaca. Cerah, bukan putih. */
        private val ACCENT_FALLBACK = Color(0xFF5B8DEF)
        private const val LYRIC_RETRY_BACKOFF_MS = 2_200L
        private const val ACTIVE_EVENT_COALESCE_MS = 150L
        private const val SESSION_PICK_GAP_MS = 1_500L
        /** Lagu harus bertahan sekian ms sebelum sampulnya di-decode; skip cepat tidak membuat bitmap. */
        private const val ART_SETTLE_MS = 2_000L
        /** Backdrop is prewarmed once the track has played this long. */
        /** Track changes before a restart is considered, and the playback time the track needs before it restarts. */
        private const val TRACK_RESTART_AFTER_CHANGES = 10
        private const val TRACK_RESTART_AFTER_PLAY_MS = 20_000L
        private const val RESTART_PREFS_NAME = "island_restart"
        private const val KEY_LAST_TRACK_KEY = "last_track_key"
        private const val KEY_TRACK_CHANGES = "track_changes"
        /** Same key and file as MainActivity (island_restart): the boot mark it compares on open. */
        private const val KEY_BOOT_TIME = "boot_time_ms"
        /** Provider album art lives in Java Bitmaps owned by the MediaSession; its pixels are freed only by GC. */
        private const val TRACK_GC_SETTLE_MS = 1_500L
        private const val TRACK_GC_MIN_INTERVAL_MS = 20_000L
        /** Lirik mulai dicari jauh lebih awal (tak menunggu settle sampul 2 detik) supaya baris
         *  pertama sudah tampil di awal lagu. Tetap ada jeda pendek agar lagu yang di-skip dalam
         *  blip metadata pertama tidak meluncurkan permintaan jaringan. */
        /** Lirik baru dicari setelah lagu sudah berjalan 1,5 detik. Jeda atau ganti lagu sebelum itu membatalkannya. */
        private const val LYRIC_SETTLE_MS = 1_500L
        /** Sebuah lagu dihitung sebagai satu lagu begitu sampulnya tampil, atau sudah diputar selama ini. */
        private const val COUNT_AFTER_PLAY_MS = 10_000L
        /** Minimum waktu antar restart paksa. Mencegah restart berulang setelah aplikasi dibuka lagi. */
        private const val RESTART_COOLDOWN_MS = 3 * 60_000L
        private const val KEY_LAST_RESTART_AT = "last_restart_at_ms"
        @Volatile private var live: WhatsAppNotificationListener? = null

        /** Rotasi layar: restart seperti restart lagu (lihat fireOrientationRestart). */
        fun onOrientationChanged() {
            live?.fireOrientationRestart()
        }

        /** Lepas callback sesi media saat layar mati. onScreenOn -> resyncMedia memasang ulang semuanya. */
        fun pauseMediaWatch() {
            live?.unwatchAll()
        }

        /**
         * Called when the screen turns on. After a long idle Android may have dropped the listener and the
         * media-session callbacks may be stale: reconnect if needed, otherwise re-read the active sessions.
         */
        fun onScreenOn(context: android.content.Context) {
            val l = live
            if (l != null) {
                l.resyncMedia()
                return
            }
            // Not connected. After a long idle Android unbinds the listener, and a single rebind request
            // can be dropped, so nothing ever reconnected it (only force-stop did). Ask again a few times
            // until onListenerConnected sets `live`. One shared sequence: never two at once.
            ensureConnected(context)
        }

        /** Called by the audio-playback callback (event-driven). Reconnects, or re-reads sessions if nothing plays on the island. */
        fun onAudioActivity(context: android.content.Context) {
            val l = live
            if (l == null) ensureConnected(context) else l.resyncIfNotPlaying()
        }

        /**
         * Makes sure the listener is bound. Needed after the permission is first granted and after a
         * Shizuku restart: until it binds there are no media sessions and no WhatsApp banners at all.
         */
        fun ensureConnected(context: android.content.Context) {
            if (live != null) return
            // Single flight: a new call restarts the one sequence instead of stacking another.
            rebindHandler.removeCallbacks(rebindTask)
            rebindApp = context.applicationContext
            rebindStep = 0
            requestListenerRebind(context.applicationContext)
            RebindPolicy.delayAfter(0)?.let { rebindHandler.postDelayed(rebindTask, it) }
        }

        private var rebindApp: android.content.Context? = null
        private var rebindStep = 0
        private val rebindTask: Runnable = Runnable {
            val app = rebindApp
            // Stop as soon as it is connected, or while the screen is off (onScreenOn starts it again).
            if (app == null || live != null || !com.faris.island.core.ScreenState.interactive.value) {
                cancelPendingRebind()
            } else {
                requestListenerRebind(app)
                rebindStep++
                val next = RebindPolicy.delayAfter(rebindStep)
                if (next != null) rebindHandler.postDelayed(rebindTask, next) else cancelPendingRebind()
            }
        }

        /** Drops the pending retries and the context reference. */
        private fun cancelPendingRebind(): Unit {
            rebindHandler.removeCallbacks(rebindTask)
            rebindApp = null
            rebindStep = 0
        }

        /**
         * STAGE 163: swipe kiri/kanan pada banner pulau menghapus notifikasinya sungguhan.
         * Hanya listener yang berwenang membatalkan notifikasi aplikasi lain. Penghapusan dari
         * sistem memicu onNotificationRemoved sehingga kartu pulau bersih secara alami; pemanggil
         * (IslandRoot) tetap memanggil clearWhatsApp sebagai fallback bila listener tidak terikat.
         */
        fun requestCancel(key: String?) {
            if (key.isNullOrBlank()) return
            val l = live ?: return
            runCatching { l.cancelNotification(key) }
                .onFailure {
                    IslandDiagnostics.recordLazy("NOTIF_CANCEL_FAIL") { "key=${key.takeLast(32)} err=${it.message}" }
                }
        }

        private val rebindHandler: android.os.Handler by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }

        /** Called under system memory pressure (see IslandApplication.onTrimMemory). */
        fun onTrimMemory() {
        }

        /** Dipanggil ArtworkBrain setelah ArtworkPolicy memutuskan RELEASE. Hanya mengeksekusi keputusan itu. */
        fun releaseIdleArtwork() {
            com.faris.island.core.IslandBus.dropMediaArtwork()
            com.faris.island.media.ArtStore.clear()
            live?.dropInstanceArtwork()
        }

        /** True selama dekode artwork sedang berjalan. ArtworkPolicy menunda pelepasan saat ini. */
        fun artworkBusy(): Boolean = live?.artworkDecodeJob?.isActive == true

        /** Dipanggil saat layar hidup kembali setelah artwork dilepas: decode ulang untuk lagu yang sedang aktif. */
        fun restoreIdleArtwork() {
            live?.let { l -> l.activeController?.let(l::updateMedia) }
        }

        /** Called by the renderer when the explicit Low-End switch changes. */
        fun onLowEndModeChanged(enabled: Boolean) {
            live?.applyLowEndMode(enabled)
        }

        /** Called when accessibility confirms the user opened an app represented by banners. */
        fun onAppOpened(packageName: String) {
            if (packageName.isNotBlank()) live?.cancelAvatarJobsForPackage(packageName)
        }

        private fun requestListenerRebind(context: android.content.Context) {
            runCatching {
                android.service.notification.NotificationListenerService.requestRebind(
                    ComponentName(context, WhatsAppNotificationListener::class.java)
                )
            }
            IslandDiagnostics.recordLazy("LISTENER_REBIND") { "requested connected=${live != null}" }
        }
    }

    /** Re-reads the active media sessions now, so playback resumed after idle is shown again. */
    private fun resyncMedia() {
        val comp = ComponentName(this, WhatsAppNotificationListener::class.java)
        runCatching { handleSessions(mediaSessionManager?.getActiveSessions(comp)) }
    }

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> com.faris.island.util.IslandDiagnostics.recordError("WhatsAppListener", "coroutine", e) })
    private val lyricsProvider = LyricsProvider()
    private val whatsAppPackages = setOf("com.whatsapp", "com.whatsapp.w4b")

    /** Notification keys already alerted in this listener session. Bounded to avoid unbounded growth. */
    private val alertedNotificationKeys = LinkedHashSet<String>()
    /** Last message-content fingerprint per notification key. */
    private val lastProcessedText = LinkedHashMap<String, String>(96, 0.75f, true)
    /** Message-level dedupe across notification-key changes/reposts, bounded for long sessions. */
    private val seenMessageFingerprints = LinkedHashSet<String>()
    /** Last alert time of timestamp-less fingerprints (see messageFingerprint). Guarded by alertedNotificationKeys. */
    private val timelessSeenAt = LinkedHashMap<String, Long>()
    /** One avatar decode per active banner slot; replaced/removed slots cancel their old work. */
    private val avatarJobsBySlot = LinkedHashMap<String, Job>()
    /** Limits concurrent avatar/icon decodes during notification bursts. */
    private val avatarDecodeGate = kotlinx.coroutines.sync.Semaphore(2)
    private val avatarNotificationToSlot = HashMap<String, String>()
    private val avatarJobNotificationBySlot = HashMap<String, String>()

    @Synchronized
    private fun cancelAvatarJobForNotification(notificationKey: String) {
        val slot = avatarNotificationToSlot.remove(notificationKey) ?: return
        if (avatarJobNotificationBySlot[slot] == notificationKey) {
            avatarJobsBySlot.remove(slot)?.cancel()
            avatarJobNotificationBySlot.remove(slot)
        }
    }

    @Synchronized
    private fun cancelAvatarJobsForPackage(packageName: String) {
        val prefix = "$packageName|"
        val slots = avatarJobsBySlot.keys.filter { it.startsWith(prefix) }
        slots.forEach { slot ->
            avatarJobsBySlot.remove(slot)?.cancel()
            avatarJobNotificationBySlot.remove(slot)?.let(avatarNotificationToSlot::remove)
        }
    }

    @Synchronized
    private fun cancelAllAvatarJobs() {
        avatarJobsBySlot.values.forEach { it.cancel() }
        avatarJobsBySlot.clear()
        avatarNotificationToSlot.clear()
        avatarJobNotificationBySlot.clear()
    }

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var mediaUpdateJob: Job? = null
    private var artworkDecodeJob: Job? = null
    @Volatile private var lastTrackGcAtMs = 0L
    /** Track whose artwork decode failed or returned nothing. Never retried per playback event. */
    @Volatile private var artFailedKey: String? = null
    private var pendingTrackKey: String? = null
    /** Track identity currently on screen. Background results must match both session and track. */
    private var currentTrackKey: String? = null
    @Volatile private var currentTrackController: MediaController? = null
    /** Monotonic token invalidates work from every previous session/track selection. */
    @Volatile private var trackGeneration: Long = 0L
    private var cachedTrackKey: String? = null
    private var cachedLyrics: List<com.faris.island.core.LyricLine> = emptyList()
    private var lyricFailKey: String? = null
    private var lyricFailAt: Long = 0L
    /** One bounded, event-triggered retry for transient provider/network failures; never a poll loop. */
    private var lyricRetryJob: Job? = null
    private var lyricRetryCount: Int = 0
    private var cachedAccentTrackKey: String? = null
    private var cachedAccent: Color? = null
    // Artwork is cached per track. MediaController.getMetadata() returns a NEW Bitmap
    // instance on every call (binder copy); passing those to Compose made the blurred
    // backdrop rebuild + cross-fade on every playback callback (the ~2 s flicker).
    private var appliedLowEndMode: Boolean = com.faris.island.core.DeviceProfile.staticGlass
    private var lastPushed: IslandActivity.Media? = null
    private var lastPushedAt: Long = 0L

    private val sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        handleSessions(controllers)
    }

    // Every candidate session is watched, not only the selected one. After a long idle a player often keeps a
    // session with no state/metadata yet (rank 0 = never selected). With a callback on the selected session only,
    // nothing fired when that player started, so the capsule stayed hidden. Callbacks are event-driven: no polling.
    private var watched: List<Pair<MediaController, MediaController.Callback>> = emptyList()

    private fun unwatchAll() {
        watched.forEach { (c, cb) -> runCatching { c.unregisterCallback(cb) } }
        watched = emptyList()
    }

    /** Same media session even when MediaSessionManager handed out a new MediaController object. */
    private fun sameSession(a: MediaController?, b: MediaController?): Boolean =
        a === b || (a != null && b != null && a.sessionToken == b.sessionToken)

    /** True only for the exact callback currently registered for this controller. */
    private fun isCurrentWatch(controller: MediaController, callback: MediaController.Callback): Boolean =
        watched.any { (registeredController, registeredCallback) ->
            registeredController === controller && registeredCallback === callback
        }

    /**
     * Reconcile registrations by controller identity. MediaSession callbacks can arrive very often;
     * tearing down and re-registering every controller on each event creates needless Binder work
     * and a window in which a still-active session has no observer.
     */
    private fun watchAll(controllers: List<MediaController>) {
        val desired = ArrayList<MediaController>(controllers.size)
        controllers.forEach { candidate ->
            if (desired.none { it === candidate }) desired.add(candidate)
        }

        val retained = watched.filter { (controller, _) -> desired.any { sameSession(it, controller) } }
        val removed = watched.filter { (controller, _) -> desired.none { sameSession(it, controller) } }
        removed.forEach { (controller, callback) ->
            runCatching { controller.unregisterCallback(callback) }
        }

        val added = desired.filter { candidate -> retained.none { sameSession(it.first, candidate) } }.map { controller ->
            var callbackRef: MediaController.Callback? = null
            val callback = object : MediaController.Callback() {
                private fun dispatchIfCurrent(immediate: Boolean = false) {
                    val registeredCallback = callbackRef ?: return
                    if (isCurrentWatch(controller, registeredCallback) && live === this@WhatsAppNotificationListener) {
                        onSessionEvent(controller, immediate)
                    }
                }

                override fun onMetadataChanged(metadata: MediaMetadata?) = dispatchIfCurrent()
                // Play/pause berubah: ikon tidak boleh menunggu jendela gabung 150 ms.
                override fun onPlaybackStateChanged(state: PlaybackState?) =
                    dispatchIfCurrent(immediate = (state?.state == PlaybackState.STATE_PLAYING) != lastPushed?.isPlaying)
                // Some players publish the like/repeat state through session extras only.
                override fun onExtrasChanged(extras: Bundle?) = dispatchIfCurrent()
            }
            callbackRef = callback
            runCatching { controller.registerCallback(callback) }
            controller to callback
        }
        watched = retained + added
    }

    // Pemutar bisa mengirim callback playback/metadata/extras berkali-kali per detik, dan SEMUA sesi media
    // (YouTube, TikTok, Chrome, dll.) diawasi. Sebelumnya tiap event menjalankan pembaruan penuh
    // (atau pemilihan ulang sesi dengan banyak panggilan binder) di main thread. Sekarang event digabung:
    // sesi aktif maksimal satu pembaruan per ACTIVE_EVENT_COALESCE_MS, sesi lain maksimal satu pemilihan
    // ulang per SESSION_PICK_GAP_MS. Perubahan play/pause tetap tertunda hanya ~150 ms.
    private var activeEventPending = false
    private val activeEventRunnable = Runnable {
        activeEventPending = false
        if (live === this) activeController?.let { updateMedia(it) }
    }
    private var sessionPickPending = false
    private var lastSessionPickAt = 0L
    private val sessionPickRunnable = Runnable {
        sessionPickPending = false
        if (live === this) {
            lastSessionPickAt = SystemClock.elapsedRealtime()
            handleSessions(watched.map { it.first })
        }
    }

    private fun onSessionEvent(c: MediaController, immediate: Boolean = false) {
        if (sameSession(c, activeController)) {
            if (immediate) {
                refreshHandler.removeCallbacks(activeEventRunnable)
                activeEventPending = false
                updateMedia(c)
            } else if (!activeEventPending) {
                activeEventPending = true
                refreshHandler.postDelayed(activeEventRunnable, ACTIVE_EVENT_COALESCE_MS)
            }
        } else if (live === this) {
            // Another session changed (e.g. a player that just started): pick again among the watched ones.
            val now = SystemClock.elapsedRealtime()
            if (now - lastSessionPickAt >= SESSION_PICK_GAP_MS) {
                lastSessionPickAt = now
                handleSessions(watched.map { it.first })
            } else if (!sessionPickPending) {
                sessionPickPending = true
                refreshHandler.postDelayed(sessionPickRunnable, SESSION_PICK_GAP_MS)
            }
        }
    }

    private var lastAudioResyncAt = 0L
    private val audioResyncRunnable = Runnable {
        if (live === this) resyncMedia()
    }

    /** Audio started/stopped somewhere. If the island shows no playing media, re-read the sessions once. */
    private fun resyncIfNotPlaying() {
        if (activeController?.playbackState?.state == PlaybackState.STATE_PLAYING) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastAudioResyncAt < 1500L) return
        lastAudioResyncAt = now
        // One owned delayed callback; repeated events coalesce rather than queue anonymous wake-ups.
        refreshHandler.removeCallbacks(audioResyncRunnable)
        refreshHandler.postDelayed(audioResyncRunnable, 700L)
    }

    // Heart and repeat state are event-driven:
    //  1. watched sessions report metadata, playback-state and extras changes,
    //  2. the player's media notification is observed when reposted,
    //  3. Controls listens to the player's repeat-mode callback,
    //  4. expanding the island performs one immediate state read.
    // No delayed retry burst or repeating refresh is scheduled. If a player does not publish
    // a state-change event, its state is refreshed on the next genuine session/notification event.
    /**
     * Lepas artwork setelah lagu dijeda cukup lama (layar tetap menyala). Saat dilanjutkan, artwork didekode
     * sekali lagi. Selama dijeda dan sudah dilepas, updateMedia tidak mendekode ulang (lihat syarat decode).
     */
    private val pauseHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val PAUSE_ART_RELEASE_MS = 180_000L
    private var pauseArtDropped = false
    private val pauseArtReleaseRunnable = Runnable {
        if (lastPushed?.isPlaying == false && artworkDecodeJob?.isActive != true) {
            releaseIdleArtwork()
            pauseArtDropped = true
            IslandDiagnostics.recordLazy("PAUSE_ART_RELEASED") { "afterMs=$PAUSE_ART_RELEASE_MS" }
        }
    }

    private val refreshHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var stateJob: Job? = null
    private var repeatJob: Job? = null
    private val repeatHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var lastRepeatSeekAt = 0L
    /** Like state read from the active player's media notification; null when it shows none. */
    private var mediaNotifLiked: Boolean? = null
    private var mediaNotifPackage: String? = null

    private val refreshBurst = Runnable { refreshLikeAndRepeat() }

    /** Re-reads heart and repeat from the player. Pushes to the UI only when one of them changed. */
    private fun refreshLikeAndRepeat() {
        try {
            com.faris.island.core.ScreenState.refresh(this)
            if (!com.faris.island.core.ScreenState.interactive.value || com.faris.island.core.ScreenState.locked.value) return
            val c = activeController ?: return
            Controls.refreshRepeat()
            val liked = currentLiked(c, c.metadata)
            if (liked != lastPushed?.userLiked) updateMedia(c)
        } catch (_: Exception) {
        }
    }

    private fun isExpandedNow(): Boolean =
        com.faris.island.core.IslandBus.state.value.islandState == com.faris.island.core.IslandState.EXPANDED

    // Status hati hanya dibaca saat panel expanded terbuka (hati tidak tampil di tempat lain).
    // Saat tertutup nilainya null; pembacaan satu kali dilakukan lagi begitu expanded dibuka (refreshBurst).
    private fun currentLiked(controller: MediaController, metadata: MediaMetadata?): Boolean? {
        if (!isExpandedNow()) return null
        return Controls.readLiked(controller, metadata)
            ?: if (mediaNotifPackage == controller.packageName) mediaNotifLiked else null
    }

    /** Restarts the track just before it ends, only while repeat-one is on and the player does not do it itself. */
    private val repeatRunnable = Runnable {
        val c = activeController ?: return@Runnable
        if (!Controls.repeatGuard.value) return@Runnable
        if (c.playbackState?.state != PlaybackState.STATE_PLAYING) return@Runnable
        val now = SystemClock.elapsedRealtime()
        if (now - lastRepeatSeekAt < 1500L) return@Runnable
        lastRepeatSeekAt = now
        c.transportControls.seekTo(0L)
    }

    private fun armRepeatGuard(controller: MediaController?, duration: Long) {
        repeatHandler.removeCallbacks(repeatRunnable)
        if (controller == null || !Controls.repeatGuard.value || duration < 3000L) return
        val st = controller.playbackState ?: return
        if (st.state != PlaybackState.STATE_PLAYING || st.position < 0L) return
        val speed = if (st.playbackSpeed > 0f) st.playbackSpeed else 1f
        val elapsed = (SystemClock.elapsedRealtime() - st.lastPositionUpdateTime).coerceAtLeast(0L)
        val pos = st.position + (elapsed * speed).toLong()
        val remainingMs = ((duration - pos) / speed).toLong()
        // One wake-up per track, 450 ms before the end. Nothing runs between tracks.
        repeatHandler.postDelayed(repeatRunnable, (remainingMs - 450L).coerceAtLeast(0L))
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        live = this
        cancelPendingRebind()
        mediaSessionManager = getSystemService(MEDIA_SESSION_SERVICE) as? MediaSessionManager
        stateJob?.cancel()
        stateJob = scope.launch {
            com.faris.island.core.IslandBus.state
                .map { it.islandState == com.faris.island.core.IslandState.EXPANDED }
                .distinctUntilChanged()
                .collect { expanded ->
                    refreshHandler.removeCallbacks(refreshBurst)
                    if (expanded) {
                        // A single read on expansion; subsequent updates arrive through player callbacks.
                        Controls.watchRepeat()
                        refreshHandler.post(refreshBurst)
                    } else {
                        // Ditutup: lepas callback repeat. Status hati tidak dibaca lagi; nilai lama di
                        // lastPushed dibandingkan dengan pembacaan baru pada expand berikutnya.
                        Controls.unwatchRepeat()
                    }
                }
        }
        repeatJob?.cancel()
        repeatJob = scope.launch {
            // Turning repeat-one on/off (or the player confirming it) re-plans the end-of-track restart.
            Controls.repeatGuard.collect { armRepeatGuard(activeController, activeController?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) }
        }
        try {
            val component = ComponentName(this, WhatsAppNotificationListener::class.java)
            // Defensive remove-before-add: a repeated connected callback must not register
            // the same listener twice and amplify every session event.
            runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) }
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionListener, component)
            handleSessions(mediaSessionManager?.getActiveSessions(component))
            // Notifications already in the tray when the listener (re)connects were alerted before.
            // Remember them so a reconnect never replays their banner.
            // A WhatsApp message that arrived while the listener was unbound is still in the tray. It is new
            // to the user (opening the chat removes it from the tray), so show it. Older tray entries are
            // marked as already seen, so a reconnect never replays old banners.
            val now = System.currentTimeMillis()
            val missed = ArrayList<android.service.notification.StatusBarNotification>()
            activeNotifications?.forEach { n ->
                if (isReplayCandidate(n) && now - n.postTime < 120_000L) {
                    missed.add(n)
                } else if (isReplayCandidate(n)) {
                    val extras = n.notification?.extras
                    val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
                    val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
                        ?: extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
                    if (!title.isNullOrBlank() && !text.isNullOrBlank()) {
                        val fingerprint = messageFingerprint(n, title, text)
                        synchronized(alertedNotificationKeys) {
                            alertedNotificationKeys.add(n.key)
                            lastProcessedText[n.key] = fingerprint
                            if (fingerprint.startsWith("T|")) {
                                timelessSeenAt[fingerprint] = SystemClock.elapsedRealtime()
                                while (timelessSeenAt.size > 200) timelessSeenAt.remove(timelessSeenAt.keys.first())
                            } else {
                                seenMessageFingerprints.add(fingerprint)
                                while (seenMessageFingerprints.size > 300) {
                                    seenMessageFingerprints.remove(seenMessageFingerprints.first())
                                }
                            }
                        }
                    }
                }
            }
            // Show the messages that were missed while unbound, oldest first. The usual dedupe still applies.
            missed.sortedBy { it.postTime }.forEach { onNotificationPosted(it) }
        } catch (_: SecurityException) {
        }
    }

    /** App name for notifications whose title is empty. Cached by Android, so this is one cheap lookup. */
    private fun appLabelOf(pkg: String): String? = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrNull()

    /** True for a tray notification that could have produced a banner (any app, never ongoing/summary/call/own). */
    private fun isReplayCandidate(n: StatusBarNotification): Boolean {
        if (n.isOngoing || n.packageName == packageName) return false
        val notif = n.notification ?: return false
        return notif.flags and Notification.FLAG_GROUP_SUMMARY == 0 && notif.category != Notification.CATEGORY_CALL
    }

    /**
     * True when Android itself would have vibrated for this notification. Only those get a banner
     * and the side indicator: a silent notification stays in the shade and nothing more.
     * Uses the listener's ranking (the real channel of the posting app); NotificationManager can only
     * read this app's own channels. Falls back to the legacy vibrate flags when no channel exists.
     */
    private fun willVibrate(sbn: StatusBarNotification): Boolean {
        val audio = getSystemService(AUDIO_SERVICE) as? android.media.AudioManager
        val ringer = audio?.ringerMode ?: android.media.AudioManager.RINGER_MODE_NORMAL
        if (ringer == android.media.AudioManager.RINGER_MODE_SILENT) return false
        val ranking = android.service.notification.NotificationListenerService.Ranking()
        val ranked = runCatching { currentRanking?.getRanking(sbn.key, ranking) == true }.getOrDefault(false)
        if (ranked) {
            if (ranking.importance < android.app.NotificationManager.IMPORTANCE_DEFAULT) return false
            if (!ranking.matchesInterruptionFilter()) return false
            val channel = ranking.channel
            if (channel != null) {
                // Vibrate ringer mode also buzzes for notifications that have a sound.
                return channel.shouldVibrate() ||
                    (ringer == android.media.AudioManager.RINGER_MODE_VIBRATE && channel.sound != null)
            }
        }
        val n = sbn.notification ?: return false
        return (n.defaults and Notification.DEFAULT_VIBRATE) != 0 || n.vibrate?.isNotEmpty() == true
    }

    /**
     * Every notification that vibrates enters the island, from any app, with the same banner,
     * stack and dedupe logic that WhatsApp always had. Media is handled separately through
     * MediaSessionManager. Returning here never cancels or alters the system notification.
     */
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        watchMediaNotification(sbn)
        // STAGE 163: SEMUA aplikasi kini boleh memunculkan banner pulau, bukan hanya WhatsApp.
        // Gate generik dipertahankan: notifikasi panggilan, ongoing, group summary, dan notifikasi
        // tanpa getaran/suara tetap dikecualikan (lihat willVibrate). Media tetap ditangani
        // terpisah lewat MediaSessionManager.
        if (sbn.notification?.category == Notification.CATEGORY_CALL) return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return
        val notification = sbn.notification ?: return
        val extras = notification.extras ?: return
        if (notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (!willVibrate(sbn)) {
            return
        }

        val title = (extras.getCharSequence(Notification.EXTRA_TITLE) ?: extras.getCharSequence(Notification.EXTRA_TITLE_BIG))
            ?.toString()?.takeIf { it.isNotBlank() } ?: appLabelOf(sbn.packageName) ?: return
        val text = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT))?.toString().orEmpty()

        // Ignore WhatsApp's maintenance/sync status notices, not actual chats or calls.
        if (isBackgroundStatusNotice(title, text, sbn.isOngoing)) return

        val isGroup = extras.getBoolean("android.isGroupConversation", false) ||
            (sbn.packageName in whatsAppPackages && title.contains(":"))
        // The notification's own message list carries the real profile name of every sender and the
        // earlier messages of the chat. Splitting the title on ":" breaks on group names that contain
        // a colon and gives the group name as the "sender" when the title has none.
        val thread = WaHistory.build(readMessageThread(extras))
        val senderName: String
        val groupName: String?
        if (isGroup) {
            val parts = title.split(":", limit = 2)
            val conversationTitle = extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)
                ?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            groupName = conversationTitle ?: parts.getOrNull(0)?.trim()
            senderName = thread.latestSender
                ?: parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
                ?: title
        } else {
            senderName = title
            groupName = null
        }

        com.faris.island.ai.NotificationDigest.add(senderName, groupName, text)
        val (reply, read) = extractActions(notification)

        val activity = IslandActivity.WhatsApp(
            id = sbn.key,
            senderName = senderName,
            message = text,
            packageName = sbn.packageName,
            isGroup = isGroup,
            groupName = groupName,
            // Avatar decoding is intentionally deferred to Dispatchers.IO below. Notification
            // callbacks run on the service main thread; loading a drawable and scaling its bitmap
            // here can block the first banner frame on slower devices.
            avatar = null,
            messageCount = 1,
            history = thread.previous,
            // Stable slot identity: message apps get one slot per contact/conversation;
            // ordinary notification apps get one slot per package.
            conversationKey = if (notification.category == Notification.CATEGORY_MESSAGE || sbn.packageName in whatsAppPackages) {
                "${sbn.packageName}|${if (isGroup) "group:${groupName.orEmpty().trim().lowercase()}" else "person:${senderName.trim().lowercase()}"}"
            } else "${sbn.packageName}|app",
            isMessaging = notification.category == Notification.CATEGORY_MESSAGE || sbn.packageName in whatsAppPackages,
            replyAction = reply?.actionIntent,
            replyRemoteInputs = reply?.remoteInputs,
            markReadAction = read?.actionIntent,
            contentIntent = notification.contentIntent
        )

        // WhatsApp commonly reuses one StatusBarNotification key for an entire chat.
        // Compare the actual MessagingStyle message timestamps as well as text: two consecutive
        // messages can legitimately contain identical text (for example, "OK" followed by "OK").
        // Metadata-only reposts keep the same message fingerprint and therefore stay silent.
        val fingerprint = messageFingerprint(sbn, title, text)
        val (alertDecision, hasNewMessageContent) = synchronized(alertedNotificationKeys) {
            val seenForKey = sbn.key in alertedNotificationKeys
            val previousFingerprint = lastProcessedText[sbn.key]
            val hasNewMessageContent = previousFingerprint != null && previousFingerprint != fingerprint
            // Dedupe by message, not only by StatusBarNotification key. WhatsApp/OEMs can
            // recreate the notification with a new key after reply/read or a repost.
            val timeless = fingerprint.startsWith("T|")
            val nowMs = SystemClock.elapsedRealtime()
            val seenMessage = if (timeless) {
                // Without a message timestamp identical text ("OK", "ok") is indistinguishable from a
                // repost, so only a quick repeat counts as a duplicate; a later one is a new message.
                timelessSeenAt[fingerprint]?.let { nowMs - it < TIMELESS_DEDUPE_MS } == true
            } else fingerprint in seenMessageFingerprints
            alertedNotificationKeys.add(sbn.key)
            while (alertedNotificationKeys.size > 200) alertedNotificationKeys.remove(alertedNotificationKeys.first())
            lastProcessedText[sbn.key] = fingerprint
            while (lastProcessedText.size > 200) lastProcessedText.remove(lastProcessedText.keys.first())
            if (timeless) {
                if (!seenMessage) timelessSeenAt[fingerprint] = nowMs
                while (timelessSeenAt.size > 200) timelessSeenAt.remove(timelessSeenAt.keys.first())
            } else {
                if (!seenMessage) seenMessageFingerprints.add(fingerprint)
                while (seenMessageFingerprints.size > 300) seenMessageFingerprints.remove(seenMessageFingerprints.first())
            }
            val duplicate = if (timeless) seenMessage else (seenMessage || (seenForKey && !hasNewMessageContent))
            duplicate to hasNewMessageContent
        }
        if (alertDecision) {
            IslandBus.updateWhatsAppInBackground(activity)
            IslandDiagnostics.recordLazy("WA_SILENT_REFRESH") { "key=${sbn.key.takeLast(32)} unchanged-content" }
            return
        }
        if (hasNewMessageContent) {
            IslandDiagnostics.recordLazy("WA_REALERT") { "key=${sbn.key.takeLast(32)} new-message-content" }
        }
        IslandBus.pushActivity(activity)
        IslandDiagnostics.recordLazy("WA_ALERT") { "key=${sbn.key.takeLast(32)}" }
        IslandDiagnostics.recordResourceSnapshot("WA_ALERT")
        // Decode/scale the contact photo away from the main thread. WhatsApp deliberately has
        // no app-icon backdrop fallback: a failed contact-photo decode remains null/transparent.
        // Other apps use their app icon as an opaque fallback. Update only while this identity
        // is still represented in the queue.
        // Same contact and photo already decoded and still queued: reuse it. No new decode for a
        // follow-up message from a chat whose photo is already in memory.
        if (activity.isMessaging && activity.conversationKey.isNotBlank()) {
            IslandBus.reusableAvatar(activity.packageName, activity.conversationKey)?.let { reused ->
                IslandBus.updateWhatsAppInBackground(activity.copy(avatar = reused))
                IslandDiagnostics.recordLazy("AVATAR_REUSED") { "conversation" }
                vibrateOnce()
                return
            }
        }
        val avatarSlot = activity.conversationKey
        // A newer notification for the same contact/app makes the previous avatar decode obsolete.
        synchronized(this) {
            avatarJobsBySlot.remove(avatarSlot)?.cancel()
            avatarJobNotificationBySlot.remove(avatarSlot)?.let(avatarNotificationToSlot::remove)
            avatarNotificationToSlot[sbn.key] = avatarSlot
        }
        lateinit var avatarJob: Job
        avatarJob = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            var avatar: Bitmap? = null
            try {
                // WhatsApp uses the contact photo; other apps fall back to their app icon.
                // Burst guard: at most two decodes (avatarDecodeGate) run at once, so a flood of
                // notifications queues up instead of allocating many bitmaps together. A failed or
                // out-of-memory decode falls back to no avatar and never reaches the app's crash handler.
                val decodedAvatar = try {
                    avatarDecodeGate.withPermit {
                        extractAvatar(notification)
                            ?: if (sbn.packageName !in whatsAppPackages) appIconBitmap(sbn.packageName) else null
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    com.faris.island.util.IslandDiagnostics.recordLazy("AVATAR_DECODE_FAILED") { e.javaClass.simpleName }
                    null
                }
                avatar = decodedAvatar
                currentCoroutineContext().ensureActive()
                if (decodedAvatar != null && !decodedAvatar.isRecycled) {
                    withContext(Dispatchers.Main.immediate) {
                        currentCoroutineContext().ensureActive()
                        IslandBus.updateWhatsAppInBackground(activity.copy(avatar = decodedAvatar))
                        // Transfer ownership inside the publication critical section. If cancellation
                        // is observed as withContext returns, finally must not recycle a bitmap already
                        // published to IslandBus / Compose.
                        avatar = null
                    }
                }
            } finally {
                // If cancellation wins after decode but before publication, release this job's bitmap.
                avatar?.let { if (!it.isRecycled) it.recycle() }
            }
        }
        synchronized(this) {
            avatarJobsBySlot[avatarSlot] = avatarJob
            avatarJobNotificationBySlot[avatarSlot] = sbn.key
        }
        avatarJob.invokeOnCompletion {
            synchronized(this@WhatsAppNotificationListener) {
                if (avatarJobsBySlot[avatarSlot] === avatarJob) avatarJobsBySlot.remove(avatarSlot)
                if (avatarJobNotificationBySlot[avatarSlot] == sbn.key) avatarJobNotificationBySlot.remove(avatarSlot)
                if (avatarNotificationToSlot[sbn.key] == avatarSlot) avatarNotificationToSlot.remove(sbn.key)
            }
        }
        avatarJob.start()
        vibrateOnce()

        // Keep unanswered chats in the island queue. They leave only after an
        // explicit reply/dismiss action or when Android reports notification removal.
    }


    /**
     * Only reads the active player's own media notification (nothing is cancelled or altered). Its action
     * buttons carry the heart state, and players repost it the moment that state changes, so the island
     * learns about a like/unlike done inside the player app without any polling.
     */
    private fun watchMediaNotification(sbn: StatusBarNotification) {
        val c = activeController ?: return
        if (sbn.packageName != c.packageName) return
        val n = sbn.notification ?: return
        if (n.extras?.containsKey("android.mediaSession") != true) return
        val liked = Controls.likeFromNotification(n.actions, sbn.packageName)
        if (mediaNotifPackage == sbn.packageName && mediaNotifLiked == liked) return
        mediaNotifPackage = sbn.packageName
        mediaNotifLiked = liked
        IslandDiagnostics.recordLazy("LIKE_NOTIF") { "pkg=${sbn.packageName} liked=$liked" }
        if ((isExpandedNow() || com.faris.island.core.GameMode.active.value) && liked != null && liked != lastPushed?.userLiked) updateMedia(c)
    }

    /** The player's notification may already be in the tray when its session appears; read it once. */
    private fun primeMediaNotification(controller: MediaController?) {
        controller ?: return
        try {
            activeNotifications?.firstOrNull {
                it.packageName == controller.packageName &&
                    it.notification?.extras?.containsKey("android.mediaSession") == true
            }?.let { watchMediaNotification(it) }
        } catch (_: Exception) {
        }
    }

    /**
     * Cover art is almost always opaque. RGB_565 keeps the same look at half the memory of ARGB_8888, so an
     * opaque bitmap is converted. Any pixel with transparency keeps the original (a transparent PNG would
     * turn black otherwise). The scan runs on the bounded (at most 160 px) bitmap only.
     */
    private fun opaqueToRgb565(src: Bitmap): Bitmap {
        if (src.isRecycled || src.config != Bitmap.Config.ARGB_8888) return src
        val px = IntArray(src.width * src.height)
        src.getPixels(px, 0, src.width, 0, 0, src.width, src.height)
        for (c in px) if ((c ushr 24) != 0xFF) return src
        // Never recycle here: when shrinkArt returned the caller's own bitmap, it still belongs to the media app.
        return src.copy(Bitmap.Config.RGB_565, false) ?: src
    }

    /** Keep notification artwork close to its on-screen pixel size to avoid retaining oversized textures. */
    private fun shrinkArt(src: Bitmap): Bitmap {
        if (src.isRecycled) return src
        val limit = com.faris.island.core.DeviceProfile.sourceArtMaxPx
        val maxSide = maxOf(src.width, src.height)
        val needsCopy = src.config == Bitmap.Config.HARDWARE
        if (maxSide <= limit && !needsCopy) return src

        // Hardware bitmaps cannot be reconfigured. Avoid src.copy(): it allocates a full-size
        // ARGB_8888 bitmap only to shrink it immediately, creating a large native-heap spike.
        // Draw the hardware source directly into the final bounded destination instead.
        val scale = minOf(1f, limit.toFloat() / maxSide.toFloat())
        val width = (src.width * scale).toInt().coerceAtLeast(1)
        val height = (src.height * scale).toInt().coerceAtLeast(1)

        if (needsCopy) {
            return runCatching { com.faris.island.util.drawScaled(src, width, height) }.getOrDefault(src)
        }
        if (maxSide <= limit) return src
        return Bitmap.createScaledBitmap(src, width, height, true)
    }

    /**
     * Stable fingerprint for a WhatsApp notification update. MessagingStyle exposes the latest
     * message timestamps in android.messages, allowing identical consecutive messages to be
     * distinguished without treating avatar/count-only refreshes as new arrivals. If WhatsApp
     * omits that payload, use the notification's post time as a conservative fallback.
     */
    private fun messageFingerprint(sbn: StatusBarNotification, title: String, text: String): String {
        val extras = sbn.notification?.extras
        val messages = extras?.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?.mapNotNull { it as? Bundle }
            ?.takeLast(8)
            .orEmpty()
        if (messages.isNotEmpty()) {
            // MessagingStyle normally contains the conversation history. Fingerprint only its
            // newest incoming item: otherwise a reply/history refresh can look like a new message.
            val latest = messages.last()
            val sender = latest.getCharSequence("sender")?.toString().orEmpty()
            val body = latest.getCharSequence("text")?.toString().orEmpty()
            val timestamp = latest.getLong("time", 0L)
            return "$title|$timestamp|$sender|$body"
        }
        // postTime changes on metadata-only reposts, so it must not be part of the fallback key.
        // "T|" marks a fingerprint with no message timestamp; it can only dedupe reposts in a short window.
        return "T|$title|${text.trim()}"
    }

    /** Messages of a MessagingStyle notification, oldest first. Empty when the app does not provide them. */
    private fun readMessageThread(extras: Bundle): List<WaHistory.Raw> = runCatching {
        extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?.mapNotNull { it as? Bundle }
            ?.takeLast(WaHistory.MAX_PREVIOUS + 1)
            ?.map { b ->
                val person = runCatching {
                    b.getParcelable("sender_person", android.app.Person::class.java)?.name?.toString()
                }.getOrNull()
                WaHistory.Raw(
                    sender = person ?: b.getCharSequence("sender")?.toString(),
                    text = b.getCharSequence("text")?.toString().orEmpty(),
                    time = b.getLong("time", 0L)
                )
            }
            .orEmpty()
    }.getOrDefault(emptyList())

    private fun isBackgroundStatusNotice(title: String, text: String, ongoing: Boolean): Boolean {
        if (ongoing) return true
        // No regex/split/normalization pipeline on the notification callback.
        // WhatsApp's maintenance strings are stable enough for direct case-insensitive checks.
        val combined = (title + " " + text).lowercase()
        return combined.contains("checking for new messages") ||
            combined.contains("check for new messages") ||
            combined.contains("memeriksa pesan baru") ||
            combined.contains("mengecek pesan baru") ||
            combined.contains("memeriksa pesan") ||
            combined.contains("checking messages") ||
            combined.contains("syncing messages") ||
            combined.contains("menyinkronkan pesan") ||
            combined.contains("menyinkronisasi pesan")
    }

    private fun vibrateOnce() {
        try {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val mgr = getSystemService(android.os.VibratorManager::class.java)
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(android.content.Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    android.os.VibrationEffect.createOneShot(45, android.os.VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(45)
            }
        } catch (_: Exception) {
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.packageName == mediaNotifPackage && sbn.notification?.extras?.containsKey("android.mediaSession") == true) {
            mediaNotifLiked = null
        }
        // The banner mirrors the source-notification lifecycle: removal from the shade,
        // app-side cancellation, or successful open/read action removes the matching slot.
        cancelAvatarJobForNotification(sbn.key)
        IslandBus.clearWhatsApp(id = sbn.key)
        val fromIslandDelete = sbn.packageName in whatsAppPackages
        IslandDiagnostics.recordLazy(if (fromIslandDelete) "WA_SOURCE_REMOVED" else "NOTIF_REMOVED") {
            "key=${sbn.key.takeLast(32)} ${if (fromIslandDelete) "kept-in-island" else "pkg=${sbn.packageName}"}"
        }
    }

    private data class Act(val actionIntent: PendingIntent?, val remoteInputs: Array<RemoteInput>?)

    private fun extractActions(n: Notification): Pair<Act?, Act?> {
        val actions = n.actions ?: return null to null
        var reply: Act? = null
        var read: Act? = null
        for (a in actions) {
            val inputs = a.remoteInputs
            val freeFormInputs = inputs?.filter { it.allowFreeFormInput }?.toTypedArray()
            if (!freeFormInputs.isNullOrEmpty() && a.actionIntent != null && reply == null) {
                reply = Act(a.actionIntent, freeFormInputs)
            } else if (read == null) {
                val title = a.title?.toString()?.lowercase() ?: ""
                if (title.contains("read") || title.contains("baca") || title.contains("mark")) {
                    read = Act(a.actionIntent, null)
                }
            }
        }
        if (read == null) {
            // fallback: first non-reply action
            for (a in actions) {
                if (a.remoteInputs.isNullOrEmpty()) {
                    read = Act(a.actionIntent, null)
                    break
                }
            }
        }
        return reply to read
    }

    private fun handleSessions(controllers: List<MediaController>?) {
        // MediaSessionManager order is not a reliable "currently playing" order. Some devices
        // return a stale paused session before the active player; selecting firstOrNull caused
        // metadata=null / paused sessions to mask the song that was actually playing.
        val candidates = controllers.orEmpty().filter {
            it.packageName !in listOf("com.android.systemui", "com.google.android.gms")
        }
        fun sessionRank(controller: MediaController): Int {
            val state = controller.playbackState?.state
            val hasTitle = !controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
            val playbackRank = when (state) {
                PlaybackState.STATE_PLAYING -> 500
                PlaybackState.STATE_BUFFERING -> 400
                PlaybackState.STATE_CONNECTING -> 350
                PlaybackState.STATE_PAUSED -> 250
                PlaybackState.STATE_STOPPED -> 100
                else -> 0
            }
            // A paused session with real track metadata is more useful than a playing but
            // metadata-less stale session; the latter must not mask the actual player.
            return playbackRank + if (hasTitle) 500 else 0
        }
        activeController = candidates.maxByOrNull(::sessionRank)?.takeIf { sessionRank(it) > 0 }
        IslandDiagnostics.recordLazy("MEDIA_SESSION_SELECTED") {
            "count=${candidates.size} selected=${activeController?.packageName ?: "none"} state=${activeController?.playbackState?.state ?: -1} title=${!activeController?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()}"
        }
        Controls.bindSession(this, activeController)
        if (activeController?.packageName != mediaNotifPackage) {
            mediaNotifLiked = null
            mediaNotifPackage = null
            primeMediaNotification(activeController)
        }
        watchAll(candidates)
        updateMedia(activeController)
    }

    /**
     * Invalidates asynchronous work whenever either the controller instance or track identity
     * changes. Comparing only package/title/artist is insufficient: a replacement MediaSession
     * can expose the same metadata while its artwork and lyric request belong to another session.
     * Called on the main thread from updateMedia().
     */
    private fun selectTrack(controller: MediaController?, trackKey: String?) {
        currentTrackController = controller
        if (trackKey == null) {
            // Metadata blip: keep the in-flight art, lyrics and cover of the same track.
            lastPushed = null
            return
        }
        // Same track on a re-created controller: keep jobs and cached cover. No re-decode.
        if (trackKey == currentTrackKey) return
        trackGeneration++
        cancelTrackRestart()
        cancelTrackCount()
        trackStartedAtMs = SystemClock.elapsedRealtime()
        mediaUpdateJob?.cancel()
        mediaUpdateJob = null
        lyricRetryJob?.cancel()
        lyricRetryJob = null
        lyricRetryCount = 0
        artworkDecodeJob?.cancel()
        artworkDecodeJob = null
        pendingTrackKey = null
        currentTrackKey = trackKey
        ArtStore.clear()
        releaseStaleProviderArt(trackKey)
        com.faris.island.util.BitmapRelease.ledger("track_change")
        IslandDiagnostics.recordResourceSnapshot("track_change")
        cachedAccent = null
        cachedAccentTrackKey = null
        artFailedKey = null
        lastPushed = null
    }

    /**
     * Switch the retained media cover to the active renderer's memory budget. Low-End keeps only
     * one tiny source bitmap; Premium asks the active session for its normal bounded cover again.
     * The old bitmap is not forcibly recycled because a just-composed frame may still reference it.
     */
    /** Melepas sisa referensi artwork milik listener. Harus di main thread. */
    internal fun dropInstanceArtwork() {
        lastPushed = lastPushed?.copy(artwork = null)
        providerArt?.let { retireProviderArt(it.third) }
        providerArt = null
    }

    private fun applyLowEndMode(enabled: Boolean) {
        if (appliedLowEndMode == enabled) return
        appliedLowEndMode = enabled
        // Drop the service's retained reference; never recycle a bitmap that a composed frame
        // may still be drawing. updateMedia() re-requests the active track and the existing
        // Dispatchers.Default pipeline rebuilds it at the newly selected bound.
        ArtStore.clear()
        artFailedKey = null
        lastPushed = null
        IslandDiagnostics.recordResourceSnapshot(if (enabled) "LOW_END_ON" else "LOW_END_OFF")
        activeController?.let(::updateMedia)
    }

    /**
     * Measures native heap after a track change has settled (no GC is requested), at most once per [TRACK_GC_MIN_INTERVAL_MS]. The previous
     * track's full-size provider artwork is freed only when the JVM collects it, so without this its
     * native pixels linger after the new song is already on screen. The before/after native sizes are
     * logged so the effect is measured, not assumed. Event-driven: a single delayed launch per change.
     */
    private fun scheduleTrackGc(generation: Long) {
        scope.launch(Dispatchers.Default) {
            delay(TRACK_GC_SETTLE_MS)
            if (trackGeneration != generation) return@launch
            val now = SystemClock.elapsedRealtime()
            if (now - lastTrackGcAtMs < TRACK_GC_MIN_INTERVAL_MS) return@launch
            lastTrackGcAtMs = now
            val beforeKb = android.os.Debug.getNativeHeapAllocatedSize() / 1024
            // Tanpa System.gc(): artwork lama dilepas lewat BitmapRelease (recycle atau BitmapPool), bukan GC.
            val afterKb = android.os.Debug.getNativeHeapAllocatedSize() / 1024
            IslandDiagnostics.recordLazy("TRACK_GC") { "nativeBeforeKb=$beforeKb nativeAfterKb=$afterKb" }
        }
    }

    /** Provider artwork of the current track: (trackKey, the metadata it came from, the bitmap). */
    private var providerArt: Triple<String, MediaMetadata, Bitmap>? = null

    private fun retainProviderArt(trackKey: String, metadata: MediaMetadata?, art: Bitmap) {
        val previous = providerArt
        if (metadata == null) return
        providerArt = Triple(trackKey, metadata, art)
        if (previous != null && previous.third !== art) retireProviderArt(previous.third)
    }

    /**
     * Retires provider artwork once its track is no longer current. The bitmap is recycled only after
     * every lease ends (decode in progress, painter), so a track change during decoding cannot crash it.
     * If recycling stays blocked, the GC backup runs (rate limited). Our own copies never alias this bitmap.
     */
    private fun releaseStaleProviderArt(currentTrackKey: String?) {
        val held = providerArt ?: return
        if (held.first == currentTrackKey) return
        providerArt = null
        retireProviderArt(held.third)
    }

    private fun retireProviderArt(art: Bitmap) {
        com.faris.island.util.BitmapRelease.retireOrFallback(art, "provider_art") { scheduleTrackGc(trackGeneration) }
    }

    /**
     * Restart rule: after 3 track changes, a track that has played for 20 s restarts the service. The count of track
     * changes is saved on disk and reset when a restart is started. A pause cancels the 20 s timer. The restart does not
     * open the app again (see [restartOnceForTrack]).
     */
    private val trackRestartHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var trackRestartArmedKey: String? = null
    /** When the current track started (elapsedRealtime). The 20 s restart rule counts from here. */
    private var trackStartedAtMs = 0L
    /** Track that is counted as a song in this process (its art shown, or 10 s played). */
    private var trackCountedKey: String? = null
    private var countArmKey: String? = null
    private val trackRestartRunnable = Runnable { fireTrackRestart() }

    private fun trackRestartPrefs() = applicationContext.getSharedPreferences(RESTART_PREFS_NAME, MODE_PRIVATE)

    private fun armTrackRestart(key: String, playing: Boolean) {
        if (!playing || key != currentTrackKey) {
            cancelTrackCount()
            cancelTrackRestart()
            return
        }
        // Counting: a song is counted once its art is shown, or after COUNT_AFTER_PLAY_MS of playback.
        if (trackCountedKey != key && countArmKey != key) {
            cancelTrackCount()
            countArmKey = key
            trackRestartHandler.postDelayed(countRunnable, COUNT_AFTER_PLAY_MS)
        }
        // Restart: only a counted song that is still playing can arm it. A track change cancels it (selectTrack).
        if (trackRestartArmedKey == key || trackCountedKey != key) return
        val prefs = trackRestartPrefs()
        if (prefs.getInt(KEY_TRACK_CHANGES, 0) < TRACK_RESTART_AFTER_CHANGES) return
        if (System.currentTimeMillis() - prefs.getLong(KEY_LAST_RESTART_AT, 0L) < RESTART_COOLDOWN_MS) return
        if (com.faris.island.system.ShizukuState.status.value != com.faris.island.system.ShizukuStatus.READY) return
        if (!isAccessibilityOn()) return
        val sinceStart = SystemClock.elapsedRealtime() - trackStartedAtMs
        trackRestartArmedKey = key
        trackRestartHandler.postDelayed(trackRestartRunnable, (TRACK_RESTART_AFTER_PLAY_MS - sinceStart).coerceAtLeast(0L))
    }

    private val countRunnable = Runnable {
        val key = countArmKey ?: return@Runnable
        countArmKey = null
        if (key == currentTrackKey && activeController?.playbackState?.state == PlaybackState.STATE_PLAYING) {
            countTrack(key)
            armTrackRestart(key, true)
        }
    }

    /** Counts a song once. Re-playing the song that was counted last is not a new song. */
    private fun countTrack(key: String) {
        if (trackCountedKey == key) return
        trackCountedKey = key
        val prefs = trackRestartPrefs()
        if (prefs.getString(KEY_LAST_TRACK_KEY, null) == key) return
        prefs.edit()
            .putString(KEY_LAST_TRACK_KEY, key)
            .putInt(KEY_TRACK_CHANGES, prefs.getInt(KEY_TRACK_CHANGES, 0) + 1)
            .apply()
    }

    private fun cancelTrackCount() {
        trackRestartHandler.removeCallbacks(countRunnable)
        countArmKey = null
    }

    /** Playback position now: the last reported position plus the time that passed since, while playing. */
    private fun livePosition(state: PlaybackState?): Long {
        if (state == null) return 0L
        if (state.state != PlaybackState.STATE_PLAYING) return state.position
        val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        return state.position + (elapsed * state.playbackSpeed).toLong()
    }

    private fun cancelTrackRestart() {
        trackRestartHandler.removeCallbacks(trackRestartRunnable)
        trackRestartArmedKey = null
    }

    /** Dipanggil saat orientasi berubah. Memakai jalur restart lagu, tanpa syarat jumlah lagu. */
    private fun fireOrientationRestart() {
        if (lastPushed?.isPlaying != true) return
        if (!com.faris.island.core.ScreenState.interactive.value) return
        scope.launch(Dispatchers.IO) {
            try {
                restartOnceForTrack(lastPushed?.title ?: "orientation", byOrientation = true)
            } catch (error: Exception) {
                IslandDiagnostics.recordError("OrientationRestart", "restart", error)
            }
        }
    }

    private fun fireTrackRestart() {
        val key = trackRestartArmedKey ?: return
        trackRestartArmedKey = null
        if (activeController?.playbackState?.state != PlaybackState.STATE_PLAYING) return
        scope.launch(Dispatchers.IO) {
            try {
                restartOnceForTrack(key)
            } catch (error: Exception) {
                IslandDiagnostics.recordError("TrackRestart", "restart", error)
            }
        }
    }

    /**
     * Procedure, in order. Each step must pass, otherwise nothing is restarted:
     *  1. Accessibility is on and Shizuku is READY. Same gates as the settings restart (MainActivity.hardRestart).
     *  2. The AI is idle, so a restart never interrupts an AI request.
     *  3. At least 3 track changes are counted, and the track has played for 20 s (checked by the caller).
     *  4. The restart slot is free: one restart at a time in this process.
     *  5. The change count is reset on disk. A failed save stops here.
     *  6. The settings flush, then a force-stop with accessibility restore and no relaunch. If it does not start, the
     *     count is restored and the slot is released.
     */
    private suspend fun restartOnceForTrack(key: String, byOrientation: Boolean = false) {
        if (!isAccessibilityOn()) return
        com.faris.island.system.ShizukuState.refresh()
        if (com.faris.island.system.ShizukuState.status.value != com.faris.island.system.ShizukuStatus.READY) return
        if (com.faris.island.ai.AiSession.status.value != com.faris.island.ai.AiSession.Status.IDLE) return
        val prefs = trackRestartPrefs()
        val changes = prefs.getInt(KEY_TRACK_CHANGES, 0)
        if (!byOrientation && changes < TRACK_RESTART_AFTER_CHANGES) return
        if (System.currentTimeMillis() - prefs.getLong(KEY_LAST_RESTART_AT, 0L) < RESTART_COOLDOWN_MS) return
        if (!com.faris.island.system.ShizukuRestart.beginRestart()) return
        // Written together with the count reset. Without this mark, the next open reads this restart as a reboot
        // and starts a second restart (with the "Memulai ulang aplikasi" toast).
        val bootTime = System.currentTimeMillis() - android.os.SystemClock.elapsedRealtime()
        if (!prefs.edit().putInt(KEY_TRACK_CHANGES, 0).putLong(KEY_BOOT_TIME, bootTime)
                .putLong(KEY_LAST_RESTART_AT, System.currentTimeMillis()).commit()) {
            com.faris.island.system.ShizukuRestart.endRestart()
            return
        }
        runCatching { (applicationContext as com.faris.island.IslandApplication).settingsRepository.flush() }
        val started = com.faris.island.system.ShizukuRestart.forceStopRestoreAccessibilityAndRelaunch(
            packageName = packageName,
            userId = android.os.Process.myUid() / 100000,
            accessibility = android.content.ComponentName(this, IslandAccessibilityService::class.java),
            launcher = null
        )
        if (!started) {
            prefs.edit().putInt(KEY_TRACK_CHANGES, changes).commit()
            com.faris.island.system.ShizukuRestart.endRestart()
            com.faris.island.util.IslandDiagnostics.recordLazy("TRACK_RESTART_NOT_STARTED") { "changes=$changes" }
        }
    }

    /** Same check as MainActivity.isAccessibilityEnabled: the service must be in the enabled list. */
    private fun isAccessibilityOn(): Boolean {
        val enabled = android.provider.Settings.Secure.getString(
            contentResolver, android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = android.content.ComponentName(this, IslandAccessibilityService::class.java)
        return enabled.split(':').any { android.content.ComponentName.unflattenFromString(it) == me }
    }

    private fun updateMedia(controller: MediaController?) {
        if (controller == null) {
            selectTrack(null, null)
            ArtStore.clear(); lastPushed = null
            releaseStaleProviderArt(null)
            repeatHandler.removeCallbacks(repeatRunnable)
            Controls.bindSession(this, null)
            IslandBus.clearMedia()
            return
        }
        Controls.mediaController = controller
        val metadata = controller.metadata
        if (metadata == null) {
            // A newly selected session may publish metadata a little later. Invalidate the old
            // session immediately rather than letting its pending artwork/lyrics finish meanwhile.
            selectTrack(controller, null)
            IslandDiagnostics.recordLazy("MEDIA_METADATA_MISSING") { "pkg=${controller.packageName} state=${controller.playbackState?.state ?: -1}" }
            return
        }
        val state = controller.playbackState
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        if (title.isBlank()) {
            selectTrack(controller, null)
            IslandDiagnostics.recordLazy("MEDIA_TITLE_MISSING") { "pkg=${controller.packageName} state=${controller.playbackState?.state ?: -1}" }
            return
        }
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
        val album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)
        // Identity = app + title + artist. Album and duration blink (null or 0, then filled) while a player
        // switches sessions; counting them made one song look like many changes (restart counter, art re-decode).
        val trackKey = "${controller.packageName}|$title|$artist"
        selectTrack(controller, trackKey)
        val generation = trackGeneration
        // Cover art is copied and scaled here, which is too heavy for the main thread: a full-size hardware
        // copy plus a pixel scan stalled the island on every track change. The track is published now
        // without art, and the art is processed in the background and published once it is ready.
        // Playing resets the pause release; a pause (re)arms it. Decode is blocked only while paused AND dropped.
        val playingNow = state?.state == PlaybackState.STATE_PLAYING
        pauseHandler.removeCallbacks(pauseArtReleaseRunnable)
        if (playingNow) pauseArtDropped = false
        else pauseHandler.postDelayed(pauseArtReleaseRunnable, PAUSE_ART_RELEASE_MS)
        val cachedArt = ArtStore.hit(trackKey)
        val cachedHit = cachedArt != null
        // Satu decode per lagu: updateMedia bisa terpanggil beberapa kali sebelum decode selesai.
        val decodeRunning = artworkDecodeJob?.isActive == true
        // containsKey tidak membuka bundle; bitmap baru diambil saat jeda tenang selesai.
        val hasArt = metadata.containsKey(MediaMetadata.METADATA_KEY_ALBUM_ART) ||
            metadata.containsKey(MediaMetadata.METADATA_KEY_ART)
        // Lagu sama, art belum siap (cache belum terisi / trackKey berubah): pertahankan art terakhir yang sudah
        // dipublikasikan. Tanpa ini artwork jadi null lalu kembali bitmap, sehingga artKey di UI berganti terus
        // dan cache backdrop miss berulang.
        val sameSongAsLast = lastPushed?.let { it.title == title && it.artist == artist } == true
        val carriedArt = lastPushed?.artwork?.takeIf { !it.isRecycled }
        val artwork: Bitmap? = if (cachedHit) cachedArt else if (sameSongAsLast) carriedArt else null
        // Decode at most once per track: a failed or empty decode is not retried on every playback event.
        if (!cachedHit && !decodeRunning && hasArt && artFailedKey != trackKey && (playingNow || !pauseArtDropped)) {
            val lowEndAtDecodeStart = com.faris.island.core.DeviceProfile.staticGlass
            artworkDecodeJob = scope.launch(Dispatchers.Default) {
                // Lagu yang di-skip sebelum jeda habis dibatalkan di sini (selectTrack), tanpa decode.
                delay(ART_SETTLE_MS)
                val sourceMetadata = controller.metadata
                val rawArt: Bitmap = sourceMetadata?.let {
                    it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                } ?: run { artFailedKey = trackKey; return@launch }
                if (rawArt.isRecycled) return@launch
                // Lease + retain run together on main and are not cancellable: a cancelled decode can never
                // leave a lease behind, and providerArt is only touched on main (no cross-thread race).
                withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main.immediate) {
                    com.faris.island.util.BitmapRelease.acquireForDraw(rawArt)
                    try {
                        retainProviderArt(trackKey, sourceMetadata, rawArt)
                    } catch (error: Throwable) {
                        // Retain failed: nothing else will release this lease, so release it here.
                        com.faris.island.util.BitmapRelease.releaseForDraw(rawArt)
                        throw error
                    }
                }
                // Track ownership explicitly: rawArt belongs to the media provider; only copies
                // created by this service may be recycled. finally also covers cancellation between
                // decode steps, so a just-created intermediate bitmap cannot leak on a track switch.
                var bounded: Bitmap? = null
                var fetched: Bitmap? = null
                var published = false
                try {
                    val scaled = shrinkArt(rawArt)
                    bounded = scaled
                    currentCoroutineContext().ensureActive()
                    // Ownership: the published bitmap must never be the provider's object (opaqueToRgb565
                    // returns its input when it cannot convert). Otherwise recycling provider art would break us.
                    val converted = opaqueToRgb565(scaled)
                    val decoded = if (converted === rawArt) rawArt.copy(Bitmap.Config.RGB_565, false) else converted
                    fetched = decoded
                    if (decoded == null) { artFailedKey = trackKey; return@launch }
                    // Accent dari artwork (warna dominan), dihitung di background dari bitmap yang sudah dibatasi.
                    val accentArgb = runCatching { com.faris.island.media.DominantColor.fromBitmap(decoded) }.getOrNull()
                    if (scaled !== rawArt && decoded !== scaled && !scaled.isRecycled) scaled.recycle()
                    currentCoroutineContext().ensureActive()
                    withContext(Dispatchers.Main) {
                        val result = decoded
                        val stillCurrent = trackGeneration == generation &&
                            sameSession(currentTrackController, controller) && currentTrackKey == trackKey &&
                            sameSession(activeController, controller)
                        if (!stillCurrent || lowEndAtDecodeStart != com.faris.island.core.DeviceProfile.staticGlass) {
                            // A mode switch invalidates only the decode budget; a stale track/session
                            // must never trigger a refresh of whichever session happens to be active.
                            if (stillCurrent && currentTrackKey == trackKey) {
                                artworkDecodeJob = null // job ini selesai; biarkan decode ulang jalan
                                activeController?.let(::updateMedia)
                            }
                            return@withContext
                        }
                        ArtStore.put(trackKey, result)
                        // The published copy is independent of the provider bitmap, so the provider's
                        // reference is released now instead of at the next track change.
                        releaseStaleProviderArt(null)
                        cachedAccentTrackKey = trackKey
                        cachedAccent = accentArgb?.let { Color(it) }
                        published = true
                        updateMedia(controller)
                    }
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (error: Exception) {
                    artFailedKey = trackKey
                } finally {
                    com.faris.island.util.BitmapRelease.releaseForDraw(rawArt)
                    if (bounded != null && bounded !== rawArt && bounded !== fetched && !bounded.isRecycled) bounded.recycle()
                    if (fetched != null && fetched !== rawArt && !published && !fetched.isRecycled) fetched.recycle()
                }
            }
        }
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        if (artwork != null) countTrack(trackKey)
        armTrackRestart(trackKey, isPlaying)
        val position = state?.position ?: 0L
        // The player's own like state, read fresh: rating, custom actions, then its media notification.
        val userLiked: Boolean? = currentLiked(controller, metadata)
        armRepeatGuard(controller, duration)

        // Playback-state callbacks are frequent. Reuse the current track's cached lyrics
        // and never restart a lyric request unless the actual track identity changes.
        val lyrics = if (cachedTrackKey == trackKey) cachedLyrics else emptyList()
        val accent = if (cachedAccentTrackKey == trackKey) cachedAccent else null
        val livePos = livePosition(state)
        val idx = lyrics.indexOfLast { it.timeMs <= livePos }.let { if (it < 0) 0 else it }
        val media = IslandActivity.Media(
            id = "media_${controller.packageName}",
            title = title,
            artist = artist,
            album = album,
            artwork = artwork,
            isPlaying = isPlaying,
            position = position,
            duration = duration,
            packageName = controller.packageName,
            accentColor = accent,
            lyrics = lyrics,
            currentLyricIndex = idx,
            userLiked = userLiked
        )
        // Skip no-op callbacks (position-only ticks from the player) so the UI is not
        // recomposed for nothing. Position drift under 1.5 s while playing is ignored.
        val prev = lastPushed
        val nowMs = SystemClock.elapsedRealtime()
        if (prev != null && prev.id == media.id && prev.title == title && prev.artist == artist &&
            prev.isPlaying == isPlaying && prev.duration == duration && prev.accentColor == accent &&
            prev.artwork === artwork && prev.lyrics === lyrics && prev.currentLyricIndex == idx && prev.userLiked == userLiked
        ) {
            val expected = if (isPlaying) prev.position + (nowMs - lastPushedAt) else prev.position
            val ui = IslandBus.state.value
            val mediaStillRepresented = ui.current is IslandActivity.Media || ui.pendingMedia?.id == media.id
            // A no-op media callback must still restore the capsule if the user/OEM hid the
            // overlay while playback continued. Previously this early return prevented any
            // later callback from making the active player visible again.
            if (abs(position - expected) < 1500L && (mediaStillRepresented || !isPlaying)) return
        }
        lastPushed = media
        lastPushedAt = nowMs
        val st = IslandBus.state.value
        // Route by the actual foreground activity, not by the expanded flag alone.
        // A previously dismissed/stopped media session can leave the island HIDDEN;
        // when playback resumes, updateMedia() would only fill pendingMedia and the
        // capsule would remain invisible. pushActivity() restores the compact island.
        when {
            st.current is IslandActivity.WhatsApp -> IslandBus.updateMedia(media)
            st.current is IslandActivity.Media -> IslandBus.updateMedia(media)
            isPlaying -> IslandBus.pushActivity(media)
            st.pendingMedia != null -> IslandBus.updateMedia(media)
            else -> IslandBus.updateMedia(media)
        }
        // Artwork lama baru dilepas setelah bus menerima artwork baru dan masa tenggang berlalu.

        val lyricRetryBlocked = lyricFailKey == trackKey && SystemClock.elapsedRealtime() - lyricFailAt < 30_000L
        // Precondition for a lyric lookup: the song is playing. A paused or stopped track fetches nothing.
        if (isPlaying && cachedTrackKey != trackKey && pendingTrackKey != trackKey && !lyricRetryBlocked) {
            pendingTrackKey = trackKey
            mediaUpdateJob = scope.launch {
                // Sama seperti artwork: lagu yang di-skip sebelum jeda habis dibatalkan (selectTrack)
                // tanpa menyentuh jaringan. Tanpa ini, tiap skip meluncurkan 7 permintaan provider.
                // Jeda lirik lebih pendek dari jeda sampul: lirik harus siap di awal lagu, bukan
                // baru muncul saat lagu berjalan ke tengah.
                delay(LYRIC_SETTLE_MS)
                if (activeController?.playbackState?.state != PlaybackState.STATE_PLAYING) {
                    pendingTrackKey = null
                    return@launch
                }
                val fetchedLyrics = try {
                    lyricsProvider.fetch(title, artist, duration, playing = isPlaying)
                } catch (error: kotlinx.coroutines.CancellationException) {
                    throw error
                } catch (error: Exception) {
                    IslandDiagnostics.recordError("LyricsProvider", "fetch", error, "title=${title.take(80)}")
                    null
                }
                currentCoroutineContext().ensureActive()
                // Bitmap lama sudah masuk retirement terkontrol saat artwork/cache diganti.
                // Jangan memaksa GC di setiap pergantian lagu: itu menambah pause CPU tanpa
                // menjamin pelepasan native pixel yang masih memiliki pemilik aktif.
                // Accent hanya dihitung oleh job artwork (satu pemilik, satu bitmap).
                currentCoroutineContext().ensureActive()
                val stillCurrent = trackGeneration == generation && sameSession(currentTrackController, controller) &&
                    currentTrackKey == trackKey && sameSession(activeController, controller) && pendingTrackKey == trackKey
                if (stillCurrent) {
                    if (fetchedLyrics == null) {
                        // A provider/network failure is not proof that the track has no lyrics.
                        // Schedule one bounded retry for this track: media-session callbacks are
                        // event-driven and may not fire again for the rest of the song.
                        lyricFailKey = trackKey
                        lyricFailAt = SystemClock.elapsedRealtime()
                        if (lyricRetryCount < MAX_LYRIC_AUTO_RETRIES) {
                            lyricRetryCount++
                            lyricRetryJob?.cancel()
                            lyricRetryJob = scope.launch {
                                delay(LYRIC_RETRY_BACKOFF_MS)
                                if (trackGeneration == generation && sameSession(currentTrackController, controller) &&
                                    currentTrackKey == trackKey && sameSession(activeController, controller)) {
                                    lyricFailKey = null
                                    // Force a single fresh media publication so updateMedia reaches
                                    // the lyric request gate even if position has not changed.
                                    lastPushed = null
                                    updateMedia(controller)
                                }
                            }
                        }
                    } else {
                        lyricFailKey = null
                        lyricRetryJob?.cancel()
                        lyricRetryJob = null
                        cachedTrackKey = trackKey
                        // Late lyrics are kept too: the active line is picked from the playback position,
                        // so lyrics that arrive mid-song show the correct line straight away.
                        cachedLyrics = fetchedLyrics
                    }
                    pendingTrackKey = null
                    // Refresh with the same controller; this time data comes from cache.
                    if (sameSession(activeController, controller)) updateMedia(controller)
                } else if (pendingTrackKey == trackKey && currentTrackKey == trackKey) {
                    // The media session was re-created while this fetch ran, for the same track. Without this the key
                    // stays set and this track never requests lyrics again. The current session requests them now.
                    pendingTrackKey = null
                    activeController?.let { updateMedia(it) }
                }
            }
        }
    }


    /** Draws a Drawable into a fresh, bounded software bitmap owned by this service. */
    private fun drawableToBitmap(d: android.graphics.drawable.Drawable, max: Int): Bitmap? {
        val sourceW = d.intrinsicWidth.takeIf { it > 0 } ?: max
        val sourceH = d.intrinsicHeight.takeIf { it > 0 } ?: max
        val scale = minOf(1f, max.toFloat() / maxOf(sourceW, sourceH))
        val width = (sourceW * scale).toInt().coerceAtLeast(1)
        val height = (sourceH * scale).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = android.graphics.Canvas(bitmap)
            d.setBounds(0, 0, width, height)
            d.draw(canvas)
            bitmap
        } catch (t: Throwable) {
            if (!bitmap.isRecycled) bitmap.recycle()
            throw t
        }
    }

    /**
     * App icon of another app, bounded to 96 px. One ARGB bitmap, drawn once: no RGB_565 copy and
     * no second pixel scan (both cost CPU and an extra allocation per message).
     */
    private fun appIconBitmap(pkg: String): Bitmap? = try {
        packageManager.getApplicationIcon(pkg).let { d -> drawableToBitmap(d, 96) }
    } catch (_: Throwable) {
        null
    }

    /**
     * Sender avatar, bounded to 96 px. ARGB keeps transparent pixels intact (a transparent avatar
     * would turn black in RGB_565). Still a CPU rasterisation per message; moving it to
     * android.graphics.drawable.Icon is a separate, device-tested step (see ARCHITECTURE.md).
     */
    private fun extractAvatar(notification: Notification): Bitmap? {
        return try {
            notification.getLargeIcon()?.loadDrawable(this)?.let { d -> drawableToBitmap(d, 96) }
        } catch (_: Throwable) {
            null
        }
    }

    override fun onListenerDisconnected() {
        // Forget this instance: a stale `live` made onScreenOn believe the listener was still connected,
        // so it never asked for a rebind and WhatsApp notifications stopped until force-stop.
        if (live === this) live = null
        // Android may not reconnect immediately. Start the same single-flight, bounded
        // rebind sequence used by screen/audio events; it stops as soon as connected or screen-off.
        ensureConnected(applicationContext)
        stateJob?.cancel()
        repeatJob?.cancel()
        refreshHandler.removeCallbacks(refreshBurst)
        refreshHandler.removeCallbacks(activeEventRunnable)
        refreshHandler.removeCallbacks(sessionPickRunnable)
        refreshHandler.removeCallbacks(audioResyncRunnable)
        lastAudioResyncAt = 0L
        activeEventPending = false
        sessionPickPending = false
        repeatHandler.removeCallbacks(repeatRunnable)
        // A listener disconnect must not leave a stale lyric/network request running.
        selectTrack(null, null)
        cancelAllAvatarJobs()
        ArtStore.clear(); lastPushed = null
        unwatchAll()
        activeController = null
        Controls.bindSession(this, null)
        try { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) } catch (_: Exception) {}
        mediaSessionManager = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (live === this) {
            live = null
            cancelPendingRebind()
        }
        refreshHandler.removeCallbacksAndMessages(null)
        repeatHandler.removeCallbacksAndMessages(null)
        pauseHandler.removeCallbacksAndMessages(null)
        trackRestartHandler.removeCallbacksAndMessages(null)
        selectTrack(null, null)
        cancelAllAvatarJobs()
        ArtStore.clear(); lastPushed = null
        unwatchAll()
        try { mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionListener) } catch (_: Exception) {}
        activeController = null
        mediaSessionManager = null
        Controls.bindSession(this, null)
        scope.cancel()
        synchronized(alertedNotificationKeys) {
            alertedNotificationKeys.clear()
            lastProcessedText.clear()
        }
        super.onDestroy()
    }
}
