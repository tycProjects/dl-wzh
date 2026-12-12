package com.smartapk.editor.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.smartapk.editor.R
import java.io.File

object BuildNotificationHelper {
    private const val CHANNEL_ID = "smart_apk_build_channel"
    private const val NOTIF_ID = 7001

    private fun ensureChannel(context: Context): NotificationManager {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "تقدم التجميع والتثبيت",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار مستمر لمتابعة تجميع وتثبيت حزم APK"
            }
            nm.createNotificationChannel(ch)
        }
        return nm
    }

    fun showProgress(context: Context, title: String, message: String, progress: Int) {
        val nm = ensureChannel(context)
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lightbulb)
            .setContentTitle(title)
            .setContentText("$message ($progress%)")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress.coerceIn(0, 100), false)
            .build()
        nm.notify(NOTIF_ID, notif)
    }

    fun showCompleted(context: Context, title: String, message: String, apkFile: File? = null) {
        val nm = ensureChannel(context)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_lightbulb)
            .setContentTitle(title)
            .setContentText(message)
            .setOngoing(false)
            .setAutoCancel(true)
            .setProgress(0, 0, false)

        if (apkFile != null && apkFile.exists()) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pi = PendingIntent.getActivity(
                context, 0, installIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.setContentIntent(pi)
        }
        nm.notify(NOTIF_ID, builder.build())
    }
}
