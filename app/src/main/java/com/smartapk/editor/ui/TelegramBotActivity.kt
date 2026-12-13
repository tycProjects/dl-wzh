package com.smartapk.editor.ui

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.core.ApkProcessor
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.databinding.ActivityTelegramBotBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class TelegramBotActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTelegramBotBinding

    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val chatId = binding.etTgChatId.text.toString().trim()
            val token = binding.etTgBotToken.text.toString().trim()
            val src = File(cacheDir, "tg_src_${System.currentTimeMillis()}.apk")
            contentResolver.openInputStream(uri)?.use { i -> src.outputStream().use { o -> i.copyTo(o) } }
            val unsigned = File(cacheDir, "tg_u_${System.currentTimeMillis()}.apk")
            val outDir = File(filesDir, "projects").apply { mkdirs() }
            val signed = File(outDir, "tg_linked_${System.currentTimeMillis()}.apk")
            val cfg = ('{"chatId":"' + chatId + '","botToken":"' + token + '","developer":"أبي المقداد الخوخي"}').toByteArray()
            ApkProcessor.rebuildApk(src, unsigned, emptyMap(), null, mapOf("assets/telegram_config.json" to cfg))
            ApkSignerHelper.signApkWithDebugKey(this, unsigned, signed)
            unsigned.delete()
            binding.tvTgStatus.text = "تم تضمين إعدادات البوت وحفظ الحزمة ✓:\n${signed.absolutePath}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTelegramBotBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnTestAndLinkTg.attachBounceClick {
            val chatId = binding.etTgChatId.text.toString().trim()
            val token = binding.etTgBotToken.text.toString().trim()
            if (chatId.isEmpty() || token.isEmpty()) {
                Toast.makeText(this, "أدخل الايدي وتوكن البوت أولاً", Toast.LENGTH_SHORT).show()
                return@attachBounceClick
            }
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) { sendTelegramNotification(token, chatId) }
                binding.tvTgStatus.text = if (ok) "تم إرسال إشعار الربط إلى بوت تلجرام بنجاح ✓" else "تعذر الإرسال — تأكد من صحة التوكن والايدي والإنترنت."
            }
        }

        binding.btnSaveTgIntoApk.attachBounceClick {
            pickApk.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }
    }

    private fun sendTelegramNotification(token: String, chatId: String): Boolean {
        return runCatching {
            val msg = URLEncoder.encode("تم ربط بوت تلجرام بتطبيق المطور أبي المقداد الخوخي ✓", "UTF-8")
            val url = URL("https://api.telegram.org/bot$token/sendMessage?chat_id=$chatId&text=$msg")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            conn.responseCode in 200..299
        }.getOrDefault(false)
    }
}
