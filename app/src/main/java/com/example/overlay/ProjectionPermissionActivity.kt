package com.example.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class ProjectionPermissionActivity : ComponentActivity() {

    private var triggerCaptureAfterGrant: Boolean = false

    private val projectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val serviceIntent = Intent(this, OverlayService::class.java).apply {
                action = OverlayService.ACTION_START_PROJECTION
                putExtra(OverlayService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(OverlayService.EXTRA_RESULT_DATA, data)
                putExtra(OverlayService.EXTRA_TRIGGER_CAPTURE, triggerCaptureAfterGrant)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            OverlayStateHolder.setStatusBannerMessage(null)
        } else {
            OverlayStateHolder.setStatusBannerMessage(
                "Izin tangkap layar dibatalkan. Berikan izin agar LayarAI dapat membaca layar."
            )
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        triggerCaptureAfterGrant =
            intent.getBooleanExtra(EXTRA_TRIGGER_CAPTURE, false)

        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projectionLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    companion object {
        const val EXTRA_TRIGGER_CAPTURE = "extra_trigger_capture"

        fun createIntent(context: Context, triggerCaptureAfterGrant: Boolean): Intent =
            Intent(context, ProjectionPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(EXTRA_TRIGGER_CAPTURE, triggerCaptureAfterGrant)
            }
    }
}
