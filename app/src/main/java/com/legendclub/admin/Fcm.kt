package com.legendclub.admin

import android.util.Base64
import com.legendclub.admin.data.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec

/** Sends push straight to FCM using the service-account key stored on THIS phone. No server needed. */
object Fcm {
    private var cached: Pair<String, Long>? = null
    fun hasKey() = Session.pushKey != null
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun accessToken(j: JSONObject): String {
        cached?.let { if (it.second > System.currentTimeMillis() + 60_000) return it.first }
        val now = System.currentTimeMillis() / 1000
        val head = b64("""{"alg":"RS256","typ":"JWT"}""".toByteArray())
        val claim = b64(JSONObject().put("iss", j.getString("client_email")).put("scope", "https://www.googleapis.com/auth/firebase.messaging")
            .put("aud", "https://oauth2.googleapis.com/token").put("iat", now).put("exp", now + 3600).toString().toByteArray())
        val pem = j.getString("private_key").replace("-----BEGIN PRIVATE KEY-----", "").replace("-----END PRIVATE KEY-----", "").replace("\\s".toRegex(), "")
        val key = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(Base64.decode(pem, Base64.DEFAULT)))
        val sig = Signature.getInstance("SHA256withRSA").apply { initSign(key); update("$head.$claim".toByteArray()) }.sign()
        val form = "grant_type=" + URLEncoder.encode("urn:ietf:params:oauth:grant-type:jwt-bearer", "UTF-8") + "&assertion=$head.$claim.${b64(sig)}"
        val c = URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 10000
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); c.outputStream.use { it.write(form.toByteArray()) }
        val r = JSONObject(c.inputStream.bufferedReader().readText())
        val t = r.getString("access_token"); cached = t to System.currentTimeMillis() + r.optLong("expires_in", 3000) * 1000
        return t
    }

    /** target = "topic" to "all_users"  or  "token" to <fcm token> */
    suspend fun send(target: Pair<String, String>, data: Map<String, String?>): Boolean = withContext(Dispatchers.IO) {
        val raw = Session.pushKey ?: return@withContext false
        try {
            val j = JSONObject(raw)
            val msg = JSONObject().put(target.first, target.second)
                .put("data", JSONObject().also { d -> data.forEach { (k, v) -> if (v != null) d.put(k, v) } })
                .put("android", JSONObject().put("priority", "HIGH").put("ttl", "86400s"))
            val c = URL("https://fcm.googleapis.com/v1/projects/${j.getString("project_id")}/messages:send").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 10000
            c.setRequestProperty("Authorization", "Bearer ${accessToken(j)}"); c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(JSONObject().put("message", msg).toString().toByteArray()) }
            c.responseCode == 200
        } catch (e: Exception) { false }
    }
}
