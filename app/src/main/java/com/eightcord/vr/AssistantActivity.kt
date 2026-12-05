// Android / Kotlin / SpeechRecognizer + TextToSpeech; target: 8cordVR Jarvis voice assistant.
package com.eightcord.vr

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class AssistantActivity : AppCompatActivity(), TextToSpeech.OnInitListener {
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private lateinit var output: TextView
    private lateinit var command: EditText
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(24, 24, 24, 24); setBackgroundColor(0xFF07111E.toInt()) }
        root.addView(TextView(this).apply { text = "JARVIS"; textSize = 30f; setTextColor(0xFF66E8FF.toInt()) })
        output = TextView(this).apply { text = "Diga o comando e finalize com ‘13’ para confirmar. Ex.: ‘abrir YouTube Corinthians 13’."; textSize = 17f; setTextColor(-1); setPadding(0, 20, 0, 20) }
        root.addView(output)
        command = EditText(this).apply { hint = "Digite um comando…"; setTextColor(-1); setHintTextColor(0xFF8CA0B5.toInt()) }
        root.addView(command)
        root.addView(Button(this).apply { text = "Enviar comando"; setOnClickListener { process(command.text.toString()) } })
        root.addView(Button(this).apply { text = "Falar com Jarvis"; setOnClickListener { listen() } })
        root.addView(Button(this).apply { text = "Fechar"; setOnClickListener { finish() } })
        setContentView(root)
        if (intent.getBooleanExtra("auto_listen", false)) listen()
    }

    override fun onInit(status: Int) { ready = status == TextToSpeech.SUCCESS; if (ready) tts?.language = Locale("pt", "BR") }
    private fun listen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 72); return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { say("Reconhecimento de voz não está disponível neste aparelho."); return }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { sr ->
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { output.text = "Estou ouvindo… finalize com 13." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { output.text = "Processando…" }
                override fun onError(error: Int) { output.text = "Não consegui entender. Toque em Falar com Jarvis para tentar novamente." }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    command.setText(spoken); process(spoken)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val req = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"); putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            sr.startListening(req)
        }
    }

    private fun process(raw: String) {
        val text = raw.trim()
        if (text.isBlank()) return
        val confirmed = text.contains("13") || text.contains("treze", true)
        if (!confirmed) { say("Entendi. Para confirmar e executar, diga 13 no final do comando."); return }
        val task = text.replace(Regex("\\b(13|treze)\\b", RegexOption.IGNORE_CASE), "").trim()
        val lower = task.lowercase(Locale("pt", "BR"))
        when {
            lower.contains("youtube") -> {
                val query = task.substringAfter("youtube", "").replace(Regex("^(abrir|pesquisar|buscar)\\s+", RegexOption.IGNORE_CASE), "").trim()
                val uri = if (query.isBlank()) Uri.parse("https://m.youtube.com") else Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))
                startActivity(Intent(Intent.ACTION_VIEW, uri)); say(if (query.isBlank()) "Abrindo YouTube." else "Pesquisando no YouTube por $query.")
            }
            lower.contains("google") || lower.contains("pesquisar") || lower.contains("buscar") -> {
                val query = task.replace(Regex("^(abrir\\s+)?(google|pesquisar|buscar)\\s*", RegexOption.IGNORE_CASE), "").trim()
                val uri = if (query.isBlank()) Uri.parse("https://www.google.com") else Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
                startActivity(Intent(Intent.ACTION_VIEW, uri)); say("Abrindo a pesquisa.")
            }
            lower.contains("configura") -> { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)); say("Abrindo configurações do Android.") }
            lower.contains("voltar") -> { finish(); }
            lower.contains("ajuda") || lower.contains("o que você faz") -> say("Posso abrir o Google, pesquisar no YouTube, abrir as configurações e iniciar aplicativos instalados. Para conversar livremente com IA, configure um serviço de IA e uma chave no próximo módulo.")
            else -> {
                val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                val match = apps.firstOrNull { it.loadLabel(packageManager).toString().contains(task, true) }
                if (match != null) {
                    val launch = packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
                    if (launch != null) { startActivity(launch); say("Abrindo ${match.loadLabel(packageManager)}.") }
                    else say("Não consegui abrir esse aplicativo.")
                } else say("Não encontrei uma ação local para: $task. Posso abrir pesquisas no Google ou no YouTube.")
            }
        }
    }
    private fun say(message: String) { output.text = message; if (ready) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "jarvis") }
    override fun onDestroy() { recognizer?.destroy(); tts?.shutdown(); super.onDestroy() }
}
