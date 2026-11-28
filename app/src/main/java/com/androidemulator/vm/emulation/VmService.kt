package com.androidemulator.vm.emulation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.androidemulator.vm.R

/**
 * Serviço em primeiro plano que manteria o processo QEMU vivo.
 * Atualmente apenas estrutura – o processo real de emulação deve ser
 * gerenciado aqui quando o módulo nativo estiver integrado.
 */
class VmService : Service() {

    companion object {
        const val CHANNEL_ID = "vm_runtime"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.androidemulator.vm.START"
        const val ACTION_STOP = "com.androidemulator.vm.STOP"
        const val EXTRA_VM_ID = "vm_id"
        const val EXTRA_VM_NAME = "vm_name"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val name = intent.getStringExtra(EXTRA_VM_NAME) ?: "VM"
                startForeground(NOTIFICATION_ID, createNotification(name))
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun createNotification(vmName: String): Notification {
        createChannel()
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Android emulator")
            .setContentText("Máquina virtual em execução: $vmName")
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setOngoing(true)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Runtime de máquinas virtuais",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}
