package com.example.dynamicisland

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Menerima notifikasi dari semua aplikasi dan meneruskannya ke Dynamic Island.
 * Pengguna harus mengaktifkan "Akses Notifikasi" untuk aplikasi ini di Setelan.
 */
class IslandNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Abaikan notifikasi milik aplikasi ini sendiri dan notifikasi yang sedang berjalan (ongoing)
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return
        if (!IslandOverlayService.isRunning) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        IslandOverlayService.push(this, title, text)
    }
}
