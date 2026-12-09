package com.example.karenassistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private lateinit var tvStatus: TextView
    private lateinit var tts: TextToSpeech
    private var ttsSiap = false

    private val izinMicLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { diberikan ->
        if (diberikan) mulaiDengarSuara()
        else tvStatus.text = "Izin mikrofon diperlukan agar Karen bisa mendengar."
    }

    private val suaraLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { hasil ->
        if (hasil.resultCode == RESULT_OK) {
            val perintah = hasil.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull().orEmpty()
            tvStatus.text = "Kamu: \"$perintah\""
            prosesPerintahKaren(perintah)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        tvStatus = findViewById(R.id.tvStatus)

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val bahasa = tts.setLanguage(Locale("id", "ID"))
                ttsSiap = bahasa != TextToSpeech.LANG_MISSING_DATA &&
                    bahasa != TextToSpeech.LANG_NOT_SUPPORTED
                bicaraKaren("Halo, aku Karen. Ada yang bisa kubantu?")
            }
        }

        findViewById<Button>(R.id.btnBicara).setOnClickListener { cekIzinDanDengar() }
        findViewById<Button>(R.id.btnAksesibilitas).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    private fun cekIzinDanDengar() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED) mulaiDengarSuara()
        else izinMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    private fun mulaiDengarSuara() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            tvStatus.text = "Pengenalan suara tidak tersedia di perangkat ini."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara pada Karen...")
        }
        suaraLauncher.launch(intent)
    }

    private fun bicaraKaren(kalimat: String) {
        tvStatus.text = "Karen: $kalimat"
        if (ttsSiap) tts.speak(kalimat, TextToSpeech.QUEUE_FLUSH, null, "karen_utterance")
    }

    private fun prosesPerintahKaren(raw: String) {
        val teks = raw.lowercase(Locale.ROOT).trim()
        val acc = KarenAccessibilityService.instance
        when {
            "scroll ke bawah" in teks || "gulir ke bawah" in teks -> {
                if (acc == null) bicaraKaren("Aktifkan dulu aksesibilitas Karen di pengaturan.")
                else { acc.scrollLayar(true); bicaraKaren("Baik, aku scroll ke bawah.") }
            }
            "scroll ke atas" in teks || "gulir ke atas" in teks -> {
                if (acc == null) bicaraKaren("Aktifkan dulu aksesibilitas Karen di pengaturan.")
                else { acc.scrollLayar(false); bicaraKaren("Oke, aku scroll ke atas.") }
            }
            "baca layar" in teks || "ada apa di layar" in teks -> {
                if (acc == null) bicaraKaren("Aktifkan dulu layanan aksesibilitas Karen di pengaturan.")
                else bicaraKaren("Di layar terlihat: ${acc.bacaTeksLayar()}")
            }
            "telepon" in teks && "whatsapp" in teks -> teleponWhatsApp(ekstrakNamaKontak(teks))
            teks.startsWith("buka ") || "buka aplikasi" in teks -> {
                val nama = teks.removePrefix("buka aplikasi").removePrefix("buka").trim()
                bukaAplikasiDenganNama(nama)
            }
            else -> bicaraKaren("Maaf, aku belum mengerti. Coba katakan buka YouTube, scroll ke bawah, baca layar, atau telepon kontak di WhatsApp.")
        }
    }

    private fun ekstrakNamaKontak(teks: String): String =
        teks.replace("karen", "").replace("tolong", "")
            .replace("telepon", "").replace("di whatsapp", "")
            .replace("whatsapp", "").trim()

    private fun bukaAplikasiDenganNama(namaTarget: String) {
        if (namaTarget.isBlank()) { bicaraKaren("Kamu mau buka aplikasi apa?"); return }
        val pm = packageManager
        val intentMain = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val daftarApp = pm.queryIntentActivities(intentMain, 0)
        val cocok = daftarApp.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(namaTarget)
        }
        if (cocok != null) {
            val launch = pm.getLaunchIntentForPackage(cocok.activityInfo.packageName)
            if (launch != null) {
                startActivity(launch)
                bicaraKaren("Membuka ${cocok.loadLabel(pm)}.")
                return
            }
        }
        bicaraKaren("Aku tidak menemukan aplikasi bernama $namaTarget.")
    }

    private fun teleponWhatsApp(namaKontak: String) {
        val wa = packageManager.getLaunchIntentForPackage("com.whatsapp")
        if (wa == null) { bicaraKaren("WhatsApp belum terpasang di perangkat ini."); return }
        startActivity(wa)
        bicaraKaren(if (namaKontak.isNotEmpty())
            "Membuka WhatsApp untuk menghubungi $namaKontak. Pilih kontaknya lalu lakukan panggilan."
            else "Membuka WhatsApp. Silakan pilih kontak yang ingin kamu telepon.")
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
