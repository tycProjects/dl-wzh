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
data class UserAccount(
  @DocumentId val id: String = "",
  val userId: String = "",
  val nickname: String = "Чабандес",
  val avatarUrl: String = "",
  val rankTier: String = "Чабандес",
  val rating: Long = 1000L,
  val coins: Long = 1800L,
  val tulpars: Long = 25L,
  val matchesPlayed: Long = 0L,
  val matchesWon: Long = 0L,
  val goalsScored: Long = 0L,
  val tackles: Long = 0L,
  val selectedHorseId: String = "argymak_bay",
  val selectedSkinId: String = "realistic_bay",
  val selectedKitId: String = "kyrgyz_red",
  val enemyKitId: String = "blue_team",
  val headgear: String = "helmet_braid",
  val riderNumber: Long = 7L,
  val riderTag: String = "ALA-TOO",
  val blocked: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerPublicCard(
  @DocumentId val id: String = "",
  val userId: String = "",
  val nickname: String = "Чабандес",
  val nicknameLower: String = "чабандес",
  val avatarUrl: String = "",
  val rankTier: String = "Чабандес",
  val rating: Long = 1000L,
  val matchesWon: Long = 0L,
  val goalsScored: Long = 0L,
  val searchable: Boolean = true,
  val online: Boolean = false,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class InventoryItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val itemId: String = "",
  val itemType: String = "kit",
  val source: String = "starter",
  @ServerTimestamp val acquiredAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CustomLoadout(
  @DocumentId val id: String = "",
  val userId: String = "",
  val slotIndex: Long = 0L,
  val slotName: String = "Слот 1",
  val kitId: String = "kyrgyz_red",
  val headgear: String = "helmet_braid",
  val primaryColor: String = "#b91c1c",
  val secondaryColor: String = "#f59e0b",
  val vestColor: String = "#991b1b",
  val pantsColor: String = "#1f2937",
  val bootsColor: String = "#171717",
  val glovesColor: String = "#27272a",
  val riderNumber: Long = 7L,
  val riderTag: String = "ALA-TOO",
  val armorEnabled: Boolean = true,
  val ornamentEnabled: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendLink(
  @DocumentId val id: String = "",
  val userId: String = "",
  val friendUid: String = "",
  val friendNickname: String = "",
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchInvite(
  @DocumentId val id: String = "",
  val fromUid: String = "",
  val fromNickname: String = "",
  val toUid: String = "",
  val roomId: String = "",
  val roomCode: String = "",
  val mode: String = "friends",
  val status: String = "pending",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CatalogItem(
  @DocumentId val id: String = "",
  val itemId: String = "",
  val category: String = "kit",
  val rarity: String = "realistic",
  val title: String = "",
  val description: String = "",
  val coinPrice: Long = 0L,
  val tulparPrice: Long = 0L,
  val iapSku: String = "",
  val active: Boolean = true,
  val limitedTotalStock: Long? = null,
  val limitedRemainingStock: Long? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchRoom(
  @DocumentId val id: String = "",
  val hostUid: String = "",
  val code: String = "",
  val mode: String = "quick",
  val format: String = "4v4",
  val stadiumId: String = "national",
  val weatherId: String = "clear",
  val privateRoom: Boolean = false,
  val status: String = "waiting",
  val maxPlayers: Long = 8L,
  val memberUids: List<String> = emptyList(),
  val colyseusRoomId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchHistory(
  @DocumentId val id: String = "",
  val mode: String = "quick",
  val format: String = "4v4",
  val stadiumId: String = "national",
  val blueScore: Long = 0L,
  val redScore: Long = 0L,
  val winnerTeam: String = "draw",
  val durationSec: Long = 0L,
  val participantUids: List<String> = emptyList(),
  @ServerTimestamp val finishedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssetPack(
  @DocumentId val id: String = "",
  val packId: String = "",
  val packType: String = "models_hq",
  val platform: String = "all",
  val version: String = "1.0.0",
  val sha256: String = "",
  val totalBytes: Long = 0L,
  val chunkSizeBytes: Long = 8388608L,
  val chunkCount: Long = 1L,
  val cdnUrl: String = "",
  val published: Boolean = false,
  @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSnapshotPayload(
  val profile: UserAccount? = null,
  val inventory: List<InventoryItem> = emptyList(),
  val loadouts: List<CustomLoadout> = emptyList(),
  val friends: List<FriendLink> = emptyList(),
  val invites: List<MatchInvite> = emptyList(),
  val catalog: List<CatalogItem> = emptyList(),
  val publicRooms: List<MatchRoom> = emptyList(),
  val matchHistory: List<MatchHistory> = emptyList(),
  val assetPacks: List<AssetPack> = emptyList()
)
