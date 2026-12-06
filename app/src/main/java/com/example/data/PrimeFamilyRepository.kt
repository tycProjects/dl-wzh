package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class PrimeFamilyRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeProfile(userId: String): Flow<UserProfile?> =
    db.collection("users")
      .document(userId)
      .snapshots()
      .map { snap ->
        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeChats(userId: String): Flow<List<ChatThread>> =
    db.collection("users")
      .document(userId)
      .collection("chats")
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(ChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeMessages(userId: String, chatId: String): Flow<List<ChatMessage>> =
    db.collection("users")
      .document(userId)
      .collection("chats")
      .document(chatId)
      .collection("messages")
      .orderBy("createdAt", Query.Direction.ASCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeKharcha(userId: String): Flow<List<KharchaEntry>> =
    db.collection("users")
      .document(userId)
      .collection("kharcha")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(KharchaEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeCalendarEvents(userId: String): Flow<List<CalendarEvent>> =
    db.collection("users")
      .document(userId)
      .collection("calendarEvents")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeReels(userId: String): Flow<List<ReelItem>> =
    db.collection("users")
      .document(userId)
      .collection("reels")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(ReelItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeReelComments(userId: String, reelId: String): Flow<List<ReelComment>> =
    db.collection("users")
      .document(userId)
      .collection("reels")
      .document(reelId)
      .collection("comments")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(ReelComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeStatuses(userId: String): Flow<List<FamilyStatus>> =
    db.collection("users")
      .document(userId)
      .collection("statuses")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(FamilyStatus::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeSosAlerts(userId: String): Flow<List<SosAlert>> =
    db.collection("users")
      .document(userId)
      .collection("sosAlerts")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(SosAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  suspend fun ensureInitialFamilyData(
    userId: String,
    phoneNumber: String,
    displayName: String,
  ): Result<Unit> =
    try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user mismatch." }
      val userRef = db.collection("users").document(uid)
      val userSnap = userRef.get().await()
      if (!userSnap.exists()) {
        val cleanPhone = phoneNumber.ifBlank { "+1 555 019 2834" }.take(30)
        val cleanName = displayName.ifBlank { auth.currentUser?.displayName ?: "Royal Member" }.take(60)
        userRef
          .set(
            mapOf(
              "userId" to uid,
              "phoneNumber" to cleanPhone,
              "displayName" to cleanName,
              "familyRole" to "Head of Family",
              "autoReplyEnabled" to false,
              "autoReplyText" to "Assalam o Alaikum, I am currently away and will reply shortly.",
              "chatTheme" to "OBSIDIAN_GOLD",
              "lastBackupLabel" to "Cloud Vault Active",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      val chatsSnap = userRef.collection("chats").limit(1).get().await()
      if (chatsSnap.isEmpty) {
        val batch = db.batch()
        val starterChats =
          listOf(
            Triple("baba", "Baba", "Assalam o Alaikum! Dinner is at 8 PM tonight.") to
              listOf("Father", "09:42 AM", true, false),
            Triple("ammi", "Ammi", "Remember to recite Dua before leaving home.") to
              listOf("Mother", "09:18 AM", true, false),
            Triple("sara", "Sara", "Uploaded our weekend tea clips to Family Reels!") to
              listOf("Sister", "Yesterday", true, false),
            Triple("family_group", "Prime Family Group", "Baba: Jummah gathering confirmed for Friday.") to
              listOf("Family Circle", "Yesterday", true, true),
          )
        starterChats.forEach { (idNameMsg, meta) ->
          val (chatId, name, lastMsg) = idNameMsg
          val role = meta[0] as String
          val time = meta[1] as String
          val isOnline = meta[2] as Boolean
          val isGroup = meta[3] as Boolean
          val chatDoc = userRef.collection("chats").document(chatId)
          batch.set(
            chatDoc,
            mapOf(
              "userId" to uid,
              "contactName" to name,
              "contactRole" to role,
              "avatarKey" to chatId,
              "lastMessage" to lastMsg,
              "lastTimeLabel" to time,
              "unreadCount" to if (chatId == "baba") 2L else 0L,
              "online" to isOnline,
              "goldenVerified" to true,
              "groupChat" to isGroup,
              "secretMode" to false,
              "hiddenChat" to false,
              "themeId" to "OBSIDIAN_GOLD",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
          val msgDoc = chatDoc.collection("messages").document("welcome_msg")
          batch.set(
            msgDoc,
            mapOf(
              "userId" to uid,
              "senderName" to name,
              "fromMe" to false,
              "text" to lastMsg,
              "messageType" to "TEXT",
              "destroyed" to false,
              "timeLabel" to time,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }

        // Seed Kharcha
        val k1 = userRef.collection("kharcha").document("kharcha_groceries")
        batch.set(
          k1,
          mapOf(
            "userId" to uid,
            "title" to "Monthly Ration & Organic Dates",
            "amount" to 12500.0,
            "category" to "Groceries",
            "paidBy" to "Baba",
            "dateLabel" to "Today",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        val k2 = userRef.collection("kharcha").document("kharcha_utilities")
        batch.set(
          k2,
          mapOf(
            "userId" to uid,
            "title" to "Home Fiber & Electricity Bill",
            "amount" to 8400.0,
            "category" to "Bills",
            "paidBy" to "Ammi",
            "dateLabel" to "Yesterday",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )

        // Seed Calendar & Birthdays
        val c1 = userRef.collection("calendarEvents").document("cal_ammi_bday")
        batch.set(
          c1,
          mapOf(
            "userId" to uid,
            "title" to "Ammi Birthday Dinner",
            "dateLabel" to "Dec 18 • 8:00 PM",
            "category" to "BIRTHDAY",
            "notes" to "Gold bouquet & family dinner",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        val c2 = userRef.collection("calendarEvents").document("cal_jummah")
        batch.set(
          c2,
          mapOf(
            "userId" to uid,
            "title" to "Family Friday Lunch",
            "dateLabel" to "Friday • 2:00 PM",
            "category" to "EVENT",
            "notes" to "Everyone at Baba's house",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )

        // Seed Reels
        val reelsSeed =
          listOf(
            Triple("reel_1", "Sunday Rooftop Chai & Tales", "Sara") to "Golden Hour Oud • Instrumental",
            Triple("reel_2", "Baba's Vintage Watch Collection", "Baba") to "Royal Heritage • Ambient",
            Triple("reel_3", "Ammi's Saffron Biryani Recipe", "Ammi") to "Warm Kitchen Acoustic",
          )
        reelsSeed.forEachIndexed { index, (idTitleAuthor, music) ->
          val (reelId, title, author) = idTitleAuthor
          val rDoc = userRef.collection("reels").document(reelId)
          batch.set(
            rDoc,
            mapOf(
              "userId" to uid,
              "title" to title,
              "authorName" to author,
              "musicTitle" to music,
              "accentStyle" to listOf("GOLD", "EMERALD", "CRIMSON")[index % 3],
              "liked" to (index == 0),
              "likesCount" to (24L + index * 11L),
              "commentsCount" to 0L,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }

        // Seed Statuses with Music
        val st1 = userRef.collection("statuses").document("status_baba")
        batch.set(
          st1,
          mapOf(
            "userId" to uid,
            "authorName" to "Baba",
            "caption" to "Morning Fajr walk in cool breeze",
            "musicTrack" to "Fajr Dawn • Flute",
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )
        val st2 = userRef.collection("statuses").document("status_sara")
        batch.set(
          st2,
          mapOf(
            "userId" to uid,
            "authorName" to "Sara",
            "caption" to "Gold-rimmed espresso with Ammi",
            "musicTrack" to "Velvet Dusk • Lo-Fi",
            "createdAt" to FieldValue.serverTimestamp(),
          ),
        )

        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$userId")
      Result.failure(e)
    }

  suspend fun sendMessage(
    userId: String,
    chatId: String,
    senderName: String,
    fromMe: Boolean,
    text: String,
    messageType: String = "TEXT",
    timeLabel: String,
    voiceProfile: String? = null,
    mediaCaption: String? = null,
    destructSeconds: Int? = null,
  ): Result<Unit> {
    val path = "users/$userId/chats/$chatId/messages"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed." }
      val chatRef = db.collection("users").document(uid).collection("chats").document(chatId)
      val msgRef = chatRef.collection("messages").document()
      val payload =
        mutableMapOf<String, Any?>(
          "userId" to uid,
          "senderName" to senderName.take(60),
          "fromMe" to fromMe,
          "text" to text.take(2000),
          "messageType" to messageType,
          "voiceProfile" to voiceProfile?.take(40),
          "mediaCaption" to mediaCaption?.take(300),
          "destructSeconds" to destructSeconds,
          "destroyed" to false,
          "timeLabel" to timeLabel.take(30),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>

      val preview =
        when (messageType) {
          "VOICE" -> "Voice message (${voiceProfile ?: "Natural"})"
          "STICKER" -> "Sticker: $text"
          "SELF_DESTRUCT_PHOTO" -> "Self-destruct photo (10s)"
          "AI_VIDEO" -> "AI Memory Video: ${mediaCaption ?: "Story"}"
          "CALL_SUMMARY" -> "Call Recording Summary"
          else -> text
        }.take(500)

      val batch = db.batch()
      batch.set(msgRef, payload)
      batch.update(
        chatRef,
        mapOf(
          "lastMessage" to preview,
          "lastTimeLabel" to timeLabel.take(30),
          "unreadCount" to 0L,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun saveMessageTranslation(
    userId: String,
    chatId: String,
    messageId: String,
    translatedText: String,
  ): Result<Unit> {
    val path = "users/$userId/chats/$chatId/messages/$messageId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.document(path)
        .update(
          mapOf(
            "translatedText" to translatedText.take(2000),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun markPhotoDestroyed(
    userId: String,
    chatId: String,
    messageId: String,
  ): Result<Unit> {
    val path = "users/$userId/chats/$chatId/messages/$messageId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.document(path)
        .update(
          mapOf(
            "destroyed" to true,
            "destructSeconds" to 0L,
            "text" to "Photo self-destructed after 10s",
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateChatFlags(
    userId: String,
    chatId: String,
    secretMode: Boolean? = null,
    hiddenChat: Boolean? = null,
    themeId: String? = null,
  ): Result<Unit> {
    val path = "users/$userId/chats/$chatId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val updates =
        mutableMapOf<String, Any?>(
          "secretMode" to secretMode,
          "hiddenChat" to hiddenChat,
          "themeId" to themeId,
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
      db.document(path).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun clearUnread(userId: String, chatId: String): Result<Unit> {
    val path = "users/$userId/chats/$chatId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.document(path)
        .update(
          mapOf(
            "unreadCount" to 0L,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun createGroupOrContactChat(
    userId: String,
    name: String,
    role: String,
    isGroup: Boolean,
  ): Result<String> {
    val path = "users/$userId/chats"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val docRef = db.collection("users").document(uid).collection("chats").document()
      docRef
        .set(
          mapOf(
            "userId" to uid,
            "contactName" to name.take(60),
            "contactRole" to role.take(40),
            "avatarKey" to if (isGroup) "family_group" else "sara",
            "lastMessage" to "Private Prime Family thread created",
            "lastTimeLabel" to "Just now",
            "unreadCount" to 0L,
            "online" to true,
            "goldenVerified" to true,
            "groupChat" to isGroup,
            "secretMode" to false,
            "hiddenChat" to false,
            "themeId" to "OBSIDIAN_GOLD",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun addKharcha(
    userId: String,
    title: String,
    amount: Double,
    category: String,
    paidBy: String,
    dateLabel: String,
  ): Result<Unit> {
    val path = "users/$userId/kharcha"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      require(title.isNotBlank() && amount > 0.0) { "Enter valid title and positive amount." }
      db.collection("users")
        .document(uid)
        .collection("kharcha")
        .document()
        .set(
          mapOf(
            "userId" to uid,
            "title" to title.trim().take(80),
            "amount" to amount,
            "category" to category.take(40),
            "paidBy" to paidBy.take(40),
            "dateLabel" to dateLabel.take(30),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteKharcha(userId: String, entryId: String): Result<Unit> {
    val path = "users/$userId/kharcha/$entryId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.document(path).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun addCalendarEvent(
    userId: String,
    title: String,
    dateLabel: String,
    category: String,
    notes: String,
  ): Result<Unit> {
    val path = "users/$userId/calendarEvents"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      require(title.isNotBlank() && dateLabel.isNotBlank()) { "Event title and date required." }
      val payload =
        mutableMapOf<String, Any?>(
          "userId" to uid,
          "title" to title.trim().take(80),
          "dateLabel" to dateLabel.trim().take(40),
          "category" to category,
          "notes" to notes.trim().take(240).ifBlank { null },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
      db.collection("users").document(uid).collection("calendarEvents").document().set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteCalendarEvent(userId: String, eventId: String): Result<Unit> {
    val path = "users/$userId/calendarEvents/$eventId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.document(path).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleReelLike(userId: String, reel: ReelItem): Result<Unit> {
    val path = "users/$userId/reels/${reel.id}"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val nextLiked = !reel.liked
      val nextCount = if (nextLiked) reel.likesCount + 1L else (reel.likesCount - 1L).coerceAtLeast(0L)
      db.document(path)
        .update(
          mapOf(
            "liked" to nextLiked,
            "likesCount" to nextCount,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun addReelComment(
    userId: String,
    reelId: String,
    authorName: String,
    text: String,
  ): Result<Unit> {
    val path = "users/$userId/reels/$reelId/comments"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      require(text.isNotBlank())
      val reelRef = db.collection("users").document(uid).collection("reels").document(reelId)
      val commentRef = reelRef.collection("comments").document()
      val batch = db.batch()
      batch.set(
        commentRef,
        mapOf(
          "userId" to uid,
          "authorName" to authorName.take(50),
          "text" to text.trim().take(300),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.update(
        reelRef,
        mapOf(
          "commentsCount" to FieldValue.increment(1L),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun addStatus(
    userId: String,
    authorName: String,
    caption: String,
    musicTrack: String,
  ): Result<Unit> {
    val path = "users/$userId/statuses"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      require(caption.isNotBlank())
      db.collection("users")
        .document(uid)
        .collection("statuses")
        .document()
        .set(
          mapOf(
            "userId" to uid,
            "authorName" to authorName.take(50),
            "caption" to caption.trim().take(200),
            "musicTrack" to musicTrack.take(80),
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun triggerSosAlert(
    userId: String,
    latitude: Double,
    longitude: Double,
  ): Result<Unit> {
    val path = "users/$userId/sosAlerts"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      db.collection("users")
        .document(uid)
        .collection("sosAlerts")
        .document()
        .set(
          mapOf(
            "userId" to uid,
            "latitude" to latitude,
            "longitude" to longitude,
            "status" to "ACTIVE",
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateProfilePreferences(
    userId: String,
    autoReplyEnabled: Boolean? = null,
    autoReplyText: String? = null,
    chatTheme: String? = null,
    lastBackupLabel: String? = null,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val updates =
        mutableMapOf<String, Any?>(
          "autoReplyEnabled" to autoReplyEnabled,
          "autoReplyText" to autoReplyText?.take(200),
          "chatTheme" to chatTheme?.take(30),
          "lastBackupLabel" to lastBackupLabel?.take(60),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
      db.document(path).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun exportChatsBackupJson(userId: String): Result<String> {
    val path = "users/$userId/chats"
    return try {
      val uid = requireUserId()
      check(uid == userId)
      val chats = db.collection("users").document(uid).collection("chats").get().await()
      val root = JSONObject()
      val chatsArray = JSONArray()
      for (chatDoc in chats.documents) {
        val chatObj = JSONObject()
        chatObj.put("id", chatDoc.id)
        chatObj.put("contactName", chatDoc.getString("contactName") ?: "")
        val msgs = chatDoc.reference.collection("messages").orderBy("createdAt").get().await()
        val msgArray = JSONArray()
        for (m in msgs.documents) {
          val msgObj = JSONObject()
          msgObj.put("senderName", m.getString("senderName") ?: "")
          msgObj.put("text", m.getString("text") ?: "")
          msgObj.put("timeLabel", m.getString("timeLabel") ?: "")
          msgArray.put(msgObj)
        }
        chatObj.put("messages", msgArray)
        chatsArray.put(chatObj)
      }
      root.put("app", "PRIME FAMILY")
      root.put("chats", chatsArray)
      Result.success(root.toString(2))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }
}
