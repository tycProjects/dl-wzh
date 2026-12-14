package com.faris.island.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentStepPromptTest {
    @Test fun checksFinishLineBeforeChoosingNextAction() {
        val p = AgentStepPrompt.build(
            listOf("Membuka WhatsApp."), emptyList(), "LAYAR", "", "buka whatsapp lalu cari ummi",
            "daftar hasil tampil", null
        )
        assertTrue(p.indexOf("CEK GARIS AKHIR") < p.indexOf("TEPAT SATU aksi"))
        assertTrue(p.contains("BUKTI SELESAI dari rencana: daftar hasil tampil"))
        assertTrue(p.contains("KONTRAK BERHENTI"))
        assertTrue(p.contains("target=[nomor]"))
        assertTrue(p.contains("jangan mengulang pekerjaan yang sudah selesai"))
    }

    @Test fun usesRecoveryTextWhenStepFailed() {
        val p = AgentStepPrompt.build(listOf("gagal"), listOf("obs"), "L", "", "buka x", null, "PEMULIHAN-X")
        assertTrue(p.contains("PEMULIHAN-X"))
        assertFalse(p.contains("BUKTI SELESAI dari rencana"))
        assertTrue(p.contains("obs"))
    }
}
