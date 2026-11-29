package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentPlannerTest {
    // STAGE 163: planning is now MANDATORY for every agent task (screenshot-anchored),
    // so one-step commands are planned too.
    @Test fun plansEvenForOneStepCommand() {
        assertTrue(AgentPlanner.shouldPlan("buka tiktok", hasFastPlan = false))
    }

    @Test fun skipsPlanningWhenFastPathAlreadyKnowsFirstStep() {
        assertFalse(AgentPlanner.shouldPlan("buka tiktok lalu cari preset", hasFastPlan = true))
    }

    @Test fun plansForMultiStepCommand() {
        assertTrue(AgentPlanner.shouldPlan("buka whatsapp lalu cari kontak ummi faris lalu tekan kontaknya", hasFastPlan = false))
    }

    @Test fun skipsBlankCommand() {
        assertFalse(AgentPlanner.shouldPlan("   ", hasFastPlan = false))
    }

    @Test fun planRequestCarriesScreenSnapshot() {
        val withScreen = AgentPlanner.planRequest("buka wifi", "Aplikasi: Settings\nElemen interaktif: 1")
        assertTrue(withScreen.contains("Snapshot layar saat ini"))
        assertTrue(withScreen.contains("Settings"))
        val withoutScreen = AgentPlanner.planRequest("buka wifi", null)
        assertTrue(withoutScreen.contains("Snapshot layar belum tersedia"))
        assertTrue(withoutScreen.contains("read_screen"))
    }

    @Test fun rejectsActionEnvelopeAsPlan() {
        assertNull(AgentPlanner.sanitize("{\"reply\":\"\",\"actions\":[{\"type\":\"open_app\"}],\"done\":false}"))
        assertNull(AgentPlanner.sanitize("<tool_call>open_app</tool_call>"))
        assertNull(AgentPlanner.sanitize("   "))
        assertNull(AgentPlanner.sanitize(null))
    }

    @Test fun keepsShortPlanAndCapsLongOne() {
        assertEquals("1. Buka WhatsApp\n2. Cari kontak", AgentPlanner.sanitize("1. Buka WhatsApp\n2. Cari kontak"))
        val capped = AgentPlanner.sanitize("a".repeat(5_000))
        assertNotNull(capped)
        assertTrue(capped!!.length <= AgentPlanner.MAX_PLAN_CHARS + 1)
    }

    @Test fun planNoteStatesItGrantsNoPermission() {
        val note = AgentPlanner.planNote("1. Buka WhatsApp")
        assertTrue(note.contains("BUKAN izin"))
        assertTrue(note.contains("Berhenti segera setelah tujuan tercapai"))
        assertTrue(note.contains("PETA RENCANA"))
    }

    private val screen = "Aplikasi aktif: WhatsApp (com.whatsapp)\n\nElemen interaktif (x):\n" +
        "[1] Cari (bisa diketuk, tengah 10,10)\n[2] Kamera (bisa diketuk, tengah 20,10)\n[3] Kolom pesan (kolom teks, tengah 5,5)"

    @Test fun verifyKeepsPlanWhenReferencesMatchScreen() {
        val plan = "LANGKAH:\n1. click_index target=[1] \"Cari\" -> kolom cari fokus"
        assertEquals(plan, AgentPlanner.verifyAgainstScreen(plan, screen))
    }

    @Test fun verifyFlagsHallucinatedNumberAndWrongLabel() {
        val missing = AgentPlanner.verifyAgainstScreen("1. click_index target=[9] \"Kirim\"", screen)
        assertTrue(missing.contains("KOREKSI RUNTIME"))
        assertTrue(missing.contains("[9] tidak ada di layar"))
        val wrong = AgentPlanner.verifyAgainstScreen("1. click_index target=[2] \"Cari\"", screen)
        assertTrue(wrong.contains("berlabel \"Kamera\""))
    }

    @Test fun verifyIgnoresMissingSnapshot() {
        assertEquals("1. x [4]", AgentPlanner.verifyAgainstScreen("1. x [4]", null))
    }

    @Test fun doneEvidenceIsExtractedFromPlanAndNote() {
        val plan = "POSISI: WA\nBUKTI SELESAI: header chat menampilkan nama Ummi\nLANGKAH:\n1. ..."
        assertEquals("header chat menampilkan nama Ummi", AgentPlanner.doneEvidence(plan))
        val note = AgentPlanner.planNote(plan, "buka whatsapp lalu cari ummi lalu tekan kontaknya")
        assertEquals("header chat menampilkan nama Ummi", AgentPlanner.evidenceFromSystemNotes(listOf("x", note)))
        assertTrue(note.contains("KONTRAK BERHENTI"))
        assertNull(AgentPlanner.doneEvidence("1. buka"))
    }

    @Test fun planSystemDemandsExactTargetsAndStopEvidence() {
        assertTrue(AgentPlanner.PLAN_SYSTEM.contains("BUKTI SELESAI"))
        assertTrue(AgentPlanner.PLAN_SYSTEM.contains("target=[N]"))
        assertTrue(AgentPlanner.PLAN_SYSTEM.contains("BERHENTI"))
    }
}
