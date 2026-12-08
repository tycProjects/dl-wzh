package com.tournament.user.push

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.tournament.user.App
import com.tournament.user.MainActivity
import com.tournament.user.R
import com.tournament.user.data.Repo
import com.tournament.user.data.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

object Push {
    const val TOPIC = "all_users"
    /** Call after login and on app start. */
    fun sync() {
        if (!Session.loggedIn.value) return
        try {
            FirebaseMessaging.getInstance().subscribeToTopic(TOPIC)
            FirebaseMessaging.getInstance().token.addOnSuccessListener { t ->
                Session.fcm = t
                CoroutineScope(Dispatchers.IO).launch { Repo.call { registerDevice(mapOf("token" to t)) } }
            }
        } catch (_: Exception) { /* Firebase not configured (no google-services.json) */ }
    }
    fun logout() {
        val t = Session.fcm
        try { FirebaseMessaging.getInstance().unsubscribeFromTopic(TOPIC) } catch (_: Exception) {}
        if (t != null) CoroutineScope(Dispatchers.IO).launch { Repo.call { unregisterDevice(mapOf("token" to t)) } }
    }
}

class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        Session.init(this); Session.fcm = token
        if (Session.token != null) CoroutineScope(Dispatchers.IO).launch { Repo.call { registerDevice(mapOf("token" to token)) } }
    }

    override fun onMessageReceived(m: RemoteMessage) {
        val d = m.data; val nid = d["nid"] ?: return
        val sp = getSharedPreferences("nids", Context.MODE_PRIVATE)
        val seen = sp.getString("list", "")!!.split(",").filter { it.isNotEmpty() }
        if (nid in seen) return                                           // de-duplication
        sp.edit().putString("list", (seen + nid).takeLast(100).joinToString(",")).apply()

        val link = d["link"]?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val intent = if (link != null) Intent(Intent.ACTION_VIEW, Uri.parse(link)) else Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(this, nid.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = d["title"] ?: getString(R.string.app_name); val body = d["body"] ?: ""
        val nb = NotificationCompat.Builder(this, App.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_notify).setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true).setContentIntent(pi).setPriority(NotificationCompat.PRIORITY_HIGH)
        d["imageUrl"]?.let { url -> download(url)?.let { bmp ->
            nb.setLargeIcon(bmp)
            nb.setStyle(NotificationCompat.BigPictureStyle().bigPicture(bmp).bigLargeIcon(null as Bitmap?).setSummaryText(body))
        } }
        try { NotificationManagerCompat.from(this).notify(nid.hashCode(), nb.build()) } catch (_: SecurityException) { /* permission denied */ }
    }

    private fun download(url: String): Bitmap? = try {
        (URL(url).openConnection() as HttpURLConnection).run { connectTimeout = 8000; readTimeout = 8000; BitmapFactory.decodeStream(inputStream) }
    } catch (_: Exception) { null }
}
