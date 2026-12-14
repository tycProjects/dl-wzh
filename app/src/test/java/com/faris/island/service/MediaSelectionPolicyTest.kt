package com.faris.island.service

import com.faris.island.service.MediaSelectionPolicy as P
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSelectionPolicyTest {
    @Test fun playingIsLive() = assertTrue(P.isLive(P.PLAYING, dismissed = false))

    @Test fun pausedIsLive() = assertTrue(P.isLive(P.PAUSED, dismissed = false))

    @Test fun skippingDuringTrackChangeIsLive() {
        assertTrue(P.isLive(P.SKIPPING_TO_NEXT, dismissed = false))
        assertTrue(P.isLive(P.SKIPPING_TO_PREVIOUS, dismissed = false))
        assertTrue(P.isLive(P.FAST_FORWARDING, dismissed = false))
        assertTrue(P.isLive(P.REWINDING, dismissed = false))
    }

    @Test fun noneAndStoppedAreNotLive() {
        assertFalse(P.isLive(P.NONE, dismissed = false))
        assertFalse(P.isLive(P.STOPPED, dismissed = false))
    }

    @Test fun dismissedSessionIsNeverLiveExceptPlaying() {
        assertFalse(P.isLive(P.PAUSED, dismissed = true))
        assertFalse(P.isLive(P.SKIPPING_TO_NEXT, dismissed = true))
        assertTrue(P.isLive(P.PLAYING, dismissed = true))
    }

    @Test fun playingOutranksSkippingOutranksPaused() {
        assertTrue(P.rank(P.PLAYING, true) > P.rank(P.SKIPPING_TO_NEXT, true))
        assertTrue(P.rank(P.SKIPPING_TO_NEXT, true) > P.rank(P.PAUSED, true))
    }

    @Test fun rankIsZeroForNoneWithoutTitle() = assertEquals(0, P.rank(P.NONE, false))

    @Test fun keepPreviousOnlyWhenNoneAndStillPresentAndNotDismissed() {
        assertTrue(P.keepPrevious(P.NONE, prevDismissed = false, prevStillPresent = true))
        assertFalse(P.keepPrevious(P.NONE, prevDismissed = true, prevStillPresent = true))
        assertFalse(P.keepPrevious(P.NONE, prevDismissed = false, prevStillPresent = false))
    }

    @Test fun keepPreviousNeverKeepsStoppedOrError() {
        assertFalse(P.keepPrevious(P.STOPPED, prevDismissed = false, prevStillPresent = true))
        assertFalse(P.keepPrevious(P.ERROR, prevDismissed = false, prevStillPresent = true))
    }
}
