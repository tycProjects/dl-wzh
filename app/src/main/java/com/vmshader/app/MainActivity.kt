package com.vmshader.app

import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var permissionButton: Button
    private var pendingLaunchPayload: String? = null
    private var pendingProjectionPayload: String? = null
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null

    // Seletor de arquivos do WebView (importar imagem no "create preset" e "import preset")
    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val cb = fileChooserCallback
            fileChooserCallback = null
            cb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        }

    private val overlayPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            val payload = pendingLaunchPayload
            pendingLaunchPayload = null
            notifyWebOverlayState()

            if (canDrawOverlays()) {
                Toast.makeText(
                    this,
                    "Sobreposição ativada! Abrindo Roblox com janela flutuante...",
                    Toast.LENGTH_SHORT
                ).show()
                if (payload != null) {
                    startOverlayAndLaunchRoblox(payload)
                }
            } else {
                Toast.makeText(
                    this,
                    "Ative 'Sobrepor a outros apps' para abrir a janela flutuante dentro do Roblox.",
                    Toast.LENGTH_LONG
                ).show()
                showOverlayHelpDialog()
                if (payload != null) {
                    launchRobloxStandard(payload)
                }
            }
        }

    // Consentimento de captura: o usuário escolhe "Compartilhar um app" > Roblox
    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val payload = pendingProjectionPayload ?: return@registerForActivityResult
            pendingProjectionPayload = null
            val data = r.data
            if (r.resultCode == RESULT_OK && data != null) {
                val serviceIntent = Intent(this, ShaderOverlayService::class.java).apply {
                    putExtra(ShaderOverlayService.EXTRA_CONFIG_JSON, payload)
                    putExtra(ShaderOverlayService.EXTRA_RESULT_CODE, r.resultCode)
                    putExtra(ShaderOverlayService.EXTRA_RESULT_DATA, data)
                }
                startForegroundService(serviceIntent)
            } else {
                Toast.makeText(this, "Captura recusada: só a janela flutuante, sem efeitos.", Toast.LENGTH_LONG).show()
            }
            launchRobloxStandard(payload)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.vmshaderWebView)
        permissionButton = findViewById(R.id.overlayPermissionButton)
        permissionButton.setOnClickListener { requestOverlayPermission() }
        setupWebView()
        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionUi()
        notifyWebOverlayState()
    }

    /** Botão nativo (fora do WebView) que só aparece enquanto a permissão estiver desligada. */
    private fun refreshPermissionUi() {
        permissionButton.visibility = if (canDrawOverlays()) View.GONE else View.VISIBLE
    }

    private fun showOverlayHelpDialog() {
        AlertDialog.Builder(this)
            .setTitle("Não consegue ativar?")
            .setMessage(
                "1) Toque em \"Abrir info do app\".\n" +
                    "2) No menu ⋮ (canto superior), escolha \"Permitir configurações restritas\".\n" +
                    "3) Volte e ative \"Sobrepor a outros apps\".\n\n" +
                    "Xiaomi/Redmi/POCO: em Outras permissões, ative também " +
                    "\"Exibir pop-ups em segundo plano\" e \"Exibir na tela de bloqueio\"."
            )
            .setPositiveButton("Abrir info do app") { _, _ ->
                try {
                    startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
                    )
                } catch (_: Exception) {
                }
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    private fun setupWebView() {
        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        // Tela estável: sem zoom/pinça, sem "esticar" ao puxar, sem barras que mexem o layout
        settings.setSupportZoom(false)
        settings.builtInZoomControls = false
        settings.displayZoomControls = false
        settings.textZoom = 100
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = false
        webView.overScrollMode = View.OVER_SCROLL_NEVER
        webView.isHorizontalScrollBarEnabled = false
        webView.isVerticalScrollBarEnabled = false

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                notifyWebOverlayState()
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null || fileChooserParams == null) return false
                fileChooserCallback?.onReceiveValue(null)      // libera um pedido anterior pendente
                fileChooserCallback = filePathCallback
                return try {
                    fileChooserLauncher.launch(fileChooserParams.createIntent())
                    true
                } catch (e: Exception) {
                    fileChooserCallback = null
                    filePathCallback.onReceiveValue(null)
                    Toast.makeText(this@MainActivity, "Não consegui abrir o seletor de arquivos.", Toast.LENGTH_LONG).show()
                    false
                }
            }
        }
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
    }

    private fun notifyWebOverlayState() {
        val granted = canDrawOverlays()
        webView.post {
            webView.evaluateJavascript(
                "if (typeof window.onNativeOverlayState === 'function') { window.onNativeOverlayState($granted); }",
                null
            )
        }
    }

    private fun canDrawOverlays(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    private fun requestOverlayPermission() {
        if (canDrawOverlays()) {
            refreshPermissionUi()
            return
        }
        val pkgUri = Uri.parse("package:$packageName")
        val attempts = listOf(
            // 1) tela oficial do Android, já na linha do app
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkgUri),
            // 2) lista geral de apps com "Sobrepor a outros apps"
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            // 3) editor de permissões da Xiaomi (MIUI / HyperOS)
            Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                .putExtra("extra_pkgname", packageName),
            // 4) info do app
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)
        )
        for ((index, intent) in attempts.withIndex()) {
            try {
                overlayPermissionLauncher.launch(intent)
                if (index >= 2) {
                    Toast.makeText(
                        this,
                        "Procure \"Sobrepor a outros apps\" / \"Exibir pop-ups\" e ative para o VMshader.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(
            this,
            "Abra Configurações > Apps > VMshader > Sobrepor a outros apps.",
            Toast.LENGTH_LONG
        ).show()
    }

    private fun startFloatingCardService(configJson: String) {
        val hudIntent = Intent(this, ShaderOverlayService::class.java).apply {
            putExtra(ShaderOverlayService.EXTRA_CONFIG_JSON, configJson)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(hudIntent)
        } else {
            startService(hudIntent)
        }
    }

    private fun startOverlayAndLaunchRoblox(configJson: String) {
        startFloatingCardService(configJson)      // a janela flutuante aparece já, igual ao v12
        if (Build.VERSION.SDK_INT < 34) {
            Toast.makeText(
                this,
                "Janela flutuante ativa! (Os efeitos reais precisam de Android 14+).",
                Toast.LENGTH_LONG
            ).show()
            launchRobloxStandard(configJson)
            return
        }
        pendingProjectionPayload = configJson
        Toast.makeText(this, "Janela flutuante aberta! Escolha \"Compartilhar um app\" > Roblox.", Toast.LENGTH_LONG).show()
        val mpm = getSystemService(MediaProjectionManager::class.java)
        projectionLauncher.launch(mpm.createScreenCaptureIntent())
    }

    private fun launchRobloxStandard(configJson: String) {
        val targetPackage = "com.roblox.client"
        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchIntent.putExtra("vmshader_config", configJson)
            startActivity(launchIntent)
            return
        }

        try {
            val uriIntent = Intent(Intent.ACTION_VIEW, Uri.parse("roblox://")).apply {
                setPackage(targetPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(uriIntent)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Roblox padrão ($targetPackage) não encontrado neste dispositivo.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    inner class AndroidBridge {

        @JavascriptInterface
        fun savePresetTxt(fileName: String, content: String) {
            runOnUiThread {
                try {
                    val cleanName = if (fileName.lowercase().endsWith(".txt")) fileName else "$fileName.txt"
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        val values = android.content.ContentValues().apply {
                            put(android.provider.MediaStore.Downloads.DISPLAY_NAME, cleanName)
                            put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain")
                            put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                        }
                        val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        if (uri != null) {
                            contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(content.toByteArray(Charsets.UTF_8))
                            }
                            Toast.makeText(this@MainActivity, "Salvo em Download/$cleanName", Toast.LENGTH_LONG).show()
                            return@runOnUiThread
                        }
                    }
                    val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                    if (!downloadsDir.exists()) downloadsDir.mkdirs()
                    val outFile = java.io.File(downloadsDir, cleanName)
                    outFile.writeText(content, Charsets.UTF_8)
                    Toast.makeText(this@MainActivity, "Salvo em ${outFile.absolutePath}", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, "Erro ao salvar .txt: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        @JavascriptInterface
        fun checkOverlayPermission(): Boolean {
            return canDrawOverlays()
        }

        @JavascriptInterface
        fun requestOverlay() {
            runOnUiThread {
                requestOverlayPermission()
            }
        }

        @JavascriptInterface
        fun launchRoblox(configJson: String) {
            runOnUiThread {
                if (!canDrawOverlays()) {
                    pendingLaunchPayload = configJson
                    Toast.makeText(
                        this@MainActivity,
                        "Permita 'Sobrepor a outros apps' para abrir a janela flutuante no jogo.",
                        Toast.LENGTH_SHORT
                    ).show()
                    requestOverlayPermission()
                } else {
                    startOverlayAndLaunchRoblox(configJson)
                }
            }
        }
    }
}
