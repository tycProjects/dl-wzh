package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

enum class AppLanguage { EN, VI }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AudienceType {
    PUBLIC, FRIENDS, SPECIFIC, PRIVATE;

    companion object {
        fun fromRaw(raw: String?): AudienceType =
            entries.firstOrNull { it.name == raw } ?: FRIENDS
    }
}

enum class MediaKind {
    PHOTO, VIDEO;

    companion object {
        fun fromRaw(raw: String?): MediaKind =
            entries.firstOrNull { it.name == raw } ?: PHOTO
    }
}

enum class ReactionType(val emoji: String) {
    LIKE("\uD83D\uDC4D"),
    LOVE("\u2764\uFE0F"),
    HAHA("\uD83D\uDE02"),
    WOW("\uD83D\uDE2E"),
    SAD("\uD83D\uDE22");

    companion object {
        fun fromRaw(raw: String?): ReactionType =
            entries.firstOrNull { it.name == raw } ?: LIKE
    }
}

enum class MediaFilter {
    ORIGINAL, OCEANIC, MINT, WARM, NOIR;

    companion object {
        fun fromRaw(raw: String?): MediaFilter =
            entries.firstOrNull { it.name == raw } ?: ORIGINAL
    }
}

enum class CropAspect(val ratio: Float?) {
    ORIGINAL(null),
    SQUARE(1f),
    PORTRAIT(0.8f),
    WIDE(16f / 9f)
}

enum class ExploreMediaFilter { ALL, PHOTOS, VIDEOS }

enum class NotificationKind {
    LIKE, COMMENT, MENTION, FRIEND_REQUEST, FRIEND_ACCEPTED, SHARED_POST, ALBUM_ADD;

    companion object {
        fun fromRaw(raw: String?): NotificationKind =
            entries.firstOrNull { it.name == raw } ?: LIKE
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarData: String = "",
    val coverData: String = "",
    val defaultAudience: String = AudienceType.FRIENDS.name,
    val discoverable: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    val notifyLikes: Boolean = true,
    val notifyComments: Boolean = true,
    val notifyFriends: Boolean = true,
    val notifyMessages: Boolean = true,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarData: String = "",
    val coverData: String = "",
    val discoverable: Boolean = true,
    val suspended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Post(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatar: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val location: String = "",
    val mediaTypes: List<String> = emptyList(),
    val mediaDataList: List<String> = emptyList(),
    val mediaLocalUris: List<String> = emptyList(),
    val mediaFilters: List<String> = emptyList(),
    val mediaRotations: List<Long> = emptyList(),
    val mediaOriginalIds: List<String> = emptyList(),
    val audience: String = AudienceType.FRIENDS.name,
    val allowedUids: List<String> = emptyList(),
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostReaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val postAuthorId: String = "",
    val audience: String = AudienceType.PUBLIC.name,
    val allowedUids: List<String> = emptyList(),
    val reaction: String = ReactionType.LIKE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatar: String = "",
    val postAuthorId: String = "",
    val audience: String = AudienceType.PUBLIC.name,
    val allowedUids: List<String> = emptyList(),
    val text: String = "",
    val parentCommentId: String = "",
    val mentions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatar: String = "",
    val mediaType: String = MediaKind.PHOTO.name,
    val mediaData: String = "",
    val mediaLocalUri: String = "",
    val originalMediaId: String = "",
    val caption: String = "",
    val audience: String = AudienceType.FRIENDS.name,
    val allowedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val uids: List<String> = emptyList(),
    val requesterId: String = "",
    val recipientId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedAlbum(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val title: String = "",
    val description: String = "",
    val coverData: String = "",
    val memberUids: List<String> = emptyList(),
    val itemCount: Long = 0L,
    val inviteCode: String = "",
    val inviteEnabled: Boolean = false,
    val passwordProtected: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AlbumInvite(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val albumId: String = "",
    val albumTitle: String = "",
    val ownerId: String = "",
    val passwordProtected: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AlbumItem(
    @DocumentId val id: String = "",
    val albumId: String = "",
    val uploaderId: String = "",
    val uploaderName: String = "",
    val memberUids: List<String> = emptyList(),
    val mediaType: String = MediaKind.PHOTO.name,
    val mediaData: String = "",
    val mediaLocalUri: String = "",
    val originalMediaId: String = "",
    val caption: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedInboxItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderHandle: String = "",
    val postId: String = "",
    val postCaption: String = "",
    val postThumb: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorAvatar: String = "",
    val type: String = NotificationKind.LIKE.name,
    val targetId: String = "",
    val previewText: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val threadId: String = "",
    val senderId: String = "",
    val participantUids: List<String> = emptyList(),
    val text: String = "",
    val sharedPostId: String = "",
    val sharedPostThumb: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// Local editor & draft models
@Serializable
data class EditableMediaItem(
    val uriString: String,
    val isVideo: Boolean = false,
    val filterName: String = MediaFilter.ORIGINAL.name,
    val rotationDegrees: Int = 0,
    val aspectName: String = CropAspect.ORIGINAL.name,
    val trimStartFraction: Float = 0f,
    val trimEndFraction: Float = 1f
)

@Serializable
data class CreateDraft(
    val id: String,
    val caption: String = "",
    val hashtagsText: String = "",
    val location: String = "",
    val audienceName: String = AudienceType.FRIENDS.name,
    val mediaItems: List<EditableMediaItem> = emptyList(),
    val savedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class MusicTrack(
    @DocumentId val id: String = "",
    val title: String = "",
    val artist: String = "",
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val chunkCount: Long = 0L,
    val uploadedByEmail: String = "",
    val uploadedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class MusicRepeatMode {
    OFF, ALL, ONE;

    fun next(): MusicRepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetUid: String = "",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

object AdminAccess {
    const val ADMIN_EMAIL = "vansang2019lk@gmail.com"
    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_EMAIL, ignoreCase = true) == true
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
