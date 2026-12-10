package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentStepGuardTest {
    private fun el(i: Int, label: String) = ScreenElements.Element(i, label, false, false, 0, 0, 10, 10)

    @Test fun parsesDeclaredTarget() {
        assertEquals(7, AgentStepGuard.declaredIndex("Halaman utama WhatsApp; target=[7] \"Cari\""))
        assertEquals("Cari", AgentStepGuard.declaredLabel("Halaman utama; target=[7] \"Cari\""))
        // Two unrelated quotes and no [N]: never guess which one is the target.
        assertNull(AgentStepGuard.declaredLabel("Layar \"Beranda\" lalu ketuk \"Cari\""))
        assertEquals("Beranda", AgentStepGuard.declaredLabel("Layar \"Beranda\"; target=[3] \"Beranda\""))
    }

    @Test fun matchingTargetPasses() {
        assertNull(AgentStepGuard.verifyClickIndex(7, el(7, "Cari"), "target=[7] \"Cari\""))
        assertNull(AgentStepGuard.verifyClickIndex(7, el(7, "Cari percakapan"), "target=[7] \"Cari\""))
    }

    @Test fun iconWithoutLabelAndMissingThoughtPass() {
        assertNull(AgentStepGuard.verifyClickIndex(4, el(4, ""), "ikon kaca pembesar [4] \"Cari\""))
        assertNull(AgentStepGuard.verifyClickIndex(4, el(4, "Cari"), "ketuk tombol cari"))
    }

    @Test fun staleOrWrongTargetIsRejected() {
        assertNotNull(AgentStepGuard.verifyClickIndex(9, null, "target=[9] \"Kirim\""))
        assertTrue(AgentStepGuard.verifyClickIndex(7, el(7, "Profil"), "target=[7] \"Cari\"")!!.contains("Profil"))
        assertTrue(AgentStepGuard.verifyClickIndex(8, el(8, "Cari"), "target=[7] \"Cari\"")!!.contains("[7]"))
    }

    @Test fun labelsAgreeIsForgivingButNotBlind() {
        assertTrue(AgentStepGuard.labelsAgree("Cari", "Cari"))
        assertTrue(AgentStepGuard.labelsAgree("kolom cari", "Cari di WhatsApp"))
        assertFalse(AgentStepGuard.labelsAgree("Kirim", "Batal"))
    }

    @Test fun mismatchPromptCarriesScreenAndAttempt() {
        val p = AgentStepGuard.mismatchPrompt("alasan", "buka wa", "LAYAR-X", 2)
        assertTrue(p.contains("alasan"))
        assertTrue(p.contains("LAYAR-X"))
        assertTrue(p.contains("ke-2"))
    }

    @Test fun profilePhotoTapIsRejectedWhenOpeningAResult() {
        val photo = el(11, "Gambar Ummi Faris")
        val reason = AgentStepGuard.verifyClickIndex(11, photo, "target=[11] \"Gambar Ummi Faris\"", avoidAvatar = true)
        assertNotNull(reason)
        assertTrue(reason!!.contains("foto profil"))
        // Same tap is fine when the user did not ask to open a result (default) or the row itself is tapped.
        assertNull(AgentStepGuard.verifyClickIndex(11, photo, "target=[11] \"Gambar Ummi Faris\""))
        assertNull(AgentStepGuard.verifyClickIndex(12, el(12, "Ummi Faris"), "target=[12] \"Ummi Faris\"", avoidAvatar = true))
        assertTrue(AgentStepGuard.isAvatarLabel("Foto profil Budi"))
    }
}
