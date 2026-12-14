package com.faris.island.ai

import com.faris.island.ai.AgentGoal.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentGoalKindTest {
    @Test fun tapObjectIsNotSearch() {
        assertEquals(Kind.TAP_OBJECT, AgentGoal.kindOf("tekan tombol cari"))
        assertEquals(Kind.TAP_OBJECT, AgentGoal.kindOf("klik ikon kamera"))
        assertEquals(Kind.TAP_OBJECT, AgentGoal.kindOf("tekan tombol kirim"))
    }

    @Test fun tapContactStillOpensChat() {
        assertEquals(Kind.OPEN_CHAT, AgentGoal.kindOf("tekan kontaknya"))
    }

    @Test fun longPress() {
        assertEquals(Kind.LONG_PRESS, AgentGoal.kindOf("tekan lama pada foto"))
        assertEquals(Kind.LONG_PRESS, AgentGoal.kindOf("tahan pesan itu"))
    }

    @Test fun dragBetweenElements() {
        assertEquals(Kind.DRAG, AgentGoal.kindOf("seret file ke folder arsip"))
    }

    @Test fun swipeDirection() {
        assertEquals(Kind.SWIPE, AgentGoal.kindOf("geser ke kiri"))
        assertEquals(Kind.SWIPE, AgentGoal.kindOf("swipe up"))
    }

    @Test fun scrollWithoutDirectionStaysScroll() {
        assertEquals(Kind.SCROLL, AgentGoal.kindOf("scroll 2 kali"))
    }

    @Test fun stopContractCoversNewKinds() {
        assertTrue(AgentGoal.stopContract("tekan tombol kirim").contains("jangan menekan"))
        assertTrue(AgentGoal.stopContract("geser ke kiri").contains("jangan menggeser"))
    }
}
