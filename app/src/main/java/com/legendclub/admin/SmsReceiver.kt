package com.legendclub.admin

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.provider.Telephony
import com.google.firebase.database.*
import com.legendclub.admin.data.Fb
import com.legendclub.admin.data.Repo
import com.legendclub.admin.data.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject

/** Reads ONLY SMS whose sender ID is exactly bKash or NAGAD. Anything else is ignored. */
object SmsForwarder {
    private val allowed = setOf("bkash", "nagad")
    fun isPayment(sender: String?) = sender?.trim()?.lowercase() in allowed
    suspend fun send(sender: String, text: String): Boolean = Repo.call { ingestSms(sender, text) }.isSuccess
    suspend fun flush() { for (p in Session.pendingSms.toList()) { val j = JSONObject(p); if (send(j.getString("s"), j.getString("t"))) Session.pendingSms = Session.pendingSms - p else break } }
}

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        Session.init(ctx)
        if (!Session.smsEnabled || Fb.auth.currentUser == null) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(i) ?: return
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        if (!SmsForwarder.isPayment(sender)) return
        val text = parts.joinToString("") { it.messageBody ?: "" }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { if (!SmsForwarder.send(sender, text)) Session.pendingSms = Session.pendingSms + JSONObject().put("s", sender).put("t", text).toString() else SmsForwarder.flush() }
            finally { pending.finish() }
        }
    }
}

/** Foreground service: watches new deposit requests and matches them with stored bKash/Nagad SMS, even when the app is closed.
 *  Android can still stop it (battery saver, force-stop). Open the app to re-run matching. */
class AutoDepositService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var q: Query? = null; private var l: ChildEventListener? = null
    override fun onBind(i: Intent?): IBinder? = null
    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        Session.init(this)
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("auto_deposit", "Auto deposit", NotificationManager.IMPORTANCE_LOW))
        val n = androidx.core.app.NotificationCompat.Builder(this, "auto_deposit").setSmallIcon(R.drawable.ic_stat_notify).setContentTitle("Auto deposit is on").setContentText("Matching bKash / Nagad payments").build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(7, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC) else startForeground(7, n)
        if (l == null && Fb.auth.currentUser != null) {
            scope.launch { SmsForwarder.flush(); Repo.api.autoMatch() }
            q = Fb.db.child("deposit_requests").orderByChild("status").equalTo("pending")
            l = object : ChildEventListener {
                override fun onChildAdded(s: DataSnapshot, p: String?) { scope.launch { try { Repo.api.autoMatch() } catch (_: Exception) {} } }
                override fun onChildChanged(s: DataSnapshot, p: String?) {}
                override fun onChildRemoved(s: DataSnapshot) {}
                override fun onChildMoved(s: DataSnapshot, p: String?) {}
                override fun onCancelled(e: DatabaseError) {}
            }
            q!!.addChildEventListener(l!!)
        }
        return START_STICKY
    }
    override fun onDestroy() { l?.let { q?.removeEventListener(it) }; scope.cancel(); super.onDestroy() }
    companion object {
        fun start(c: Context) { val i = Intent(c, AutoDepositService::class.java); if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i) }
        fun stop(c: Context) { c.stopService(Intent(c, AutoDepositService::class.java)) }
    }
}
