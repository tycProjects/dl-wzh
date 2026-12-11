package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class TapCoordinatesTest {
    @Test fun centerMapsToCenterOfAnyScreen() {
        assertEquals(540 to 1200, TapCoordinates.toScreen(500, 500, true, 1080, 2400))
    }

    @Test fun cornersClampInsideTheScreen() {
        assertEquals(1079 to 2399, TapCoordinates.toScreen(1000, 1000, true, 1080, 2400))
        assertEquals(0 to 0, TapCoordinates.toScreen(0, 0, true, 1080, 2400))
    }

    @Test fun pixelCoordinatesPassThroughUnchanged() {
        assertEquals(100 to 200, TapCoordinates.toScreen(100, 200, false, 1080, 2400))
    }

    @Test fun unknownScreenSizeKeepsTheRequestedValues() {
        assertEquals(500 to 500, TapCoordinates.toScreen(500, 500, true, 0, 0))
    }
}
