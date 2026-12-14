package com.faris.island.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentGoalFinalStageTest {
    @Test fun tapObjectFinalStagePendingAfterOpenOnly() {
        assertTrue(AgentGoal.finalStagePending("buka wa lalu tekan tombol kirim", listOf("OpenApp")))
    }

    @Test fun tapObjectFinalStageDoneAfterTap() {
        assertFalse(AgentGoal.finalStagePending("buka wa lalu tekan tombol kirim", listOf("OpenApp", "ClickIndex")))
    }

    @Test fun swipeFinalStagePendingUntilSwipeRan() {
        assertTrue(AgentGoal.finalStagePending("buka galeri lalu geser ke kiri", listOf("OpenApp")))
        assertFalse(AgentGoal.finalStagePending("buka galeri lalu geser ke kiri", listOf("OpenApp", "Swipe")))
    }

    @Test fun openResultRuleUnchanged() {
        assertFalse(AgentGoal.finalStagePending("buka whatsapp lalu tekan", listOf("OpenApp")))
    }
}
