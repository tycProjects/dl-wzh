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

    @Test fun captureAndReleaseClearsTheSnapshot() {
        val s = snapshot()
        IslandMotionController.discardOutgoing() // clean slate
        IslandMotionController.captureOutgoing(s)
        assertEquals(s, IslandMotionController.outgoing)
        val stamp = IslandMotionController.currentStamp()
        IslandMotionController.releaseOutgoing(stamp)
        assertNull(IslandMotionController.outgoing)
        assertFalse(IslandMotionController.closeInProgress)
    }

    @Test fun equalCapturesDoNotBumpTheStamp() {
        IslandMotionController.discardOutgoing()
        val s = snapshot()
        IslandMotionController.captureOutgoing(s)
        val before = IslandMotionController.currentStamp()
        // Repeated ordinary recompositions capture the same values: no stamp churn.
        IslandMotionController.captureOutgoing(s)
        assertEquals(before, IslandMotionController.currentStamp())
    }

    @Test fun staleReleaseCannotWipeANewerSnapshot() {
        IslandMotionController.discardOutgoing()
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

    @Test fun closingFlagBlocksExpandUntilReleased() {
        IslandMotionController.discardOutgoing()
        IslandMotionController.captureOutgoing(snapshot())
        IslandMotionController.beginClose()
        assertTrue(IslandMotionController.closeInProgress)
        assertFalse(IslandMotionController.expandAllowed())
        IslandMotionController.releaseOutgoing(IslandMotionController.currentStamp())
        assertTrue(IslandMotionController.expandAllowed())
    }

    @Test fun discardEndsTheCloseForANewTransition() {
        IslandMotionController.discardOutgoing()
        IslandMotionController.captureOutgoing(snapshot())
        IslandMotionController.beginClose()
        IslandMotionController.discardOutgoing()
        assertNull(IslandMotionController.outgoing)
        assertTrue(IslandMotionController.expandAllowed())
    }
}
