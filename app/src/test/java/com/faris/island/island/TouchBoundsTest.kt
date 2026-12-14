package com.faris.island.island

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TouchBoundsTest {
    // Persegi kartu: kiri 100, atas 200, kanan 300, bawah 400, tanpa pergeseran.
    private fun inside(x: Float, y: Float, dx: Float = 0f, dy: Float = 0f) =
        TouchBounds.pointInRect(x, y, 100f, 200f, 300f, 400f, dx, dy)

    @Test fun pointInsideCardIsInside() {
        assertTrue(inside(150f, 250f))
    }

    @Test fun pointOutsideEachSideIsOutside() {
        assertFalse(inside(99f, 250f))   // kiri
        assertFalse(inside(301f, 250f))  // kanan
        assertFalse(inside(150f, 199f))  // atas
        assertFalse(inside(150f, 401f))  // bawah
    }

    @Test fun edgesCountAsInside() {
        assertTrue(inside(100f, 200f))
        assertTrue(inside(300f, 400f))
    }

    @Test fun offsetMovesThePointIntoTheCardCoordinates() {
        // Sentuhan di (10, 10) di jendela sentuh, jendela gambar digeser (+140, +240): titik jatuh di (150, 250).
        assertTrue(inside(10f, 10f, dx = 140f, dy = 240f))
        // Tanpa pergeseran titik yang sama jatuh di luar kartu.
        assertFalse(inside(10f, 10f))
    }

    @Test fun negativeCoordinatesFromOutsideWindowAreOutside() {
        // ACTION_OUTSIDE bisa membawa koordinat negatif relatif terhadap jendela.
        assertFalse(inside(-50f, -50f))
    }
}
