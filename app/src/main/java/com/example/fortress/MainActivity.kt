package com.example.fortress

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.security.MessageDigest
import java.text.NumberFormat
import java.util.Locale

class MainActivity : Activity() {
    companion object {
        init {
            System.loadLibrary("native-lib")
        }
    }

    private external fun nativeSecurityCheck(signatureSha256: String): Boolean

    private var points = 0
    private var colorButtonUnlocked = false
    private var cycleIndex = 0
    private lateinit var pointsLabel: TextView
    private lateinit var mainButton: Button
    private lateinit var colorButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // A missing certificate or any native security failure is fail-closed.
        if (!nativeSecurityCheck(readSigningCertificateSha256())) {
            nativeKillProcess()
            return
        }

        buildGameUi()
    }

    /** Called from native C++ immediately when a security check fails. */
    fun nativeKillProcess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            finishAndRemoveTask()
        } else {
            finish()
        }
        System.exit(0)
    }

    private fun readSigningCertificateSha256(): String {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    packageName,
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(
                    packageName,
                    android.content.pm.PackageManager.GET_SIGNATURES
                )
            }

            val certificateBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.signatures?.firstOrNull()?.toByteArray()
            } ?: return ""

            val digest = MessageDigest.getInstance("SHA-256").digest(certificateBytes)
            digest.joinToString(separator = "") { byte -> "%02X".format(byte) }
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildGameUi() {
        window.statusBarColor = Color.rgb(20, 32, 55)
        window.navigationBarColor = Color.rgb(20, 32, 55)
        window.decorView.layoutDirection = ViewGroup.LAYOUT_DIRECTION_RTL

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(32), dp(28), dp(32))
            setBackgroundColor(Color.rgb(245, 247, 251))
            layoutDirection = ViewGroup.LAYOUT_DIRECTION_RTL
        }

        val title = TextView(this).apply {
            text = "حصن Fortress"
            textSize = 28f
            setTextColor(Color.rgb(20, 32, 55))
            gravity = Gravity.CENTER
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(title, matchWrap())

        pointsLabel = TextView(this).apply {
            textSize = 24f
            setTextColor(Color.rgb(55, 65, 81))
            gravity = Gravity.CENTER
            setPadding(0, dp(28), 0, dp(24))
            updatePointsLabel()
        }
        root.addView(pointsLabel, matchWrap())

        mainButton = Button(this).apply {
            text = "انقر لكسب نقطة"
            textSize = 18f
            isAllCaps = false
            setTextColor(Color.WHITE)
            backgroundTintList = ColorStateList.valueOf(Color.rgb(35, 95, 180))
            setOnClickListener {
                points += 1
                updatePointsLabel()
                unlockColorIfNeeded()
            }
        }
        root.addView(mainButton, matchWidth(dp(58)))

        colorButton = Button(this).apply {
            text = "غيّر لون الزر — يتاح عند ٥ نقاط"
            textSize = 15f
            isAllCaps = false
            isEnabled = false
            setOnClickListener {
                if (points >= 10) {
                    val colors = intArrayOf(Color.BLUE, Color.RED, Color.GREEN)
                    val names = arrayOf("أزرق", "أحمر", "أخضر")
                    mainButton.backgroundTintList = ColorStateList.valueOf(colors[cycleIndex])
                    text = "تغيير اللون (${names[cycleIndex]})"
                    cycleIndex = (cycleIndex + 1) % colors.size
                } else {
                    text = "اجمع ١٠ نقاط لتدوير الألوان"
                }
            }
        }
        val colorParams = matchWidth(dp(58)).apply { topMargin = dp(16) }
        root.addView(colorButton, colorParams)

        val hint = TextView(this).apply {
            text = "عند ٥ نقاط يُفتح زر اللون ويصبح الزر أحمر. عند ١٠ نقاط يبدأ تدوير الألوان."
            textSize = 14f
            setTextColor(Color.rgb(107, 114, 128))
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        }
        root.addView(hint, matchWrap())

        setContentView(root)
    }

    private fun unlockColorIfNeeded() {
        if (!colorButtonUnlocked && points >= 5) {
            colorButtonUnlocked = true
            colorButton.isEnabled = true
            mainButton.backgroundTintList = ColorStateList.valueOf(Color.RED)
            colorButton.text = "غيّر اللون (التدوير عند ١٠ نقاط)"
        }
    }

    private fun updatePointsLabel() {
        if (::pointsLabel.isInitialized) {
            val localizedPoints = NumberFormat.getIntegerInstance(Locale("ar")).format(points)
            pointsLabel.text = "النقاط: $localizedPoints"
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun matchWidth(height: Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        height
    )
}
