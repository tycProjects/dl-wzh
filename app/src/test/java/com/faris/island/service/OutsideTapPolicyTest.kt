package com.faris.island.service

import org.junit.Assert.assertEquals
import org.junit.Test

class OutsideTapPolicyTest {
    private fun down(
        expanded: Boolean = true, media: Boolean = true, ready: Boolean = true, settled: Boolean = true,
        cardDown: Boolean = false, inside: Boolean = false, reply: Boolean = false, ai: Boolean = false, busy: Boolean = false,
    ) = OutsideTapPolicy.collapseOnDown(expanded, media, ready, settled, cardDown, inside, reply, ai, busy)

    private fun outside(
        expanded: Boolean = true, ready: Boolean = true, settled: Boolean = true, inCard: Boolean = false,
        reply: Boolean = false, ai: Boolean = false, busy: Boolean = false,
    ) = OutsideTapPolicy.collapseOnOutside(expanded, ready, settled, inCard, reply, ai, busy)

    @Test fun tapBelowMusicCardCollapses() = assertEquals(true, down())
    @Test fun tapAboveMusicCardCollapses() = assertEquals(true, outside())
    @Test fun tapOnCardDoesNotCollapse() = assertEquals(false, down(cardDown = true))
    @Test fun tapInsideCardRectDoesNotCollapse() = assertEquals(false, down(inside = true))
    @Test fun notReadyBoundsBlocksBoth() {
        assertEquals(false, down(ready = false))
        assertEquals(false, outside(ready = false))
    }
    @Test fun withinSettleWindowDoesNotCollapse() = assertEquals(false, down(settled = false))
    @Test fun replyOpenBlocks() = assertEquals(false, down(reply = true))
    @Test fun externalAiBlocks() = assertEquals(false, outside(ai = true))
    @Test fun agentBusyBlocks() = assertEquals(false, outside(busy = true))
    @Test fun aiPanelClosesOnOutsideTap() = assertEquals(true, outside())
    @Test fun aiPanelNotHandledByMusicDownPath() = assertEquals(false, down(media = false))
    @Test fun tapInsideCardIsNotOutside() = assertEquals(false, outside(inCard = true))
    @Test fun tapOutsideCardStillCollapses() = assertEquals(true, outside(inCard = false))
    @Test fun cardDownAloneBlocksDownCollapse() = assertEquals(false, down(cardDown = true, inside = false))
    @Test fun notExpandedNeverCollapses() = assertEquals(false, outside(expanded = false))
}
