package com.hoangsub.core.subtitle

import com.hoangsub.core.model.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleOpsTest {

    private fun cues() = listOf(
        Cue(1, 1_000, 3_000, "Xin chào các bạn"),
        Cue(2, 3_200, 5_000, "Hôm nay trời đẹp"),
        Cue(3, 5_200, 7_000, "Chúng ta đi chơi"),
    )

    @Test
    fun `shift clamps to zero and keeps positive duration`() {
        val shifted = SubtitleOps.shift(cues(), -2_000)
        assertEquals(0L, shifted[0].startMs)
        assertTrue(shifted[0].endMs > shifted[0].startMs)
        assertEquals(1_200L, shifted[1].startMs)
    }

    @Test
    fun `split divides text and keeps time contiguous`() {
        val split = SubtitleOps.split(cues(), id = 1)
        assertEquals(4, split.size)
        assertEquals(1_000L, split[0].startMs)
        assertEquals(2_000L, split[0].endMs)
        assertEquals(split[0].endMs, split[1].startMs)
        assertEquals(3_000L, split[1].endMs)
        assertEquals(listOf(1L, 2L, 3L, 4L), split.map { it.id })
        assertTrue(split[0].text.isNotBlank())
        assertTrue(split[1].text.isNotBlank())
    }

    @Test
    fun `merge joins two cues`() {
        val merged = SubtitleOps.mergeWithNext(cues(), id = 2)
        assertEquals(2, merged.size)
        assertEquals(3_200L, merged[1].startMs)
        assertEquals(7_000L, merged[1].endMs)
        assertTrue(merged[1].text.contains("Hôm nay"))
        assertTrue(merged[1].text.contains("Chúng ta"))
    }

    @Test
    fun `fix overlaps trims previous cue`() {
        val overlapping = listOf(
            Cue(1, 0, 5_000, "A"),
            Cue(2, 3_000, 6_000, "B"),
        )
        val fixed = SubtitleOps.fixOverlaps(overlapping)
        assertEquals(3_000L, fixed[0].endMs)
        assertEquals(3_000L, fixed[1].startMs)
    }

    @Test
    fun `ensure minimum duration respects next cue`() {
        val short = listOf(
            Cue(1, 0, 100, "A"),
            Cue(2, 900, 2_000, "B"),
        )
        val fixed = SubtitleOps.ensureMinDuration(short, 700)
        assertEquals(700L, fixed[0].endMs)
        assertEquals(900L, fixed[1].startMs)
    }

    @Test
    fun `add after and delete stay indexed`() {
        val added = SubtitleOps.addAfter(cues(), 1)
        assertEquals(4, added.size)
        assertEquals(2L, added[1].id)
        assertEquals(3L, added[2].id)
        val deleted = SubtitleOps.delete(added, 2)
        assertEquals(listOf(1L, 2L, 3L), deleted.map { it.id })
    }
}
