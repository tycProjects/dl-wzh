package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val visibility: String = "public",
    val verified: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val likesCount: Long = 0L,
    val videosCount: Long = 0L,
    val language: String = "am",
    val category: String = "Music",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserPrivateSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val privateAccount: Boolean = false,
    val allowComments: Boolean = true,
    val allowDuet: Boolean = true,
    val allowMessages: Boolean = true,
    val preferredLanguage: String = "am",
    val preferredCategories: List<String> = emptyList(),
    val coinBalance: Long = 100L,
    val creatorEarningsEtb: Double = 0.0,
    val blockedUserIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoPost(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorUsername: String = "",
    val creatorDisplayName: String = "",
    val creatorAvatarUrl: String = "",
    val caption: String = "",
    val videoUrl: String = "",
    val thumbnailUrl: String = "",
    val soundId: String = "",
    val soundTitle: String = "Original Sound",
    val hashtags: List<String> = emptyList(),
    val category: String = "Music",
    val language: String = "am",
    val filterName: String = "Original",
    val durationSec: Long = 15L,
    val resolution: String = "1080x1920",
    val visibility: String = "public",
    val status: String = "published",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val favoritesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatarUrl: String = "",
    val text: String = "",
    val likesCount: Long = 0L,
    val replyToId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserInteraction(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val creatorId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FollowRelation(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val targetUsername: String = "",
    val targetDisplayName: String = "",
    val targetAvatarUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorUsername: String = "",
    val type: String = "system",
    val title: String = "",
    val body: String = "",
    val targetVideoId: String = "",
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = "topup",
    val amountCoins: Long = 0L,
    val amountEtb: Double = 0.0,
    val description: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SoundTrack(
    @DocumentId val id: String = "",
    val title: String = "",
    val artist: String = "",
    val category: String = "Music",
    val durationSec: Long = 30L,
    val bpm: Long = 110L,
    val audioUrl: String = "",
    val creatorId: String = "",
    val usesCount: Long = 0L,
    val visibility: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LiveSession(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostUsername: String = "",
    val hostDisplayName: String = "",
    val title: String = "",
    val category: String = "Music",
    val status: String = "live",
    val viewerCount: Long = 1L,
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "video",
    val targetId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class VideoFilterPreset(
    val displayName: String,
    val tintArgb: Long,
    val overlayAlpha: Float,
) {
    ORIGINAL("Original", 0x00000000L, 0f),
    ADDIS_GOLD("Addis Gold", 0xFFF7C948L, 0.16f),
    RIFT_EMERALD("Rift Emerald", 0xFF00D188L, 0.14f),
    HABESHA_NEON("Habesha Neon", 0xFFFF3366L, 0.14f),
    HIGHLAND_WARM("Highland Warm", 0xFFE67E22L, 0.15f),
    CINEMA_NOIR("Cinema Noir", 0xFF0B132BL, 0.28f),
}

val EthioCategories = listOf(
    "Music",
    "Dance",
    "Comedy",
    "Culture",
    "Food",
    "Travel",
    "Tech",
    "Sports",
    "Fashion",
    "Education",
)

val EthioLanguages = listOf(
    "am" to "Amharic (አማርኛ)",
    "en" to "English",
    "om" to "Afaan Oromo",
    "ti" to "Tigrigna (ትግርኛ)",
)
