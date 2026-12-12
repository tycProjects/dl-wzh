package com.smartapk.editor.ui

import android.animation.ObjectAnimator
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.GridLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityHumanVerifyBinding

class HumanVerifyActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHumanVerifyBinding
    private var targetEmoji = "📱"
    private var selectedCorrect = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHumanVerifyBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ObjectAnimator.ofFloat(binding.tvVerifyCredits, "alpha", 0.55f, 1.0f).apply {
            duration = 1200; repeatCount = ObjectAnimator.INFINITE; repeatMode = ObjectAnimator.REVERSE; start()
        }

        setupPuzzle()
        binding.btnRefreshCaptcha.attachBounceClick { setupPuzzle() }
    }

    private fun setupPuzzle() {
        selectedCorrect = 0
        binding.tvCaptchaStatus.text = "تم اختيار 0 من 3"
        val targets = listOf("📱" to "الهاتف", "🔒" to "القفل", "⚙" to "الإعدادات")
        val chosen = targets.random()
        targetEmoji = chosen.first
        binding.tvCaptchaPrompt.text = "اختر 3 أيقونات (${chosen.second} $targetEmoji) للدخول:"

        val decoys = listOf("🌟", "🚀", "🎨", "📁", "🔑", "🛡")
        val gridItems = mutableListOf(targetEmoji, targetEmoji, targetEmoji)
        repeat(6) { gridItems.add(decoys.random()) }
        gridItems.shuffle()

        val density = resources.displayMetrics.density
        val boxPx = (56 * density).toInt() // Smaller, compact icon buttons

        binding.gridCaptcha.removeAllViews()
        gridItems.forEach { emoji ->
            val btn = Button(this).apply {
                text = emoji
                textSize = 20f
                setBackgroundColor(Color.parseColor("#FFF8E1")) // Soft yellow tint
                setPadding(0, 0, 0, 0)
                layoutParams = GridLayout.LayoutParams().apply {
                    width = boxPx
                    height = boxPx
                    setMargins(10, 10, 10, 10)
                }
                attachBounceClick {
                    if (emoji == targetEmoji) {
                        isEnabled = false
                        setBackgroundColor(Color.parseColor("#FDD835")) // Bright yellow on match
                        selectedCorrect++
                        binding.tvCaptchaStatus.text = "تم اختيار $selectedCorrect من 3"
                        if (selectedCorrect >= 3) {
                            Toast.makeText(this@HumanVerifyActivity, "تم التحقق بنجاح ✓", Toast.LENGTH_SHORT).show()
                            startActivity(Intent(this@HumanVerifyActivity, MainActivity::class.java))
                            finish()
                        }
                    } else {
                        setBackgroundColor(Color.parseColor("#E0E0E0")) // Gray feedback on wrong
                        Toast.makeText(this@HumanVerifyActivity, "اختيار خاطئ! حاول مرة أخرى", Toast.LENGTH_SHORT).show()
                        setupPuzzle()
                    }
                }
            }
            binding.gridCaptcha.addView(btn)
        }
    }
}
