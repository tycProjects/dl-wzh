package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentGoalTest {
    @Test fun lastVerbDecidesKind() {
        assertEquals(AgentGoal.Kind.OPEN_APP, AgentGoal.kindOf("buka tiktok"))
        assertEquals(AgentGoal.Kind.SEARCH, AgentGoal.kindOf(AgentGoal.lastClause("buka tiktok lalu cari preset")))
        assertEquals(AgentGoal.Kind.OPEN_CHAT, AgentGoal.kindOf(AgentGoal.lastClause("buka whatsapp lalu cari kontak ummi faris lalu tekan kontaknya")))
        assertEquals(AgentGoal.Kind.PLAY, AgentGoal.kindOf(AgentGoal.lastClause("buka spotify cari lagu X lalu putar")))
    }

    @Test fun splitsOnConnectorsIncludingDan() {
        assertEquals(2, AgentGoal.clauses("buka youtube dan cari lagu").size)
        assertEquals(1, AgentGoal.clauses("tolong buka tiktok").size)
        assertEquals("buka tiktok", AgentGoal.clauses("tolong buka tiktok").first())
    }

    @Test fun stopContractNamesTheLastStage() {
        val c = AgentGoal.stopContract("buka whatsapp lalu cari kontak ummi lalu tekan kontaknya")
        assertTrue(c.contains("3 tahap"))
        assertTrue(c.contains("header percakapan"))
        assertTrue(c.contains("done true"))
        assertTrue(AgentGoal.stopContract("cari preset di tiktok").contains("daftar hasil"))
        assertEquals("", AgentGoal.stopContract("   "))
    }

    @Test fun openAppReachedOnlyForSingleOpenCommandWithMatchingForeground() {
        assertTrue(AgentGoal.openAppReached("buka whatsapp", "WhatsApp", "com.whatsapp"))
        assertTrue(AgentGoal.openAppReached("tolong buka aplikasi youtube", "YouTube", "com.google.android.youtube"))
        assertFalse(AgentGoal.openAppReached("buka whatsapp lalu cari ummi", "WhatsApp", "com.whatsapp"))
        assertFalse(AgentGoal.openAppReached("buka whatsapp", "Chrome", "com.android.chrome"))
        assertFalse(AgentGoal.openAppReached("buka whatsapp", "Aether Island", "com.faris.island"))
        assertFalse(AgentGoal.openAppReached("cari lagu di youtube", "YouTube", "com.google.android.youtube"))
    }

    @Test fun multiStepTiktokCommandStopsOnlyAtLastVerb() {
        val cmd = "buka tiktok lalu cari preset lalu enter lalu klik video pertama"
        assertEquals(4, AgentGoal.clauses(cmd).size)
        assertEquals(AgentGoal.Kind.OPEN_RESULT, AgentGoal.kindOf(AgentGoal.lastClause(cmd)))
        assertEquals(AgentGoal.Kind.SUBMIT, AgentGoal.kindOf("enter"))
        assertFalse(AgentGoal.openAppReached(cmd, "TikTok", "com.zhiliaoapp.musically"))
        assertTrue(AgentGoal.stopContract(cmd).contains("4 tahap"))
    }

    @Test fun bareTekanAfterSearchMeansOpenTheResult() {
        val cmd = "buka whatsapp lalu cari kontak ummi faris lalu tekan"
        assertEquals(3, AgentGoal.clauses(cmd).size)
        assertEquals(AgentGoal.Kind.OPEN_RESULT, AgentGoal.kindOf(AgentGoal.lastClause(cmd)))
        assertTrue(AgentGoal.stopContract(cmd).contains("BUKAN lagi daftar hasil"))
    }

    @Test fun finalStagePendingWhileOnlySearchRan() {
        val cmd = "buka whatsapp lalu cari kontak ummi faris lalu tekan"
        assertTrue(AgentGoal.finalStagePending(cmd, listOf("OpenApp", "SearchInApp")))
        assertTrue(AgentGoal.finalStagePending(cmd, listOf("OpenApp", "ClickIndex", "TypeText", "PressEnter")))
        // A tap that ran AFTER the search means the final stage was attempted.
        assertFalse(AgentGoal.finalStagePending(cmd, listOf("OpenApp", "SearchInApp", "ClickIndex")))
        // A tap before the search (opening the search field) does not count.
        assertTrue(AgentGoal.finalStagePending(cmd, listOf("OpenApp", "ClickIndex", "SearchInApp")))
    }

    @Test fun finalStageNotPendingWhenCommandEndsWithSearchOrIsSingle() {
        assertFalse(AgentGoal.finalStagePending("buka whatsapp lalu cari ummi", listOf("OpenApp", "SearchInApp")))
        assertFalse(AgentGoal.finalStagePending("buka whatsapp", listOf("OpenApp")))
        assertFalse(AgentGoal.finalStagePending("buka whatsapp lalu tekan", listOf("OpenApp")))
    }

    @Test fun pendingStagePromptCarriesScreenAndWarnsAboutProfilePhoto() {
        val p = AgentGoal.pendingStagePrompt("buka wa lalu cari ummi lalu tekan", "LAYAR-Y", 1)
        assertTrue(p.contains("BELUM SELESAI"))
        assertTrue(p.contains("LAYAR-Y"))
        assertTrue(p.contains("Gambar <nama>"))
    }

    @Test fun danSplitsOnlyBeforeAnActionVerb() {
        assertEquals(1, AgentGoal.clauses("buka chat Dan").size)
        assertEquals(1, AgentGoal.clauses("cari Dani dan Rina").size)
        assertEquals(2, AgentGoal.clauses("buka wa dan cari ummi").size)
    }
}
