package com.example.ioslockscreen

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject

class NotificationReader : NotificationListenerService() {
    override fun onListenerConnected() = refresh()
    override fun onNotificationPosted(sbn: StatusBarNotification) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification) = refresh()

    private fun refresh() {
        val records = activeNotifications
            ?.filter { !it.isOngoing }
            ?.sortedByDescending { it.postTime }
            ?.take(10)
            ?.mapNotNull { sbn ->
                val ex = sbn.notification.extras
                val title = ex.getCharSequence("android.title")?.toString().orEmpty()
                val body = ex.getCharSequence("android.text")?.toString().orEmpty()
                val app = try {
                    packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(sbn.packageName, 0)
                    ).toString()
                } catch (_: Exception) { sbn.packageName }
                if (title.isBlank() && body.isBlank()) null
                else JSONObject().apply {
                    put("package", sbn.packageName)
                    put("app", app)
                    put("title", title)
                    put("body", body)
                    put("time", sbn.postTime)
                }
            } ?: emptyList()
        val array = JSONArray()
        records.forEach { array.put(it) }
        getSharedPreferences("lock", MODE_PRIVATE).edit().putString("notifications", array.toString()).apply()
    }
}
