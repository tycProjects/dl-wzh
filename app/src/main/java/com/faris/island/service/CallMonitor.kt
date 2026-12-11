package com.faris.island.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.faris.island.core.IslandActivity
import com.faris.island.core.IslandBus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/** Izin yang dibutuhkan agar status, nomor, nama, dan jawab/tolak panggilan berfungsi. */
val CALL_PERMISSIONS: Array<String> = arrayOf(
    Manifest.permission.READ_PHONE_STATE,
    Manifest.permission.READ_CALL_LOG,
    Manifest.permission.READ_CONTACTS,
    Manifest.permission.ANSWER_PHONE_CALLS,
)

/**
 * Status panggilan dibaca dari broadcast status telepon (RINGING -> OFFHOOK -> IDLE), bukan dari
 * notifikasi. Banyak dialer (Xiaomi, Samsung) menampilkan panggilan masuk di jendelanya sendiri tanpa
 * notifikasi, jadi notifikasi tidak bisa diandalkan. Logika ini dipindahkan dari Dynamic Island.
 *
 * Satu sumber kebenaran: notifikasi panggilan tetap di-skip di WhatsAppNotificationListener,
 * sehingga panggilan tidak tampil dua kali.
 */
class CallMonitor(private val context: Context, private val scope: CoroutineScope) {
    private var lastState: String? = null
    private var number: String? = null
    private var lastCall: IslandActivity.Call? = null
    private var lookupJob: Job? = null
    private var connectedAt = 0L

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) = handle(intent)
    }

    fun start() {
        ContextCompat.registerReceiver(
            context, receiver, IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
        finish()
    }

    private fun handle(intent: Intent) {
        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        // Nomor hanya datang dengan izin READ_CALL_LOG, dan bisa datang di pesan kedua.
        @Suppress("DEPRECATION")
        val num = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        if (!num.isNullOrBlank()) number = num
        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                connectedAt = 0L
                publish(ringing = true)
            }
            // Diangkat (dari RINGING) atau panggilan keluar (langsung OFFHOOK): sama-sama "berlangsung".
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                if (lastState != TelephonyManager.EXTRA_STATE_OFFHOOK) connectedAt = System.currentTimeMillis()
                publish(ringing = false)
            }
            TelephonyManager.EXTRA_STATE_IDLE -> finish()
        }
        lastState = state
    }

    private fun publish(ringing: Boolean) {
        val num = number
        val call = IslandActivity.Call(
            id = KEY,
            callerName = num?.let(::format) ?: "Tidak dikenal",
            subtitle = "",
            isIncoming = ringing,
            connectedAt = connectedAt,
        )
        lastCall = call
        IslandBus.pushActivity(call)

        // Nama dan foto dari kontak, ditempelkan begitu ketemu. Tidak menunda tampilan awal.
        lookupJob?.cancel()
        if (num != null && granted(Manifest.permission.READ_CONTACTS)) {
            lookupJob = scope.launch {
                val contact = withContext(Dispatchers.IO) { lookup(num) } ?: return@launch
                val cur = lastCall ?: return@launch
                if (cur.id != KEY) return@launch
                val updated = cur.copy(callerName = contact.first, avatar = contact.second ?: cur.avatar)
                lastCall = updated
                IslandBus.pushActivity(updated)
            }
        }
    }

    private fun finish() {
        lookupJob?.cancel()
        number = null
        connectedAt = 0L
        if (lastCall == null) return
        lastCall = null
        IslandBus.endCall()
    }

    private fun lookup(num: String): Pair<String, android.graphics.Bitmap?>? = runCatching {
        val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(num))
        val cols = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI)
        context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
            if (!c.moveToFirst()) return@use null
            val name = c.getString(0) ?: return@use null
            val photo = c.getString(1)?.let { p ->
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(p))?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
            name to photo
        }
    }.getOrNull()

    private fun format(num: String): String =
        PhoneNumberUtils.formatNumber(num, Locale.getDefault().country) ?: num

    private fun granted(p: String) =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val KEY = "telephony"
    }
}
