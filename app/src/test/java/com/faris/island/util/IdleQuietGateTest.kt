package com.faris.island.util

import org.junit.Assert.assertEquals
import org.junit.Test

class IdleQuietGateTest {
    private val now = 100_000L

    @Test fun panelOpenCancels() {
        assertEquals(IdleQuietGate.CANCEL, IdleQuietGate.nextWaitMs(false, true, now - 9_000, now))
    }

    @Test fun morphingWaitsForSettleEvent() {
        assertEquals(IdleQuietGate.MORPHING, IdleQuietGate.nextWaitMs(true, false, now - 9_000, now))
    }

    @Test fun quietLongEnoughRunsNow() {
        assertEquals(IdleQuietGate.RUN_NOW, IdleQuietGate.nextWaitMs(false, false, now - 3_000, now))
    }

    @Test fun waitsRemainderOfQuietWindow() {
        assertEquals(2_000L, IdleQuietGate.nextWaitMs(false, false, now - 1_000, now))
    }
}
