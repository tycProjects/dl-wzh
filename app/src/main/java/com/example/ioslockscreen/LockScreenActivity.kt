package com.example.ioslockscreen

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.animation.ObjectAnimator
import android.widget.*
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LockScreenActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("lock", MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private var clock: TextView? = null
    private var dateView: TextView? = null
    private var root: LinearLayout? = null

    private val clockTicker = object : Runnable {
        override fun run() {
            val pattern = if (prefs.getBoolean("clock24", true)) "HH:mm" else "h:mm"
            clock?.text = SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
            dateView?.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
                .format(Date()).replaceFirstChar { it.uppercase() }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(58), dp(22), dp(18))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF243B59.toInt(), 0xFF111C31.toInt(), 0xFF52617A.toInt())
            )
        }
        root = page
        loadWallpaper(page)

        dateView = TextView(this).apply {
            textSize = 17f
            setTextColor(0xFFF4F7FF.toInt())
            gravity = Gravity.CENTER
            setShadowLayer(10f, 0f, 2f, 0x66000000)
        }
        page.addView(dateView)

        clock = TextView(this).apply {
            textSize = prefs.getInt("clockSize", 82).toFloat()
            typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
            setTextColor(clockColor())
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(22))
            setShadowLayer(18f, 0f, 3f, 0x55000000)
            letterSpacing = -0.035f
        }
        page.addView(clock)
        applyClockPosition()
        enableClockDragging()

        val notificationTitle = TextView(this).apply {
            text = "Уведомления"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.START
            setPadding(dp(4), dp(10), dp(4), dp(12))
        }
        page.addView(notificationTitle)

        val scroll = ScrollView(this).apply { clipToPadding = false }
        val cards = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val arr = try { JSONArray(prefs.getString("notifications", "[]")) } catch (_: Exception) { JSONArray() }
        if (arr.length() == 0) {
            cards.addView(notificationCard("Уведомления", "Новых уведомлений пока нет"))
        } else {
            for (i in 0 until arr.length()) {
                val n = arr.optJSONObject(i) ?: continue
                val app = n.optString("app", "Приложение")
                val title = n.optString("title", "")
                val body = n.optString("body", "")
                cards.addView(notificationCard(app, listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")))
            }
        }
        scroll.addView(cards)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        page.addView(TextView(this).apply {
            text = "Зажми экран для настройки  ·  Проведи вверх, чтобы закрыть"
            textSize = 12f
            setTextColor(0xDDEEF2FF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        })

        enableLongPress(page)
        setContentView(page)
        handler.post(clockTicker)
        animateIn(page)
    }

    private fun enableLongPress(view: View) {
        view.isLongClickable = true
        view.setOnLongClickListener {
            it.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            showEditor()
            true
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) enableLongPress(view.getChildAt(i))
        }
    }

    private fun animateIn(page: View) {
        page.alpha = 0f
        page.scaleX = 1.025f
        page.scaleY = 1.025f
        page.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(520)
            .setInterpolator(AccelerateDecelerateInterpolator()).start()
    }

    private fun showEditor() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(8), dp(22), dp(4))
        }
        content.addView(TextView(this).apply {
            text = "Настройка экрана"
            textSize = 21f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, 0, 0, dp(10))
        })
        content.addView(TextView(this).apply {
            text = "Размер часов"
            textSize = 14f
            setTextColor(0xFFE7ECF5.toInt())
        })
        val sizeLabel = TextView(this).apply {
            text = "${prefs.getInt("clockSize", 82)} sp"
            textSize = 13f
            setTextColor(0xFFB8C7DE.toInt())
        }
        content.addView(sizeLabel)
        val seek = SeekBar(this).apply {
            max = 60
            progress = (prefs.getInt("clockSize", 82) - 60).coerceIn(0, 60)
        }
        content.addView(seek)
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val size = 60 + progress
                sizeLabel.text = "$size sp"
                clock?.textSize = size.toFloat()
                prefs.edit().putInt("clockSize", size).apply()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })

        val colorButton = Button(this).apply {
            text = "Цвет часов: изменить"
            setOnClickListener {
                val next = if (prefs.getString("clockColor", "white") == "white") "blue" else "white"
                prefs.edit().putString("clockColor", next).apply()
                clock?.setTextColor(clockColor())
            }
        }
        content.addView(colorButton)
        content.addView(Button(this).apply {
            text = "Шрифт часов: ${fontLabel()}"
            setOnClickListener {
                val next = (prefs.getInt("clockFont", 0) + 1) % 4
                prefs.edit().putInt("clockFont", next).apply()
                applyClockFont()
                text = "Шрифт часов: ${fontLabel()}"
            }
        })
        content.addView(Button(this).apply {
            text = if (prefs.getBoolean("clock24", true)) "Формат времени: 24 часа" else "Формат времени: 12 часов"
            setOnClickListener {
                val next = !prefs.getBoolean("clock24", true)
                prefs.edit().putBoolean("clock24", next).apply()
                text = if (next) "Формат времени: 24 часа" else "Формат времени: 12 часов"
                clockTicker.run()
            }
        })
        content.addView(Button(this).apply {
            text = "Выбрать свои обои"
            setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(pick, 31)
            }
        })
        content.addView(Button(this).apply {
            text = "Сбросить размер часов"
            setOnClickListener {
                prefs.edit().putInt("clockSize", 82).apply()
                clock?.textSize = 82f
                seek.progress = 22
                sizeLabel.text = "82 sp"
            }
        })

        val dialog = AlertDialog.Builder(this)
            .setView(content)
            .setNegativeButton("Готово", null)
            .create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawable(GradientDrawable().apply {
                setColor(0xEE202A3A.toInt())
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), 0x66FFFFFF)
            })
        }
        dialog.show()
    }

    private fun fontLabel(): String = when (prefs.getInt("clockFont", 0)) {
        1 -> "Rounded"
        2 -> "Serif"
        3 -> "Light"
        else -> "System"
    }

    private fun applyClockFont() {
        val family = when (prefs.getInt("clockFont", 0)) {
            1 -> "sans-serif-rounded"
            2 -> "serif"
            3 -> "sans-serif-thin"
            else -> "sans-serif"
        }
        clock?.typeface = Typeface.create(family, Typeface.NORMAL)
    }

    private fun applyClockPosition() {
        clock?.translationX = prefs.getFloat("clockX", 0f)
        clock?.translationY = prefs.getFloat("clockY", 0f)
        applyClockFont()
    }

    // Перетаскивание часов пальцем; координаты сохраняются между запусками.
    private fun enableClockDragging() {
        var downX = 0f
        var downY = 0f
        var startX = 0f
        var startY = 0f
        var moved = false
        clock?.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = view.translationX
                    startY = view.translationY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > dp(5)) moved = true
                    if (moved) {
                        view.translationX = (startX + dx).coerceIn(-dp(120).toFloat(), dp(120).toFloat())
                        view.translationY = (startY + dy).coerceIn(-dp(260).toFloat(), dp(260).toFloat())
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        prefs.edit()
                            .putFloat("clockX", view.translationX)
                            .putFloat("clockY", view.translationY)
                            .apply()
                    }
                    true
                }
                else -> true
            }
        }
    }

    private fun clockColor(): Int =
        if (prefs.getString("clockColor", "white") == "blue") 0xFFBFD8FF.toInt() else Color.WHITE

    private fun loadWallpaper(target: LinearLayout) {
        val value = prefs.getString("wallpaper", null)
        if (value.isNullOrBlank()) return
        try {
            val uri = Uri.parse(value)
            val stream = contentResolver.openInputStream(uri) ?: return
            val bitmap = BitmapFactory.decodeStream(stream)
            stream.close()
            if (bitmap != null) {
                target.background = BitmapDrawable(resources, bitmap).apply {
                    gravity = Gravity.FILL
                    alpha = 245
                }
                target.foreground = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(0x4409162B, 0x2209162B, 0x9909162B.toInt())
                )
            }
        } catch (_: Exception) { }
    }

    private fun notificationCard(app: String, message: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(14), dp(17), dp(14))
        background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(0x66FFFFFF, 0x33FFFFFF, 0x55DDEAFF)
        ).apply {
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), 0x77FFFFFF)
        }
        elevation = dp(5).toFloat()
        addView(TextView(this@LockScreenActivity).apply {
            text = app
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(0xFFFFFFFF.toInt())
        })
        addView(TextView(this@LockScreenActivity).apply {
            text = message
            textSize = 15f
            setTextColor(0xFFF7F8FC.toInt())
            setPadding(0, dp(5), 0, 0)
        })
        alpha = 0f
        translationY = dp(14).toFloat()
        post {
            animate().alpha(1f).translationY(0f).setDuration(380)
                .setStartDelay(65L).start()
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 31 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("wallpaper", uri.toString()).apply()
                root?.let { loadWallpaper(it) }
                Toast.makeText(this, "Обои применены", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Не удалось открыть это изображение", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(clockTicker)
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
