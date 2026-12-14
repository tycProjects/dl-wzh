package com.faris.island.ai

import org.junit.Assert.*
import org.junit.Test

class AgentIntentClassifierTest {
    @Test fun singleStepSearchHasNoFollowUp() {
        assertTrue(AgentIntentClassifier.isSingleStepSearch("cari di google mediator markaz quran"))
        assertFalse(AgentIntentClassifier.isSingleStepSearch("cari kucing di youtube lalu putar video pertama"))
        assertFalse(AgentIntentClassifier.isSingleStepSearch("buka youtube"))
    }
}
