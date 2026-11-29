package com.faris.island.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RequestIntentTest {
    @Test fun pastedJsonWithTerbaruIsNotANewsRequest() {
        val pasted = "{ ini buat apa ya\n  \"name\": \"Mirainime API\",\n  \"description\": \"katalog rilis terbaru\",\n  \"example\": \"https://x.test/api/terbaru\"\n}"
        assertFalse(WebSearch.isCurrentNewsQuery(pasted))
        assertEquals("{ ini buat apa ya", WebSearch.requestPart(pasted))
    }

    @Test fun realNewsRequestStillRoutesToNews() {
        assertTrue(WebSearch.isCurrentNewsQuery("berita terbaru tentang pemilu"))
        assertTrue(WebSearch.isCurrentNewsQuery("apa berita hari ini"))
    }

    @Test fun wordMatchesOnlyNotSubstrings() {
        assertFalse(WebSearch.isCurrentNewsQuery("hantu yang terbang berapi di indonesia"))
        assertFalse(WebSearch.isCurrentNewsQuery("terbarukan energi itu apa"))
    }
}
