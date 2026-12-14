package com.universal.app

import com.universal.app.data.Confidence
import com.universal.app.data.Fingerprint
import com.universal.app.data.GameConsole
import com.universal.app.data.RangeReader
import com.universal.app.data.TitleCleaner
import com.universal.app.data.XboxProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XboxProbeTest {
    /** Disque factice : seuls les blocs déclarés existent, lus à leur offset exact. */
    private class FakeDisk(val chunks: Map<Long, ByteArray>) : RangeReader {
        override fun read(offset: Long, length: Int): ByteArray? =
            chunks[offset]?.let { it.copyOf(minOf(length, it.size)) }
    }

    private fun le32(v: Long) = ByteArray(4) { ((v shr (8 * it)) and 0xFF).toByte() }

    /** Descripteur de volume + répertoire racine contenant [exe]. */
    private fun disk(base: Long, exe: String?): FakeDisk {
        val vd = "MICROSOFT*XBOX*MEDIA".toByteArray() + le32(33) + le32(2048) + ByteArray(8)
        val chunks = mutableMapOf(base + 0x10000L to vd)
        if (exe != null) chunks[base + 33L * 2048L] = ByteArray(64) + exe.toByteArray() + ByteArray(32)
        return FakeDisk(chunks)
    }

    private val big = 8_000_000_000L

    @Test fun xdvdfsWithXexIsX360() {
        val d = XboxProbe.probe(disk(0xFD90000L, "default.xex"), big)!!
        assertEquals(GameConsole.X360, d.console)
        assertEquals(Confidence.CERTAIN, d.confidence)
    }

    @Test fun trimmedImageWithXbeIsXbox() {
        assertEquals(GameConsole.XBOX, XboxProbe.probe(disk(0L, "default.xbe"), 4_000_000_000L)!!.console)
    }

    @Test fun rootExecutableNameIsCaseInsensitive() {
        assertEquals(GameConsole.X360, XboxProbe.probe(disk(0x2090000L, "DEFAULT.XEX"), big)!!.console)
    }

    @Test fun partitionOffsetGivesGenerationWhenRootIsUnreadable() {
        assertEquals(GameConsole.XBOX, XboxProbe.probe(disk(0x18300000L, null), big)!!.console)
        assertEquals(GameConsole.X360, XboxProbe.probe(disk(0xFD90000L, null), big)!!.console)
    }

    @Test fun imageStartedAtZeroWithoutExecutableStaysAmbiguous() {
        val d = XboxProbe.probe(disk(0L, null), big)!!
        assertNull(d.console)
        assertEquals(Confidence.AMBIGUOUS, d.confidence)
    }

    @Test fun nonXboxDiscIsNotMatched() {
        assertNull(XboxProbe.probe(FakeDisk(emptyMap()), big))
    }

    @Test fun titleCleaning() {
        assertEquals("Game Name", TitleCleaner.clean("Game_Name (USA) [!].iso"))
        assertEquals("Final Fantasy VII (Disc 1)", TitleCleaner.clean("Final Fantasy VII (Europe) (Disc 1).bin"))
        assertEquals("(USA)", TitleCleaner.clean("(USA).iso"))
    }

    @Test fun fingerprintDependsOnContentAndSize() {
        val a = ByteArray(1000) { 1 }
        val b = ByteArray(1000) { 2 }
        assertEquals(Fingerprint.of(a, 1000, null), Fingerprint.of(a.copyOf(), 1000, null))
        assertNotEquals(Fingerprint.of(a, 1000, null), Fingerprint.of(b, 1000, null))
        assertNotEquals(Fingerprint.of(a, 1000, null), Fingerprint.of(a, 1001, null))
    }
}
