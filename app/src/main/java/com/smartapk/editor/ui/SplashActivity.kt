package com.smartapk.editor.ui

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.Intent
import android.os.Bundle
import android.os.CountDownTimer
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val pulse = ObjectAnimator.ofPropertyValuesHolder(
            binding.ivSplashIcon,
            PropertyValuesHolder.ofFloat("scaleX", 0.92f, 1.08f),
            PropertyValuesHolder.ofFloat("scaleY", 0.92f, 1.08f)
        ).apply {
            duration = 950
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
        }
        pulse.start()

        binding.tvSplashDev.alpha = 0f
        binding.tvSplashDev.animate().alpha(1f).translationYBy(-10f).setDuration(900).start()
        binding.tvSplashSubtitle.alpha = 0f
        binding.tvSplashSubtitle.animate().alpha(1f).setStartDelay(350).setDuration(900).start()

        val totalMs = 10_000L
        timer = object : CountDownTimer(totalMs, 100) {
            override fun onTick(millisUntilFinished: Long) {
                val pct = (((totalMs - millisUntilFinished) * 100) / totalMs).toInt()
                binding.pbSplashProgress.progress = pct
                val secs = (millisUntilFinished / 1000L) + 1
                binding.tvSplashCountdown.text = "جاري فتح الصفحة الرئيسية... $secs ثانية"
            }

            override fun onFinish() {
                binding.pbSplashProgress.progress = 100
                startActivity(Intent(this@SplashActivity, MainActivity::class.java))
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                finish()
            }
        }.start()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }
}
