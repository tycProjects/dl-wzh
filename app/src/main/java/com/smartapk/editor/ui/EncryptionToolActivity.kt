package com.smartapk.editor.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.R
import com.smartapk.editor.core.ApkProcessor
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.core.BuildNotificationHelper
import com.smartapk.editor.databinding.ActivityEncryptionBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import java.util.zip.ZipFile
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class EncryptionToolActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEncryptionBinding
    private var lastEncryptedFile: File? = null

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) encryptFile(uri)
    }

    private val pickApkToEncrypt = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) encryptApkSafely(uri)
    }

    private val saveEncryptedToPhone = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val src = lastEncryptedFile
        if (uri != null && src != null) {
            contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
            Toast.makeText(this, "تم حفظ الملف المشفر في الهاتف ✓", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEncryptionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnEncNormal.attachBounceClick {
            val txt = binding.etEncInput.text.toString()
            binding.tvEncOutput.text = "تشفير عادي:\n${Base64.encodeToString(txt.toByteArray(), Base64.NO_WRAP)}"
        }

        binding.btnEncStrong.attachBounceClick {
            val txt = binding.etEncInput.text.toString()
            val pass = binding.etEncPassword.text.toString().ifEmpty { "SmartApk2026" }
            val out = encryptAesGcm(txt.toByteArray(), pass)
            binding.tvEncOutput.text = "تشفير قوي (AES-256-GCM):\n${Base64.encodeToString(out, Base64.NO_WRAP)}"
        }

        binding.btnEncFile.attachBounceClick { pickFile.launch(arrayOf("*/*")) }
        binding.btnPickApkToEncrypt.attachBounceClick {
            pickApkToEncrypt.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }
    }

    private fun encryptFile(uri: Uri) {
        val pass = binding.etEncPassword.text.toString().ifEmpty { "SmartApk2026" }
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
        val enc = encryptAesGcm(bytes, pass)
        val outDir = File(filesDir, "projects").apply { mkdirs() }
        val outFile = File(outDir, "encrypted_${System.currentTimeMillis()}.enc")
        outFile.writeBytes(enc)
        lastEncryptedFile = outFile
        binding.tvEncOutput.text = "تم تشفير الملف بنجاح ✓ اختر مكان الحفظ."
        saveEncryptedToPhone.launch(outFile.name)
    }

    private fun encryptApkSafely(uri: Uri) {
        val pass = binding.etEncPassword.text.toString().ifEmpty { "SmartApk2026" }
        val modeId = binding.rgApkEncMode.checkedRadioButtonId
        binding.tvEncOutput.text = "جاري تشفير الموارد المحددة وإعادة التوقيع..."
        BuildNotificationHelper.showProgress(this, "تشفير APK", "جاري التشفير الآمن وتوقيع التطبيق...", 40)

        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val src = File(cacheDir, "enc_src_${System.currentTimeMillis()}.apk")
                    contentResolver.openInputStream(uri)?.use { i -> src.outputStream().use { o -> i.copyTo(o) } }
                    val extraAssets = mutableMapOf<String, ByteArray>()
                    var count = 0
                    ZipFile(src).use { zf ->
                        val en = zf.entries()
                        while (en.hasMoreElements()) {
                            val e = en.nextElement()
                            if (e.isDirectory) continue
                            val n = e.name
                            val match = when (modeId) {
                                R.id.rbEncAssets -> n.startsWith("assets/")
                                R.id.rbEncImages -> n.startsWith("assets/") && (n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".webp"))
                                R.id.rbEncSource -> n.endsWith(".js") || n.endsWith(".html") || n.endsWith(".json") || n.endsWith(".css")
                                else -> n.startsWith("assets/") || n.endsWith(".json") || n.endsWith(".js")
                            }
                            if (match) {
                                val data = zf.getInputStream(e).readBytes()
                                extraAssets["assets/encrypted_vault/${n.replace('/', '_')}.enc"] = encryptAesGcm(data, pass)
                                count++
                            }
                        }
                    }
                    extraAssets["assets/encrypted_vault/manifest.txt"] = "Encrypted entries: $count\nDeveloper: أبي المقداد الخوخي".toByteArray()
                    val unsigned = File(cacheDir, "enc_unsigned_${System.currentTimeMillis()}.apk")
                    ApkProcessor.rebuildApk(src, unsigned, emptyMap(), null, extraAssets)
                    val outDir = File(filesDir, "edited_apks").apply { mkdirs() }
                    val signed = File(outDir, "encrypted_signed_${System.currentTimeMillis()}.apk")
                    ApkSignerHelper.signApkWithDebugKey(this@EncryptionToolActivity, unsigned, signed)
                    unsigned.delete()
                    Pair(signed, count)
                }
            }
            res.onSuccess { (signed, count) ->
                lastEncryptedFile = signed
                binding.tvEncOutput.text = "تم تشفير $count ملف بأمان وتوقيع التطبيق دون إتلاف التثبيت ✓"
                BuildNotificationHelper.showCompleted(this@EncryptionToolActivity, "اكتمل التشفير الآمن ✓", "جاهز للتثبيت: ${signed.name}", signed)
                val apkUri = FileProvider.getUriForFile(this@EncryptionToolActivity, "${packageName}.fileprovider", signed)
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(apkUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }.onFailure { err ->
                binding.tvEncOutput.text = "فشل التشفير: ${err.localizedMessage}"
                BuildNotificationHelper.showCompleted(this@EncryptionToolActivity, "فشل التشفير", err.localizedMessage ?: "خطأ")
            }
        }
    }

    private fun encryptAesGcm(plain: ByteArray, password: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, 65536, 256)
        val key = SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        return salt + iv + cipher.doFinal(plain)
    }
}
