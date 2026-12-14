package com.universal.app

import com.universal.app.data.Confidence
import com.universal.app.data.GameConsole
import com.universal.app.data.GameDetector
import com.universal.app.data.ZipImporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionTest {
    private fun bytes(size: Int, vararg put: Pair<Int, String>): ByteArray {
        val b = ByteArray(size)
        for ((off, text) in put) text.forEachIndexed { i, c -> b[off + i] = c.code.toByte() }
        return b
    }

    @Test fun nesSignature() {
        val head = byteArrayOf(0x4E, 0x45, 0x53, 0x1A) + ByteArray(12)
        val d = GameDetector.detect("zelda.nes", head, head.size.toLong())
        assertEquals(GameConsole.NES, d.console)
        assertEquals(Confidence.CERTAIN, d.confidence)
    }

    @Test fun cueAndArchivesAreRejected() {
        assertNotNull(GameDetector.detect("disc.cue", ByteArray(10) { 1 }, 10).rejection)
        assertNotNull(GameDetector.detect("pack.rar", ByteArray(10) { 1 }, 10).rejection)
        assertNotNull(GameDetector.detect("empty.nes", ByteArray(0), 0).rejection)
    }

    @Test fun ps2Disc() {
        val head = bytes(0x10000, 0x8001 to "CD001", 0x9000 to "BOOT2 = cdrom0:\\SLUS_123.45;1")
        assertEquals(GameConsole.PS2, GameDetector.detect("game.iso", head, 700_000_000L).console)
    }

    @Test fun ps1Disc() {
        val head = bytes(0x10000, 0x8001 to "CD001", 0x9000 to "BOOT = cdrom:\\SLUS_000.01;1")
        assertEquals(GameConsole.PS1, GameDetector.detect("game.bin", head, 700_000_000L).console)
    }

    @Test fun pspDisc() {
        val head = bytes(0x10000, 0x8001 to "CD001", 0x9000 to "PSP_GAME")
        assertEquals(GameConsole.PSP, GameDetector.detect("game.iso", head, 300_000_000L).console)
    }

    @Test fun psxExecutable() {
        val head = bytes(0x800, 0 to "PS-X EXE")
        assertEquals(GameConsole.PS1, GameDetector.detect("SLUS_000.01", head, 0x800).console)
    }

    @Test fun xbeIsXbox() {
        val head = bytes(0x200, 0 to "XBEH")
        val d = GameDetector.detect("default.xbe", head, 0x200)
        assertEquals(GameConsole.XBOX, d.console)
        assertEquals(Confidence.CERTAIN, d.confidence)
    }

    @Test fun xexIsX360() {
        val head = bytes(0x200, 0 to "XEX2")
        assertEquals(GameConsole.X360, GameDetector.detect("game.xex", head, 0x200).console)
    }

    @Test fun xboxDiscHeadIsAmbiguousBetweenGenerations() {
        val head = bytes(0x10040, 0x10000 to "MICROSOFT*XBOX*MEDIA")
        val d = GameDetector.detect("game.iso", head, 0x10040)
        assertEquals(GameConsole.XBOX, d.console)
        assertTrue(GameConsole.X360 in d.candidates)
    }

    @Test fun unknownDiscAsksForConsole() {
        val d = GameDetector.detect("mystery.iso", ByteArray(4096), 4096)
        assertNull(d.console)
    }

    @Test fun gameGearAndMasterSystemAreToldApart() {
        val gg = bytes(0x8000, 0x7FF0 to "TMR SEGA").also { it[0x7FFF] = 0x60 }
        assertEquals(GameConsole.GG, GameDetector.detect("sonic.gg", gg, gg.size.toLong()).console)
        val sms = bytes(0x8000, 0x7FF0 to "TMR SEGA").also { it[0x7FFF] = 0x40 }
        assertEquals(GameConsole.SMS, GameDetector.detect("alex.sms", sms, sms.size.toLong()).console)
    }

    @Test fun snesHeaderChecksumIsRecognised() {
        val rom = bytes(0x10000, 0x7FC0 to "SUPER TEST GAME       ")
        // complément 0x5A5A + somme 0xA5A5 = 0xFFFF (petit-boutiste)
        rom[0x7FC0 + 0x1C] = 0x5A; rom[0x7FC0 + 0x1D] = 0x5A
        rom[0x7FC0 + 0x1E] = 0xA5.toByte(); rom[0x7FC0 + 0x1F] = 0xA5.toByte()
        val d = GameDetector.detect("game.sfc", rom, rom.size.toLong())
        assertEquals(GameConsole.SNES, d.console)
        assertEquals(Confidence.CERTAIN, d.confidence)
    }

    @Test fun snesWithoutValidHeaderFallsBackToExtension() {
        val d = GameDetector.detect("game.smc", ByteArray(0x10000), 0x10000)
        assertEquals(GameConsole.SNES, d.console)
        assertEquals(Confidence.PROBABLE, d.confidence)
    }

    @Test fun famicomDiskSystem() {
        val head = bytes(0x100, 0 to "FDS\u001A")
        assertEquals(GameConsole.FDS, GameDetector.detect("zelda.fds", head, 0x100).console)
    }

    @Test fun wiiUAndSwitchByExtension() {
        assertEquals(GameConsole.WIIU, GameDetector.detect("game.wux", ByteArray(64) { 1 }, 64).console)
        assertEquals(GameConsole.SWITCH, GameDetector.detect("game.nro", ByteArray(64) { 1 }, 64).console)
        assertEquals(GameConsole.GC, GameDetector.detect("game.gcz", ByteArray(64) { 1 }, 64).console)
    }

    @Test fun archiveKinds() {
        assertEquals(ZipImporter.Kind.ZIP, ZipImporter.kindOf("a.zip", ByteArray(0)))
        assertEquals(ZipImporter.Kind.SEVEN_Z, ZipImporter.kindOf("a.7z", ByteArray(0)))
        assertEquals(ZipImporter.Kind.GZIP, ZipImporter.kindOf("jeu.nes.gz", ByteArray(0)))
        val sevenZ = byteArrayOf(0x37, 0x7A, 0xBC.toByte(), 0xAF.toByte(), 0x27, 0x1C, 0, 4)
        assertEquals(ZipImporter.Kind.SEVEN_Z, ZipImporter.kindOf("renamed.bin", sevenZ))
        assertNull(ZipImporter.kindOf("game.nes", byteArrayOf(0x4E, 0x45, 0x53, 0x1A)))
    }
}
