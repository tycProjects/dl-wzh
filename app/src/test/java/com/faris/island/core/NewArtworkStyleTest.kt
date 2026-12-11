package com.faris.island.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewArtworkStyleTest {

    @Test fun savedNameWins() {
        assertEquals(NewArtworkStyle.SPIN, NewArtworkStyle.fromSaved("SPIN", legacyRecord = true))
    }

    @Test fun legacyRecordToggleMapsToVinyl() {
        assertEquals(NewArtworkStyle.RECORD, NewArtworkStyle.fromSaved(null, legacyRecord = true))
    }

    @Test fun defaultIsStandardArtwork() {
        assertEquals(NewArtworkStyle.STANDARD, NewArtworkStyle.fromSaved(null, legacyRecord = false))
    }

    @Test fun unknownSavedValueFallsBackSafely() {
        assertEquals(NewArtworkStyle.STANDARD, NewArtworkStyle.fromSaved("REMOVED_STYLE", legacyRecord = false))
    }
}
