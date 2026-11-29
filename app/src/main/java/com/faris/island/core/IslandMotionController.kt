package com.faris.island.core

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Unified Animation Controller — the ONE coordination point for every transition between the
 * three island surfaces (Compact Capsule, AI Panel, Music Expanded / other expanded cards).
 *
 * Division of responsibility (no duplication of existing systems):
 *  - [IslandBus.state] stays the single source of truth for the DESIRED layout (which activity
 *    is current, which IslandState is target). This controller never decides a target.
 *  - IslandRoot's single `progress` Animatable stays the single owner of the shared morph
 *    progress; every panel keeps its own per-property animation, synchronized because they all
 *    read the same `openProgress` and the same targets.
 *  - THIS controller owns only the in-flight TRANSITION lifecycle: the snapshot of the panel
 *    that is leaving (activity + frozen geometry, so a close never re-renders the incoming
 *    surface mid-choreography), a monotonic capture stamp for stale-callback protection, and a
 *    closing flag so components outside the renderer do not fire expand/banner events while a
 *    close is still painting.
 *
 * Performance: plain object, one Compose state field, no observers, no loops, no polling.
 * Every method is O(1) and allocation-free (except the snapshot data class captured once per
 * expanded geometry change, not per frame).
 */
object IslandMotionController {

    /**
     * The expanded panel that is currently closing out. Frozen at the moment the expanded
     * state was left, so the closing shell keeps the OUTGOING activity and geometry instead
     * of snapping to the incoming surface (the restored music expanded card that used to pop
     * in full-size while the AI panel was closing).
     */
    data class OutgoingPanel(
        val activity: IslandActivity,
        val widthDp: Dp,
        val heightDp: Dp,
        val topDp: Dp
    )

    private var _outgoing by mutableStateOf<OutgoingPanel?>(null)

    // The overlay window must stay attached while a closing panel is still painting. Compose state is
    // not observable from the accessibility service, so the same fact is mirrored into a StateFlow.
    // Event-driven: it changes only when a close starts or settles, never on a timer.
    private val _holdsOverlay = MutableStateFlow(false)

    /** True while a closing panel still needs the overlay window (false once the close has settled). */
    val holdsOverlay: StateFlow<Boolean> = _holdsOverlay.asStateFlow()

    private fun syncHoldsOverlay() {
        _holdsOverlay.value = _outgoing != null
    }

    /** Panel leaving during the current close choreography; null when idle. */
    val outgoing: OutgoingPanel? get() = _outgoing

    /** Bumped on every accepted capture/release; stale release calls are ignored. */
    private var captureStamp = 0L

    /**
     * True while a panel close is still painting (from the frame the expanded state is left
     * until the morph has fully settled). Callbacks outside the renderer (delayed banner raise,
     * window height settle) must wait for this flag instead of guessing a fixed delay.
     */
    @Volatile
    var closeInProgress: Boolean = false
        private set

    /**
     * Remember the currently expanded panel. Called from the renderer while EXPANDED.
     * Equal snapshots are ignored (no stamp churn, no recomposition) so repeated captures
     * during ordinary recomposition are free.
     */
    fun captureOutgoing(snapshot: OutgoingPanel) {
        if (_outgoing == snapshot) return
        captureStamp++
        _outgoing = snapshot
        syncHoldsOverlay()
    }

    /**
     * Clear the outgoing snapshot once its close has settled. Only the release that matches
     * the stamp captured at close start may clear: if a newer transition captured a new
     * snapshot meanwhile, an expired close callback cannot wipe the newer state.
     */
    fun releaseOutgoing(stamp: Long) {
        if (captureStamp == stamp) {
            _outgoing = null
            closeInProgress = false
            syncHoldsOverlay()
        }
    }

    /**
     * A newer transition replaced the old one mid-flight (e.g. the user re-opened a panel
     * while the previous close was still painting): drop the stale snapshot and mark the
     * close finished. Old close callbacks can no longer affect the new transition.
     */
    fun discardOutgoing() {
        captureStamp++
        _outgoing = null
        closeInProgress = false
        syncHoldsOverlay()
    }

    /** Stamp to hand to [releaseOutgoing] when this close settles. */
    fun currentStamp(): Long = captureStamp

    /** Mark the close choreography as painting (called when the expanded state is left). */
    fun beginClose() {
        closeInProgress = true
    }

    /** Force the closing flag off (used when a new expanded state starts). */
    fun endClose() {
        closeInProgress = false
    }

    /**
     * Guard for expand-raising events: while a close is painting, a delayed/auto expand event
     * from an expired transition must not open another panel on top of the choreography.
     */
    fun expandAllowed(): Boolean = !closeInProgress
}
