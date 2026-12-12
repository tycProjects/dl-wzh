package com.smartapk.editor.ui

import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.databinding.ActivityDeveloperBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

class DeveloperSectionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeveloperBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeveloperBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Animated pulse effect on developer image
        ObjectAnimator.ofFloat(binding.ivDevProfile, "scaleX", 0.94f, 1.06f).apply {
            duration = 1200; repeatCount = ObjectAnimator.INFINITE; repeatMode = ObjectAnimator.REVERSE; start()
        }
        ObjectAnimator.ofFloat(binding.ivDevProfile, "scaleY", 0.94f, 1.06f).apply {
            duration = 1200; repeatCount = ObjectAnimator.INFINITE; repeatMode = ObjectAnimator.REVERSE; start()
        }

        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { URL("https://i.ibb.co/q3z26DWm/image.png").openStream().use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
            if (bmp != null) binding.ivDevProfile.setImageBitmap(bmp)
        }

        val buttons = listOf(binding.btnDevWa, binding.btnDevWaChannel, binding.btnDevTg1, binding.btnDevTg2, binding.btnDevTg3, binding.btnDevTg4)
        buttons.forEachIndexed { idx, btn ->
            btn.alpha = 0f
            btn.translationY = 40f
            btn.animate().alpha(1f).translationY(0f).setStartDelay(idx * 90L).setDuration(350).start()
        }

        binding.btnDevWa.setOnClickListener { openUrl("https://wa.me/967771620853") }
        binding.btnDevWaChannel.setOnClickListener { openUrl("https://whatsapp.com/channel/0029VbDPwPz3GJP3uEUAOf17") }
        binding.btnDevTg1.setOnClickListener { openUrl("https://t.me/W_78_22") }
        binding.btnDevTg2.setOnClickListener { openUrl("https://t.me/W_78_23") }
        binding.btnDevTg3.setOnClickListener { openUrl("https://t.me/ZCQ2_g") }
        binding.btnDevTg4.setOnClickListener { openUrl("https://t.me/ABO_SB") }
    }

    private fun openUrl(url: String) = startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}
