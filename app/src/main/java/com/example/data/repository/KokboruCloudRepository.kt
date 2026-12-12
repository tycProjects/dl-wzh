package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AssetPack
import com.example.data.model.CatalogItem
import com.example.data.model.CustomLoadout
import com.example.data.model.FriendLink
import com.example.data.model.InventoryItem
import com.example.data.model.MatchHistory
import com.example.data.model.MatchInvite
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerPublicCard
import com.example.data.model.UserAccount
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KokboruCloudRepository(private val db: FirebaseFirestore) {

  // Strictly initialize with R.string.firestore_database_id (never default FirebaseFirestore.getInstance())
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private val auth = FirebaseAuth.getInstance()

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Требуется вход через Google перед обращением к облаку.")
  }

  private fun sanitizeNickname(raw: String?): String {
    val clean = (raw ?: "").trim().take(24)
    return if (clean.length >= 2) clean else "Чабандес"
  }

  suspend fun ensureProfileInitialized(): Result<Unit> {
    var path = "users/unknown"
    return try {
      val user = auth.currentUser ?: throw IllegalStateException("Not authenticated")
      val uid = user.uid
      path = "users/$uid"
      val nick = sanitizeNickname(user.displayName)
      val avatar = (user.photoUrl?.toString() ?: "").take(500)

      val userRef = db.collection("users").document(uid)
      val userSnap = userRef.get().await()
      if (!userSnap.exists()) {
        val accountPayload = mapOf(
          "userId" to uid,
          "nickname" to nick,
          "avatarUrl" to avatar,
          "rankTier" to "Чабандес",
          "rating" to 1000L,
          "coins" to 1800L,
          "tulpars" to 25L,
          "matchesPlayed" to 0L,
          "matchesWon" to 0L,
          "goalsScored" to 0L,
          "tackles" to 0L,
          "selectedHorseId" to "argymak_bay",
          "selectedSkinId" to "realistic_bay",
          "selectedKitId" to "kyrgyz_red",
          "enemyKitId" to "blue_team",
          "headgear" to "helmet_braid",
          "riderNumber" to 7L,
          "riderTag" to "ALA-TOO",
          "blocked" to false,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        userRef.set(accountPayload).await()
      }

      val privRef = userRef.collection("private").document("info")
      val privSnap = privRef.get().await()
      val email = (user.email ?: "").take(254)
      if (!privSnap.exists()) {
        privRef.set(
          mapOf(
            "userId" to uid,
            "email" to email,
            "platform" to "android",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        privRef.update(
          mapOf(
            "email" to email,
            "platform" to "android",
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }

      val pubRef = db.collection("players_public").document(uid)
      val pubSnap = pubRef.get().await()
      if (!pubSnap.exists()) {
        pubRef.set(
          mapOf(
            "userId" to uid,
            "nickname" to nick,
            "nicknameLower" to nick.lowercase(),
            "avatarUrl" to avatar,
            "rankTier" to "Чабандес",
            "rating" to 1000L,
            "matchesWon" to 0L,
            "goalsScored" to 0L,
            "searchable" to true,
            "online" to true,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      } else {
        pubRef.update(
          mapOf(
            "online" to true,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private fun <T> observeSafeList(
    path: String,
    op: OperationType = OperationType.LIST,
    flowProvider: (uid: String) -> Flow<List<T>>
  ): Flow<List<T>> = flow {
    val uid = requireUserId()
    flowProvider(uid)
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        if (auth.currentUser?.uid == uid) {
          handleFirestoreError(fsErr ?: err, op, path)
        }
        throw err
      }
      .collect { emit(it) }
  }

  fun observeProfile(): Flow<UserAccount?> = flow {
    val uid = requireUserId()
    val path = "users/$uid"
    db.collection("users").document(uid)
      .snapshots()
      .map { snap -> snap.toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE) }
      .catch { err ->
        val fsErr = generateSequence(err) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (fsErr == null && err is CancellationException) throw err
        if (auth.currentUser?.uid == uid) {
          handleFirestoreError(fsErr ?: err, OperationType.GET, path)
        }
        throw err
      }
      .collect { emit(it) }
  }

  fun observeInventory(): Flow<List<InventoryItem>> = observeSafeList("users/*/inventory") { uid ->
    db.collection("users").document(uid).collection("inventory")
      .snapshots()
      .map { it.toObjects(InventoryItem::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observeCustomLoadouts(): Flow<List<CustomLoadout>> = observeSafeList("users/*/custom_loadouts") { uid ->
    db.collection("users").document(uid).collection("custom_loadouts")
      .snapshots()
      .map { it.toObjects(CustomLoadout::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observeFriends(): Flow<List<FriendLink>> = observeSafeList("users/*/friends") { uid ->
    db.collection("users").document(uid).collection("friends")
      .snapshots()
      .map { it.toObjects(FriendLink::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observeInvites(): Flow<List<MatchInvite>> = observeSafeList("users/*/invites") { uid ->
    db.collection("users").document(uid).collection("invites")
      .snapshots()
      .map { it.toObjects(MatchInvite::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observeCatalog(): Flow<List<CatalogItem>> = observeSafeList("catalog_items") {
    db.collection("catalog_items")
      .whereEqualTo("active", true)
      .snapshots()
      .map { it.toObjects(CatalogItem::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observePublicRooms(): Flow<List<MatchRoom>> = observeSafeList("match_rooms") {
    db.collection("match_rooms")
      .whereEqualTo("privateRoom", false)
      .snapshots()
      .map { it.toObjects(MatchRoom::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observeMatchHistory(): Flow<List<MatchHistory>> = observeSafeList("match_history") { uid ->
    db.collection("match_history")
      .whereArrayContains("participantUids", uid)
      .snapshots()
      .map { it.toObjects(MatchHistory::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  fun observeAssetPacks(): Flow<List<AssetPack>> = observeSafeList("asset_packs") {
    db.collection("asset_packs")
      .whereEqualTo("published", true)
      .snapshots()
      .map { it.toObjects(AssetPack::class.java, ServerTimestampBehavior.ESTIMATE) }
  }

  suspend fun updateAppearance(
    nickname: String,
    selectedHorseId: String,
    selectedSkinId: String,
    selectedKitId: String,
    enemyKitId: String,
    headgear: String,
    riderNumber: Long,
    riderTag: String
  ): Result<Unit> {
    var path = "users/unknown"
    return try {
      val uid = requireUserId()
      val safeNick = sanitizeNickname(nickname)
      val safeHeadgear = if (headgear in listOf("helmet", "helmet_braid", "kalpak", "braid")) headgear else "helmet_braid"
      val safeNumber = riderNumber.coerceIn(1L, 99L)
      val safeTag = riderTag.trim().ifEmpty { "ALA-TOO" }.take(16)

      path = "users/$uid"
      db.collection("users").document(uid).update(
        mapOf(
          "nickname" to safeNick,
          "selectedHorseId" to selectedHorseId.take(64).ifEmpty { "argymak_bay" },
          "selectedSkinId" to selectedSkinId.take(64).ifEmpty { "realistic_bay" },
          "selectedKitId" to selectedKitId.take(64).ifEmpty { "kyrgyz_red" },
          "enemyKitId" to enemyKitId.take(64).ifEmpty { "blue_team" },
          "headgear" to safeHeadgear,
          "riderNumber" to safeNumber,
          "riderTag" to safeTag,
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()

      db.collection("players_public").document(uid).update(
        mapOf(
          "nickname" to safeNick,
          "nicknameLower" to safeNick.lowercase(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun saveCustomLoadout(loadout: CustomLoadout): Result<Unit> {
    var path = "users/unknown/custom_loadouts"
    return try {
      val uid = requireUserId()
      val slotId = loadout.id.ifBlank { "slot_${loadout.slotIndex.coerceIn(0L, 15L)}" }
      val ref = db.collection("users").document(uid).collection("custom_loadouts").document(slotId)
      path = ref.path
      val existing = ref.get().await()
      val safeHeadgear = if (loadout.headgear in listOf("helmet", "helmet_braid", "kalpak", "braid")) loadout.headgear else "helmet_braid"
      val safeNum = loadout.riderNumber.coerceIn(1L, 99L)
      val safeName = loadout.slotName.trim().ifEmpty { "Боец ${loadout.slotIndex + 1}" }.take(32)
      val safeTag = loadout.riderTag.trim().ifEmpty { "KGZ" }.take(16)

      if (!existing.exists()) {
        val createMap = mapOf(
          "userId" to uid,
          "slotIndex" to loadout.slotIndex.coerceIn(0L, 15L),
          "slotName" to safeName,
          "kitId" to loadout.kitId.take(64),
          "headgear" to safeHeadgear,
          "primaryColor" to loadout.primaryColor.take(16),
          "secondaryColor" to loadout.secondaryColor.take(16),
          "vestColor" to loadout.vestColor.take(16),
          "pantsColor" to loadout.pantsColor.take(16),
          "bootsColor" to loadout.bootsColor.take(16),
          "glovesColor" to loadout.glovesColor.take(16),
          "riderNumber" to safeNum,
          "riderTag" to safeTag,
          "armorEnabled" to loadout.armorEnabled,
          "ornamentEnabled" to loadout.ornamentEnabled,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(createMap).await()
      } else {
        ref.update(
          mapOf(
            "slotIndex" to loadout.slotIndex.coerceIn(0L, 15L),
            "slotName" to safeName,
            "kitId" to loadout.kitId.take(64),
            "headgear" to safeHeadgear,
            "primaryColor" to loadout.primaryColor.take(16),
            "secondaryColor" to loadout.secondaryColor.take(16),
            "vestColor" to loadout.vestColor.take(16),
            "pantsColor" to loadout.pantsColor.take(16),
            "bootsColor" to loadout.bootsColor.take(16),
            "glovesColor" to loadout.glovesColor.take(16),
            "riderNumber" to safeNum,
            "riderTag" to safeTag,
            "armorEnabled" to loadout.armorEnabled,
            "ornamentEnabled" to loadout.ornamentEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun searchPlayersByNickname(prefix: String): Result<List<PlayerPublicCard>> {
    val path = "players_public"
    return try {
      requireUserId()
      val clean = prefix.trim().lowercase()
      if (clean.length < 2) return Result.success(emptyList())
      val snap = db.collection("players_public")
        .whereEqualTo("searchable", true)
        .orderBy("nicknameLower")
        .startAt(clean)
        .endAt(clean + "\uf8ff")
        .limit(20)
        .get()
        .await()
      Result.success(snap.toObjects(PlayerPublicCard::class.java, ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  suspend fun sendFriendRequest(friendUid: String, friendNickname: String): Result<Unit> {
    var path = "users/unknown/friends"
    return try {
      val uid = requireUserId()
      require(friendUid.isNotBlank() && friendUid != uid) { "Некорректный UID друга" }
      val ref = db.collection("users").document(uid).collection("friends").document(friendUid)
      path = ref.path
      ref.set(
        mapOf(
          "userId" to uid,
          "friendUid" to friendUid,
          "friendNickname" to friendNickname.trim().ifEmpty { "Игрок" }.take(32),
          "status" to "pending",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun respondToInvite(inviteId: String, accept: Boolean): Result<Unit> {
    var path = "users/unknown/invites"
    return try {
      val uid = requireUserId()
      val ref = db.collection("users").document(uid).collection("invites").document(inviteId)
      path = ref.path
      ref.update(
        mapOf(
          "status" to if (accept) "accepted" else "declined",
          "updatedAt" to FieldValue.serverTimestamp()
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }
}
