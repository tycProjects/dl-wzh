package com.droidstore.app.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.droidstore.app.data.Api
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Уведомления: канал, получение токена устройства и его сохранение в базе. */
object Push {
    const val CHANNEL_ID = "droidstore_updates"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL_ID, "Обновления и статусы", NotificationManager.IMPORTANCE_DEFAULT)
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    /** Показывает уведомление прямо на телефоне (без сервера). */
    fun showLocal(context: Context, title: String, body: String) {
        ensureChannel(context)
        val notification = androidx.core.app.NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(System.currentTimeMillis().toInt(), notification)
    }

    /**
     * Получает токен устройства и сохраняет его для текущего пользователя.
     * Если Firebase не инициализирован (например, сборка с другим именем пакета), просто пропускает.
     */
    fun registerToken(context: Context) {
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) return
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                scope.launch { runCatching { Api.saveToken(token) } }
            }
        }
    }
}
