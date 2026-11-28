package com.alpha.ai

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private var brain = "ALPHA GPT"
    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val brainPicker = findViewById<TextView>(R.id.brainPicker)
        val modelPicker = findViewById<TextView>(R.id.modelPicker)
        val output = findViewById<TextView>(R.id.chatOutput)
        val input = findViewById<EditText>(R.id.messageInput)
        val send = findViewById<Button>(R.id.sendButton)
        val menu = findViewById<TextView>(R.id.menuButton)

        brainPicker.setOnClickListener {
            val options = arrayOf("ALPHA GPT — Coding and reasoning",
                "ALPHA CYBER — Defensive security and authorized labs",
                "ALPHA CORE — General assistant and model routing")
            AlertDialog.Builder(this).setTitle("Select ALPHA brain")
                .setItems(options) { _, which ->
                    brain = when (which) { 1 -> "ALPHA CYBER"; 2 -> "ALPHA CORE"; else -> "ALPHA GPT" }
                    brainPicker.text = "Brain: $brain  ▾"
                }.show()
        }

        modelPicker.setOnClickListener {
            AlertDialog.Builder(this).setTitle("AI provider")
                .setMessage("This build uses OpenRouter's free-model router. Change model routing in backend/.env.")
                .setPositiveButton("OK", null).show()
        }

        menu.setOnClickListener {
            val options = arrayOf("AI Chat", "Coding Lab", "Cybersecurity Lab",
                "Network Security", "Web Security", "Malware Analysis", "Research", "About")
            AlertDialog.Builder(this).setTitle("ALPHA AI panels")
                .setItems(options) { _, which ->
                    val prompts = arrayOf(
                        "You are ALPHA GPT, a helpful coding and reasoning assistant.",
                        "You are ALPHA GPT. Help with software engineering, code generation and debugging.",
                        "You are ALPHA CYBER. Teach defensive cybersecurity and authorized lab practice.",
                        "Explain defensive network security, configuration review and log analysis.",
                        "Explain secure web development and authorized website security assessment.",
                        "Explain safe, defensive malware analysis concepts without enabling deployment or evasion.",
                        "Help research and compare technical information.",
                        "ALPHA AI v1.1 — real API-connected starter."
                    )
                    output.text = prompts[which]
                }.show()
        }

        send.setOnClickListener {
            val message = input.text.toString().trim()
            if (message.isEmpty()) { input.error = "Enter a message"; return@setOnClickListener }
            send.isEnabled = false
            output.text = "ALPHA is thinking..."
            executor.execute {
                try {
                    val conn = (URL("http://127.0.0.1:8000/chat").openConnection() as HttpURLConnection)
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 15000
                    conn.readTimeout = 90000
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    val body = JSONObject().put("brain", brain).put("message", message)
                    OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                    val code = conn.responseCode
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val response = stream.bufferedReader().use { it.readText() }
                    val answer = JSONObject(response).optString("reply", "No reply received.")
                    runOnUiThread { output.text = answer; send.isEnabled = true }
                    conn.disconnect()
                } catch (e: Exception) {
                    runOnUiThread {
                        output.text = "Could not reach ALPHA backend.\n\n1. Start the backend in Termux.\n2. Check that the API key is configured.\n3. Keep the backend running and try again.\n\nDetails: ${e.localizedMessage}"
                        send.isEnabled = true
                    }
                }
            }
            input.text.clear()
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
