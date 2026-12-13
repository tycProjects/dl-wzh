package com.hoangsub.app.pipeline

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.hoangsub.app.HoangSubApp
import com.hoangsub.app.MainActivity
import com.hoangsub.app.R
import com.hoangsub.app.data.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Giữ tiến trình dịch video chạy khi người dùng chuyển ứng dụng hoặc tắt màn hình.
 * Mọi trạng thái thật nằm trong [PipelineController]; service chỉ hiển thị thông báo.
 */
class PipelineService : android.app.Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null
    private lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = (application as HoangSubApp).container
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val projectId = intent?.getStringExtra(EXTRA_PROJECT_ID)
        if (intent?.action == ACTION_CANCEL) {
            if (projectId != null) {
                val state = container.pipeline.current(projectId)
                    ?: PipelineState(projectId, PipelineStage.CANCELLED, 0, "Đã huỷ.")
                runCatching { startForeground(NOTIFICATION_ID, buildNotification(state, projectId, ongoing = false)) }
                container.pipeline.cancel(projectId)
            }
            stopSelf()
            return START_NOT_STICKY
        }
        if (projectId == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val state = container.pipeline.current(projectId)
            ?: PipelineState(projectId, PipelineStage.PREPARING, 0, "Đang chuẩn bị…")
        try {
            startForeground(NOTIFICATION_ID, buildNotification(state, projectId))
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        container.pipeline.start(projectId)
        observer?.cancel()
        observer = scope.launch {
            container.pipeline.state(projectId).collect { latest ->
                if (latest == null) return@collect
                if (latest.stage.terminal) {
                    finish(latest, projectId)
                    return@collect
                }
                try {
                    startForeground(NOTIFICATION_ID, buildNotification(latest, projectId))
                } catch (_: Exception) {
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun finish(state: PipelineState, projectId: String) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(false)
        }
        val finalNotification = buildNotification(state, projectId, ongoing = false)
        runCatching { manager.notify(NOTIFICATION_ID, finalNotification) }
        stopSelf()
    }

    private fun buildNotification(
        state: PipelineState,
        projectId: String,
        ongoing: Boolean = true,
    ): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_PROJECT_ID, projectId)
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            projectId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val cancelIntent = PendingIntent.getService(
            this,
            projectId.hashCode() + 7,
            Intent(this, PipelineService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_PROJECT_ID, projectId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val title = when (state.stage) {
            PipelineStage.DONE -> "Hoàn tất xử lý video"
            PipelineStage.FAILED -> "Xử lý video thất bại"
            PipelineStage.CANCELLED -> "Đã huỷ xử lý video"
            else -> state.stage.label
        }
        val text = state.error ?: state.message.ifBlank { "Đang xử lý…" }
        val builder = NotificationCompat.Builder(this, HoangSubApp.CHANNEL_PIPELINE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setShowWhen(false)

        if (ongoing && state.stage != PipelineStage.IDLE) {
            builder.setProgress(100, state.percent, state.percent <= 0)
        }
        if (state.stage == PipelineStage.DONE) {
            builder.setProgress(0, 0, false)
        }
        if (ongoing) {
            builder.addAction(0, "Huỷ", cancelIntent)
        }
        return builder.build()
    }

    override fun onDestroy() {
        observer?.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): android.os.IBinder? = null

    companion object {
        private const val EXTRA_PROJECT_ID = "project_id"
        private const val ACTION_CANCEL = "com.hoangsub.app.action.CANCEL_PIPELINE"
        private const val NOTIFICATION_ID = 4110

        fun start(context: Context, projectId: String) {
            val intent = Intent(context, PipelineService::class.java)
                .putExtra(EXTRA_PROJECT_ID, projectId)
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancel(context: Context, projectId: String) {
            val intent = Intent(context, PipelineService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_PROJECT_ID, projectId)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
