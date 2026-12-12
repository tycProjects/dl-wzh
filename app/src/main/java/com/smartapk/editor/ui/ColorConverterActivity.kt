package com.smartapk.editor.ui
import android.graphics.Color; import android.os.Bundle; import android.widget.Toast; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityColorConverterBinding
class ColorConverterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityColorConverterBinding.inflate(layoutInflater); setContentView(b.root)
        b.btnConvertColor.setOnClickListener {
            try {
                val c = Color.parseColor(b.etHexInput.text.toString().trim()); b.viewColorPreview.setBackgroundColor(c)
                b.tvColorResult.text = "HEX: #${Integer.toHexString(c).uppercase()}\nARGB: (${Color.alpha(c)}, ${Color.red(c)}, ${Color.green(c)}, ${Color.blue(c)})"
            } catch (_: Exception) { Toast.makeText(this, "صيغة غير صحيحة", Toast.LENGTH_SHORT).show() }
        }
    }
}
