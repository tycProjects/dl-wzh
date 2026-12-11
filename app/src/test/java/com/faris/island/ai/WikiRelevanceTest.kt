package com.faris.island.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WikiRelevanceTest {
    @Test fun articleWithKeyWordIsRelevant() {
        assertTrue(WebSearch.wikiRelevant("hantu terbang berapi di indonesia", "Banaspati", "Banaspati adalah hantu api dalam cerita rakyat Jawa"))
    }

    @Test fun unrelatedArticleIsRejected() {
        assertFalse(WebSearch.wikiRelevant("harga tiket konser", "Sungai Nil", "Sungai terpanjang di Afrika"))
    }

    @Test fun questionWithOnlyStopWordsIsNotSearchedOnWiki() {
        assertFalse(WebSearch.wikiRelevant("apa itu yang", "Judul", "isi"))
    }
}
