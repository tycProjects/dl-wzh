package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Test

class SongMoodArabicTest {
    @Test
    fun arabicTitleIsReligious() {
        assertEquals(SongMood.RELIGIOUS, SongMoodClassifier.of("طلع البدر", "Artis", emptyList(), "Pop"))
    }

    @Test
    fun arabicArtistIsReligious() {
        assertEquals(SongMood.RELIGIOUS, SongMoodClassifier.of("Judul", "مشاري", emptyList()))
    }

    @Test
    fun unknownGenreDances() {
        assertEquals(SongMood.DANCE, SongMoodClassifier.of("Lagu Biasa", "Artis", emptyList()))
    }
}
