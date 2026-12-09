package com.faris.island.island

import com.faris.island.island.TapRouting.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TapRoutingTest {
    private fun r(music: Boolean, mediaWaiting: Boolean = false, queued: Boolean = false, call: Boolean = false, wa: Boolean = false) =
        TapRouting.resolve(music, mediaWaiting, queued, call, wa)

    @Test fun playingMusicAlwaysOpensMusicExpandEvenWithQueuedMessages() {
        assertEquals(Route.EXPAND, r(music = true, queued = true))
        assertEquals(Route.EXPAND, r(music = true, queued = true, wa = true))
        assertEquals(Route.EXPAND_MEDIA_FROM_BANNER, r(music = true, mediaWaiting = true, queued = true))
    }

    @Test fun pausedMusicAlsoOpensMusicExpandNotReplay() {
        assertEquals(Route.EXPAND, r(music = true, queued = true))
        assertEquals(Route.EXPAND_MEDIA_FROM_BANNER, r(music = true, mediaWaiting = true, queued = true))
    }

    @Test fun withoutMusicQueuedMessagesAreReplayed() {
        assertEquals(Route.REPLAY_WHATSAPP, r(music = false, queued = true))
        assertEquals(Route.REPLAY_WHATSAPP, r(music = false, queued = true, wa = true))
    }

    @Test fun callCapsuleNeverStartsReplay() {
        assertEquals(Route.EXPAND, r(music = false, queued = true, call = true))
    }

    @Test fun noMusicNoQueueFallsBackToWhatsAppOrExpand() {
        assertEquals(Route.OPEN_WHATSAPP, r(music = false, wa = true))
        assertEquals(Route.EXPAND, r(music = false))
    }

    @Test fun doubleTapWindowOnlyOnMusicCapsule() {
        assertTrue(TapRouting.doubleTapWindowEnabled(configured = true, activityIsMedia = true))
        assertFalse(TapRouting.doubleTapWindowEnabled(configured = true, activityIsMedia = false))
        assertFalse(TapRouting.doubleTapWindowEnabled(configured = false, activityIsMedia = true))
    }
}
