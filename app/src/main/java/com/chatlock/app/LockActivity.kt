package com.chatlock.app

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.chatlock.app.UiKit.dp

class LockActivity : AppCompatActivity() {

    private var chat = ""
    private var unlockedOk = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        chat = intent.getStringExtra("chat") ?: ""
        val pad = dp(this, 24)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad); setBackgroundColor(UiKit.BG)
        }
        root.addView(UiKit.text(this, "🔒", 64f).apply { gravity = Gravity.CENTER })
        root.addView(UiKit.text(this, "Your Chat is Locked", 26f, UiKit.GREEN, true).apply { gravity = Gravity.CENTER })
        root.addView(UiKit.text(this, "Fingerprint ya password se unlock karein", 14f).apply { gravity = Gravity.CENTER; setPadding(0, pad / 2, 0, pad) })

        val wide = { LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(this@LockActivity, 10) } }

        root.addView(UiKit.button(this, "Scan Fingerprint").apply { setOnClickListener { showBiometric() } }, wide())
        val pw = UiKit.input(this, "Password").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        root.addView(pw, wide())
        root.addView(UiKit.button(this, "Use Password", false).apply {
            setOnClickListener {
                if (Store.checkPassword(this@LockActivity, pw.text.toString())) success()
                else { pw.setText(""); pw.error = "Ghalat password" }
            }
        }, wide())
        setContentView(root)
        showBiometric()
    }

    private fun showBiometric() {
        val can = BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) return
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = success()
            })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Chat Unlock")
                .setSubtitle("Fingerprint scan karein")
                .setNegativeButtonText("Use Password")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
        )
    }

    private fun success() {
        unlockedOk = true
        ChatLockService.unlocked.add(chat)
        finish()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { goHome(); finish() }

    override fun onDestroy() {
        ChatLockService.showing = false
        if (!unlockedOk) goHome()
        super.onDestroy()
    }
}
