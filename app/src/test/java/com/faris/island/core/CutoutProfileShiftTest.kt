package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * STAGE173: the automatic cutout shifts must follow the SELECTED profile, not just the detected
 * cutout. Fixed-shape profiles are user-chosen positions; only AUTO / PUNCH_HOLE follow the
 * device geometry. This is the Samsung Exynos "normal capsule bergeser" fix.
 */
class CutoutProfileShiftTest {

    /** Off-centre punch hole (centerX at 1/3 of the screen), e.g. a left-corner camera hole. */
    private val hole = CutoutInfo(
        type = CutoutType.PUNCH_HOLE,
        left = 100, top = 24, right = 136, bottom = 60,
        width = 36, height = 36, centerX = 0.34f
    )

    @Test fun fixedShapeProfilesNeverShift() {
        for (profile in listOf(
            CutoutProfile.IPHONE, CutoutProfile.WATERDROP, CutoutProfile.WIDE_NOTCH
        )) {
            assertEquals(0f, CutoutProfile.autoShiftDp(profile, hole, 400), 0.001f)
            assertEquals(0f, CutoutProfile.autoShiftYDp(profile, hole, 3f, 34), 0.001f)
        }
    }

    @Test fun customProfileNeverShifts() {
        assertEquals(0f, CutoutProfile.autoShiftDp(CutoutProfile.CUSTOM, hole, 400), 0.001f)
        assertEquals(0f, CutoutProfile.autoShiftYDp(CutoutProfile.CUSTOM, hole, 3f, 34), 0.001f)
    }

    @Test fun autoAndPunchHoleFollowTheDetectedHole() {
        // (0.34 - 0.5) * 400 = -64 dp horizontal.
        assertEquals(-64f, CutoutProfile.autoShiftDp(CutoutProfile.AUTO, hole, 400), 0.001f)
        assertEquals(-64f, CutoutProfile.autoShiftDp(CutoutProfile.PUNCH_HOLE, hole, 400), 0.001f)
        // Centre of the hole = (24+60)/2 = 42 px = 14 dp at density 3 -> 14 - 34/2 = -3 -> clamped 0.
        assertEquals(0f, CutoutProfile.autoShiftYDp(CutoutProfile.AUTO, hole, 3f, 34), 0.001f)
    }

    @Test fun verticalShiftOnlyForDetectedPunchHole() {
        val notch = hole.copy(type = CutoutType.NOTCH)
        assertEquals(0f, CutoutProfile.autoShiftYDp(CutoutProfile.AUTO, notch, 3f, 34), 0.001f)
        val deepHole = hole.copy(top = 0, bottom = 90)
        // Centre = 45 px = 15 dp; 15 - 17 = -2 -> 0. Positive case: capsule 20 dp tall.
        assertEquals(5f, CutoutProfile.autoShiftYDp(CutoutProfile.AUTO, deepHole, 3f, 20), 0.001f)
    }

    @Test fun centredHoleOrNoCutoutNeverShiftsHorizontally() {
        val centred = hole.copy(centerX = 0.5f)
        assertEquals(0f, CutoutProfile.autoShiftDp(CutoutProfile.AUTO, centred, 400), 0.001f)
        assertEquals(0f, CutoutProfile.autoShiftDp(CutoutProfile.AUTO, CutoutInfo(), 400), 0.001f)
    }
}
