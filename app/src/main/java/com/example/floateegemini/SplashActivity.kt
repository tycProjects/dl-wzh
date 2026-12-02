package com.example.floateegemini

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.VideoView
import androidx.appcompat.app.AppCompatActivity

class SplashActivity : AppCompatActivity() {

    private var hasNavigated = false
    private val handler = Handler(Looper.getMainLooper())
    private var progressValue = 10

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val videoView = findViewById<VideoView>(R.id.splashVideoView)
        val btnSkip = findViewById<Button>(R.id.btnSkipSplash)
        val progressBar = findViewById<ProgressBar>(R.id.splashProgressBar)
        val tvStatus = findViewById<TextView>(R.id.tvLoadingStatus)

        btnSkip.setOnClickListener {
            pindahKeMainActivity()
        }

        val progressRunnable = object : Runnable {
            override fun run() {
                if (hasNavigated) return
                progressValue = (progressValue + 2).coerceAtMost(100)
                progressBar.progress = progressValue
                tvStatus.text = when {
                    progressValue < 35 -> "Memuat antarmuka awan biru..."
                    progressValue < 70 -> "Menyiapkan pemindai layar pintar..."
                    progressValue < 95 -> "Menghubungkan asisten Gemini AI..."
                    else -> "Siap digunakan!"
                }
                if (progressValue < 100) {
                    handler.postDelayed(this, 110L)
                }
            }
        }
        handler.post(progressRunnable)

        try {
            val videoUri = Uri.parse("android.resource://${packageName}/${R.raw.splash_video}")
            videoView.setVideoURI(videoUri)
            videoView.setOnPreparedListener { mp ->
                mp.isLooping = false
                if (videoView.width > 0 && videoView.height > 0 && mp.videoWidth > 0 && mp.videoHeight > 0) {
                    val videoRatio = mp.videoWidth.toFloat() / mp.videoHeight.toFloat()
                    val screenRatio = videoView.width.toFloat() / videoView.height.toFloat()
                    val scaleX = videoRatio / screenRatio
                    if (scaleX >= 1f) {
                        videoView.scaleX = scaleX
                    } else {
                        videoView.scaleY = 1f / scaleX
                    }
                }
                videoView.start()
            }
            videoView.setOnCompletionListener {
                pindahKeMainActivity()
            }
            videoView.setOnErrorListener { _, _, _ ->
                pindahKeMainActivity()
                true
            }
            handler.postDelayed({ pindahKeMainActivity() }, 6000L)
        } catch (e: Exception) {
            pindahKeMainActivity()
        }
    }

    private fun pindahKeMainActivity() {
        if (hasNavigated) return
        hasNavigated = true
        handler.removeCallbacksAndMessages(null)
        startActivity(Intent(this, MainActivity::class.java))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }
}
