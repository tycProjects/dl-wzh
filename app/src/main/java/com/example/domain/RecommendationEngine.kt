package com.example.domain

import com.example.data.local.WatchHistoryEntity
import com.example.data.model.VideoPost
import kotlin.math.exp
import kotlin.math.ln

data class RecommendationContext(
    val userId: String,
    val preferredLanguage: String,
    val preferredCategories: List<String>,
    val followedCreatorIds: Set<String>,
    val likedVideoIds: Set<String>,
    val watchHistory: List<WatchHistoryEntity>,
    val nowEpochMillis: Long = System.currentTimeMillis(),
)

/**
 * Clean pluggable scoring boundary so future ML rankers (e.g., two-tower or on-device TFLite)
 * can replace or blend with the rule-based engine without touching UI or ViewModels.
 */
interface RecommendationScorer {
    fun rankForYouFeed(
        candidates: List<VideoPost>,
        context: RecommendationContext,
    ): List<VideoPost>
}

class RuleBasedRecommendationEngine : RecommendationScorer {

    override fun rankForYouFeed(
        candidates: List<VideoPost>,
        context: RecommendationContext,
    ): List<VideoPost> {
        if (candidates.isEmpty()) return emptyList()

        // 1. Build interest profiles from watch history & completion ratios
        val categoryAffinity = mutableMapOf<String, Double>()
        val hashtagAffinity = mutableMapOf<String, Double>()
        val creatorWatchBoost = mutableMapOf<String, Double>()
        val watchedVideoCompletion = mutableMapOf<String, Double>()

        context.preferredCategories.forEach { cat ->
            categoryAffinity[cat.lowercase()] = (categoryAffinity[cat.lowercase()] ?: 0.0) + 1.5
        }

        context.watchHistory.forEach { entry ->
            val completion = if (entry.totalDurationMs > 0L) {
                (entry.watchDurationMs.toDouble() / entry.totalDurationMs.toDouble()).coerceIn(0.0, 2.0)
            } else {
                0.5
            }
            watchedVideoCompletion[entry.videoId] = completion

            val weight = if (completion >= 0.75) 1.4 else if (completion >= 0.35) 0.5 else -0.3
            val catKey = entry.category.lowercase()
            categoryAffinity[catKey] = (categoryAffinity[catKey] ?: 0.0) + weight

            creatorWatchBoost[entry.creatorId] = (creatorWatchBoost[entry.creatorId] ?: 0.0) + weight

            entry.hashtagsCsv.split(",")
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .forEach { tag ->
                    hashtagAffinity[tag] = (hashtagAffinity[tag] ?: 0.0) + (weight * 0.6)
                }
        }

        // 2. Compute composite score for each candidate
        val scored = candidates.map { video ->
            val engagementRaw =
                (video.likesCount * 2.0) +
                    (video.commentsCount * 3.5) +
                    (video.sharesCount * 4.5) +
                    (video.favoritesCount * 3.0) +
                    (video.viewsCount * 0.15)
            val engagementScore = ln(1.0 + engagementRaw) * 2.2

            val followBoost = if (video.creatorId in context.followedCreatorIds) 3.0 else 0.0
            val languageBoost = if (video.language.equals(context.preferredLanguage, ignoreCase = true)) 2.0 else 0.3
            val categoryScore = (categoryAffinity[video.category.lowercase()] ?: 0.0).coerceIn(-1.5, 6.0)
            val hashtagScore = video.hashtags.sumOf { tag ->
                hashtagAffinity[tag.lowercase()] ?: 0.0
            }.coerceIn(-1.0, 4.5)
            val creatorScore = (creatorWatchBoost[video.creatorId] ?: 0.0).coerceIn(-1.0, 3.0)

            // Freshness exponential decay (half-life ~72 hours)
            val createdMs = video.createdAt?.toDate()?.time ?: context.nowEpochMillis
            val ageHours = ((context.nowEpochMillis - createdMs).coerceAtLeast(0L)) / 3_600_000.0
            val freshnessScore = 4.5 * exp(-ageHours / 72.0)

            // Slight penalty for already completed videos so unseen videos surface first
            val seenPenalty = when {
                (watchedVideoCompletion[video.id] ?: 0.0) >= 0.85 -> -3.5
                video.id in context.likedVideoIds -> -1.0
                else -> 0.0
            }

            val total = engagementScore +
                followBoost +
                languageBoost +
                categoryScore +
                hashtagScore +
                creatorScore +
                freshnessScore +
                seenPenalty

            video to total
        }.sortedByDescending { it.second }

        // 3. Diversity re-ranking: avoid back-to-back videos from same creator or category when alternatives exist
        val remaining = scored.toMutableList()
        val diversified = mutableListOf<VideoPost>()
        var lastCreatorId: String? = null
        var lastCategory: String? = null

        while (remaining.isNotEmpty()) {
            val pickIndex = remaining.indexOfFirst { (video, _) ->
                video.creatorId != lastCreatorId && video.category != lastCategory
            }.takeIf { it >= 0 }
                ?: remaining.indexOfFirst { (video, _) -> video.creatorId != lastCreatorId }
                    .takeIf { it >= 0 }
                ?: 0

            val chosen = remaining.removeAt(pickIndex).first
            diversified.add(chosen)
            lastCreatorId = chosen.creatorId
            lastCategory = chosen.category
        }

        return diversified
    }
}
