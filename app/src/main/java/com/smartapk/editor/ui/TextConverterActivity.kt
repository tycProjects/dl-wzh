package com.smartapk.editor.ui
import android.os.Bundle; import android.util.Base64; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityTextConverterBinding; import java.security.MessageDigest
class TextConverterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityTextConverterBinding.inflate(layoutInflater); setContentView(b.root)
        b.btnBase64Encode.setOnClickListener { b.tvTextOutput.text = Base64.encodeToString(b.etTextInput.text.toString().toByteArray(), Base64.NO_WRAP) }
        b.btnBase64Decode.setOnClickListener { b.tvTextOutput.text = runCatching { String(Base64.decode(b.etTextInput.text.toString(), Base64.DEFAULT)) }.getOrElse { "نص غير صالح" } }
        b.btnToHex.setOnClickListener { b.tvTextOutput.text = b.etTextInput.text.toString().toByteArray().joinToString(" ") { "%02X".format(it) } }
        b.btnSha256.setOnClickListener { b.tvTextOutput.text = MessageDigest.getInstance("SHA-256").digest(b.etTextInput.text.toString().toByteArray()).joinToString("") { "%02x".format(it) } }
    }
}
