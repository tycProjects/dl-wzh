package com.faris.island.service

import kotlinx.coroutines.sync.withPermit
import com.faris.island.util.IslandDiagnostics

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.ComponentName
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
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
        private const val LYRIC_RETRY_BACKOFF_MS = 2_200L
        private const val ACTIVE_EVENT_COALESCE_MS = 150L
        private const val SESSION_PICK_GAP_MS = 1_500L
        /** Lagu harus bertahan sekian ms sebelum sampulnya di-decode; skip cepat tidak membuat bitmap. */
        private const val ART_SETTLE_MS = 2_000L
        /** Preferensi kecil untuk debounce restart rotasi. */
        private const val RESTART_PREFS_NAME = "island_restart"
        /** Lirik mulai dicari jauh lebih awal (tak menunggu settle sampul 2 detik) supaya baris
         *  pertama sudah tampil di awal lagu. Tetap ada jeda pendek agar lagu yang di-skip dalam
         *  blip metadata pertama tidak meluncurkan permintaan jaringan. */
        /** Lirik baru dicari setelah lagu sudah berjalan 1,5 detik. Jeda atau ganti lagu sebelum itu membatalkannya. */
        private const val LYRIC_SETTLE_MS = 1_500L
        /** Jeda ini hanya menahan callback ganda untuk satu rotasi yang sama. */
        private const val ORIENTATION_RESTART_DEBOUNCE_MS = 8_000L
        private const val KEY_LAST_ORIENTATION_RESTART_AT = "last_orientation_restart_at_ms"
        @Volatile private var live: WhatsAppNotificationListener? = null

        /** Rotasi layar: satu-satunya restart otomatis yang tersisa. */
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

        /** Cancel unneeded in-flight avatar decodes; already-published avatars remain visible and owned. */
        fun onTrimMemory() {
            live?.cancelAllAvatarJobs()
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
    /** A cancelled blocking bitmap conversion must finish before the next track allocates its copy. */
    private val artworkDecodeGate = kotlinx.coroutines.sync.Semaphore(1)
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
    private var cachedAccents: List<Color> = emptyList()
    // Artwork is cached per track. MediaController.getMetadata() returns a NEW Bitmap
    // instance on every call (binder copy); passing those to Compose made the blurred
    // backdrop rebuild + cross-fade on every playback callback (the ~2 s flicker).
    private var appliedLowEndMode: Boolean = com.faris.island.core.DeviceProfile.lowEndRender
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
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    // Jeda juga memicu pembersihan tenang (jalur idle), dengan aturan tunda yang sama seperti buka/tutup.
                    if (state?.state != PlaybackState.STATE_PLAYING) com.faris.island.util.NativeTrim.onPlaybackPaused()
                    dispatchIfCurrent(immediate = (state?.state == PlaybackState.STATE_PLAYING) != lastPushed?.isPlaying)
                }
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
            Controls.refreshShuffle()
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

    /**
     * Jalur cadangan kontrol (lihat Controls.notificationFallback): tombol aksi di notifikasi pemutar aktif.
     * Judul aksi dicocokkan dengan kata kunci Inggris dan Indonesia; bila tidak cocok, tidak ada yang dikirim.
     */
    private fun performNotificationAction(kind: String): Boolean {
        val c = activeController ?: return false
        val n = try {
            activeNotifications?.firstOrNull {
                it.packageName == c.packageName && it.notification?.extras?.containsKey("android.mediaSession") == true
            }?.notification
        } catch (_: Exception) {
            null
        } ?: return false
        val actions = n.actions ?: return false
        val action = when (kind) {
            // "like": pilih tombol yang saat ini berarti "belum disukai" (labelnya Tambah/Simpan).
            // "unlike": pilih tombol yang saat ini berarti "sudah disukai" (labelnya Hapus/Batal).
            "like", "unlike" -> actions.firstOrNull { a ->
                val title = a.title?.toString()?.trim()
                // BitChord's notification intentionally keeps the fixed label "Favorite" while
                // changing only its star icon. Its action is a toggle, so allow this exact action
                // only for BitChord; this fallback is called only after a desired-state mismatch.
                (c.packageName == "com.music.bitchord" && title.equals("Favorite", ignoreCase = true)) ||
                    Controls.likeVerdict(a.title, c.packageName) == (kind == "unlike")
            }
            "repeat" -> actions.firstOrNull { a ->
                val t = a.title?.toString()?.lowercase() ?: return@firstOrNull false
                t.contains("repeat") || t.contains("ulang")
            }
            "shuffle_on", "shuffle_off" -> actions.firstOrNull { a ->
                val t = a.title?.toString()?.lowercase() ?: return@firstOrNull false
                if (c.packageName == "com.music.bitchord") {
                    if (kind == "shuffle_on") t.contains("shuffle on") else t.contains("shuffle off")
                } else {
                    t.contains("shuffle") && (if (kind == "shuffle_on") t.contains("on") else t.contains("off"))
                }
            }
            else -> pickMediaAction(kind, actions, n.extras?.getIntArray("android.compactActions"))
        }
        val pi = action?.actionIntent
        val sent = pi != null && runCatching { pi.send(); true }.getOrDefault(false)
        IslandDiagnostics.recordLazy("CTRL_FALLBACK") {
            "pkg=${c.packageName} kind=$kind actions=${actions.size} sent=$sent titles=${actions.joinToString("|") { it.title?.toString().orEmpty() }}"
        }
        return sent
    }

    /**
     * Memilih tombol aksi media untuk [kind]. Lebih dulu dengan judul (Inggris dan Indonesia), lalu dengan
     * posisi di tampilan ringkas (android.compactActions): urutan standar MediaStyle adalah sebelumnya,
     * putar/jeda, berikutnya. Posisi hanya dipakai bila judul tidak mengenali tombol itu.
     */
    private fun pickMediaAction(
        kind: String,
        actions: Array<android.app.Notification.Action>,
        compact: IntArray?,
    ): android.app.Notification.Action? {
        val keys = when (kind) {
            "play" -> listOf("play", "putar")
            "pause" -> listOf("pause", "jeda")
            "next" -> listOf("next", "skip to next", "berikut")
            "prev" -> listOf("previous", "prev", "sebelum")
            else -> return null
        }
        actions.firstOrNull { a ->
            val t = a.title?.toString()?.lowercase() ?: return@firstOrNull false
            keys.any { t.contains(it) }
        }?.let { return it }

        if (compact == null || compact.isEmpty()) return null
        val slot = when (kind) {
            "prev" -> 0
            "next" -> compact.size - 1
            else -> if (compact.size >= 3) 1 else return null
        }
        if (slot !in compact.indices) return null
        val index = compact[slot]
        // Posisi hanya dipercaya bila tombolnya memang bukan tombol kebalikannya.
        val title = actions.getOrNull(index)?.title?.toString()?.lowercase() ?: return null
        val opposite = when (kind) {
            "prev" -> listOf("next", "skip to next", "berikut")
            "next" -> listOf("previous", "prev", "sebelum")
            "play" -> listOf("pause", "jeda")
            "pause" -> listOf("play", "putar")
            else -> emptyList()
        }
        return if (opposite.any { title.contains(it) }) null else actions.getOrNull(index)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        live = this
        Controls.notificationFallback = { kind -> performNotificationAction(kind) }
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
                                while (timelessSeenAt.size > 64) timelessSeenAt.remove(timelessSeenAt.keys.first())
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
        // Kartu yang sudah ditutup dari pulau tidak dimunculkan lagi lewat replay/rebind.
        if (com.faris.island.core.IslandBus.isStaleWhatsApp(sbn.key, sbn.postTime)) return
        watchMediaNotification(sbn)
        // Gate generik dipertahankan: notifikasi panggilan, ongoing, group summary, dan notifikasi
        // tanpa getaran/suara tetap dikecualikan (lihat willVibrate). Media tetap ditangani
        // terpisah lewat MediaSessionManager.
        if (sbn.notification?.category == Notification.CATEGORY_CALL) {
            if (sbn.packageName in whatsAppPackages) onWhatsAppCall(sbn)
            return
        }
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
            while (alertedNotificationKeys.size > 64) alertedNotificationKeys.remove(alertedNotificationKeys.first())
            lastProcessedText[sbn.key] = fingerprint
            while (lastProcessedText.size > 64) lastProcessedText.remove(lastProcessedText.keys.first())
            if (timeless) {
                if (!seenMessage) timelessSeenAt[fingerprint] = nowMs
                while (timelessSeenAt.size > 64) timelessSeenAt.remove(timelessSeenAt.keys.first())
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
        // Read the previous conversation avatar before pushActivity replaces that queue slot.
        // Reusing it avoids an unnecessary decode/allocation on every message from the same chat.
        val reusedAvatar = if (activity.isMessaging && activity.conversationKey.isNotBlank()) {
            IslandBus.reusableAvatar(activity.packageName, activity.conversationKey)
        } else null
        val activityToPublish = if (reusedAvatar != null) activity.copy(avatar = reusedAvatar) else activity
        IslandBus.pushActivity(activityToPublish)
        IslandDiagnostics.recordLazy("WA_ALERT") { "key=${sbn.key.takeLast(32)}" }
        IslandDiagnostics.recordResourceSnapshot("WA_ALERT")
        if (reusedAvatar != null) {
            IslandDiagnostics.recordLazy("AVATAR_REUSED") { "conversation" }
            vibrateOnce()
            return
        }
        // Decode/scale the contact photo away from the main thread. WhatsApp deliberately has
        // no app-icon backdrop fallback: a failed contact-photo decode remains null/transparent.
        // Other apps use their app icon as an opaque fallback. The result is published only while
        // this exact notification identity is still retained by IslandBus.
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
                        val adopted = IslandBus.updateWhatsAppInBackground(activityToPublish.copy(avatar = decodedAvatar))
                        // Transfer ownership only when the notification is still retained. A dismissed
                        // or evicted card rejects the late decode, leaving it in this job's finally path.
                        if (adopted) avatar = null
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
     * Keep notification artwork close to its on-screen pixel size and preserve alpha.
     * Bitmap.hasAlpha() is used conservatively; RGB_565 is selected only when alpha is disabled.
     */
    /** Decode artwork gagal untuk [trackKey]: terbitkan ulang state agar cover lagu lama tidak tertinggal. */
    private fun onArtDecodeFailed(trackKey: String) {
        artFailedKey = trackKey
        scope.launch(Dispatchers.Main) {
            if (currentTrackKey == trackKey) activeController?.let(::updateMedia)
        }
    }

    private fun shrinkArt(src: Bitmap): Bitmap {
        check(!src.isRecycled) { "Artwork was already recycled" }
        val limit = com.faris.island.core.DeviceProfile.sourceArtMaxPx.coerceAtLeast(1)
        val maxSide = maxOf(src.width, src.height)
        val needsCopy = src.config == Bitmap.Config.HARDWARE
        if (maxSide <= limit && !needsCopy) return src

        val scale = minOf(1f, limit.toFloat() / maxSide.toFloat())
        val width = (src.width * scale).toInt().coerceAtLeast(1)
        val height = (src.height * scale).toInt().coerceAtLeast(1)
        return if (needsCopy) {
            // A failed hardware conversion must fail this decode; never publish the oversized source.
            com.faris.island.util.drawScaled(src, width, height)
        } else {
            Bitmap.createScaledBitmap(src, width, height, true)
                .also { check(it !== src || (width == src.width && height == src.height)) }
        }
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

    /**
     * Panggilan WhatsApp (VoIP) tidak lewat status telepon, jadi datangnya dari notifikasi panggilannya.
     * Jawab/tolak memakai tombol notifikasi itu. Tombol hanya dipakai bila labelnya jelas; kalau tidak,
     * jawab membuka layar panggilan WhatsApp lewat contentIntent.
     */
    private fun onWhatsAppCall(sbn: StatusBarNotification) {
        val notif = sbn.notification ?: return
        val extras = notif.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() } ?: "WhatsApp"
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val actions = notif.actions ?: emptyArray()
        fun label(a: Notification.Action) = a.title?.toString()?.trim()?.lowercase().orEmpty()
        val decline = actions.firstOrNull { label(it) in CALL_DECLINE_WORDS }?.actionIntent
        val answer = actions.firstOrNull { label(it) in CALL_ANSWER_WORDS }?.actionIntent
        val incoming = !sbn.isOngoing && (answer != null || decline != null)
        val open = notif.contentIntent
        WhatsAppCalls.activeKey = sbn.key
        IslandBus.pushActivity(
            com.faris.island.core.IslandActivity.Call(
                id = com.faris.island.core.WHATSAPP_CALL_ID,
                callerName = title,
                subtitle = text.ifBlank { "WhatsApp" },
                isIncoming = incoming,
                answerAction = if (incoming) (answer ?: open) else null,
                declineAction = decline,
                contentIntent = open,
            )
        )
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        if (sbn == null) return
        if (sbn.key == WhatsAppCalls.activeKey) {
            WhatsAppCalls.activeKey = null
            IslandBus.endWhatsAppCall()
        }
        if (sbn.packageName == mediaNotifPackage && sbn.notification?.extras?.containsKey("android.mediaSession") == true) {
            mediaNotifLiked = null
        }
        if (sbn.notification?.extras?.containsKey("android.mediaSession") == true) onMediaNotificationRemoved(sbn.packageName)
        // The banner mirrors the source-notification lifecycle: removal from the shade,
        // app-side cancellation, or successful open/read action removes the matching slot.
        cancelAvatarJobForNotification(sbn.key)
        IslandBus.clearWhatsApp(id = sbn.key)
        val fromIslandDelete = sbn.packageName in whatsAppPackages
        IslandDiagnostics.recordLazy(if (fromIslandDelete) "WA_SOURCE_REMOVED" else "NOTIF_REMOVED") {
            "key=${sbn.key.takeLast(32)} ${if (fromIslandDelete) "kept-in-island" else "pkg=${sbn.packageName}"}"
        }
    }

    /**
     * The system dropped the media notification of [pkg] (the Now Bar goes with it). A paused or stopped
     * session then stops being shown on the island. A playing player re-posts its notification, so it is kept.
     */
    private fun onMediaNotificationRemoved(pkg: String) {
        val c = activeController ?: return
        if (c.packageName != pkg) return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) return
        dismissedSession = c.sessionToken
        activeController = null
        updateMedia(null)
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

    /** Session the system removed its media notification for. Stays out of selection until it plays again. */
    private var dismissedSession: MediaSession.Token? = null

    private fun isLiveMedia(c: MediaController): Boolean =
        MediaSelectionPolicy.isLive(c.playbackState?.state ?: MediaSelectionPolicy.NONE, c.sessionToken == dismissedSession)

    private fun handleSessions(controllers: List<MediaController>?) {
        // MediaSessionManager order is not a reliable "currently playing" order. Some devices
        // return a stale paused session before the active player; selecting firstOrNull caused
        // metadata=null / paused sessions to mask the song that was actually playing.
        val candidates = controllers.orEmpty().filter {
            it.packageName !in listOf("com.android.systemui", "com.google.android.gms")
        }
        fun sessionRank(controller: MediaController): Int {
            val state = controller.playbackState?.state ?: MediaSelectionPolicy.NONE
            val hasTitle = !controller.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank()
            return MediaSelectionPolicy.rank(state, hasTitle)
        }
        // Only live media can be shown: a stopped/ended session or one the system dropped is not music.
        // All candidates stay watched above, so a session that starts again still raises an event.
        val previous = activeController
        var selected = candidates.filter(::isLiveMedia).maxByOrNull(::sessionRank)?.takeIf { sessionRank(it) > 0 }
        // Tidak ada sesi hidup, tapi sesi sebelumnya masih ada dan hanya sedang NONE saat lagu berganti:
        // pertahankan, jangan kosongkan kapsul.
        if (selected == null && previous != null) {
            val prevState = previous.playbackState?.state ?: MediaSelectionPolicy.NONE
            val prevPresent = candidates.any { sameSession(it, previous) }
            if (MediaSelectionPolicy.keepPrevious(prevState, previous.sessionToken == dismissedSession, prevPresent)) {
                selected = previous
            }
        }
        activeController = selected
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
        com.faris.island.util.BitmapRelease.ledger("track_change")
        IslandDiagnostics.recordResourceSnapshot("track_change")
        cachedAccents = emptyList()
        cachedAccentTrackKey = null
        artFailedKey = null
        lastPushed = null
    }

    /**
     * Switch the media cover to the active renderer's memory budget. Low-End requests a smaller
     * app-owned copy; Premium asks the active session for its normal bounded cover again.
     */
    /** Melepas sisa referensi artwork milik listener. Harus di main thread. */
    internal fun dropInstanceArtwork() {
        lastPushed = lastPushed?.copy(artwork = null)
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

    /** Playback position now: the last reported position plus the time that passed since, while playing. */
    private fun livePosition(state: PlaybackState?): Long {
        if (state == null) return 0L
        if (state.state != PlaybackState.STATE_PLAYING) return state.position
        val elapsed = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        return state.position + (elapsed * state.playbackSpeed).toLong()
    }

    /** Dipanggil saat orientasi berubah. */
    private fun fireOrientationRestart() {
        if (lastPushed?.isPlaying != true) return
        if (!com.faris.island.core.ScreenState.interactive.value) return
        scope.launch(Dispatchers.IO) {
            try {
                restartForOrientation()
            } catch (error: Exception) {
                IslandDiagnostics.recordError("OrientationRestart", "restart", error)
            }
        }
    }

    /**
     * Restart saat rotasi, dengan syarat: aksesibilitas aktif, Shizuku READY, AI sedang idle (tidak memotong
     * permintaan AI), dan debounce 8 detik sudah lewat. Tidak ada jalur restart lain.
     */
    private suspend fun restartForOrientation() {
        if (!isAccessibilityOn()) return
        com.faris.island.system.ShizukuState.refresh()
        if (com.faris.island.system.ShizukuState.status.value != com.faris.island.system.ShizukuStatus.READY) return
        if (com.faris.island.ai.AiSession.status.value != com.faris.island.ai.AiSession.Status.IDLE) return
        val prefs = applicationContext.getSharedPreferences(RESTART_PREFS_NAME, MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        if (nowMs - prefs.getLong(KEY_LAST_ORIENTATION_RESTART_AT, 0L) < ORIENTATION_RESTART_DEBOUNCE_MS) return
        if (!com.faris.island.system.ShizukuRestart.beginRestart()) return
        if (!prefs.edit().putLong(KEY_LAST_ORIENTATION_RESTART_AT, nowMs).commit()) {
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
            com.faris.island.system.ShizukuRestart.endRestart()
            com.faris.island.util.IslandDiagnostics.recordLazy("ORIENTATION_RESTART_NOT_STARTED") { "" }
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
        // Sumber tunggal "sedang diputar" untuk fitur capsule bawaan. Diset sebelum jalur early return di bawah,
        // sehingga jeda (posisi tidak berubah) tetap terbaca.
        IslandBus.setMediaPlaying(controller?.playbackState?.state == PlaybackState.STATE_PLAYING)
        if (controller == null) {
            selectTrack(null, null)
            ArtStore.clear(); lastPushed = null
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
        val genre = metadata.getString(MediaMetadata.METADATA_KEY_GENRE)?.trim()?.takeIf { it.isNotEmpty() }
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
        ArtStore.keepOnly(trackKey)
        // Lagu berganti: artwork lagu lama sudah dilepas. Cek PSS sekali dan bersihkan penuh bila melewati batas.
        com.faris.island.util.NativeTrim.onSongChanged()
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
        // Ganti lagu: artwork lama tetap tampil sampai decode lagu baru selesai (tidak berkedip kosong).
        // Bila lagu baru tidak punya artwork sama sekali, artwork lama dilepas.
        val willDecode = hasArt && !decodeRunning && artFailedKey != trackKey && (playingNow || !pauseArtDropped)
        val artwork: Bitmap? = if (cachedHit) cachedArt else if (sameSongAsLast || willDecode) carriedArt else null
        // Decode at most once per track: a failed or empty decode is not retried on every playback event.
        if (!cachedHit && !decodeRunning && hasArt && artFailedKey != trackKey && (playingNow || !pauseArtDropped)) {
            val lowEndAtDecodeStart = com.faris.island.core.DeviceProfile.lowEndRender
            artworkDecodeJob = scope.launch(Dispatchers.Default) {
                artworkDecodeGate.withPermit {
                    // Serialize non-cancellable native bitmap copies: rapid track changes may cancel a
                    // coroutine while its current Bitmap operation is still finishing on the worker.
                    // Lagu yang di-skip sebelum jeda habis dibatalkan di sini (selectTrack), tanpa decode.
                    delay(ART_SETTLE_MS)
                    val sourceMetadata = controller.metadata
                    val rawArt = sourceMetadata?.let {
                        it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                    }
                    if (rawArt == null) {
                        onArtDecodeFailed(trackKey)
                        return@withPermit
                    }
                    if (rawArt.isRecycled) return@withPermit
                    // MediaSession owns rawArt. Treat it as read-only external memory: never call recycle()
                    // on the provider's bitmap. All published artwork is copied into an app-owned bounded bitmap.
                    var bounded: Bitmap? = null
                    var fetched: Bitmap? = null
                    var published = false
                    try {
                        val scaled = shrinkArt(rawArt)
                        bounded = scaled
                        currentCoroutineContext().ensureActive()
                        // Published artwork must never alias the media provider's bitmap. Keep alpha intact;
                        // RGB_565 is used only when the source is known to be opaque.
                        val decoded = if (scaled === rawArt) {
                            val targetConfig = if (!scaled.hasAlpha()) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                            scaled.copy(targetConfig, false)
                                ?: throw IllegalStateException("Unable to copy bounded provider artwork")
                        } else scaled
                        fetched = decoded
                        // Accent dari artwork (warna dominan), dihitung di background dari bitmap yang sudah dibatasi.
                        val accentArgbs = runCatching { com.faris.island.media.DominantColor.topFromBitmap(decoded, 3) }.getOrDefault(emptyList())
                        currentCoroutineContext().ensureActive()
                        withContext(Dispatchers.Main) {
                            val result = decoded
                            val stillCurrent = trackGeneration == generation &&
                                sameSession(currentTrackController, controller) && currentTrackKey == trackKey &&
                                sameSession(activeController, controller)
                            if (!stillCurrent || lowEndAtDecodeStart != com.faris.island.core.DeviceProfile.lowEndRender) {
                                // A mode switch invalidates only the decode budget; a stale track/session
                                // must never trigger a refresh of whichever session happens to be active.
                                if (stillCurrent && currentTrackKey == trackKey) {
                                    artworkDecodeJob = null // job ini selesai; biarkan decode ulang jalan
                                    activeController?.let(::updateMedia)
                                }
                                return@withContext
                            }
                            ArtStore.put(trackKey, result)
                            cachedAccentTrackKey = trackKey
                            cachedAccents = accentArgbs.map { Color(it) }
                            published = true
                            updateMedia(controller)
                        }
                    } catch (error: kotlinx.coroutines.CancellationException) {
                        throw error
                    } catch (_: OutOfMemoryError) {
                        // A provider may expose a very large hardware cover. Fail this track's art once;
                        // never retry on each playback-position callback or crash the notification listener.
                        onArtDecodeFailed(trackKey)
                        com.faris.island.util.IslandDiagnostics.record("ART_DECODE_OOM", "track=${trackKey.hashCode()}")
                    } catch (_: Exception) {
                        onArtDecodeFailed(trackKey)
                    } finally {
                        if (bounded != null && bounded !== rawArt && bounded !== fetched && !bounded.isRecycled) bounded.recycle()
                        if (fetched != null && fetched !== rawArt && !published && !fetched.isRecycled) fetched.recycle()
                    }
                }
            }
        }
        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        // Posisi dikirim sebagai posisi hidup (ditambah waktu sejak pemutar terakhir melapor), bukan posisi mentah
        // yang bisa tertinggal beberapa detik. Dengan begitu jam aplikasi membandingkan angka yang sebanding.
        val position = livePosition(state)
        // The player's own like state, read fresh: rating, custom actions, then its media notification.
        val userLiked: Boolean? = currentLiked(controller, metadata)

        // Playback-state callbacks are frequent. Reuse the current track's cached lyrics
        // and never restart a lyric request unless the actual track identity changes.
        val lyrics = if (cachedTrackKey == trackKey) cachedLyrics else emptyList()
        val accents = if (cachedAccentTrackKey == trackKey) cachedAccents else emptyList()
        val accent = accents.firstOrNull()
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
            accentColors = accents,
            lyrics = lyrics,
            currentLyricIndex = idx,
            userLiked = userLiked,
            genre = genre
        )
        // Skip no-op callbacks (position-only ticks from the player) so the UI is not
        // recomposed for nothing. Position drift under 1.5 s while playing is ignored.
        val prev = lastPushed
        val nowMs = SystemClock.elapsedRealtime()
        if (prev != null && prev.id == media.id && prev.title == title && prev.artist == artist &&
            prev.isPlaying == isPlaying && prev.duration == duration && prev.accentColor == accent && prev.accentColors == accents &&
            prev.artwork === artwork && prev.lyrics === lyrics && prev.currentLyricIndex == idx && prev.userLiked == userLiked &&
            prev.genre == genre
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
        packageManager.getApplicationIcon(pkg).let { d -> drawableToBitmap(d, 80) }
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
            notification.getLargeIcon()?.loadDrawable(this)?.let { d -> drawableToBitmap(d, 80) }
        } catch (_: Throwable) {
            null
        }
    }

    override fun onListenerDisconnected() {
        Controls.notificationFallback = null
        // Forget this instance: a stale `live` made onScreenOn believe the listener was still connected,
        // so it never asked for a rebind and WhatsApp notifications stopped until force-stop.
        if (live === this) live = null
        // Android may not reconnect immediately. Start the same single-flight, bounded
        // rebind sequence used by screen/audio events; it stops as soon as connected or screen-off.
        ensureConnected(applicationContext)
        stateJob?.cancel()
        refreshHandler.removeCallbacks(refreshBurst)
        refreshHandler.removeCallbacks(activeEventRunnable)
        refreshHandler.removeCallbacks(sessionPickRunnable)
        refreshHandler.removeCallbacks(audioResyncRunnable)
        lastAudioResyncAt = 0L
        activeEventPending = false
        sessionPickPending = false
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
        pauseHandler.removeCallbacksAndMessages(null)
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

private val CALL_ANSWER_WORDS = setOf("jawab", "terima", "answer", "accept")
private val CALL_DECLINE_WORDS = setOf("tolak", "decline", "reject", "akhiri", "end", "end call")
