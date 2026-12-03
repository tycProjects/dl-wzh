package com.modwanz.wanzify.ui.splash

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.modwanz.wanzify.WanzifyApp
import com.modwanz.wanzify.databinding.ActivitySplashBinding
import com.modwanz.wanzify.ui.main.MainActivity
import com.modwanz.wanzify.ui.onboarding.OnboardingActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.ivLogo.alpha = 0f
        binding.ivLogo.scaleX = 0.8f
        binding.ivLogo.scaleY = 0.8f
        binding.ivLogo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(600).start()

        lifecycleScope.launch {
            delay(1300L)
            val app = application as WanzifyApp
            val next = if (app.prefs.isOnboardingDone) {
                Intent(this@SplashActivity, MainActivity::class.java)
            } else {
                Intent(this@SplashActivity, OnboardingActivity::class.java)
            }
            startActivity(next)
            finish()
        }
    }
}
