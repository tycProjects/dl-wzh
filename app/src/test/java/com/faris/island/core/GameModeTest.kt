package com.faris.island.core

import com.faris.island.island.GameCapsuleSizing
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameModeTest {
    @After
    fun reset() {
        GameMode.onOrientation(false)
        GameMode.onMediaPresent(false)
    }

    @Test
    fun activeWhileLandscapeAndMediaSessionExists_evenWhenPaused() {
        GameMode.onOrientation(true)
        GameMode.onMediaPresent(true)
        assertTrue(GameMode.active.value)
        // Pause / ganti lagu tidak memanggil onMediaPresent(false): mode game tetap aktif.
        assertTrue(GameMode.active.value)
    }

    @Test
    fun inactiveInPortraitOrWithoutMedia() {
        GameMode.onOrientation(false)
        GameMode.onMediaPresent(true)
        assertFalse(GameMode.active.value)
        GameMode.onOrientation(true)
        GameMode.onMediaPresent(false)
        assertFalse(GameMode.active.value)
        assertTrue(GameMode.landscapeState.value)
    }

    @Test
    fun albumArtDiameterFollowsCapsuleHeight() {
        // 30 dp kapsul, skala 100%: 30 * 0.90 - 1 = 26 dp.
        assertEquals(26f, GameCapsuleSizing.compactArtDp(30f, 1f), 0.001f)
    }
}
