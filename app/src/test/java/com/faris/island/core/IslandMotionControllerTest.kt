package com.faris.island.core

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unified Animation Controller coordination semantics: outgoing-panel snapshot lifecycle,
 * stamp-checked release (stale close callbacks cannot wipe newer state) and the
 * close-in-progress flag used by delayed banner raise / window settle.
 */
class IslandMotionControllerTest {

    private fun panel() = IslandActivity.Ai()
    private fun snapshot() =
        IslandMotionController.OutgoingPanel(panel(), 300.dp, 400.dp, 40.dp)

    /** Clears any snapshot and close flag left by a previous test (the controller is a singleton). */
    private fun reset() {
        IslandMotionController.releaseOutgoing(IslandMotionController.currentStamp())
        IslandMotionController.endClose()
    }

    @Test fun captureAndReleaseClearsTheSnapshot() {
        reset()
        val s = snapshot()
        IslandMotionController.captureOutgoing(s)
        assertEquals(s, IslandMotionController.outgoing)
        IslandMotionController.releaseOutgoing(IslandMotionController.currentStamp())
        assertNull(IslandMotionController.outgoing)
        assertFalse(IslandMotionController.closeInProgress)
    }

    @Test fun equalCapturesDoNotBumpTheStamp() {
        reset()
        val s = snapshot()
        IslandMotionController.captureOutgoing(s)
        val before = IslandMotionController.currentStamp()
        // Repeated ordinary recompositions capture the same values: no stamp churn.
        IslandMotionController.captureOutgoing(s)
        assertEquals(before, IslandMotionController.currentStamp())
    }

    @Test fun staleReleaseCannotWipeANewerSnapshot() {
        reset()
        IslandMotionController.captureOutgoing(snapshot())
        val oldStamp = IslandMotionController.currentStamp()
        // A newer transition captured a different snapshot meanwhile.
        IslandMotionController.captureOutgoing(
            IslandMotionController.OutgoingPanel(
                IslandActivity.Media("m1", title = "T", artist = "A"), 300.dp, 200.dp, 40.dp
            )
        )
        // The old close settles late: its release must be ignored.
        IslandMotionController.releaseOutgoing(oldStamp)
        assertEquals("m1", IslandMotionController.outgoing?.activity?.id)
    }

    @Test fun closeInProgressStaysSetUntilTheMatchingReleaseSettles() {
        reset()
        IslandMotionController.captureOutgoing(snapshot())
        IslandMotionController.beginClose()
        assertTrue(IslandMotionController.closeInProgress)
        IslandMotionController.releaseOutgoing(IslandMotionController.currentStamp())
        assertFalse(IslandMotionController.closeInProgress)
    }

    @Test fun endCloseClearsTheFlagForANewExpandedState() {
        reset()
        IslandMotionController.beginClose()
        IslandMotionController.endClose()
        assertFalse(IslandMotionController.closeInProgress)
    }
}
