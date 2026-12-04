package com.prismlite.shader

import android.Manifest
import android.app.AppOpsManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts

class MainActivity : ComponentActivity() {

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val data = r.data
            if (r.resultCode == RESULT_OK && data != null) {
                val i = Intent(this, ShaderService::class.java)
                    .setAction(ShaderService.ACTION_START)
                    .putExtra(ShaderService.EXTRA_CODE, r.resultCode)
                    .putExtra(ShaderService.EXTRA_DATA, data)
                startForegroundService(i)
                packageManager.getLaunchIntentForPackage(ROBLOX)?.let { startActivity(it) }
            }
        }

    private val notifLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ShaderState.presets.isEmpty()) ShaderState.presets = Preset.loadAll(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 16f; setPadding(0, pad / 2, 0, pad / 4) }

        root.addView(TextView(this).apply { text = "PrismLite"; textSize = 28f })
        root.addView(label("Preset"))
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                ShaderState.presets.map { it.name })
            setSelection(ShaderState.index)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) { ShaderState.index = pos }
                override fun onNothingSelected(p: AdapterView<*>?) {}
            }
        }
        root.addView(spinner)

        root.addView(label("Intensidade"))
        root.addView(SeekBar(this).apply {
            max = 150; progress = (ShaderState.strength * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { ShaderState.strength = p / 100f }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })

        root.addView(TextView(this).apply {
            text = "\nAo ativar, escolha \"Compartilhar um app\" e selecione o Roblox (NÃO \"Tela inteira\"). " +
                "O shader só aparece com o Roblox aberto. Troque de preset pela notificação."
            textSize = 14f
        })
        root.addView(Button(this).apply { text = "Ativar shaders"; setOnClickListener { start() } })
        root.addView(Button(this).apply {
            text = "Parar"
            setOnClickListener { startService(Intent(this@MainActivity, ShaderService::class.java).setAction(ShaderService.ACTION_STOP)) }
        })
        setContentView(root)
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(AppOpsManager::class.java)
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName) ==
            AppOpsManager.MODE_ALLOWED
    }

    private fun start() {
        if (Build.VERSION.SDK_INT < 34) {
            Toast.makeText(this, "Precisa de Android 14+: nas versões antigas o overlay captura a si mesmo", Toast.LENGTH_LONG).show()
            return
        }
        if (ShaderService.running) {
            Toast.makeText(this, "O shader já está ativo", Toast.LENGTH_SHORT).show()
            return
        }
        if (!hasUsageAccess()) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            Toast.makeText(this, "Ative o acesso de uso para o PrismLite (para ligar só no Roblox) e toque em Ativar de novo", Toast.LENGTH_LONG).show()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            Toast.makeText(this, "Permita \"Sobrepor outros apps\" e toque em Ativar de novo", Toast.LENGTH_LONG).show()
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    companion object { private const val ROBLOX = "com.roblox.client" }
}
