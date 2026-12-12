package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AssetPack
import com.example.data.model.CatalogItem
import com.example.data.model.CloudSnapshotPayload
import com.example.data.model.CustomLoadout
import com.example.data.model.FriendLink
import com.example.data.model.InventoryItem
import com.example.data.model.MatchHistory
import com.example.data.model.MatchInvite
import com.example.data.model.MatchRoom
import com.example.data.model.UiState
import com.example.data.model.UserAccount
import com.example.data.repository.KokboruCloudRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class KokboruAppViewModel(
  val currentUserId: String,
  private val repository: KokboruCloudRepository
) : ViewModel() {

  private val _syncNotice = MutableStateFlow<String?>(null)

  init {
    viewModelScope.launch {
      val res = repository.ensureProfileInitialized()
      if (res.isFailure) {
        _syncNotice.value = res.exceptionOrNull()?.localizedMessage ?: "Ошибка синхронизации облачного профиля"
      }
    }
  }

  private fun <T> Flow<List<T>>.safeList(): Flow<List<T>> = catch { err ->
    val fsErr = generateSequence(err) { it.cause }
      .filterIsInstance<FirebaseFirestoreException>()
      .firstOrNull()
    if (fsErr == null && err is CancellationException) throw err
    emit(emptyList())
  }

  val snapshotState: StateFlow<UiState<CloudSnapshotPayload>> = combine(
    repository.observeProfile(),
    repository.observeInventory().safeList(),
    repository.observeCustomLoadouts().safeList(),
    repository.observeFriends().safeList(),
    repository.observeInvites().safeList(),
    repository.observeCatalog().safeList(),
    repository.observePublicRooms().safeList(),
    repository.observeMatchHistory().safeList(),
    repository.observeAssetPacks().safeList()
  ) { arr ->
    @Suppress("UNCHECKED_CAST")
    CloudSnapshotPayload(
      profile = arr[0] as UserAccount?,
      inventory = arr[1] as List<InventoryItem>,
      loadouts = arr[2] as List<CustomLoadout>,
      friends = arr[3] as List<FriendLink>,
      invites = arr[4] as List<MatchInvite>,
      catalog = arr[5] as List<CatalogItem>,
      publicRooms = arr[6] as List<MatchRoom>,
      matchHistory = arr[7] as List<MatchHistory>,
      assetPacks = arr[8] as List<AssetPack>
    )
  }
    .map<CloudSnapshotPayload, UiState<CloudSnapshotPayload>> { UiState.Success(it) }
    .catch { error ->
      val fsError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
      if (fsError == null && error is CancellationException) throw error
      val root = fsError ?: error
      emit(UiState.Error(root.message ?: "Ошибка загрузки данных из Firestore"))
    }
    .stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000L),
      initialValue = UiState.Loading
    )

  fun buildCloudSnapshotJson(): String {
    val state = snapshotState.value
    val payload = (state as? UiState.Success)?.data ?: return JSONObject().put("loading", state is UiState.Loading).toString()

    val root = JSONObject()
    root.put("uid", currentUserId)
    root.put("loading", false)
    _syncNotice.value?.let { root.put("notice", it) }

    payload.profile?.let { p ->
      root.put(
        "profile",
        JSONObject()
          .put("userId", p.userId)
          .put("nickname", p.nickname)
          .put("avatarUrl", p.avatarUrl)
          .put("rankTier", p.rankTier)
          .put("rating", p.rating)
          .put("coins", p.coins)
          .put("tulpars", p.tulpars)
          .put("matchesPlayed", p.matchesPlayed)
          .put("matchesWon", p.matchesWon)
          .put("goalsScored", p.goalsScored)
          .put("tackles", p.tackles)
          .put("selectedHorseId", p.selectedHorseId)
          .put("selectedSkinId", p.selectedSkinId)
          .put("selectedKitId", p.selectedKitId)
          .put("enemyKitId", p.enemyKitId)
          .put("headgear", p.headgear)
          .put("riderNumber", p.riderNumber)
          .put("riderTag", p.riderTag)
          .put("blocked", p.blocked)
      )
    }

    root.put("inventory", JSONArray().apply {
      payload.inventory.forEach {
        put(JSONObject().put("itemId", it.itemId).put("itemType", it.itemType).put("source", it.source))
      }
    })

    root.put("loadouts", JSONArray().apply {
      payload.loadouts.sortedBy { it.slotIndex }.forEach {
        put(
          JSONObject()
            .put("id", it.id)
            .put("slotIndex", it.slotIndex)
            .put("slotName", it.slotName)
            .put("kitId", it.kitId)
            .put("headgear", it.headgear)
            .put("primaryColor", it.primaryColor)
            .put("secondaryColor", it.secondaryColor)
            .put("vestColor", it.vestColor)
            .put("pantsColor", it.pantsColor)
            .put("bootsColor", it.bootsColor)
            .put("glovesColor", it.glovesColor)
            .put("riderNumber", it.riderNumber)
            .put("riderTag", it.riderTag)
            .put("armorEnabled", it.armorEnabled)
            .put("ornamentEnabled", it.ornamentEnabled)
        )
      }
    })

    root.put("friends", JSONArray().apply {
      payload.friends.forEach {
        put(JSONObject().put("friendUid", it.friendUid).put("friendNickname", it.friendNickname).put("status", it.status))
      }
    })

    root.put("invites", JSONArray().apply {
      payload.invites.filter { it.status == "pending" }.forEach {
        put(
          JSONObject()
            .put("id", it.id)
            .put("fromUid", it.fromUid)
            .put("fromNickname", it.fromNickname)
            .put("roomId", it.roomId)
            .put("roomCode", it.roomCode)
            .put("mode", it.mode)
        )
      }
    })

    root.put("catalog", JSONArray().apply {
      payload.catalog.forEach {
        put(
          JSONObject()
            .put("itemId", it.itemId)
            .put("category", it.category)
            .put("rarity", it.rarity)
            .put("title", it.title)
            .put("description", it.description)
            .put("coinPrice", it.coinPrice)
            .put("tulparPrice", it.tulparPrice)
            .put("iapSku", it.iapSku)
            .put("limitedTotalStock", it.limitedTotalStock ?: JSONObject.NULL)
            .put("limitedRemainingStock", it.limitedRemainingStock ?: JSONObject.NULL)
        )
      }
    })

    root.put("publicRooms", JSONArray().apply {
      payload.publicRooms.forEach {
        put(
          JSONObject()
            .put("id", it.id)
            .put("code", it.code)
            .put("mode", it.mode)
            .put("format", it.format)
            .put("stadiumId", it.stadiumId)
            .put("status", it.status)
            .put("players", it.memberUids.size)
            .put("maxPlayers", it.maxPlayers)
            .put("colyseusRoomId", it.colyseusRoomId)
        )
      }
    })

    root.put("matchHistory", JSONArray().apply {
      payload.matchHistory.take(15).forEach {
        put(
          JSONObject()
            .put("id", it.id)
            .put("mode", it.mode)
            .put("format", it.format)
            .put("stadiumId", it.stadiumId)
            .put("blueScore", it.blueScore)
            .put("redScore", it.redScore)
            .put("winnerTeam", it.winnerTeam)
            .put("durationSec", it.durationSec)
        )
      }
    })

    root.put("assetPacks", JSONArray().apply {
      payload.assetPacks.forEach {
        put(
          JSONObject()
            .put("packId", it.packId)
            .put("packType", it.packType)
            .put("platform", it.platform)
            .put("version", it.version)
            .put("sha256", it.sha256)
            .put("totalBytes", it.totalBytes)
            .put("cdnUrl", it.cdnUrl)
        )
      }
    })

    return root.toString()
  }

  fun syncAppearanceFromJson(rawJson: String) {
    viewModelScope.launch {
      try {
        val j = JSONObject(rawJson)
        repository.updateAppearance(
          nickname = j.optString("nickname", "Чабандес"),
          selectedHorseId = j.optString("selectedHorseId", "argymak_bay"),
          selectedSkinId = j.optString("selectedSkinId", "realistic_bay"),
          selectedKitId = j.optString("selectedKitId", "kyrgyz_red"),
          enemyKitId = j.optString("enemyKitId", "blue_team"),
          headgear = j.optString("headgear", "helmet_braid"),
          riderNumber = j.optLong("riderNumber", 7L),
          riderTag = j.optString("riderTag", "ALA-TOO")
        )
      } catch (_: Exception) {}
    }
  }

  fun saveTeamLoadoutsFromJson(rawJson: String) {
    viewModelScope.launch {
      try {
        val arr = JSONArray(rawJson)
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val slotIndex = obj.optLong("slotIndex", i.toLong())
          repository.saveCustomLoadout(
            CustomLoadout(
              id = obj.optString("id", "slot_$slotIndex"),
              userId = currentUserId,
              slotIndex = slotIndex,
              slotName = obj.optString("slotName", "Боец ${slotIndex + 1}"),
              kitId = obj.optString("kitId", "kyrgyz_red"),
              headgear = obj.optString("headgear", "helmet_braid"),
              primaryColor = obj.optString("primaryColor", "#b91c1c"),
              secondaryColor = obj.optString("secondaryColor", "#f59e0b"),
              vestColor = obj.optString("vestColor", "#991b1b"),
              pantsColor = obj.optString("pantsColor", "#1f2937"),
              bootsColor = obj.optString("bootsColor", "#171717"),
              glovesColor = obj.optString("glovesColor", "#27272a"),
              riderNumber = obj.optLong("riderNumber", (7L + i)),
              riderTag = obj.optString("riderTag", "KGZ"),
              armorEnabled = obj.optBoolean("armorEnabled", true),
              ornamentEnabled = obj.optBoolean("ornamentEnabled", true)
            )
          )
        }
      } catch (_: Exception) {}
    }
  }
}
