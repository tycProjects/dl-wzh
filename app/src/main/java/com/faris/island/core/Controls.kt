package com.faris.island.core

import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Commands the island sends to the system.
 * mediaController is set by WhatsAppNotificationListener when a session is active.
 */
object Controls {
    @Volatile
    var mediaController: MediaController? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    /** Kompatibilitas controller untuk membaca repeat/shuffle; dibuat ulang saat sesi berganti. */
    @Volatile private var compat: MediaControllerCompat? = null
    /** Paket sesi yang sedang terikat, agar controller tidak dibuat ulang untuk paket yang sama. */
    @Volatile private var boundPackage: String? = null

    // Cache state pemutar, diisi dari callback (asinkron). Dibaca di main thread (tap, clock) tanpa
    // panggilan Binder sinkron, yang bisa menahan UI bila aplikasi musik sedang sibuk.
    @Volatile private var cachedState: PlaybackState? = null
    @Volatile private var cachedTitle: String? = null
    private val stateCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            cachedState = state
            // Ketersediaan tombol repeat ikut berubah saat pemutar mengubah aksi (mis. setelah antrean dimuat).
            // Dibaca dari state yang sudah ada di cache, tanpa panggilan Binder di main thread.
            updateRepeatSupport(state?.actions)
        }
        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) {
            cachedTitle = metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
        }
    }

    /** Status pemutar dari cache (tanpa Binder). Null bila belum ada sesi atau belum ada callback pertama. */
    fun cachedPlaybackState(): PlaybackState? = cachedState

    // ---- repeat one -------------------------------------------------------------------------
    // Repeat dikirim lewat MediaController. Bila pemutar tidak mengubah mode dalam VERIFY_DELAY_MS,
    // tombol "repeat" di notifikasi pemutar dipakai sebagai cadangan (sama seperti play/pause/shuffle).
    // UI hanya berubah bila pemutar melaporkan mode baru; tidak ada status repeat palsu.
    private val _repeatOne = MutableStateFlow(false)
    private val _repeatSupported = MutableStateFlow(false)
    /** True only when the active session advertises repeat-mode control. */
    val repeatSupported: StateFlow<Boolean> = _repeatSupported.asStateFlow()
    /** Repeat-one as the user and the player currently have it. */
    val repeatOne: StateFlow<Boolean> = _repeatOne.asStateFlow()
    /** Mode yang diminta pengguna dan belum dikonfirmasi pemutar; null bila tidak ada permintaan yang menunggu. */
    @Volatile private var pendingRepeatOne: Boolean? = null

    /** The player tells us when its repeat mode changes, so repeat-one never needs polling. */
    private val repeatCallback = object : MediaControllerCompat.Callback() {
        override fun onRepeatModeChanged(repeatMode: Int) { refreshRepeat() }
        override fun onShuffleModeChanged(shuffleMode: Int) { refreshShuffle() }
    }
    private val verifyRepeat = Runnable {
        val want = pendingRepeatOne ?: return@Runnable
        refreshRepeat()
        if (readRepeatOne() == want) { pendingRepeatOne = null; return@Runnable }
        val c = mediaController
        if (c != null && c.packageName != BITCHORD_PACKAGE &&
            notificationFallback?.invoke("repeat") == true
        ) {
            mainHandler.postDelayed({
                refreshRepeat()
                pendingRepeatOne = null
            }, VERIFY_DELAY_MS)
        } else {
            pendingRepeatOne = null
        }
    }

    /** Called by the listener when the active session changes. Repeat resets only for a different player. */
    fun bindSession(context: Context, controller: MediaController?) {
        mediaController?.let { runCatching { it.unregisterCallback(stateCallback) } }
        mediaController = controller
        cachedState = null
        cachedTitle = null
        if (controller != null) {
            runCatching { controller.registerCallback(stateCallback, mainHandler) }
            // Isi awal sekali saat sesi berubah, bukan di setiap tap.
            cachedState = runCatching { controller.playbackState }.getOrNull()
            cachedTitle = runCatching {
                controller.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
            }.getOrNull()
        }
        if (controller == null) {
            unwatchRepeat()
            compat = null
            boundPackage = null
            mainHandler.removeCallbacks(verifyRepeat)
            pendingRepeatOne = null
            _repeatOne.value = false
            _repeatSupported.value = false
            mainHandler.removeCallbacks(verifyShuffle)
            pendingShuffle = null
            _shuffle.value = false
            _shuffleSupported.value = false
            return
        }
        if (boundPackage == controller.packageName && compat != null) {
            updateRepeatSupport(cachedState?.actions)
            return
        }
        boundPackage = controller.packageName
        mainHandler.removeCallbacks(verifyRepeat)
        mainHandler.removeCallbacks(verifyShuffle)
        pendingShuffle = null
        pendingRepeatOne = null
        _repeatOne.value = false
        _repeatSupported.value = false
        unwatchRepeat()
        compat = runCatching {
            MediaControllerCompat(
                context.applicationContext,
                MediaSessionCompat.Token.fromToken(controller.sessionToken)
            )
        }.getOrNull()
        // Callback hanya terpasang selama expanded terbuka (watchRepeat); satu pembacaan di sini cukup.
        callbackAttached = false
        updateRepeatSupport(cachedState?.actions)
        refreshRepeat()
        _shuffle.value = false
        _shuffleSupported.value = false
        refreshShuffle()
    }

    @Volatile private var callbackAttached = false

    /** Dipasang saat expanded dibuka: pemain memberi tahu perubahan repeat tanpa polling. */
    fun watchRepeat() {
        if (callbackAttached) return
        val c = compat ?: return
        callbackAttached = runCatching { c.registerCallback(repeatCallback, mainHandler) }.isSuccess
    }

    /** Dilepas segera saat expanded ditutup: tidak ada callback binder yang tersisa. */
    fun unwatchRepeat() {
        if (!callbackAttached) return
        runCatching { compat?.unregisterCallback(repeatCallback) }
        callbackAttached = false
    }

    /** The player's own repeat-one state, or null when the player does not report a repeat mode. */
    fun readRepeatOne(): Boolean? {
        val mode = runCatching { compat?.repeatMode }.getOrNull() ?: return null
        return when (mode) {
            PlaybackStateCompat.REPEAT_MODE_ONE -> true
            PlaybackStateCompat.REPEAT_MODE_NONE,
            PlaybackStateCompat.REPEAT_MODE_ALL,
            PlaybackStateCompat.REPEAT_MODE_GROUP -> false
            else -> null
        }
    }

    /** Ketersediaan dari bit aksi pemutar. [actions] = null berarti belum ada state; tombol disembunyikan. */
    private fun updateRepeatSupport(actions: Long?) {
        // BitChord tidak punya repeat: tombolnya disembunyikan walau sesi mengiklankan aksi itu.
        _repeatSupported.value = actions != null &&
            (actions and PlaybackStateCompat.ACTION_SET_REPEAT_MODE) != 0L &&
            mediaController?.packageName != BITCHORD_PACKAGE
    }

    /** Adopts only the repeat state reported by the selected player. */
    fun refreshRepeat() {
        val actions = runCatching { compat?.playbackState?.actions }.getOrNull()
        updateRepeatSupport(actions)
        val native = readRepeatOne() ?: return
        if (native != _repeatOne.value) _repeatOne.value = native
    }

    fun setRepeatOne(on: Boolean) {
        val c = compat ?: return
        if (!_repeatSupported.value) return
        val target = if (on) PlaybackStateCompat.REPEAT_MODE_ONE else PlaybackStateCompat.REPEAT_MODE_NONE
        mainHandler.removeCallbacks(verifyRepeat)
        pendingRepeatOne = on
        // Media3 exposes repeat through the legacy MediaSession bridge. Send the requested mode,
        // then read back the session's state; the UI changes only when the player reports it.
        val sent = runCatching { c.transportControls.setRepeatMode(target) }.isSuccess
        if (sent) {
            mainHandler.postDelayed(verifyRepeat, VERIFY_DELAY_MS)
        } else {
            // Perintah tidak sampai ke pemutar: langsung coba tombol notifikasi.
            pendingRepeatOne = on
            mainHandler.post(verifyRepeat)
        }
    }

    // ---- shuffle ----------------------------------------------------------------------------
    // Hanya untuk pemutar yang melaporkan mode shuffle. Pemutar lain tidak menampilkan tombol ini.
    private val _shuffle = MutableStateFlow(false)
    /** Shuffle as the player currently has it. */
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()
    private val _shuffleSupported = MutableStateFlow(false)
    /** True only when the player reports a shuffle mode. The shuffle button is shown only then. */
    val shuffleSupported: StateFlow<Boolean> = _shuffleSupported.asStateFlow()

    /** Membaca mode shuffle dari pemutar; dipanggil saat sesi berganti dan saat pemutar memberi tahu. */
    fun refreshShuffle() {
        val mode = runCatching { compat?.shuffleMode }.getOrNull()
        val supported = mode != null && mode != PlaybackStateCompat.SHUFFLE_MODE_INVALID
        _shuffleSupported.value = supported
        if (!supported) {
            _shuffle.value = false
            return
        }
        val on = mode == PlaybackStateCompat.SHUFFLE_MODE_ALL || mode == PlaybackStateCompat.SHUFFLE_MODE_GROUP
        if (on != _shuffle.value) _shuffle.value = on
    }

    fun setShuffle(on: Boolean) {
        val c = mediaController ?: return
        if (!_shuffleSupported.value && c.packageName != BITCHORD_PACKAGE) return
        if (c.packageName == BITCHORD_PACKAGE) {
            // BitChord exposes shuffle as a toggle custom command / notification action, not
            // MediaSessionCompat.setShuffleMode. Prefer the notification action matching target state.
            if (notificationFallback?.invoke(if (on) "shuffle_on" else "shuffle_off") == true) {
                _shuffle.value = on
                return
            }
            val current = _shuffle.value
            if (current == on) return
            runCatching { compat?.transportControls?.sendCustomAction(BITCHORD_SHUFFLE_COMMAND, Bundle.EMPTY) }
                .onSuccess { _shuffle.value = on }
            return
        }
        // Tidak ada pembaruan optimistik: UI berubah hanya setelah pemutar melaporkan mode baru.
        mainHandler.removeCallbacks(verifyShuffle)
        pendingShuffle = on
        val sent = runCatching {
            compat?.transportControls?.setShuffleMode(
                if (on) PlaybackStateCompat.SHUFFLE_MODE_ALL else PlaybackStateCompat.SHUFFLE_MODE_NONE
            )
        }.isSuccess
        if (sent) mainHandler.postDelayed(verifyShuffle, VERIFY_DELAY_MS)
        else mainHandler.post(verifyShuffle)
    }

    /** Shuffle yang diminta pengguna dan belum dikonfirmasi pemutar; null bila tidak ada permintaan. */
    @Volatile private var pendingShuffle: Boolean? = null
    private val verifyShuffle = Runnable {
        val want = pendingShuffle ?: return@Runnable
        refreshShuffle()
        if (_shuffle.value == want) { pendingShuffle = null; return@Runnable }
        val c = mediaController
        if (c != null && c.packageName != BITCHORD_PACKAGE &&
            notificationFallback?.invoke(if (want) "shuffle_on" else "shuffle_off") == true
        ) {
            mainHandler.postDelayed({
                refreshShuffle()
                pendingShuffle = null
            }, VERIFY_DELAY_MS)
        } else {
            pendingShuffle = null
        }
    }

    // ---- like / heart -----------------------------------------------------------------------
    private val dislikeWords = listOf("dislike", "thumb down", "thumbs down", "tidak suka")
    private val removeWords = listOf("unlike", "un-like", "unfavorite", "unfavourite", "unsave", "remove", "hapus", "batal", "delete")
    private val addWords = listOf("add", "tambah", "save to", "simpan ke")
    private val stateWords = listOf("liked", "saved", "favorited", "disukai", "tersimpan")
    private val verbWords = listOf("like", "heart", "favorite", "favourite", "love", "save", "favorit", "suka", "simpan")

    /** Players seen to change an action's label when the like state changes (so a bare "Like" can be trusted). */
    private val togglingLabelPackages: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    private enum class LabelState { LIKED, NOT_LIKED, NOT_LIKED_BARE }

    private fun classify(label: CharSequence?): LabelState? {
        val t = label?.toString()?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        if (dislikeWords.any { it in t }) return null
        val about = verbWords.any { it in t } || stateWords.any { it in t }
        if (!about) return null
        // "Remove from Liked Songs" / "Unlike" is offered while the track IS liked.
        if (removeWords.any { it in t }) return LabelState.LIKED
        // "Add to Liked Songs" is offered while it is NOT liked.
        if (addWords.any { it in t }) return LabelState.NOT_LIKED
        if (stateWords.any { it in t }) return LabelState.LIKED
        return LabelState.NOT_LIKED_BARE
    }

    /**
     * Reads a like state out of an action label. Players show a different label for each state, so the
     * label is a real signal. A bare "Like" is only believed once this player has been seen to switch
     * labels; some apps keep one fixed label, and trusting it would show a wrong heart.
     * Null when the label says nothing about liking.
     */
    fun likeVerdict(label: CharSequence?, pkg: String?): Boolean? {
        val v = classify(label) ?: return null
        return when (v) {
            LabelState.LIKED -> { pkg?.let { togglingLabelPackages.add(it) }; true }
            LabelState.NOT_LIKED -> { pkg?.let { togglingLabelPackages.add(it) }; false }
            LabelState.NOT_LIKED_BARE -> if (pkg != null && pkg in togglingLabelPackages) false else null
        }
    }

    /** Verdict from a notification's action buttons (event driven: players repost it when the heart changes). */
    fun likeFromNotification(actions: Array<android.app.Notification.Action>?, pkg: String?): Boolean? {
        actions ?: return null
        for (a in actions) likeVerdict(a.title, pkg)?.let { return it }
        return null
    }

    /**
     * Current like state read fresh from the player, never from a cache. Order: the metadata rating
     * (explicit), then the player's custom actions. Null when neither reports anything.
     */
    fun readLiked(controller: MediaController, metadata: android.media.MediaMetadata?): Boolean? {
        metadata?.getRating(android.media.MediaMetadata.METADATA_KEY_USER_RATING)?.let { r ->
            when (r.ratingStyle) {
                android.media.Rating.RATING_HEART -> return r.hasHeart()
                android.media.Rating.RATING_THUMB_UP_DOWN -> return r.isThumbUp
                // Bintang: Aether menulis 0 (tidak disukai) atau jumlah bintang maksimum (disukai), jadi > 0 = disukai.
                android.media.Rating.RATING_3_STARS,
                android.media.Rating.RATING_4_STARS,
                android.media.Rating.RATING_5_STARS -> return if (r.isRated) r.starRating > 0f else null
                else -> {}
            }
        }
        cachedState?.customActions?.forEach { a ->
            likeVerdict("${a.action} ${a.name}", controller.packageName)?.let { return it }
        }
        return null
    }

    /**
     * Jalur cadangan: tombol notifikasi pemutar (PendingIntent). Dipasang listener. Dipakai bila perintah lewat
     * MediaController tidak mengubah apa-apa. Dugaan (belum diverifikasi di perangkat): BitChord (Media3) menolak
     * controller pihak ketiga di onConnect, sehingga perintahnya diabaikan sementara metadatanya tetap terbaca.
     * Dugaan lain: PendingIntent tombol notifikasi dibuat pemutar sendiri dan tidak lewat pemeriksaan itu.
     * Argumen: "play", "pause", "next", "prev".
     */
    @Volatile
    var notificationFallback: ((String) -> Boolean)? = null
    private const val VERIFY_DELAY_MS = 600L
    private const val BITCHORD_PACKAGE = "com.music.bitchord"
    private const val BITCHORD_FAVORITE_COMMAND = "com.music.bitchord.action.TOGGLE_FAVORITE"
    private const val BITCHORD_SHUFFLE_COMMAND = "com.music.bitchord.action.TOGGLE_SHUFFLE"

    /**
     * Paket yang sudah terbukti menolak perintah MediaController (perintah tidak mengubah apa pun, tetapi tombol
     * notifikasi berhasil). Untuk paket ini perintah berikutnya langsung lewat tombol notifikasi, tanpa menunggu
     * verifikasi. Ini yang membuat keterlambatan sekitar satu detik hilang setelah percobaan pertama.
     */
    private val blockedPackages: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())

    private fun stateSnapshot(c: MediaController): Pair<Int?, String?> =
        cachedState?.state to cachedTitle

    /** Perintah lewat MediaController; bila tidak mengubah apa pun dalam [VERIFY_DELAY_MS], pakai tombol notifikasi. */
    private fun sendVerified(kind: String, c: MediaController, command: () -> Unit) {
        val pkg = c.packageName
        if (pkg in blockedPackages && notificationFallback?.invoke(kind) == true) return
        val before = stateSnapshot(c)
        runCatching { command() }
        mainHandler.postDelayed({
            val now = mediaController ?: return@postDelayed
            if (now.sessionToken != c.sessionToken) return@postDelayed
            val after = stateSnapshot(now)
            // Perubahan apa pun (termasuk BUFFERING) dihitung sebagai diterima; hanya diam total yang dianggap ditolak.
            if (after != before) return@postDelayed
            if (notificationFallback?.invoke(kind) == true) blockedPackages.add(pkg)
        }, VERIFY_DELAY_MS)
    }

    /** [play] = target yang diminta UI; null = balik dari status pemutar saat ini. */
    private fun sendBitChordNotificationFirst(kind: String, c: MediaController): Boolean =
        c.packageName == BITCHORD_PACKAGE && notificationFallback?.invoke(kind) == true

    fun playPause(play: Boolean? = null) {
        val c = mediaController ?: return
        val want = play ?: (cachedState?.state != PlaybackState.STATE_PLAYING)
        val kind = if (want) "play" else "pause"
        // BitChord rejects ordinary third-party MediaSession connections. Its own notification
        // PendingIntents are the supported external control path, so use them immediately.
        if (sendBitChordNotificationFirst(kind, c)) return
        sendVerified(kind, c) {
            if (want) c.transportControls.play() else c.transportControls.pause()
        }
    }

    fun next() {
        val c = mediaController ?: return
        if (sendBitChordNotificationFirst("next", c)) return
        sendVerified("next", c) { c.transportControls.skipToNext() }
    }

    fun prev() {
        val c = mediaController ?: return
        if (sendBitChordNotificationFirst("prev", c)) return
        sendVerified("prev", c) { c.transportControls.skipToPrevious() }
    }

    fun seekTo(ms: Long) {
        val c = mediaController ?: return
        // BitChord menolak controller pihak ketiga (lihat isControllerAllowed di PlaybackService), jadi
        // seekTo langsung tidak pernah sampai. Jalur yang tersedia: tombol media fast-forward/rewind
        // lewat Shizuku. Itu relatif dan berloncat sebesar langkah seek BitChord.
        if (c.packageName == BITCHORD_PACKAGE) {
            requestBitChordSeek(ms)
            return
        }
        c.transportControls?.seekTo(ms)
    }

    private const val KEYCODE_MEDIA_REWIND = 89
    private const val KEYCODE_MEDIA_FAST_FORWARD = 90
    /** Jeda setelah tiap tekanan pertama (pengukuran langkah): beri waktu BitChord memperbarui PlaybackState. */
    private const val BITCHORD_SEEK_SETTLE_MS = 400L
    /** Jeda antar tekanan saat satu seek dikirim sekaligus, setelah ukuran langkah diketahui. */
    private const val BITCHORD_PRESS_GAP_MS = 110L
    /** Selisih di bawah ini diabaikan: lebih kecil dari satu detik tidak berarti untuk pengguna. */
    private const val BITCHORD_SEEK_MIN_MS = 1_000L
    private const val BITCHORD_SEEK_MAX_PRESSES = 40
    private const val BITCHORD_SEEK_ROUNDS = 3
    private val seekExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "island-bitchord-seek").apply { isDaemon = true }
    }
    @Volatile private var seekGeneration = 0L

    /** Posisi pemutar sekarang: posisi terakhir yang dilaporkan, ditambah waktu berjalan bila sedang memutar. */
    private fun livePositionMs(): Long? {
        val st = runCatching { compat?.playbackState }.getOrNull() ?: return null
        var pos = st.position
        if (st.state == PlaybackStateCompat.STATE_PLAYING && st.lastPositionUpdateTime > 0L) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - st.lastPositionUpdateTime
            pos += (elapsed * st.playbackSpeed).toLong()
        }
        return pos
    }

    private fun requestBitChordSeek(targetMs: Long) {
        val gen = ++seekGeneration
        seekExecutor.execute { seekBitChordByKeys(targetMs.coerceAtLeast(0L), gen) }
    }

    /**
     * Menggeser BitChord dengan tombol fast-forward/rewind. Ukuran langkah tidak diketahui dari luar, jadi:
     * (1) satu tekanan pertama mengukur langkahnya, (2) sisa jarak dihitung dalam jumlah langkah dan dikirim
     * sekaligus dengan jeda pendek (tidak menunggu 400 ms per tekanan), (3) posisi dibaca lagi dan dikoreksi
     * paling banyak [BITCHORD_SEEK_ROUNDS] kali. Permintaan seek baru membatalkan yang sedang berjalan.
     */
    private fun seekBitChordByKeys(target: Long, gen: Long) {
        if (!com.faris.island.system.ShizukuShell.available()) return
        var pos = livePositionMs() ?: return
        if (kotlin.math.abs(target - pos) < BITCHORD_SEEK_MIN_MS) return
        val firstKey = if (target > pos) KEYCODE_MEDIA_FAST_FORWARD else KEYCODE_MEDIA_REWIND
        if (!com.faris.island.system.ShizukuShell.pressKey(firstKey)) return
        try { Thread.sleep(BITCHORD_SEEK_SETTLE_MS) } catch (_: InterruptedException) { return }
        if (gen != seekGeneration) return
        val after = livePositionMs() ?: return
        val step = kotlin.math.abs(after - pos)
        if (step == 0L) return
        pos = after
        repeat(BITCHORD_SEEK_ROUNDS) {
            if (gen != seekGeneration) return
            val delta = target - pos
            if (kotlin.math.abs(delta) < step / 2) return
            val key = if (delta > 0) KEYCODE_MEDIA_FAST_FORWARD else KEYCODE_MEDIA_REWIND
            val presses = ((kotlin.math.abs(delta) + step / 2) / step).toInt()
                .coerceIn(1, BITCHORD_SEEK_MAX_PRESSES)
            for (i in 0 until presses) {
                if (gen != seekGeneration) return
                if (!com.faris.island.system.ShizukuShell.pressKey(key)) return
                try { Thread.sleep(BITCHORD_PRESS_GAP_MS) } catch (_: InterruptedException) { return }
            }
            try { Thread.sleep(BITCHORD_SEEK_SETTLE_MS) } catch (_: InterruptedException) { return }
            pos = livePositionMs() ?: return
        }
    }

    fun openApp(context: Context, pkg: String): Boolean {
        val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(launch); true }.getOrDefault(false)
    }

    /**
     * Opens one WhatsApp chat from its notification intent. Android 14+ blocks background activity
     * starts from notification intents unless the sender opts in, so the start mode is requested
     * explicitly. If the intent cannot be sent, WhatsApp itself is launched instead.
     */
    fun openChat(context: Context, contentIntent: PendingIntent?, pkg: String): Boolean {
        val sent = contentIntent != null && runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 34) {
                val options = android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    ).toBundle()
                contentIntent.send(context, 0, null, null, null, null, options)
            } else {
                contentIntent.send()
            }
            true
        }.getOrDefault(false)
        val opened = sent || (pkg.isNotBlank() && openApp(context, pkg))
        com.faris.island.util.IslandDiagnostics.recordLazy("NOTIF_OPEN") { "pkg=$pkg intentSent=$sent opened=$opened" }
        return opened
    }

    /**
     * Membuka chat dalam jendela melayang (freeform) di titik tempat banner dilepas. Jalurnya sama dengan
     * [openChat]: intent notifikasi lebih dulu, lalu fallback ke aplikasi pengirim. Bila perangkat tidak
     * mendukung freeform, Android membuka layar penuh.
     */
    fun openChatFloating(context: Context, contentIntent: PendingIntent?, pkg: String, dropX: Int, dropY: Int): Boolean {
        val dm = context.resources.displayMetrics
        val bounds = FloatingWindow.boundsAround(dm.widthPixels, dm.heightPixels, dropX, dropY)
        val bundle = FloatingWindow.options(bounds, backgroundStartAllowed = true)
        val sent = contentIntent != null && runCatching {
            contentIntent.send(context, 0, null, null, null, null, bundle)
            true
        }.getOrDefault(false)
        val opened = sent || (pkg.isNotBlank() && runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg) ?: return@runCatching false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch, bundle)
            true
        }.getOrDefault(false))
        com.faris.island.util.IslandDiagnostics.recordLazy("NOTIF_OPEN_FLOAT") {
            "pkg=$pkg intentSent=$sent opened=$opened bounds=${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}"
        }
        return opened
    }

    /**
     * Send a quick reply through the notification's RemoteInput action.
     */
    fun sendReply(context: Context, action: PendingIntent?, remoteInputs: Array<RemoteInput>?, text: String): Boolean {
        if (action == null || remoteInputs.isNullOrEmpty() || text.isBlank()) return false
        return try {
            val fill = Intent().apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val results = Bundle()
            for (ri in remoteInputs) {
                results.putCharSequence(ri.resultKey, text.trim())
            }
            RemoteInput.addResultsToIntent(remoteInputs, fill, results)
            // Also set results on the intent extras for older OEM handlers
            fill.putExtra("android.intent.extra.TEXT", text.trim())
            action.send(context, 0, fill)
            true
        } catch (e: Exception) {
            if (com.faris.island.util.IslandDiagnostics.isEnabled()) e.printStackTrace()
            false
        }
    }

    /**
     * Terima panggilan lewat TelecomManager, sama seperti Dynamic Island. Bila izin ANSWER_PHONE_CALLS
     * belum diberikan atau gagal, layar panggilan sistem dibuka supaya pengguna bisa menjawab di sana.
     */
    @Suppress("MissingPermission")
    fun answerCall(context: Context, call: IslandActivity.Call) {
        if (fireAction(context, call.answerAction)) return
        val telecom = context.getSystemService(android.telecom.TelecomManager::class.java)
        val ok = telecom != null && runCatching { telecom.acceptRingingCall() }.isSuccess
        if (!ok) showCallScreen(context)
    }

    /** Tolak panggilan masuk, atau akhiri panggilan yang sedang berlangsung. */
    @Suppress("MissingPermission")
    fun endCall(context: Context, call: IslandActivity.Call) {
        if (fireAction(context, call.declineAction)) return
        val telecom = context.getSystemService(android.telecom.TelecomManager::class.java)
        val ok = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P &&
            telecom != null && runCatching { telecom.endCall() }.getOrDefault(false)
        if (!ok) showCallScreen(context)
    }

    /** Layar panggilan sistem; tombolnya selalu bekerja walau izin telepon belum diberikan. */
    fun showCallScreen(context: Context) {
        val telecom = context.getSystemService(android.telecom.TelecomManager::class.java)
        runCatching { telecom?.showInCallScreen(false) }
    }

    fun fireAction(context: Context, action: PendingIntent?): Boolean {
        if (action == null) return false
        return try {
            action.send()
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Try to heart/favorite the current track in the player.
     * Uses MediaController rating if the session supports it; otherwise false.
     */
    fun toggleFavorite(liked: Boolean): Boolean {
        val c = mediaController ?: return false
        return try {
            val controls = c.transportControls
            if (c.packageName == BITCHORD_PACKAGE) {
                // BitChord exposes Favorite as a Media3 custom session command (not a rating).
                // Send it through the compat custom-action bridge, then verify; if its controller
                // gate rejects it, the listener falls back to BitChord's notification PendingIntent.
                val current = readLiked(c, c.metadata)
                if (current == liked) return true
                // Notification's Favorite PendingIntent is BitChord's first-party toggle and
                // avoids its third-party MediaSession connection gate. Fire it immediately.
                if (notificationFallback?.invoke(if (liked) "like" else "unlike") == true) return true
                val sent = runCatching {
                    compat?.transportControls?.sendCustomAction(BITCHORD_FAVORITE_COMMAND, Bundle.EMPTY)
                }.isSuccess
                if (!sent) return notificationFallback?.invoke(if (liked) "like" else "unlike") == true
                mainHandler.postDelayed({
                    val now = mediaController ?: return@postDelayed
                    if (now.sessionToken != c.sessionToken || readLiked(now, now.metadata) == liked) return@postDelayed
                    notificationFallback?.invoke(if (liked) "like" else "unlike")
                }, VERIFY_DELAY_MS)
                return true
            }
            when (c.ratingType) {
                android.media.Rating.RATING_HEART -> controls.setRating(android.media.Rating.newHeartRating(liked))
                android.media.Rating.RATING_THUMB_UP_DOWN -> controls.setRating(android.media.Rating.newThumbRating(liked))
                android.media.Rating.RATING_5_STARS -> controls.setRating(android.media.Rating.newStarRating(5, if (liked) 5f else 0f))
                android.media.Rating.RATING_4_STARS -> controls.setRating(android.media.Rating.newStarRating(4, if (liked) 4f else 0f))
                android.media.Rating.RATING_3_STARS -> controls.setRating(android.media.Rating.newStarRating(3, if (liked) 3f else 0f))
                else -> {
                    // A custom "like" action usually toggles, so only send it when the state really differs.
                    if (readLiked(c, c.metadata) == liked) return true
                    val action = cachedState?.customActions?.firstOrNull { a ->
                        classify("${a.action} ${a.name}") != null
                    } ?: return false
                    controls.sendCustomAction(action.action, null)
                }
            }
            // Perintah rating dan aksi kustom juga bisa ditolak pemutar (lihat sendVerified). Bila status tidak
            // berubah, minta tombol "suka" di notifikasi pemutar, yang hanya dipilih bila labelnya sesuai.
            mainHandler.postDelayed({
                val now = mediaController ?: return@postDelayed
                if (now.sessionToken != c.sessionToken) return@postDelayed
                if (readLiked(now, now.metadata) == liked) return@postDelayed
                notificationFallback?.invoke(if (liked) "like" else "unlike")
            }, VERIFY_DELAY_MS)
            true
        } catch (_: Exception) {
            false
        }
    }
}
