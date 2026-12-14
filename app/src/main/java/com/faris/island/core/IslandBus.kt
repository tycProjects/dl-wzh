package com.faris.island.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Central reactive bus for island activities.
 * Priority: WhatsApp (20) > Media (10)
 * State preservation: Media state kept when WhatsApp arrives.
 *
 * Expanded media stays open until the user dismisses it (outside tap / swipe).
 * Media stop / track change / resume must NOT auto-collapse expanded.
 */
object IslandBus {
    /** Upper bound for unread cards across all contacts. Each contact keeps one card, so this only limits bursts from many different people. */
    private const val MAX_WHATSAPP_QUEUE = 20
    /** Cards older than this leave the queue so a forgotten notification never pins its avatar in memory. */
    private const val MAX_ITEM_AGE_MS = 12L * 60L * 60L * 1000L


    private val _state = MutableStateFlow(IslandUiState())

    /** Geometri kartu musik gaya baru untuk blur latar belakang; null saat tidak tampil. */
    private val _musicCardBackdrop = kotlinx.coroutines.flow.MutableStateFlow<MusicCardBackdropGeometry?>(null)
    val musicCardBackdrop: kotlinx.coroutines.flow.StateFlow<MusicCardBackdropGeometry?> = _musicCardBackdrop

    fun setMusicCardBackdrop(geometry: MusicCardBackdropGeometry?) {
        _musicCardBackdrop.value = geometry
    }

    /** Serializes artwork-reference bookkeeping; state writes can come from several callers. */
    private val artworkLock = Any()
    /** Media artwork still referenced by state, pending, or snapshot after the last write. */
    private var artworkRefs: Set<android.graphics.Bitmap> = emptySet()

    /**
     * Every state write goes through here. A media artwork that just left current/pending/snapshot
     * wakes its BitmapRelease retirement at once, instead of waiting out a backoff timer.
     */
    private inline fun updateState(transform: (IslandUiState) -> IslandUiState) {
        _state.update { old -> guardGameExpand(old, transform(old)) }
        releaseDroppedArtwork()
        com.faris.island.util.BitmapRelease.ownerStateChanged()
    }

    /** Diisi hanya selama tutup yang disengaja (tap di luar atau geser ke atas) berjalan. */
    @Volatile private var explicitCollapse = false

    /**
     * Pengaman kartu game landscape: selama kartu game (media) terbuka, perubahan ke COMPACT dari jalur otomatis
     * diabaikan dan dicatat. Tutup yang disengaja lewat [explicitCollapse] tetap berjalan. HIDDEN dan BANNER
     * tetap diizinkan, karena berarti media hilang atau ada notifikasi lain.
     */
    private fun guardGameExpand(old: IslandUiState, new: IslandUiState): IslandUiState {
        if (old.islandState != IslandState.EXPANDED || new.islandState != IslandState.COMPACT) return new
        // Hanya kartu game (media) yang dilindungi. Panel AI yang ditutup (closeAi) harus tetap bisa kembali ke kapsul.
        if (old.current !is IslandActivity.Media || new.current !is IslandActivity.Media) return new
        if (!com.faris.island.core.GameMode.landscapeState.value || !com.faris.island.core.GameMode.active.value) return new
        if (explicitCollapse) return new
        com.faris.island.util.IslandDiagnostics.recordLazy("GAME_COLLAPSE_BLOCKED") { "by=${transitionCaller()}" }
        return new.copy(islandState = IslandState.EXPANDED)
    }

    private fun releaseDroppedArtwork() {
        val s = _state.value
        val now = HashSet<android.graphics.Bitmap>(4)
        (s.current as? IslandActivity.Media)?.artwork?.let(now::add)
        s.pendingMedia?.artwork?.let(now::add)
        mediaSnapshot?.artwork?.let(now::add)
        val dropped = synchronized(artworkLock) {
            val gone = artworkRefs - now
            artworkRefs = now
            gone
        }
        dropped.forEach(com.faris.island.util.BitmapRelease::ownerReleased)
    }
    val state: StateFlow<IslandUiState> = _state.asStateFlow()

    private val activityQueue = ConcurrentLinkedQueue<IslandActivity>()
    private var mediaSnapshot: IslandActivity.Media? = null
    private val mediaPlayingFlow = kotlinx.coroutines.flow.MutableStateFlow(false)
    /** Dipanggil listener dari PlaybackState pemutar aktif. False saat tidak ada sesi. */
    fun setMediaPlaying(playing: Boolean) { mediaPlayingFlow.value = playing }
    /** True while the current media session reports PLAYING. Used to gate the native capsule hide. */
    val mediaPlayingState: kotlinx.coroutines.flow.StateFlow<Boolean> = mediaPlayingFlow
    /** AI remains in memory while a WhatsApp banner briefly takes visual priority. */

    /** Pesan banner sedang dibaca penuh: banner tidak hilang oleh timer selama flag ini aktif. */
    val bannerReadingFlow = MutableStateFlow(false)

    /** True selama kartu banner diseret ke jendela melayang. Overlay memperlebar window ke layar penuh. */
    private val _floatDragging = MutableStateFlow(false)
    val floatDragging: StateFlow<Boolean> = _floatDragging.asStateFlow()

    fun setFloatDragging(on: Boolean) {
        _floatDragging.value = on
    }
    var bannerReading: Boolean
        get() = bannerReadingFlow.value
        set(value) { bannerReadingFlow.value = value }

    /** Baris lirik tambahan (0 atau 1) yang dibutuhkan lirik aktif; kartu musik menambah tinggi satu baris saat 1. */
    val lyricExtraLines = MutableStateFlow(0)
    private val replyOpenFlow = MutableStateFlow(false)
    /** Observable twin of [replyOpen]: collectors wake on the change instead of polling it. */
    val replyOpenState: StateFlow<Boolean> = replyOpenFlow.asStateFlow()
    var replyOpen: Boolean
        get() = replyOpenFlow.value
        set(value) { replyOpenFlow.value = value }
    private val _replyCloseRequests = MutableStateFlow(0L)
    val replyCloseRequests: StateFlow<Long> = _replyCloseRequests.asStateFlow()

    /**
     * True while the AI chat input has focus or the system file picker is over the island.
     * Guards the outside-tap collapse (the keyboard and picker are windows outside the
     * island) and lets the AI panel shrink its chat area while the keyboard is up.
     */
    private val aiTypingFlow = MutableStateFlow(false)
    val aiTyping: StateFlow<Boolean> = aiTypingFlow.asStateFlow()
    fun setAiTyping(active: Boolean) { aiTypingFlow.value = active }

    /**
     * Counts AI windows opened on top of the overlay (composer, file picker). While any is open the
     * panel must not clear the typing flag, otherwise the next tap outside collapses it.
     */
    @Volatile private var externalAiCount = 0
    /** User asked to open AI (assist / launcher). Survives until the card is shown or closed. */
    @Volatile var pendingAiSummon: Boolean = false
        private set
    val externalAiActive: Boolean get() = externalAiCount > 0
    @Synchronized fun beginExternalAi() { externalAiCount++; aiTypingFlow.value = true }
    @Synchronized fun endExternalAi() { externalAiCount = (externalAiCount - 1).coerceAtLeast(0) }

    /**
     * Measured height (dp) of the expanded AI chat card; 0 until it has laid out.
     * Reported by the panel after layout.
     */
    fun setAiPanelHeight(dp: Int) {
        updateState { if (it.aiPanelHeightDp == dp) it else it.copy(aiPanelHeightDp = dp) }
    }

    /**
     * Measured height (dp) of the WhatsApp/notification banner as it is actually drawn. The touch
     * window uses max(setting, measured) so a taller card (two-line text, "lihat seluruh pesan")
     * is never left without a touchable area.
     */
    fun setBannerMeasuredHeight(dp: Int) {
        updateState { if (it.bannerMeasuredDp == dp) it else it.copy(bannerMeasuredDp = dp) }
    }

    fun init(context: Context) {
        // Ready for service binding
    }

    /**
     * The AI card only owns the foreground while it is actually on screen. A HIDDEN island that
     * still carries an Ai activity is stale state; treating it as foreground used to block every
     * later media capsule until the app was restarted.
     */
    private fun IslandUiState.aiForeground(): Boolean =
        current is IslandActivity.Ai && islandState != IslandState.HIDDEN

    /** Same track, same visible state; only playback position moved (under 1.5 s). Such ticks must not push a new state. */
    private fun onlyPositionDrift(cur: IslandActivity.Media, next: IslandActivity.Media): Boolean =
        cur.id == next.id && cur.title == next.title && cur.artist == next.artist &&
            cur.isPlaying == next.isPlaying && cur.duration == next.duration &&
            cur.accentColor == next.accentColor && cur.accentColors == next.accentColors && cur.userLiked == next.userLiked &&
            cur.genre == next.genre &&
            cur.currentLyricIndex == next.currentLyricIndex && cur.lyrics == next.lyrics &&
            cur.artwork === next.artwork && kotlin.math.abs(cur.position - next.position) < 1_500L

    /** Mode "hanya musik": banner notifikasi dan panggilan tidak ditampilkan, notif sistem tetap asli. */
    @Volatile var musicOnlyMode: Boolean = false

    // Hanya musik: panggilan diblokir. Pesan WhatsApp tetap masuk antrean agar indikator tetap ada,
    // tetapi banner tidak ditampilkan (lihat cabang WhatsApp di pushActivity).
    private fun blockedByMusicOnly(activity: IslandActivity): Boolean =
        musicOnlyMode && activity is IslandActivity.Call

    fun pushActivity(activity: IslandActivity) {
        if (blockedByMusicOnly(activity)) return
        when (activity) {
            is IslandActivity.Media -> {
                mediaSnapshot = activity
                val cur = _state.value
                if ((cur.current as? IslandActivity.Media)?.let { onlyPositionDrift(it, activity) } == true) return
                when {
                    // AI chat is the user's foreground: keep it open, media waits behind it
                    // and is restored by closeAi() (the latest metadata, never null).
                    cur.aiForeground() -> {
                        updateState { it.copy(pendingMedia = activity) }
                    }
                    // WhatsApp banner on top — keep media pending
                    cur.current is IslandActivity.WhatsApp -> {
                        updateState { it.copy(pendingMedia = activity) }
                    }
                    // Already expanded media — refresh content only, stay expanded
                    cur.islandState == IslandState.EXPANDED && cur.current is IslandActivity.Media -> {
                        updateState { it.copy(current = activity, pendingMedia = null) }
                    }
                    // Expanded something else → switch to this media expanded
                    cur.islandState == IslandState.EXPANDED -> {
                        updateState { it.copy(current = activity, pendingMedia = null) }
                    }
                    // Default: show compact immediately
                    else -> {
                        updateState {
                            it.copy(
                                current = activity,
                                islandState = IslandState.COMPACT,
                                pendingMedia = null
                            )
                        }
                    }
                }
            }
            // AI is opened explicitly through pushAi(); it is not a notification event.
            is IslandActivity.Ai -> Unit
            is IslandActivity.Call -> pushCall(activity)
            is IslandActivity.WhatsApp -> {
                // A chat message must never stop the music; only calls do (see pushCall).
                val items = activityQueue.filterIsInstance<IslandActivity.WhatsApp>().toMutableList()
                // The same message from the same sender is shown only once. A different message,
                // or the same text from another sender, is allowed.
                val duplicate = items.any {
                    it.id != activity.id && it.packageName == activity.packageName &&
                        it.senderName == activity.senderName &&
                        it.message == activity.message && it.groupName == activity.groupName
                }
                if (duplicate) return
                // One retained banner slot per ordinary app; message apps get one per
                // contact/conversation. Replace the previous slot instead of accumulating
                // stale notification IDs and avatar references.
                val existingIndex = items.indexOfFirst { existing ->
                    when {
                        existing.id == activity.id -> true
                        existing.packageName != activity.packageName -> false
                        activity.isMessaging && existing.isMessaging ->
                            existing.conversationKey == activity.conversationKey
                        !activity.isMessaging && !existing.isMessaging -> true
                        else -> false
                    }
                }
                if (existingIndex >= 0) items[existingIndex] = activity else items.add(activity)
                val retainedIds = items.mapTo(HashSet()) { it.id }
                bannerFifo.removeAll { it !in retainedIds }
                val cutoff = System.currentTimeMillis() - MAX_ITEM_AGE_MS
                items.removeAll { it.timestamp < cutoff && it.id != activity.id }
                // The list is oldest-first, so the front is dropped when the cap is exceeded.
                while (items.size > MAX_WHATSAPP_QUEUE) items.removeAt(0)
                val queueBefore = activityQueue.toList()
                activityQueue.clear()
                items.forEach { activityQueue.offer(it) }
                retireDroppedAvatars(queueBefore)
                val queuedItems = items.toList()
                if (musicOnlyMode) {
                    // Hanya musik: pesan tidak menampilkan indikator dan tidak ada banner.
                    updateState { old -> old.copy(whatsAppItems = emptyList()) }
                    return
                }
        if (_state.value.current is IslandActivity.Call) return
                if (_state.value.aiForeground()) {
                    // The AI panel is the user's foreground and must never be closed by a notification:
                    // the new item is only queued (unread marker). It shows after the panel is closed.
                    updateState { old -> old.copy(whatsAppItems = queuedItems) }
                    return
                }
                val showingOther = _state.value.islandState == IslandState.BANNER &&
                    (_state.value.current as? IslandActivity.WhatsApp)?.let { it.id != activity.id } == true
                if (showingOther) {
                    // One banner at a time: the newcomer waits its turn behind the visible banner.
                    if (activity.id !in bannerFifo) bannerFifo.addLast(activity.id)
                    updateState { old -> old.copy(whatsAppItems = queuedItems) }
                    return
                }
                updateState { old ->
                    // Newest message takes the banner; older messages stay in the stack.
                    // If some other card is EXPANDED, do NOT swap its content in one frame:
                    // morph down to the capsule first, then raise the chat banner (raiseBannerAfterMorph).
                    val active = activity
                    if (old.islandState == IslandState.EXPANDED && old.current !is IslandActivity.WhatsApp) {
                        old.copy(
                            current = active.copy(messageCount = queuedItems.count { it.packageName == activity.packageName }),
                            islandState = IslandState.COMPACT,
                            pendingMedia = mediaSnapshot,
                            whatsAppItems = queuedItems
                        )
                    } else old.copy(
                        current = active.copy(messageCount = queuedItems.count { it.packageName == activity.packageName }),
                        islandState = if (old.islandState == IslandState.EXPANDED &&
                            old.current is IslandActivity.WhatsApp) IslandState.EXPANDED else IslandState.BANNER,
                        pendingMedia = mediaSnapshot,
                        whatsAppItems = queuedItems
                    )
                }
                if (_state.value.islandState == IslandState.COMPACT && _state.value.current is IslandActivity.WhatsApp &&
                    (_state.value.current as IslandActivity.WhatsApp).id == activity.id) {
                    raiseBannerAfterMorph(activity.id)
                }
            }
        }
    }


    /** Avatar of a card already queued for this chat, so a new message from the same contact is not decoded again. */
    @Synchronized
    fun reusableAvatar(pkg: String, conversationKey: String): android.graphics.Bitmap? =
        activityQueue.asSequence()
            .filterIsInstance<IslandActivity.WhatsApp>()
            .firstOrNull { it.packageName == pkg && it.conversationKey == conversationKey && it.avatar?.isRecycled == false }
            ?.avatar

    /**
     * Called after every queue change. Avatars that left the queue are released with BitmapRelease:
     * recycled after a few frames, and only if no queued card or banner state still shows them.
     * App icons are kept only for packages that still have a queued card.
     */
    private fun retireDroppedAvatars(before: List<IslandActivity>) {
        val queuedPackages = activityQueue.mapNotNullTo(HashSet()) { (it as? IslandActivity.WhatsApp)?.packageName }
        com.faris.island.island.keepAppIconsFor(queuedPackages)
        val queuedAvatars = HashSet<android.graphics.Bitmap>()
        activityQueue.forEach { if (it is IslandActivity.WhatsApp) it.avatar?.let(queuedAvatars::add) }
        for (item in before) {
            val bmp = (item as? IslandActivity.WhatsApp)?.avatar ?: continue
            if (bmp in queuedAvatars) continue
            com.faris.island.util.BitmapRelease.retire(bmp, "avatar") { isAvatarShown(bmp) }
        }
        com.faris.island.util.BitmapRelease.ownerStateChanged()
    }

    /** True while the media state (current, pending or snapshot) still holds this artwork bitmap. */
    @Synchronized
    fun isArtworkReferenced(bmp: android.graphics.Bitmap): Boolean {
        val s = _state.value
        return (s.current as? IslandActivity.Media)?.artwork === bmp ||
            s.pendingMedia?.artwork === bmp ||
            mediaSnapshot?.artwork === bmp
    }

    private fun isAvatarShown(bmp: android.graphics.Bitmap): Boolean = isAvatarReferenced(bmp)

    /** True while a queued or retained notification state still owns this avatar bitmap. */
    @Synchronized
    fun isAvatarReferenced(bmp: android.graphics.Bitmap): Boolean {
        if (activityQueue.any { it is IslandActivity.WhatsApp && it.avatar === bmp }) return true
        val s = _state.value
        return (s.current as? IslandActivity.WhatsApp)?.avatar === bmp ||
            s.whatsAppItems.any { it.avatar === bmp }
    }

    /** Refresh an already-alerted notification's metadata without changing the visible island state. */
    @Synchronized
    fun updateWhatsAppInBackground(activity: IslandActivity.WhatsApp): Boolean {
        val oldState = _state.value
        val isStillOwned = activityQueue.any { it is IslandActivity.WhatsApp && it.id == activity.id } ||
            (oldState.current as? IslandActivity.WhatsApp)?.id == activity.id ||
            oldState.whatsAppItems.any { it.id == activity.id }
        // A notification can be dismissed/evicted while its avatar is still decoding. Reject the
        // late result so its decode job retains ownership and recycles it instead of leaking it.
        if (!isStillOwned) return false

        val queueBefore = activityQueue.toList()
        val updated = activityQueue.map { item ->
            if (item is IslandActivity.WhatsApp && item.id == activity.id) {
                // Metadata-only refreshes may arrive before the async avatar decode completes.
                // Preserve the last valid foreground avatar instead of clearing it with null.
                activity.copy(avatar = activity.avatar ?: item.avatar)
            } else item
        }
        activityQueue.clear()
        updated.forEach { activityQueue.offer(it) }
        retireDroppedAvatars(queueBefore)
        updateState { old ->
            val current = old.current as? IslandActivity.WhatsApp
            old.copy(
                current = if (current?.id == activity.id) {
                    activity.copy(avatar = activity.avatar ?: current.avatar, messageCount = updated.size)
                } else old.current,
                whatsAppItems = old.whatsAppItems.map {
                    if (it.id == activity.id) activity.copy(avatar = activity.avatar ?: it.avatar) else it
                }
            )
        }
        return true
    }

    /** The call currently shown (banner or capsule). Null when no call is active. */
    private var activeCall: IslandActivity.Call? = null
    private val callHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val callBannerMs = 2500L

    /**
     * Delayed banner raise after an expanded card was interrupted. The morph-down runs first
     * (~0.55 s); raising the banner on the same frame made the expanded card vanish in one
     * frame (the "patah-patah" report) while the call/chat banner popped in on top of it.
     */
    private val bannerSwapHandler = android.os.Handler(android.os.Looper.getMainLooper())
    /**
     * Antrean FIFO banner, seperti Dynamic Island: hanya satu banner tampil; notifikasi yang datang
     * saat banner lain tampil menunggu giliran (urutan masuk), bukan menggantikan banner aktif.
     * Ketika banner menutup, notifikasi berikutnya naik setelah jeda BANNER_GAP_MS.
     */
    private val bannerFifo = ArrayDeque<String>()
    private val bannerNextHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private const val BANNER_GAP_MS = 110L
    private val BANNER_SWAP_DELAY_MS = 560L

    private fun raiseBannerAfterMorph(id: String) {
        if (musicOnlyMode) return
        bannerSwapHandler.removeCallbacksAndMessages(null)
        postBannerRaise(id, firstDelay = true, attemptsLeft = BANNER_RAISE_MAX_ATTEMPTS)
    }

    /** Retry delay while a panel close choreography is still painting (Unified Animation Controller). */
    private const val BANNER_RAISE_RETRY_MS = 120L
    /** Bounded so a stuck close flag can never swallow the banner forever (~1.9 s of retries). */
    private const val BANNER_RAISE_MAX_ATTEMPTS = 16

    private fun postBannerRaise(id: String, firstDelay: Boolean, attemptsLeft: Int) {
        bannerSwapHandler.postDelayed({
            val st = _state.value
            val match = when (st.current) {
                is IslandActivity.Call -> (st.current as IslandActivity.Call).id == id
                is IslandActivity.WhatsApp -> (st.current as IslandActivity.WhatsApp).id == id
                else -> false
            }
            // Only complete the swap if nothing else (user tap, another call) moved the island meanwhile.
            if (!match || st.islandState != IslandState.COMPACT) return@postDelayed
            // Unified motion coordination: a panel close (e.g. AI closed while music plays)
            // may still be painting. Re-arm instead of raising BANNER mid-choreography —
            // raising it early unmounted the closing shell and looked like a hard swap.
            if (IslandMotionController.closeInProgress) {
                if (attemptsLeft > 0) postBannerRaise(id, firstDelay = false, attemptsLeft = attemptsLeft - 1)
                return@postDelayed
            }
            updateState { it.copy(islandState = IslandState.BANNER) }
        }, if (firstDelay) BANNER_SWAP_DELAY_MS else BANNER_RAISE_RETRY_MS)
    }

    /** Musik yang kita jeda karena panggilan; dilanjutkan lagi saat panggilan selesai. */
    private var pausedByCall = false

    private fun pauseMediaForInterruption() {
        if (mediaSnapshot?.isPlaying == true) {
            com.faris.island.core.Controls.mediaController?.transportControls?.pause()
            pausedByCall = true
        }
    }

    /**
     * Panggilan selesai (diakhiri, ditolak, atau tidak terjawab). Banner dilepas dan musik yang tadi
     * dijeda dilanjutkan. Dipanggil dari CallMonitor saat status telepon kembali IDLE.
     */
    /** Akhiri banner panggilan WhatsApp saja (notifikasinya hilang). Panggilan seluler tidak disentuh. */
    @Synchronized
    fun endWhatsAppCall() {
        if (activeCall?.id == WHATSAPP_CALL_ID) endCall()
    }

    @Synchronized
    fun endCall() {
        if (activeCall == null && _state.value.current !is IslandActivity.Call) return
        activeCall = null
        callHandler.removeCallbacksAndMessages(null)
        bannerSwapHandler.removeCallbacksAndMessages(null)
        val next = promotableNext()
        updateState {
            it.copy(
                current = next ?: mediaSnapshot,
                islandState = when {
                    next != null -> IslandState.BANNER
                    mediaSnapshot != null -> IslandState.COMPACT
                    else -> IslandState.HIDDEN
                },
                pendingMedia = null
            )
        }
        if (pausedByCall) {
            pausedByCall = false
            // Jangan memutar ulang bila pengguna sudah memutar musik sendiri selama panggilan.
            if (mediaSnapshot?.isPlaying != true) {
                com.faris.island.core.Controls.mediaController?.transportControls?.play()
            }
        }
    }

    /**
     * A call interrupts whatever is on screen: a short banner first, then it settles into the capsule
     * with the caller's photo and the elapsed time. Music pauses. WhatsApp messages keep queueing.
     */
    @Synchronized
    fun pushCall(call: IslandActivity.Call) {
        if (musicOnlyMode) return
        if (!call.isIncoming && call.connectedAt > 0) {
            // Sudah tersambung: banner tidak tampil lagi. Kapsul hanya menampilkan avatar (tanpa tulisan, lihat CompactIsland).
            activeCall = call
            pauseMediaForInterruption()
            callHandler.removeCallbacksAndMessages(null)
            bannerSwapHandler.removeCallbacksAndMessages(null)
            updateState {
                it.copy(
                    current = call,
                    islandState = if (it.islandState == IslandState.EXPANDED) it.islandState else IslandState.COMPACT
                )
            }
            return
        }
        activeCall = call
        pauseMediaForInterruption()
        if (_state.value.current is IslandActivity.Ai) {
            // A call takes over the AI card: release its typing/picker flags so they cannot stay stuck.
            aiTypingFlow.value = false
            externalAiCount = 0
        }
        bannerSwapHandler.removeCallbacksAndMessages(null)
        if (_state.value.islandState == IslandState.EXPANDED) {
            // Smooth interrupt: morph the expanded card down to the capsule (which already shows
            // the caller), THEN raise the call banner. The old one-frame swap is gone.
            updateState { it.copy(
                current = call, islandState = IslandState.COMPACT, pendingMedia = mediaSnapshot, aiPanelHeightDp = 0,
                replayMode = false, replayIds = emptyList(), replayIndex = 0
            ) }
            callHandler.removeCallbacksAndMessages(null)
            raiseBannerAfterMorph(call.id)
            callHandler.postDelayed({ settleCall(call.id) }, callBannerMs + BANNER_SWAP_DELAY_MS)
            return
        }
        updateState { it.copy(
            current = call, islandState = IslandState.BANNER, pendingMedia = mediaSnapshot, aiPanelHeightDp = 0,
            replayMode = false, replayIds = emptyList(), replayIndex = 0
        ) }
        callHandler.removeCallbacksAndMessages(null)
        // Tapping the banner fires the call's own contentIntent (opens the app) rather than
        // expanding in-app, so nothing else moves the state off BANNER during this window;
        // settleCall re-checks activeCall/current by id, so a repost (e.g. ringing -> ongoing)
        // that calls pushCall again simply cancels and restarts this timer, same as the banner.
        callHandler.postDelayed({ settleCall(call.id) }, callBannerMs)
    }

    @Synchronized
    private fun settleCall(id: String) {
        if (activeCall?.id != id) return
        val cur = _state.value.current
        if (cur is IslandActivity.Call && cur.id == id) {
            updateState { it.copy(islandState = IslandState.COMPACT) }
        }
    }

    /** Musik sedang berjalan menurut snapshot terakhir. Dibaca ArtworkBrain untuk memilih jeda idle. */
    fun mediaPlaying(): Boolean = mediaSnapshot?.isPlaying == true

    /**
     * Melepas referensi artwork dari state, pending, dan snapshot. Bitmap yang tidak lagi dipegang
     * di-retire oleh releaseDroppedArtwork lewat updateState. Metadata lain tetap utuh.
     */
    fun dropMediaArtwork() {
        mediaSnapshot = mediaSnapshot?.copy(artwork = null)
        updateState { s ->
            s.copy(
                current = (s.current as? IslandActivity.Media)?.copy(artwork = null) ?: s.current,
                pendingMedia = s.pendingMedia?.copy(artwork = null)
            )
        }
    }

    fun updateMedia(media: IslandActivity.Media) {
        mediaSnapshot = media
        val cur = _state.value
        if ((cur.current as? IslandActivity.Media)?.let { onlyPositionDrift(it, media) } == true) return
        when {
            cur.current is IslandActivity.Media -> {
                // Refresh content, keep the same islandState (COMPACT or EXPANDED). If the
                // overlay was hidden while this media is still playing, bring the capsule back.
                updateState {
                    it.copy(
                        current = media,
                        islandState = if (it.islandState == IslandState.HIDDEN && media.isPlaying)
                            IslandState.COMPACT else it.islandState
                    )
                }
            }
            cur.aiForeground() -> {
                // The AI chat must not be kicked off screen by a media tick; keep the latest
                // metadata queued so closing the chat restores the current song.
                updateState { it.copy(pendingMedia = media) }
            }
            cur.current is IslandActivity.Ai -> {
                // Stale hidden AI state: show the media instead of dropping it.
                updateState {
                    it.copy(
                        current = media,
                        islandState = if (media.isPlaying) IslandState.COMPACT else IslandState.HIDDEN,
                        pendingMedia = if (media.isPlaying) null else media
                    )
                }
            }
            cur.islandState == IslandState.EXPANDED && cur.current is IslandActivity.WhatsApp -> {
                // Keep the WhatsApp stack as the expanded foreground. Media updates
                // remain queued behind it and must never replace the stack mid-view.
                updateState { it.copy(pendingMedia = media) }
            }
            cur.islandState == IslandState.EXPANDED -> {
                // User is still looking at expanded media UI
                updateState { it.copy(current = media, pendingMedia = null) }
            }
            else -> {
                updateState { it.copy(pendingMedia = media) }
            }
        }
    }


    /**
     * Starts a manual notification replay from the currently active notification queue.
     * The source notifications remain untouched; only the replay cursor changes.
     */
    @Synchronized
    fun startWhatsAppReplay() {
        // Hanya musik: indikator hanya penanda, ketukannya tidak membuka banner.
        if (musicOnlyMode) return
        if (activeCall != null || _state.value.aiForeground()) return
        val items = activityQueue.filterIsInstance<IslandActivity.WhatsApp>().toList()
        if (items.isEmpty()) return
        bannerNextHandler.removeCallbacksAndMessages(null)
        bannerSwapHandler.removeCallbacksAndMessages(null)
        bannerFifo.clear()
        val ids = items.map { it.id }
        val first = items.first()
        updateState {
            it.copy(
                current = first.copy(messageCount = items.count { item -> item.packageName == first.packageName }),
                islandState = IslandState.BANNER,
                pendingMedia = mediaSnapshot,
                whatsAppItems = items,
                replayMode = true,
                replayIds = ids,
                replayIndex = 0
            )
        }
    }

    /** Ends replay presentation only. Notifications remain in the queue and Android shade. */
    @Synchronized
    fun endWhatsAppReplay() {
        val old = _state.value
        if (!old.replayMode) return
        bannerNextHandler.removeCallbacksAndMessages(null)
        bannerFifo.clear()
        val items = activityQueue.filterIsInstance<IslandActivity.WhatsApp>().toList()
        val current = (old.current as? IslandActivity.WhatsApp)
            ?.let { active -> items.firstOrNull { it.id == active.id } }
            ?: items.firstOrNull()
        val nextState = when {
            current != null -> IslandState.COMPACT
            activeCall != null -> IslandState.COMPACT
            mediaSnapshot != null -> IslandState.COMPACT
            else -> IslandState.HIDDEN
        }
        updateState {
            it.copy(
                current = current ?: activeCall ?: mediaSnapshot,
                islandState = nextState,
                pendingMedia = if (current != null) mediaSnapshot else null,
                whatsAppItems = items,
                replayMode = false,
                replayIds = emptyList(),
                replayIndex = 0
            )
        }
    }

    /**
     * Kartu WhatsApp yang sudah ditutup/dibuka dari pulau, dengan waktu penutupannya. Notifikasi yang
     * masih aktif di sistem lalu diputar ulang (rebind listener, repost) tidak boleh muncul lagi bila
     * waktu postingnya sebelum penutupan. Pesan baru (postTime setelahnya) tetap lolos.
     */
    private val dismissedWhatsAppAt = object : LinkedHashMap<String, Long>(64, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean = size > 30
    }

    fun isStaleWhatsApp(key: String?, postTime: Long): Boolean {
        if (key.isNullOrBlank()) return false
        val at = synchronized(dismissedWhatsAppAt) { dismissedWhatsAppAt[key] } ?: return false
        return postTime <= at
    }

    @Synchronized
    fun clearWhatsApp(id: String? = null, packageName: String? = null) {
        val before = activityQueue.size
        val queueBefore = activityQueue.toList()
        if (id != null) {
            synchronized(dismissedWhatsAppAt) { dismissedWhatsAppAt[id] = System.currentTimeMillis() }
            activityQueue.removeIf { it is IslandActivity.WhatsApp && it.id == id }
        } else if (packageName != null) {
            // Opening an app clears only that app's cards; other apps keep their own stacks.
            activityQueue.removeIf { it is IslandActivity.WhatsApp && it.packageName == packageName }
        } else {
            activityQueue.clear()
        }
        retireDroppedAvatars(queueBefore)
        // Tidak ada kartu yang dihapus (mis. notifikasi lain dihapus): state dibiarkan apa adanya.
        if ((id != null || packageName != null) && activityQueue.size == before) return
        val items = activityQueue.filterIsInstance<IslandActivity.WhatsApp>().toList()
        if (_state.value.aiForeground()) {
            updateState { it.copy(whatsAppItems = items) }
            return
        }

        val old = _state.value
        if (old.replayMode) {
            val currentId = old.replayIds.getOrNull(old.replayIndex)
            val currentStillActive = currentId?.let { key -> items.firstOrNull { it.id == key } }
            if (currentStillActive != null) {
                updateState { it.copy(whatsAppItems = items) }
                return
            }
            // If the current notification was removed/opened, continue to the next still-active
            // notification in this replay pass. Earlier cards are not repeated automatically.
            val byId = items.associateBy { it.id }
            val nextIndex = (old.replayIndex + 1 until old.replayIds.size)
                .firstOrNull { old.replayIds[it] in byId }
            if (nextIndex != null) {
                val next = byId[old.replayIds[nextIndex]] ?: return
                updateState {
                    it.copy(
                        current = next.copy(messageCount = items.count { item -> item.packageName == next.packageName }),
                        islandState = IslandState.BANNER,
                        pendingMedia = mediaSnapshot,
                        whatsAppItems = items,
                        replayIndex = nextIndex
                    )
                }
            } else {
                endWhatsAppReplay()
            }
            return
        }

        val previous = old.current as? IslandActivity.WhatsApp
        val next = previous?.let { p -> items.firstOrNull { it.id == p.id } } ?: items.firstOrNull()
        if (next != null) {
            updateState {
                it.copy(
                    current = next.copy(messageCount = items.count { item -> item.packageName == next.packageName }),
                    islandState = if (it.islandState == IslandState.EXPANDED) IslandState.EXPANDED else IslandState.BANNER,
                    pendingMedia = mediaSnapshot,
                    whatsAppItems = items
                )
            }
        } else {
            val ongoing = activeCall
            if (ongoing != null) {
                // WhatsApp is gone while a call is still going: back to the call in the capsule.
                updateState {
                    it.copy(current = ongoing, islandState = IslandState.COMPACT, pendingMedia = null, whatsAppItems = emptyList())
                }
                return
            }
            val media = mediaSnapshot
            val keepExpandedMedia = old.islandState == IslandState.EXPANDED &&
                old.current is IslandActivity.Media
            updateState {
                it.copy(
                    current = media,
                    islandState = when {
                        media == null -> IslandState.HIDDEN
                        keepExpandedMedia -> IslandState.EXPANDED
                        else -> IslandState.COMPACT
                    },
                    pendingMedia = null,
                    whatsAppItems = emptyList()
                )
            }
        }
    }

    /** Keep unread WhatsApp items queued, but tuck the toast back into the capsule. */
    @Synchronized
    fun collapseWhatsAppBanner() {
        if (_state.value.replayMode) {
            endWhatsAppReplay()
            return
        }
        if (musicOnlyMode) {
            applyMusicOnlyChange(true)
            return
        }
        val items = activityQueue.filterIsInstance<IslandActivity.WhatsApp>().toList()
        activeCall?.let { call ->
            // A call is still going: the WhatsApp banner gives way back to the call in the capsule.
            updateState { it.copy(current = call, islandState = IslandState.COMPACT, pendingMedia = null, whatsAppItems = items) }
            return
        }
        val current = _state.value.current as? IslandActivity.WhatsApp
        val active = current?.let { c -> items.firstOrNull { it.id == c.id } } ?: items.firstOrNull()
        if (active != null) {
            updateState {
                it.copy(
                    current = active.copy(messageCount = items.size.coerceAtLeast(1)),
                    islandState = IslandState.COMPACT,
                    pendingMedia = mediaSnapshot,
                    whatsAppItems = items
                )
            }
            showNextQueuedBanner()
        }
    }

    /** Naikkan notifikasi berikutnya dari antrean FIFO setelah jeda singkat; id yang sudah hilang dilewati. */
    private fun showNextQueuedBanner() {
        if (musicOnlyMode) return
        bannerNextHandler.removeCallbacksAndMessages(null)
        bannerNextHandler.postDelayed({
            val st = _state.value
            if (st.islandState != IslandState.COMPACT || st.current is IslandActivity.Call || st.aiForeground()) return@postDelayed
            while (bannerFifo.isNotEmpty()) {
                val id = bannerFifo.removeFirst()
                val next = st.whatsAppItems.firstOrNull { it.id == id } ?: continue
                updateState { it.copy(current = next, islandState = IslandState.COMPACT) }
                raiseBannerAfterMorph(id)
                return@postDelayed
            }
        }, BANNER_GAP_MS)
    }

    /**
     * Dipanggil saat toggle "hanya musik" berubah. Saat diaktifkan, banner WhatsApp atau panggilan yang
     * sedang tampil langsung diganti kembali ke musik (atau disembunyikan); indikator tetap dari antrean.
     */
    @Synchronized
    fun applyMusicOnlyChange(on: Boolean) {
        musicOnlyMode = on
        if (!on) return
        val cur = _state.value.current
        if (cur !is IslandActivity.WhatsApp && cur !is IslandActivity.Call) return
        activeCall = null
        callHandler.removeCallbacksAndMessages(null)
        bannerFifo.clear()
        bannerNextHandler.removeCallbacksAndMessages(null)
        bannerSwapHandler.removeCallbacksAndMessages(null)
        val media = mediaSnapshot
        updateState {
            it.copy(
                current = media,
                islandState = if (media != null) IslandState.COMPACT else IslandState.HIDDEN,
                pendingMedia = null,
                replayMode = false,
                replayIds = emptyList(),
                replayIndex = 0,
            )
        }
    }

    /** Antrean untuk dinaikkan jadi banner/capsule; saat mode hanya musik, pesan tidak pernah dinaikkan. */
    private fun promotableNext(): IslandActivity? =
        activityQueue.peek()?.takeUnless { musicOnlyMode && it is IslandActivity.WhatsApp }

    @Synchronized
    fun clearMedia() {
        mediaPlayingFlow.value = false
        // The media session is gone: the island follows it, like Samsung's Now Bar. Nothing is kept,
        // not even when the panel is expanded (that used to show the last song after playback ended).
        mediaSnapshot = null
        val cur = _state.value
        if (cur.current is IslandActivity.Media) {
            val next = promotableNext()
            updateState {
                it.copy(
                    current = next,
                    islandState = if (next != null) IslandState.BANNER else IslandState.HIDDEN,
                    pendingMedia = null
                )
            }
        } else {
            updateState { it.copy(pendingMedia = null) }
        }
    }

    /** Pemanggil di luar IslandBus, untuk log diagnostik transisi (hanya dihitung saat diagnostik aktif). */
    private fun transitionCaller(): String =
        Throwable().stackTrace.firstOrNull { it.className != IslandBus::class.java.name }
            ?.let { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" } ?: "unknown"

    /** Batas waktu setelah geser ganti lagu di landscape: tap yang ikut terbaca sebagai expand diabaikan. */
    private const val TRACK_SWIPE_GUARD_MS = 500L
    @Volatile private var lastTrackSwipeMs = 0L

    /** Dicatat saat geser ganti lagu di kapsul game landscape. */
    fun noteTrackSwipe() {
        lastTrackSwipeMs = android.os.SystemClock.uptimeMillis()
    }

    @Synchronized
    fun expand() {
        // Tidak menunda saat tutup masih berjalan: ketukan langsung membalik morph dari posisi
        // sekarang (jalur reversal di IslandRoot). Menunggu tutup selesai membuat buka terasa 1-2 dtk.
        com.faris.island.util.IslandDiagnostics.recordLazy("ISLAND_EXPAND_CALL") { "from=${_state.value.islandState} by=${transitionCaller()}" }
        // Calls never open the expanded popup; they stay as banner and capsule.
        // A chat/notification never opens an expanded panel (no stack): it is only a banner and the unread marker.
        if (_state.value.current is IslandActivity.Call || _state.value.current is IslandActivity.WhatsApp) return
        if (com.faris.island.core.GameMode.landscapeState.value &&
            android.os.SystemClock.uptimeMillis() - lastTrackSwipeMs < TRACK_SWIPE_GUARD_MS) return
        // Landscape: only the game card may expand, and only while Game Mode is active (music playing).
        // A paused track in landscape must never open the portrait ExpandedIsland.
        if (com.faris.island.core.GameMode.landscapeState.value &&
            (_state.value.current !is IslandActivity.Media || !com.faris.island.core.GameMode.active.value)) return
        if (_state.value.current != null) {
            updateState { it.copy(islandState = IslandState.EXPANDED) }
        }
    }

    /**
     * Summon the AI assistant: expands the island into the AI chat card.
     * Music keeps playing, queued WhatsApp chats stay queued, and a call always wins:
     * summoning during a call is ignored (the call keeps the banner).
     */
    /**
     * Event-driven AI summon from the digital assistant or launcher alias.
     * Sets [pendingAiSummon] so accessibility / screen-on collectors can finish
     * showing the card after a cold start — no retry loops required.
     */
    @Synchronized
    fun requestAiSummon() {
        pendingAiSummon = true
        pushAi()
    }

    @Synchronized
    fun pushAi() {
        // AI tidak tersedia saat landscape: tidak ada panel AI yang dibuka dari mode game.
        if (com.faris.island.core.GameMode.landscapeState.value) return
        if (_state.value.current is IslandActivity.Call) return
        updateState {
            it.copy(
                current = IslandActivity.Ai(),
                islandState = IslandState.EXPANDED,
                pendingMedia = it.pendingMedia ?: mediaSnapshot,
                replayMode = false,
                replayIds = emptyList(),
                replayIndex = 0
            )
        }
    }

    /** Called when the overlay is actually presenting the AI card. */
    @Synchronized
    fun markAiSummonPresented() {
        if (_state.value.current is IslandActivity.Ai) pendingAiSummon = false
    }

    /**
     * Collapse from the AI card, restoring whatever was on screen before the summon:
     * the paused/playing media in the capsule, an unread WhatsApp banner, or hiding.
     */
    @Synchronized
    fun closeAi() {
        if (_state.value.current !is IslandActivity.Ai) return
        pendingAiSummon = false
        // Closing the panel must leave no AI state behind, or the capsule and banner stay hidden
        // and the window keeps the panel's size.
        aiTypingFlow.value = false
        externalAiCount = 0
        updateState { it.copy(aiPanelHeightDp = 0) }
        val back = _state.value.pendingMedia ?: mediaSnapshot
        val items = activityQueue.filterIsInstance<IslandActivity.WhatsApp>().toList()
        when {
            // Unread chats were queued while the AI card was open: close into the compact
            // capsule FIRST, then raise the newest chat as the banner once the morph has
            // settled (raiseBannerAfterMorph waits for the Unified Animation Controller).
            // Setting BANNER on the same frame used to unmount the closing shell mid-animation.
            // Media stays pending behind the banner; media alone must not hide the chats.
            items.isNotEmpty() && !musicOnlyMode -> {
                val newest = items.last().copy(messageCount = items.size)
                updateState {
                    it.copy(
                        current = newest,
                        islandState = IslandState.COMPACT,
                        pendingMedia = back,
                        whatsAppItems = items
                    )
                }
                raiseBannerAfterMorph(newest.id)
            }
            back != null -> updateState {
                it.copy(current = back, islandState = IslandState.COMPACT, pendingMedia = null)
            }
            else -> updateState {
                // Nothing to restore: drop the AI activity itself, not just hide the window.
                it.copy(current = null, islandState = IslandState.HIDDEN, pendingMedia = null)
            }
        }
    }

    @Synchronized
    fun collapse() {
        com.faris.island.util.IslandDiagnostics.recordLazy("ISLAND_COLLAPSE_CALL") { "from=${_state.value.islandState} by=${transitionCaller()}" }
        // Kartu game landscape yang sedang terbuka hanya boleh tertutup lewat geser ke atas yang disengaja
        // (collapseDeliberate). Pemanggil lain tidak boleh menutupnya diam-diam.
        if (com.faris.island.core.GameMode.landscapeState.value && com.faris.island.core.GameMode.active.value &&
            _state.value.islandState == IslandState.EXPANDED && _state.value.current is IslandActivity.Media) return
        doCollapse()
    }

    /** Tutup yang disengaja: geser ke atas pada kartu game, atau tap di luar kartu (potret dan landscape). */
    fun collapseDeliberate() {
        explicitCollapse = true
        try { doCollapse() } finally { explicitCollapse = false }
    }

    private fun doCollapse() {
        if (_state.value.current is IslandActivity.Call) return
        if (_state.value.replayMode) {
            endWhatsAppReplay()
            return
        }
        if (_state.value.current is IslandActivity.Ai) {
            closeAi()
            return
        }
        val current = _state.value.current
        val target = when (current) {
            is IslandActivity.WhatsApp -> IslandState.BANNER
            is IslandActivity.Call -> IslandState.COMPACT
            is IslandActivity.Media -> IslandState.COMPACT
            is IslandActivity.Ai -> IslandState.EXPANDED
            null -> IslandState.HIDDEN
        }
        updateState { it.copy(islandState = target) }
    }

    @Synchronized
    fun hide() {
        updateState {
            // Never leave a hidden Ai activity behind; it would block later capsules/banners.
            if (it.current is IslandActivity.Ai) it.copy(
                current = null, islandState = IslandState.HIDDEN, aiPanelHeightDp = 0,
                replayMode = false, replayIds = emptyList(), replayIndex = 0
            )
            else it.copy(
                islandState = IslandState.HIDDEN,
                replayMode = false, replayIds = emptyList(), replayIndex = 0
            )
        }
    }


    /** Force-dismiss media (swipe-right on expanded). Clears snapshot and hides. */

    /** User tapped compact media while WA banner is showing → expand media, keep WA in queue. */
    @Synchronized
    fun expandMediaFromBanner() {
        // Tap pengguna tidak menunggu tutup selesai: morph membalik dari posisi sekarang (lihat IslandRoot).
        val media = mediaSnapshot ?: _state.value.pendingMedia ?: return
        updateState {
            it.copy(
                current = media,
                pendingMedia = null,
                islandState = IslandState.EXPANDED,
                replayMode = false,
                replayIds = emptyList(),
                replayIndex = 0
            )
        }
    }

    @Synchronized
    fun forceDismissMedia() {
        mediaSnapshot = null
        activityQueue.removeIf { it is IslandActivity.Media }
        if (_state.value.aiForeground()) {
            // Media was dismissed while the AI chat is open: keep the chat, only clear the pending restore.
            updateState { it.copy(pendingMedia = null) }
            return
        }
        val next = promotableNext()
        updateState {
            it.copy(
                current = next,
                pendingMedia = null,
                islandState = when {
                    next != null -> IslandState.BANNER
                    else -> IslandState.HIDDEN
                }
            )
        }
    }

    fun setLayout(layout: IslandLayout) {
        updateState { it.copy(layout = layout) }
    }

    fun setCutout(cutout: CutoutInfo) {
        updateState { it.copy(cutout = cutout) }
    }

    fun setGlassConfig(config: GlassConfig) {
        updateState { it.copy(glassConfig = config) }
    }
}

data class IslandUiState(
    val current: IslandActivity? = null,
    val pendingMedia: IslandActivity.Media? = null,
    val whatsAppItems: List<IslandActivity.WhatsApp> = emptyList(),
    /** Manual replay session: cursor over a snapshot of notification IDs, not a timer-driven stack. */
    val replayMode: Boolean = false,
    val replayIds: List<String> = emptyList(),
    val replayIndex: Int = 0,
    val islandState: IslandState = IslandState.HIDDEN,
    val layout: IslandLayout = IslandLayout(),
    val cutout: CutoutInfo = CutoutInfo(),
    val glassConfig: GlassConfig = GlassConfig(),
    /** Measured height (dp) of the expanded AI chat card; 0 until it has laid out. */
    val aiPanelHeightDp: Int = 0,
    /** Measured height (dp) of the drawn banner; 0 until it has laid out. */
    val bannerMeasuredDp: Int = 0
) {
    /** Cards of the app that owns the current banner. Stacks never mix apps. */
    fun stackItems(): List<IslandActivity.WhatsApp> {
        val pkg = (current as? IslandActivity.WhatsApp)?.packageName ?: return whatsAppItems
        return whatsAppItems.filter { it.packageName == pkg }
    }
}
