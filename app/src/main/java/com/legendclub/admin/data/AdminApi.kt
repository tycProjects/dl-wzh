package com.legendclub.admin.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.database.*
import com.google.firebase.storage.FirebaseStorage
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.legendclub.admin.BuildConfig
import com.legendclub.admin.Fcm
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import kotlin.coroutines.resume
import kotlin.math.roundToLong

object Fb {
    val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    val db: DatabaseReference by lazy { FirebaseDatabase.getInstance(BuildConfig.DATABASE_URL).reference }
}
private fun DataSnapshot.num(k: String) = (child(k).value as? Number)?.toDouble() ?: 0.0
private fun DataSnapshot.lng(k: String) = (child(k).value as? Number)?.toLong() ?: 0L
private fun DataSnapshot.str(k: String) = child(k).value?.toString() ?: ""
private fun m2(d: Double) = String.format(Locale.US, "%.2f", d)
private fun r2(d: Double) = (d * 100).roundToLong() / 100.0
private fun stamp(ms: Long) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
private fun String.m(re: String): List<String>? = Regex(re).matchEntire(this)?.groupValues
private val defaultCats = listOf(Triple("br_solo", "BR Solo", 1), Triple("br_duo", "BR Duo", 2), Triple("br_squad", "BR Squad", 4), Triple("cs_4v4", "CS 4v4", 1), Triple("lw_1v1", "Lone Wolf 1v1", 1), Triple("lw_2v2", "Lone Wolf 2v2", 1))
private val tables = mapOf("sliders" to "sliders", "social_links" to "social", "shop_items" to "shop", "rule_categories" to "rule_categories")
private const val PIN_EMAIL = "admin@legendclub.app"

/** Atomic number change. f returns the new value or null to abort. */
private suspend fun txNum(ref: DatabaseReference, f: (Double) -> Double?): Boolean = suspendCancellableCoroutine { c ->
    ref.runTransaction(object : Transaction.Handler {
        override fun doTransaction(d: MutableData): Transaction.Result { val n = f((d.value as? Number)?.toDouble() ?: 0.0) ?: return Transaction.abort(); d.value = r2(n); return Transaction.success(d) }
        override fun onComplete(e: DatabaseError?, committed: Boolean, s: DataSnapshot?) { if (c.isActive) { if (e != null) c.resumeWith(Result.failure(e.toException())) else c.resume(committed) } }
    })
}
/** Moves a status from -> to exactly once (guards against double approve / double pay). */
private suspend fun claim(ref: DatabaseReference, from: String, to: String): Boolean = suspendCancellableCoroutine { c ->
    ref.runTransaction(object : Transaction.Handler {
        override fun doTransaction(d: MutableData): Transaction.Result { if (d.value == null) return Transaction.success(d); if (d.value == from) { d.value = to; return Transaction.success(d) }; return Transaction.abort() }
        override fun onComplete(e: DatabaseError?, committed: Boolean, s: DataSnapshot?) { if (c.isActive) { if (e != null) c.resumeWith(Result.failure(e.toException())) else c.resume(committed && s?.value == to) } }
    })
}
private suspend fun nextCode(): Int = suspendCancellableCoroutine { c ->
    Fb.db.child("counters/matchCode").runTransaction(object : Transaction.Handler {
        override fun doTransaction(d: MutableData): Transaction.Result { d.value = ((d.value as? Number)?.toLong() ?: 10000L) + 1; return Transaction.success(d) }
        override fun onComplete(e: DatabaseError?, committed: Boolean, s: DataSnapshot?) { if (c.isActive) { if (e != null) c.resumeWith(Result.failure(e.toException())) else c.resume((s?.value as Number).toInt()) } }
    })
}

class AdminApi {
    private val db get() = Fb.db
    private suspend fun at(p: String) = db.child(p).get().await()
    suspend fun get(path: String, q: Map<String, String> = emptyMap()) = route("GET", path, q, emptyMap())
    suspend fun post(path: String, b: Map<String, Any?> = emptyMap()) = route("POST", path, emptyMap(), b)
    suspend fun put(path: String, b: Map<String, Any?>) = route("PUT", path, emptyMap(), b)
    suspend fun delete(path: String) = route("DELETE", path, emptyMap(), emptyMap())

    // ---------- login: PIN is the password of one fixed admin account ----------
    suspend fun login(pin: String): JsonObject {
        if (!Regex("^\\d{4,8}\$").matches(pin)) throw Exception("Enter your PIN")
        if (Session.lockUntil > System.currentTimeMillis()) throw Exception("Too many wrong PINs. Try again in ${(Session.lockUntil - System.currentTimeMillis()) / 60000 + 1} min.")
        val pw = "LC-$pin-club"
        try { Fb.auth.signInWithEmailAndPassword(PIN_EMAIL, pw).await() }
        catch (e: Exception) {
            if (e is com.google.firebase.FirebaseNetworkException) throw e
            // not signed in: either wrong PIN, or first-time setup. Try creating the admin account (fails if it already exists).
            try {
                Fb.auth.createUserWithEmailAndPassword(PIN_EMAIL, pw).await()
                try { db.child("admins/${Fb.auth.currentUser!!.uid}").setValue(true).await() }
                catch (x: Exception) { Fb.auth.currentUser?.delete()?.await(); throw Exception("Admin already set up. Wrong PIN.") }
            } catch (c: FirebaseAuthUserCollisionException) { failPin(); throw Exception("Wrong PIN") }
        }
        val ok = try { at("admins/${Fb.auth.currentUser!!.uid}").exists() } catch (e: Exception) { false }
        if (!ok) { Fb.auth.signOut(); failPin(); throw Exception("Wrong PIN") }
        Session.fails = 0
        return jo("ok" to true)
    }
    suspend fun changePin(old: String, new: String): JsonObject {
        if (!Regex("^\\d{4,8}\$").matches(new)) throw Exception("New PIN must be 4-8 digits")
        val u = Fb.auth.currentUser ?: throw Exception("Please login again")
        try { u.reauthenticate(EmailAuthProvider.getCredential(u.email!!, "LC-$old-club")).await() } catch (e: Exception) { throw Exception("Current PIN is wrong") }
        u.updatePassword("LC-$new-club").await(); return jo("ok" to true)
    }
    private fun failPin() { Session.fails += 1; if (Session.fails >= 5) { Session.fails = 0; Session.lockUntil = System.currentTimeMillis() + 15 * 60_000 } }

    // ---------- storage upload (needs Firebase Storage; otherwise paste an image link) ----------
    suspend fun upload(bytes: ByteArray, mime: String): JsonObject {
        try {
            val ref = FirebaseStorage.getInstance().reference.child("media/${UUID.randomUUID()}.${if (mime.contains("png")) "png" else "jpg"}")
            ref.putBytes(bytes).await(); return jo("url" to ref.downloadUrl.await().toString())
        } catch (e: Exception) { throw Exception("Image upload needs Firebase Storage. Paste an image link instead.") }
    }

    // ---------- notifications ----------
    private fun link(v: String): String? {
        var s = v.trim(); if (s.isEmpty()) return null
        if (!Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE).matches(s.take(12).let { it }) && !s.contains("://")) {
            if (Regex("^[a-z][a-z0-9+.-]*:", RegexOption.IGNORE_CASE).containsMatchIn(s) && !Regex("^[^/]+\\.[a-z]{2,}(:\\d+)?(/|\$)", RegexOption.IGNORE_CASE).containsMatchIn(s)) throw Exception("Invalid link")
            s = "https://$s"
        }
        if (!s.startsWith("https://", true) && !s.startsWith("http://", true)) throw Exception("Only web links are allowed")
        if (!Regex("^https?://[A-Za-z0-9.-]+\\.[A-Za-z]{2,}([:/?#].*)?\$", RegexOption.IGNORE_CASE).matches(s)) throw Exception("Invalid link")
        return s.take(255)
    }
    /** uids == null -> everyone (FCM topic). Always saved in the in-app notification centre; push is sent when a push key is imported. */
    suspend fun pushNotify(uids: List<String>?, title: String, body: String, type: String, img: String? = null, lnk: String? = null): JsonObject {
        val key = db.child("notifications").push().key!!
        val rec = mapOf("type" to type, "title" to title, "body" to body, "image_url" to img, "link" to lnk, "at" to ServerValue.TIMESTAMP)
        fun data(id: String) = mapOf("nid" to id, "title" to title, "body" to body, "imageUrl" to img, "link" to lnk, "type" to type)
        var ok = 0; var bad = 0
        if (uids == null) {
            db.child("notifications/$key").setValue(rec).await()
            if (Fcm.send("topic" to "all_users", data(key))) ok++ else bad++
        } else for (u in uids.distinct()) {
            val id = db.child("user_notifications/$u").push().key!!
            db.child("user_notifications/$u/$id").setValue(rec).await()
            val tok = at("fcm_tokens/$u").value?.toString()
            if (tok != null && Fcm.send("token" to tok, data(id))) ok++ else bad++
        }
        val who = if (uids == null) "Everyone" else if (uids.size == 1) at("users/${uids[0]}/username").value?.toString() ?: uids[0] else "${uids.size} players"
        db.child("notification_history/$key").setValue(mapOf("title" to title, "body" to body, "to" to who, "type" to type, "ok" to ok, "fail" to bad,
            "push" to if (Fcm.hasKey()) "sent" else "no push key", "at" to ServerValue.TIMESTAMP)).await()
        return jo("ok" to true)
    }

    // ---------- money ----------
    private suspend fun addBal(uid: String, field: String, amt: Double) = txNum(db.child("users/$uid/$field")) { r2(it + amt) }
    private suspend fun record(uid: String, type: String, amt: Double, note: String) {
        val u = at("users/$uid"); db.child("transactions/$uid").push().setValue(mapOf("type" to type, "amount" to amt, "after" to r2(u.num("deposit") + u.num("winning")), "note" to note, "at" to ServerValue.TIMESTAMP)).await()
    }
    suspend fun approveDeposit(key: String, auto: Boolean): Boolean {
        val d = at("deposit_requests/$key"); if (!d.exists()) return false
        if (!claim(db.child("deposit_requests/$key/status"), "pending", "approved")) return false
        val amt = d.num("amount"); val uid = d.str("uid")
        addBal(uid, "deposit", amt); record(uid, "Deposit", amt, "${d.str("method")} ${d.str("trx")}")
        db.child("deposit_requests/$key/auto").setValue(auto).await()
        val ref = at("users/$uid"); val referrer = ref.str("referred_by")
        if (referrer.isNotBlank() && ref.child("referral_paid").value != true) {
            val minD = at("app_settings/refer_min").value?.toString()?.toDoubleOrNull() ?: 500.0; val bonus = at("app_settings/refer_bonus").value?.toString()?.toDoubleOrNull() ?: 50.0
            if (amt >= minD && bonus > 0) { db.child("users/$uid/referral_paid").setValue(true).await(); addBal(referrer, "winning", bonus); record(referrer, "Refer bonus", bonus, "Friend's first deposit"); pushNotify(listOf(referrer), "Refer bonus", "You earned ৳${m2(bonus)} from a referral.", "refer") }
        }
        pushNotify(listOf(uid), "Deposit approved", "৳${m2(amt)} added to your wallet.", "deposit"); return true
    }
    /** SMS from bKash / NAGAD only. */
    suspend fun ingestSms(sender: String, text: String): JsonObject {
        val s = sender.trim().lowercase(); var prov = ""; var amt = ""; var payer = ""; var trx = ""
        if (s == "bkash") Regex("received\\s+Tk\\s*([\\d,]+(?:\\.\\d+)?)\\s+from\\s+(01\\d{9}).*?TrxID\\s+([A-Z0-9]{6,20})", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(text)?.let { prov = "bkash"; amt = it.groupValues[1]; payer = it.groupValues[2]; trx = it.groupValues[3] }
        if (s == "nagad" && text.contains("Money Received", true)) {
            val a = Regex("Amount:\\s*Tk\\s*([\\d,]+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE).find(text); val p = Regex("Sender:\\s*(01\\d{9})", RegexOption.IGNORE_CASE).find(text); val t = Regex("TxnID:\\s*([A-Z0-9]{6,20})", RegexOption.IGNORE_CASE).find(text)
            if (a != null && p != null && t != null) { prov = "nagad"; amt = a.groupValues[1]; payer = p.groupValues[1]; trx = t.groupValues[1] }
        }
        if (prov.isEmpty()) return jo("status" to "ignored")
        trx = trx.uppercase(); val amount = r2(amt.replace(",", "").toDouble()); val id = "${prov}_$trx"
        if (at("sms_inbox/$id").exists()) return jo("status" to "duplicate")
        db.child("sms_inbox/$id").setValue(mapOf("provider" to prov, "trx" to trx, "amount" to amount, "payer" to payer, "claimed" to false, "raw" to text.take(500), "at" to ServerValue.TIMESTAMP)).await()
        autoMatch(); return jo("status" to "stored")
    }
    /** Matches pending deposit requests with stored SMS (same provider + TrxID + amount). */
    suspend fun autoMatch() {
        for (d in db.child("deposit_requests").orderByChild("status").equalTo("pending").get().await().children) {
            val id = "${d.str("method")}_${d.str("trx")}"; val sms = at("sms_inbox/$id")
            if (sms.exists() && sms.child("claimed").value != true && Math.abs(sms.num("amount") - d.num("amount")) < 0.005)
                if (approveDeposit(d.key!!, true)) db.child("sms_inbox/$id/claimed").setValue(true).await()
        }
    }

    // ---------- the router (same paths the screens already use) ----------
    private fun tourJson(m: DataSnapshot, joined: Int) = jo("id" to m.key!!.toInt(), "code" to m.key!!.toInt(), "category" to m.str("category"), "category_id" to m.str("ckey"), "title" to m.str("title"),
        "entry_fee" to m2(m.num("entry_fee")), "prize_pool" to m2(m.num("prize_pool")), "max_slots" to m.lng("max_slots"), "start_time" to stamp(m.lng("start_time")), "status" to m.str("status"),
        "joined" to joined, "rules" to m.str("rules"), "per_kill" to m.str("per_kill"), "map" to m.str("map"), "prize_desc" to m.str("prize_desc"), "room_id" to m.str("room_id"), "room_pass" to m.str("room_pass"), "room_published" to if (m.child("room_published").value == true) "1" else "0")
    private suspend fun route(method: String, path: String, q: Map<String, String>, b: Map<String, Any?>): JsonObject {
        val p = path.removePrefix("admin/"); val k = "$method $p"
        fun S(x: String) = (b[x] ?: "").toString().trim()
        when (k) {
            "GET dashboard" -> {
                val us = at("users"); val ms = at("matches"); val dr = at("deposit_requests"); val wr = at("withdraw_requests")
                val today = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
                return jo("stats" to jo("users" to us.childrenCount, "banned" to us.children.count { it.str("status") == "banned" },
                    "open_tournaments" to ms.children.count { it.str("status") in listOf("open", "locked", "live") },
                    "pending_deposits" to dr.children.count { it.str("status") == "pending" }, "pending_withdrawals" to wr.children.count { it.str("status") == "pending" },
                    "wallet_total" to m2(us.children.sumOf { it.num("deposit") + it.num("winning") }),
                    "deposits_today" to m2(dr.children.filter { it.str("status") == "approved" && it.lng("at") >= today }.sumOf { it.num("amount") })))
            }
            "GET categories" -> {
                val cs = at("categories")
                return jo("categories" to ja(if (cs.exists()) cs.children.sortedBy { it.lng("sort") }.map { jo("id" to it.key, "ckey" to it.key, "title" to it.str("title"), "team_size" to it.lng("team_size"), "image_url" to it.str("image_url"), "sort" to it.lng("sort")) }
                    else defaultCats.mapIndexed { i, c -> jo("id" to c.first, "ckey" to c.first, "title" to c.second, "team_size" to c.third, "image_url" to "", "sort" to i) }))
            }
            "POST categories" -> {
                val title = S("title"); if (title.length < 2) throw Exception("Enter a title")
                val key = S("id").ifBlank { title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_') }
                if (at("categories").exists().not()) defaultCats.forEachIndexed { i, c -> db.child("categories/${c.first}").setValue(mapOf("title" to c.second, "team_size" to c.third, "sort" to i, "image_url" to "")).await() }   // seed defaults once so edits do not hide them
                db.child("categories/$key").updateChildren(mapOf("title" to title, "team_size" to (S("team_size").toIntOrNull() ?: 1).coerceIn(1, 8), "image_url" to S("image_url"), "sort" to (S("sort").toLongOrNull() ?: System.currentTimeMillis() / 1000))).await()
                return jo("ok" to true)
            }
            "GET tournaments" -> { val ms = at("matches"); val sl = at("slots")
                return jo("tournaments" to ja(ms.children.sortedByDescending { it.lng("start_time") }.take(200).map { tourJson(it, sl.child(it.key!!).childrenCount.toInt()) })) }
            "POST tournaments" -> {
                val c = S("category_id"); val cats = at("categories/$c"); val dc = defaultCats.firstOrNull { it.first == c }
                val title = if (cats.exists()) cats.str("title") else dc?.second ?: throw Exception("Choose a category"); val team = if (cats.exists()) cats.lng("team_size") else (dc?.third ?: 1).toLong()
                val code = nextCode(); val start = startMs(S("start_time"))
                db.child("matches/$code").setValue(mapOf("ckey" to c, "category" to title, "team_size" to team, "title" to S("title"), "entry_fee" to S("entry_fee").toDouble(), "prize_pool" to S("prize_pool").toDouble(),
                    "max_slots" to S("max_slots").toInt(), "start_time" to start, "status" to "open", "rules" to S("rules"), "per_kill" to (S("per_kill").toDoubleOrNull() ?: 0.0), "map" to S("map"), "prize_desc" to S("prize_desc"), "room_published" to false, "created_at" to ServerValue.TIMESTAMP)).await()
                if (b["notify"] == true) pushNotify(null, "New tournament #$code", "${S("title")} — entry ৳${S("entry_fee")}", "new_tournament")
                return jo("id" to code, "code" to code)
            }
            "GET users" -> {
                val qq = (q["q"] ?: "").lowercase()
                return jo("users" to ja(at("users").children.filter { qq.isEmpty() || it.str("username").lowercase().contains(qq) || it.str("email").lowercase().contains(qq) || it.str("phone").contains(qq) }
                    .sortedByDescending { it.lng("createdAt") }.take(100).map { jo("id" to it.key, "username" to it.str("username"), "ign" to it.str("ign"), "email" to it.str("email"), "phone" to it.str("phone"), "hb" to it.lng("hb"), "game_uid" to it.str("game_uid"),
                        "deposit" to m2(it.num("deposit")), "winning" to m2(it.num("winning")), "balance" to m2(it.num("deposit") + it.num("winning")), "status" to it.str("status"), "ban_reason" to it.str("banReason"), "created_at" to stamp(it.lng("createdAt"))) }))
            }
            "GET deposits" -> {
                val st = q["status"] ?: "pending"
                return jo("deposits" to ja(db.child("deposit_requests").orderByChild("status").equalTo(st).get().await().children.sortedByDescending { it.lng("at") }.take(100).map {
                    jo("id" to it.key, "username" to it.str("username"), "method" to it.str("method"), "amount" to m2(it.num("amount")), "trx_id" to it.str("trx"), "sender_number" to it.str("sender"),
                        "status" to it.str("status"), "created_at" to stamp(it.lng("at")), "auto_matched" to if (it.child("auto").value == true) "1" else "0") }))
            }
            "GET withdrawals" -> {
                val st = q["status"] ?: "pending"
                return jo("withdrawals" to ja(db.child("withdraw_requests").orderByChild("status").equalTo(st).get().await().children.sortedByDescending { it.lng("at") }.take(100).map {
                    jo("id" to it.key, "username" to it.str("username"), "method" to it.str("method"), "number" to it.str("number"), "amount" to m2(it.num("amount")), "status" to it.str("status"), "created_at" to stamp(it.lng("at"))) }))
            }
            "GET sms" -> return jo("sms" to ja(db.child("sms_inbox").orderByKey().limitToLast(100).get().await().children.reversed().map {
                jo("id" to it.key, "provider" to it.str("provider"), "trx_id" to it.str("trx"), "amount" to m2(it.num("amount")), "payer" to it.str("payer"), "claimed" to if (it.child("claimed").value == true) "1" else "0", "created_at" to stamp(it.lng("at"))) }))
            "POST sms" -> return ingestSms(S("sender"), S("text"))
            "POST notify" -> {
                val img = S("image_url").ifBlank { null }; if (img != null && !img.startsWith("https://") && !img.startsWith("http://")) throw Exception("Image must be a web link")
                pushNotify(if (S("user_id").isBlank()) null else listOf(S("user_id")), S("title").also { if (it.length < 2) throw Exception("Enter a title") }, S("body").also { if (it.isEmpty()) throw Exception("Enter a message") }, if (S("user_id").isBlank()) "broadcast" else "custom", img, link(S("link")))
                return jo("ok" to true)
            }
            "GET notifications" -> return jo("notifications" to ja(db.child("notification_history").orderByKey().limitToLast(100).get().await().children.reversed().map {
                jo("id" to it.key, "title" to it.str("title"), "body" to it.str("body"), "username" to if (it.str("to") == "Everyone") "" else it.str("to"), "type" to it.str("type"), "created_at" to stamp(it.lng("at")), "sent_ok" to it.lng("ok"), "sent_fail" to it.lng("fail")) }))
            "GET settings" -> return jo("settings" to JsonObject().also { o -> at("app_settings").children.forEach { if (it.key != "update" && it.value !is Map<*, *>) o.addProperty(it.key, it.value.toString()) } })
            "PUT settings" -> { b.forEach { (kk, v) -> if (Regex("^[a-z0-9_]{2,40}\$").matches(kk) && kk != "update") db.child("app_settings/$kk").setValue(v.toString().take(4000)).await() }; return jo("ok" to true) }
            "POST updates" -> { val u = link(S("url")) ?: throw Exception("Enter the APK link"); val app = if (S("app") == "admin") "admin" else "user"
                db.child("app_settings/update/$app").setValue(mapOf("version_code" to (b["version_code"] as? Number ?: S("version_code").toInt()), "version_name" to S("version_name"), "url" to u,
                    "force_update" to if (b["force_update"] == true) 1 else 0, "notes" to S("notes"))).await(); return jo("ok" to true) }
            "GET server/status" -> {
                val t = System.currentTimeMillis(); val u = at("users"); val ms = System.currentTimeMillis() - t
                return jo("api" to "online", "database" to jo("status" to "online", "latency_ms" to ms, "version" to "Firebase Realtime Database", "size_mb" to "-"),
                    "storage" to jo("uploads_mb" to "-", "disk_free_mb" to "-"), "fcm" to if (Fcm.hasKey()) "configured" else "not configured", "php" to "Firebase", "active_users_15m" to "-", "devices" to at("fcm_tokens").childrenCount, "users" to u.childrenCount)
            }
            "GET backup/export" -> return jo("json" to Gson().toJson(db.get().await().value))
            "POST backup/restore" -> {
                if (S("confirm") != "RESTORE") throw Exception("Type RESTORE to confirm")
                @Suppress("UNCHECKED_CAST") val map = Gson().fromJson(S("json"), Map::class.java) as Map<String, Any?>
                if (!map.containsKey("admins")) throw Exception("This is not a valid backup (no admins node)")
                db.setValue(map).await(); return jo("ok" to true)
            }
        }
        k.m("DELETE categories/(.+)")?.let { r -> if (at("matches").children.any { it.str("ckey") == r[1] }) throw Exception("Matches use this category"); db.child("categories/${r[1]}").removeValue().await(); return jo("ok" to true) }
        // content tables
        k.m("GET content/(sliders|social_links|shop_items|rule_categories)")?.let { r -> return jo("items" to ja(at(tables[r[1]]!!).children.sortedBy { it.lng("sort") }.map { s ->
            JsonObject().also { o -> o.addProperty("id", s.key); s.children.forEach { c -> o.addProperty(c.key, c.value.toString()) } } })) }
        k.m("POST content/(sliders|social_links|shop_items|rule_categories)")?.let { r ->
            val vals = HashMap<String, Any?>(); b.forEach { (kk, v) -> if (kk != "id" && v != null) vals[kk] = if (kk == "link" || kk == "url") (link(v.toString()) ?: "") else if (kk == "price") (v.toString().toDoubleOrNull() ?: 0.0) else v }
            vals.putIfAbsent("active", 1); vals.putIfAbsent("sort", System.currentTimeMillis() / 1000)
            db.child(tables[r[1]]!!).child(S("id").ifBlank { db.push().key!! }).updateChildren(vals).await(); return jo("ok" to true) }
        k.m("DELETE content/(sliders|social_links|shop_items|rule_categories)/(.+)")?.let { r -> db.child("${tables[r[1]]}/${r[2]}").removeValue().await(); return jo("ok" to true) }
        // tournaments
        k.m("PUT tournaments/(\\d+)")?.let { r ->
            val c = S("category_id"); val cats = at("categories/$c"); val dc = defaultCats.firstOrNull { it.first == c }
            db.child("matches/${r[1]}").updateChildren(mapOf("ckey" to c, "category" to (if (cats.exists()) cats.str("title") else dc?.second ?: c), "team_size" to (if (cats.exists()) cats.lng("team_size") else (dc?.third ?: 1).toLong()),
                "title" to S("title"), "entry_fee" to S("entry_fee").toDouble(), "prize_pool" to S("prize_pool").toDouble(), "max_slots" to S("max_slots").toInt(), "start_time" to startMs(S("start_time")), "rules" to S("rules"), "per_kill" to (S("per_kill").toDoubleOrNull() ?: 0.0), "map" to S("map"), "prize_desc" to S("prize_desc"))).await(); return jo("ok" to true) }
        k.m("POST tournaments/(\\d+)/status")?.let { r -> val st = S("status"); if (st !in listOf("open", "locked", "live")) throw Exception("Invalid status")
            if (at("matches/${r[1]}/status").value in listOf("completed", "cancelled")) throw Exception("Match is finished"); db.child("matches/${r[1]}/status").setValue(st).await(); return jo("ok" to true) }
        k.m("GET tournaments/(\\d+)/players")?.let { r ->
            val users = HashMap<String, DataSnapshot>()
            return jo("players" to ja(at("slots/${r[1]}").children.sortedBy { it.key!!.toInt() }.map { s ->
                val uid = s.str("uid"); val u = users.getOrPut(uid) { at("users/$uid") }
                jo("slot_no" to s.key!!.toInt(), "ign" to s.str("name"), "team_name" to s.str("team"), "user_id" to uid, "username" to u.str("username"), "phone" to u.str("phone")) })) }
        k.m("POST tournaments/(\\d+)/room")?.let { r ->
            val id = r[1]; val rid = S("room_id"); val rp = S("room_pass"); if (rid.isEmpty() || rp.isEmpty()) throw Exception("Enter room ID and password")
            db.child("matches/$id").updateChildren(mapOf("room_id" to rid, "room_pass" to rp, "room_published" to true)).await()
            val uids = at("slots/$id").children.map { it.str("uid") }.distinct()
            pushNotify(uids, "Room ID & Password", "Match #$id — Room: $rid  Pass: $rp", "room"); return jo("notified" to uids.size) }
        k.m("POST tournaments/(\\d+)/results")?.let { r ->
            val id = r[1]; val m = at("matches/$id"); if (!m.exists() || m.str("status") in listOf("completed", "cancelled")) throw Exception("Match already finished")
            @Suppress("UNCHECKED_CAST") val rows = (b["rows"] as? List<Map<String, Any?>>) ?: throw Exception("No rows")
            val prizes = HashMap<String, Double>()
            for (row in rows) {
                val sn = (row["slot_no"] as Number).toInt(); val s = at("slots/$id/$sn"); if (!s.exists()) throw Exception("Slot $sn is empty")
                val uid = s.str("uid"); val prize = r2((row["prize"]?.toString() ?: "0").toDouble())
                db.child("results/$id/$sn").setValue(mapOf("uid" to uid, "name" to s.str("name"), "position" to row["position"], "kills" to row["kills"], "prize" to prize, "at" to ServerValue.TIMESTAMP)).await()
                if (prize > 0) { addBal(uid, "winning", prize); record(uid, "Prize", prize, "Match #$id slot $sn")
                    db.child("earnings/$uid").push().setValue(mapOf("prize" to prize, "mid" to id, "name" to s.str("name"), "at" to ServerValue.TIMESTAMP)).await(); prizes[uid] = (prizes[uid] ?: 0.0) + prize }
            }
            db.child("matches/$id").updateChildren(mapOf("status" to "completed", "result_screenshot" to (b["screenshot_url"]?.toString() ?: ""))).await()
            prizes.forEach { (uid, pz) -> pushNotify(listOf(uid), "You won ৳${m2(pz)}", "Result of #$id is out. Prize added to your wallet.", "result") }
            pushNotify(null, "Result published", "Match #$id results are out.", "result", b["screenshot_url"]?.toString()?.ifBlank { null }); return jo("ok" to true) }
        k.m("POST tournaments/(\\d+)/cancel")?.let { r ->
            val id = r[1]; val m = at("matches/$id"); if (!m.exists() || m.str("status") in listOf("completed", "cancelled")) throw Exception("Cannot cancel")
            val uids = ArrayList<String>()
            for (u in at("slots/$id").children.map { it.str("uid") }.distinct()) { val paid = at("user_matches/$u/$id/paid").value as? Number ?: continue
                if (paid.toDouble() > 0) { addBal(u, "deposit", paid.toDouble()); record(u, "Refund", paid.toDouble(), "Cancelled #$id") }; uids.add(u) }
            db.child("matches/$id/status").setValue("cancelled").await()
            pushNotify(uids, "Tournament cancelled", "Match #$id was cancelled. Entry fee refunded.", "cancelled"); return jo("refunded" to uids.size) }
        k.m("DELETE tournaments/(\\d+)")?.let { r -> if (at("slots/${r[1]}").exists()) throw Exception("Has players. Cancel it instead (refunds)."); db.child("matches/${r[1]}").removeValue().await(); return jo("ok" to true) }
        // users
        k.m("POST users/(.+)/ban")?.let { r -> db.child("users/${r[1]}").updateChildren(mapOf("status" to "banned", "banReason" to S("reason"))).await(); return jo("ok" to true) }
        k.m("POST users/(.+)/unban")?.let { r -> db.child("users/${r[1]}").updateChildren(mapOf("status" to "active", "banReason" to null)).await(); return jo("ok" to true) }
        k.m("POST users/(.+)/balance")?.let { r ->
            val uid = r[1]; val d = r2(S("deposit").toDoubleOrNull() ?: throw Exception("Invalid deposit")); val w = r2(S("winning").toDoubleOrNull() ?: throw Exception("Invalid winning")); if (d < 0 || w < 0) throw Exception("Cannot be negative")
            val u = at("users/$uid"); val diff = r2(d + w - u.num("deposit") - u.num("winning"))
            db.child("users/$uid").updateChildren(mapOf("deposit" to d, "winning" to w)).await()
            if (diff != 0.0) db.child("transactions/$uid").push().setValue(mapOf("type" to "Admin edit", "amount" to diff, "after" to r2(d + w), "note" to "Balance edited by admin", "at" to ServerValue.TIMESTAMP)).await()
            return jo("ok" to true) }
        k.m("POST users/(.+)/reset")?.let { r -> val em = at("users/${r[1]}/email").value?.toString() ?: throw Exception("User not found"); Fb.auth.sendPasswordResetEmail(em).await(); return jo("ok" to true) }
        k.m("POST users/(.+)/remove")?.let { r -> val uid = r[1]; val u = at("users/$uid"); if (!u.exists()) throw Exception("User not found")
            val up = HashMap<String, Any?>("users/$uid" to null, "players/$uid" to null, "photos/$uid" to null, "fcm_tokens/$uid" to null, "user_notifications/$uid" to null,
                "usernames/${u.str("username").lowercase().replace(" ", "_")}" to null, "phones/${u.str("phone")}" to null, "refcodes/${u.str("ref_code")}" to null)
            db.updateChildren(up).await(); return jo("ok" to true) }
        k.m("POST users/(.+)/adjust")?.let { r ->
            val uid = r[1]; val amt = r2(S("amount").toDoubleOrNull() ?: throw Exception("Invalid amount")); val note = S("note"); if (amt <= 0 || note.length < 3) throw Exception("Enter amount and a note")
            if (S("direction") == "debit") { val u = at("users/$uid"); val fromDep = minOf(u.num("deposit"), amt); val fromWin = r2(amt - fromDep)
                if (u.num("winning") + 0.0001 < fromWin) throw Exception("Insufficient balance")
                if (fromDep > 0) addBal(uid, "deposit", -fromDep); if (fromWin > 0) addBal(uid, "winning", -fromWin); record(uid, "Admin debit", -amt, note) }
            else { addBal(uid, "deposit", amt); record(uid, "Admin credit", amt, note) }
            return jo("ok" to true) }
        // money
        k.m("POST deposits/(.+)/approve")?.let { r -> if (!approveDeposit(r[1], false)) throw Exception("Not pending"); return jo("ok" to true) }
        k.m("POST deposits/(.+)/reject")?.let { r -> if (!claim(db.child("deposit_requests/${r[1]}/status"), "pending", "rejected")) throw Exception("Not pending"); return jo("ok" to true) }
        k.m("POST withdrawals/(.+)/paid")?.let { r -> val w = at("withdraw_requests/${r[1]}"); if (!claim(db.child("withdraw_requests/${r[1]}/status"), "pending", "paid")) throw Exception("Not pending")
            pushNotify(listOf(w.str("uid")), "Withdrawal paid", "৳${m2(w.num("amount"))} sent to ${w.str("number")}.", "withdraw"); return jo("ok" to true) }
        k.m("POST withdrawals/(.+)/reject")?.let { r -> val w = at("withdraw_requests/${r[1]}"); if (!claim(db.child("withdraw_requests/${r[1]}/status"), "pending", "rejected")) throw Exception("Not pending")
            addBal(w.str("uid"), "winning", w.num("amount")); record(w.str("uid"), "Withdraw refund", w.num("amount"), "Rejected")
            pushNotify(listOf(w.str("uid")), "Withdrawal rejected", "Your amount was returned to the wallet.", "withdraw"); return jo("ok" to true) }
        throw Exception("Unknown action: $k")
    }
    private fun startMs(s: String): Long = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).parse(s)?.time ?: throw Exception("Invalid date")
}
