package com.legendclub.admin.data

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.*
import com.google.firebase.database.DatabaseException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object Session {
    private lateinit var sp: android.content.SharedPreferences
    private val _in = MutableStateFlow(false)
    val loggedIn: StateFlow<Boolean> = _in
    fun init(c: Context) {
        if (::sp.isInitialized) return
        sp = c.applicationContext.getSharedPreferences("admin_session", Context.MODE_PRIVATE)
        val a = FirebaseAuth.getInstance(); _in.value = a.currentUser != null
        a.addAuthStateListener { _in.value = it.currentUser != null }
    }
    fun logout() = FirebaseAuth.getInstance().signOut()
    var role: String get() = "superadmin"; set(_) {}
    val isSuper get() = true
    var smsEnabled: Boolean get() = sp.getBoolean("sms", false); set(v) { sp.edit().putBoolean("sms", v).apply() }
    var pendingSms: Set<String> get() = sp.getStringSet("pending", emptySet())!!; set(v) { sp.edit().putStringSet("pending", v).apply() }
    /** Firebase service-account JSON for sending push. Lives only on this phone (never in the APK / repo). */
    var pushKey: String? get() = sp.getString("pushkey", null); set(v) { sp.edit().apply { if (v == null) remove("pushkey") else putString("pushkey", v) }.apply() }
    var lockUntil: Long get() = sp.getLong("lock", 0); set(v) { sp.edit().putLong("lock", v).apply() }
    var fails: Int get() = sp.getInt("fails", 0); set(v) { sp.edit().putInt("fails", v).apply() }
}

object Repo {
    val api: AdminApi by lazy { AdminApi() }
    suspend fun call(block: suspend AdminApi.() -> JsonObject): Result<JsonObject> = try { Result.success(api.block()) } catch (e: Throwable) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        Result.failure(Exception(when (e) {
            is FirebaseNetworkException -> "No internet connection"
            is DatabaseException -> "Database error: ${e.message}"
            else -> if (e.message?.contains("Permission denied", true) == true) "Not allowed (database rules / not an admin)" else e.message ?: "Error"
        }))
    }
}

fun JsonObject.str(k: String): String = get(k)?.takeIf { !it.isJsonNull }?.asString ?: ""
fun JsonObject.int(k: String): Int = str(k).toDoubleOrNull()?.toInt() ?: 0
fun JsonObject.obj(k: String): JsonObject = get(k)?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
fun JsonObject.arr(k: String): List<JsonObject> = get(k)?.takeIf { it.isJsonArray }?.asJsonArray?.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject } ?: emptyList()
fun jo(vararg p: Pair<String, Any?>): JsonObject {
    val o = JsonObject()
    p.forEach { (k, v) -> when (v) { null -> o.add(k, JsonNull.INSTANCE); is String -> o.addProperty(k, v); is Number -> o.addProperty(k, v); is Boolean -> o.addProperty(k, v); is JsonElement -> o.add(k, v); else -> o.addProperty(k, v.toString()) } }
    return o
}
fun ja(l: List<JsonObject>): JsonArray = JsonArray().also { a -> l.forEach { a.add(it) } }
