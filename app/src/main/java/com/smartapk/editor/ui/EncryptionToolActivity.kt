package com.smartapk.editor.ui

import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityEncryptionBinding
import java.io.File
import java.security.SecureRandom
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

        binding.btnEncNormal.setOnClickListener {
            val txt = binding.etEncInput.text.toString()
            binding.tvEncOutput.text = "تشفير عادي:\n${Base64.encodeToString(txt.toByteArray(), Base64.NO_WRAP)}"
        }

        binding.btnEncStrong.setOnClickListener {
            val txt = binding.etEncInput.text.toString()
            val pass = binding.etEncPassword.text.toString().ifEmpty { "SmartApk2026" }
            val out = encryptAesGcm(txt.toByteArray(), pass)
            binding.tvEncOutput.text = "تشفير قوي (AES-256-GCM):\n${Base64.encodeToString(out, Base64.NO_WRAP)}"
        }

        binding.btnEncFile.setOnClickListener { pickFile.launch(arrayOf("*/*")) }
    }

    private fun encryptFile(uri: Uri) {
        val pass = binding.etEncPassword.text.toString().ifEmpty { "SmartApk2026" }
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return
        val enc = encryptAesGcm(bytes, pass)
        val outDir = File(filesDir, "projects").apply { mkdirs() }
        val outFile = File(outDir, "encrypted_${System.currentTimeMillis()}.apk.enc")
        outFile.writeBytes(enc)
        lastEncryptedFile = outFile
        binding.tvEncOutput.text = "تم التشفير بنجاح ✓ اختر مكان الحفظ في الهاتف."
        saveEncryptedToPhone.launch(outFile.name)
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
