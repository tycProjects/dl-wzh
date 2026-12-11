package com.faris.island.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FilePruneTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file(name: String, ageRank: Int): File =
        tmp.newFile(name).also { it.setLastModified(1_000_000L + ageRank * 1_000L) }

    @Test fun keepsNewestAndDeletesRest() {
        val files = (0 until 5).map { file("f$it.png", it) }
        val victims = FilePrune.victims(files, keep = 2)
        assertEquals(setOf("f0.png", "f1.png", "f2.png"), victims.map { it.name }.toSet())
    }

    @Test fun protectedOldFileSurvives() {
        val files = (0 until 4).map { file("g$it.png", it) }
        val protectedPath = files[0].absolutePath
        val victims = FilePrune.victims(files, keep = 1, protectedPaths = setOf(protectedPath))
        assertTrue(victims.none { it.absolutePath == protectedPath })
        assertEquals(2, victims.size)
    }
}
