package com.example.simplekeyboard

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.Slider

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val heightValue = findViewById<TextView>(R.id.heightValue)
        val heightSlider = findViewById<Slider>(R.id.heightSlider)
        val resetButton = findViewById<MaterialButton>(R.id.resetButton)

        val current = KeyboardPrefs.getHeightDp(this)
        heightSlider.value = current.toFloat()
        heightValue.text = getString(R.string.height_value, current)

        heightSlider.addOnChangeListener { _, value, fromUser ->
            val heightDp = value.toInt()
            heightValue.text = getString(R.string.height_value, heightDp)
            if (fromUser) KeyboardPrefs.setHeightDp(this, heightDp)
        }

        resetButton.setOnClickListener {
            KeyboardPrefs.setHeightDp(this, KeyboardPrefs.DEFAULT_HEIGHT_DP)
            heightSlider.value = KeyboardPrefs.DEFAULT_HEIGHT_DP.toFloat()
        }
    }
}
