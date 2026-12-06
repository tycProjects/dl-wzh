package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val phoneNumber: String = "",
  val displayName: String = "Royal Member",
  val familyRole: String = "Head of Family",
  val autoReplyEnabled: Boolean = false,
  val autoReplyText: String = "Assalam o Alaikum, I am currently away and will reply shortly.",
  val chatTheme: String = "OBSIDIAN_GOLD",
  val lastBackupLabel: String = "Not backed up yet",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatThread(
  @DocumentId val id: String = "",
  val userId: String = "",
  val contactName: String = "",
  val contactRole: String = "",
  val avatarKey: String = "baba",
  val lastMessage: String = "",
  val lastTimeLabel: String = "",
  val unreadCount: Long = 0L,
  val online: Boolean = true,
  val goldenVerified: Boolean = true,
  val groupChat: Boolean = false,
  val secretMode: Boolean = false,
  val hiddenChat: Boolean = false,
  val themeId: String = "OBSIDIAN_GOLD",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val userId: String = "",
  val senderName: String = "",
  val fromMe: Boolean = false,
  val text: String = "",
  val messageType: String = "TEXT",
  val translatedText: String? = null,
  val voiceProfile: String? = null,
  val mediaCaption: String? = null,
  val destructSeconds: Long? = null,
  val destroyed: Boolean = false,
  val timeLabel: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KharchaEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val amount: Double = 0.0,
  val category: String = "Groceries",
  val paidBy: String = "Me",
  val dateLabel: String = "Today",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val dateLabel: String = "",
  val category: String = "EVENT",
  val notes: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReelItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val authorName: String = "",
  val musicTitle: String = "",
  val accentStyle: String = "GOLD",
  val liked: Boolean = false,
  val likesCount: Long = 0L,
  val commentsCount: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReelComment(
  @DocumentId val id: String = "",
  val userId: String = "",
  val authorName: String = "",
  val text: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SosAlert(
  @DocumentId val id: String = "",
  val userId: String = "",
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val status: String = "ACTIVE",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FamilyStatus(
  @DocumentId val id: String = "",
  val userId: String = "",
  val authorName: String = "",
  val caption: String = "",
  val musicTrack: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class PrivacyPreferences(
  val faceLockEnabled: Boolean = false,
  val fingerprintLockEnabled: Boolean = false,
  val hideChatsVaultEnabled: Boolean = true,
  val selfDestructTimerEnabled: Boolean = true,
  val ghostModeEnabled: Boolean = false,
  val screenshotBlockEnabled: Boolean = false,
  val appLockEnabled: Boolean = false,
  val prayerAlertsEnabled: Boolean = true,
  val activeChatTheme: String = "OBSIDIAN_GOLD",
)
