package com.example

import com.example.data.local.WatchHistoryEntity
import com.example.data.model.VideoPost
import com.example.domain.RecommendationContext
import com.example.domain.RuleBasedRecommendationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class RecommendationEngineTest {

    private val engine = RuleBasedRecommendationEngine()

    @Test
    fun `followed creator and matching language rank higher than unengaged video`() {
        val v1 = VideoPost(
            id = "v1",
            creatorId = "c1",
            category = "Music",
            language = "am",
            hashtags = listOf("addis", "tizita"),
            likesCount = 20,
            commentsCount = 5,
            sharesCount = 3,
            viewsCount = 200,
        )
        val v2 = VideoPost(
            id = "v2",
            creatorId = "c2",
            category = "Sports",
            language = "en",
            hashtags = listOf("football"),
            likesCount = 1,
            commentsCount = 0,
            sharesCount = 0,
            viewsCount = 10,
        )

        val ranked = engine.rankForYouFeed(
            candidates = listOf(v2, v1),
            context = RecommendationContext(
                userId = "u1",
                preferredLanguage = "am",
                preferredCategories = listOf("Music"),
                followedCreatorIds = setOf("c1"),
                likedVideoIds = emptySet(),
                watchHistory = emptyList(),
            ),
        )

        assertEquals("v1", ranked.first().id)
    }

    @Test
    fun `diversity re-ranking separates back-to-back videos from the same creator`() {
        val a1 = VideoPost(id = "a1", creatorId = "creatorA", category = "Music", likesCount = 500, viewsCount = 1000)
        val a2 = VideoPost(id = "a2", creatorId = "creatorA", category = "Music", likesCount = 480, viewsCount = 950)
        val b1 = VideoPost(id = "b1", creatorId = "creatorB", category = "Dance", likesCount = 300, viewsCount = 700)

        val ranked = engine.rankForYouFeed(
            candidates = listOf(a1, a2, b1),
            context = RecommendationContext(
                userId = "u1",
                preferredLanguage = "am",
                preferredCategories = listOf("Music", "Dance"),
                followedCreatorIds = emptySet(),
                likedVideoIds = emptySet(),
                watchHistory = listOf(
                    WatchHistoryEntity(
                        videoId = "old",
                        userId = "u1",
                        creatorId = "creatorB",
                        category = "Dance",
                        language = "am",
                        hashtagsCsv = "eskista",
                        watchDurationMs = 14_000L,
                        totalDurationMs = 15_000L,
                    ),
                ),
            ),
        )

        assertEquals(3, ranked.size)
        assertNotEquals(ranked[0].creatorId, ranked[1].creatorId)
    }
}
