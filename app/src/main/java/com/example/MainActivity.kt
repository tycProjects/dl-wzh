package com.example

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.billing.PlayBillingManager
import com.example.data.auth.GoogleAuthManager
import com.example.data.auth.findActivity
import com.example.data.model.UiState
import com.example.data.network.ChunkedAssetDownloader
import com.example.data.repository.KokboruCloudRepository
import com.example.ui.KokboruAppViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.auth.FirebaseAuth
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {

  private var activeWebView: WebView? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    applyImmersiveMode(true)

    setContent {
      MyApplicationTheme {
        AppContent()
      }
    }
  }

  @Composable
  private fun AppContent() {
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
      val listener = FirebaseAuth.AuthStateListener { fa ->
        currentUser = fa.currentUser
      }
      auth.addAuthStateListener(listener)
      onDispose {
        auth.removeAuthStateListener(listener)
      }
    }

    if (currentUser == null) {
      AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
      val uid = currentUser!!.uid
      key(uid) {
        AuthenticatedGameHost(
          uid = uid,
          onSignedOut = { currentUser = null }
        )
      }
    }
  }

  @Composable
  private fun AuthenticatedGameHost(
    uid: String,
    onSignedOut: () -> Unit
  ) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val repository = remember(uid) { KokboruCloudRepository(context.applicationContext) }
    val downloader = remember(uid) { ChunkedAssetDownloader(context.applicationContext) }
    val prefs = remember(uid) {
      context.applicationContext.getSharedPreferences("kokboru_elite_prefs", Context.MODE_PRIVATE)
    }

    val viewModel: KokboruAppViewModel = viewModel(
      key = uid,
      factory = viewModelFactory {
        initializer { KokboruAppViewModel(uid, repository) }
      }
    )

    val snapshotState by viewModel.snapshotState.collectAsStateWithLifecycle()
    var gameWebView by remember(uid) { mutableStateOf<WebView?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }

    val billingManager = remember(uid) {
      PlayBillingManager(
        context = context.applicationContext,
        serverBaseUrlProvider = { prefs.getString("server_base_url", "http://10.0.2.2:2567") ?: "http://10.0.2.2:2567" },
        onPurchaseEvent = { eventJson ->
          val wv = gameWebView ?: return@PlayBillingManager
          wv.post {
            wv.evaluateJavascript(
              "window.KokboruCloudBridge && window.KokboruCloudBridge.onBillingEvent(${JSONObject.quote(eventJson.toString())});",
              null
            )
          }
        }
      )
    }

    DisposableEffect(billingManager) {
      onDispose {
        billingManager.destroy()
      }
    }

    // Push reactive Firestore snapshot updates straight into the WebGL 3D game hub
    LaunchedEffect(snapshotState, gameWebView) {
      val wv = gameWebView ?: return@LaunchedEffect
      val json = when (snapshotState) {
        is UiState.Success -> viewModel.buildCloudSnapshotJson()
        is UiState.Loading -> JSONObject().put("loading", true).put("uid", uid).toString()
        is UiState.Error -> JSONObject()
          .put("loading", false)
          .put("uid", uid)
          .put("error", (snapshotState as UiState.Error).message)
          .toString()
      }
      wv.evaluateJavascript(
        "window.KokboruCloudBridge && window.KokboruCloudBridge.onSnapshot(${JSONObject.quote(json)});",
        null
      )
    }

    BackHandler {
      val wv = gameWebView
      if (wv != null) {
        wv.evaluateJavascript(
          "(function(){ return window.KokboruApp ? window.KokboruApp.onAndroidBack() : false; })()"
        ) { result ->
          if (result != "true") {
            showExitDialog = true
          }
        }
      } else {
        showExitDialog = true
      }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF100A07))) {
      AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
          createKokboruWebView(
            context = ctx,
            uid = uid,
            scope = scope,
            repository = repository,
            viewModel = viewModel,
            downloader = downloader,
            billingManager = billingManager,
            credentialManager = credentialManager,
            onSignedOut = onSignedOut
          ).also {
            gameWebView = it
            activeWebView = it
          }
        }
      )

      if (showExitDialog) {
        AlertDialog(
          onDismissRequest = { showExitDialog = false },
          title = { Text(stringResource(R.string.exit_dialog_title)) },
          text = { Text(stringResource(R.string.exit_dialog_message)) },
          confirmButton = {
            Button(
              onClick = { finish() },
              colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
            ) {
              Text(stringResource(R.string.exit_dialog_confirm))
            }
          },
          dismissButton = {
            TextButton(onClick = { showExitDialog = false }) {
              Text(stringResource(R.string.exit_dialog_cancel))
            }
          }
        )
      }
    }
  }

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) applyImmersiveMode(true)
  }

  override fun onPause() {
    super.onPause()
    activeWebView?.onPause()
  }

  override fun onResume() {
    super.onResume()
    activeWebView?.onResume()
    applyImmersiveMode(true)
  }

  override fun onDestroy() {
    activeWebView?.destroy()
    activeWebView = null
    super.onDestroy()
  }

  private fun applyImmersiveMode(enabled: Boolean) {
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.systemBarsBehavior =
      WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    if (enabled) {
      controller.hide(WindowInsetsCompat.Type.systemBars())
    } else {
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun createKokboruWebView(
    context: Context,
    uid: String,
    scope: CoroutineScope,
    repository: KokboruCloudRepository,
    viewModel: KokboruAppViewModel,
    downloader: ChunkedAssetDownloader,
    billingManager: PlayBillingManager,
    credentialManager: CredentialManager,
    onSignedOut: () -> Unit
  ): WebView {
    return WebView(context).apply {
      layoutParams = android.view.ViewGroup.LayoutParams(
        android.view.ViewGroup.LayoutParams.MATCH_PARENT,
        android.view.ViewGroup.LayoutParams.MATCH_PARENT
      )
      setLayerType(View.LAYER_TYPE_HARDWARE, null)
      setBackgroundColor(android.graphics.Color.parseColor("#100A07"))

      settings.apply {
        javaScriptEnabled = true
        domStorageEnabled = true
        allowFileAccess = true
        allowContentAccess = true
        mediaPlaybackRequiresUserGesture = false
        useWideViewPort = true
        loadWithOverviewMode = true
        cacheMode = WebSettings.LOAD_DEFAULT
      }

      val webViewRef = this
      addJavascriptInterface(
        AndroidBridge(
          context = context,
          webView = webViewRef,
          uid = uid,
          scope = scope,
          repository = repository,
          viewModel = viewModel,
          downloader = downloader,
          billingManager = billingManager,
          credentialManager = credentialManager,
          onSignedOut = onSignedOut
        ),
        "AndroidBridge"
      )

      webChromeClient = object : WebChromeClient() {
        override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage?): Boolean {
          consoleMessage?.let {
            Log.d("KokboruWebView", "${it.message()} (${it.sourceId()}:${it.lineNumber()})")
          }
          return true
        }
      }
      webViewClient = OfflineAssetWebViewClient(context)

      loadUrl("https://appassets.androidplatform.net/assets/kokboru/index.html")
    }
  }

  private class OfflineAssetWebViewClient(private val context: Context) : WebViewClient() {
    override fun shouldInterceptRequest(
      view: WebView?,
      request: WebResourceRequest?
    ): WebResourceResponse? {
      val url = request?.url ?: return null
      if (url.host != "appassets.androidplatform.net") return null

      val headers = mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Access-Control-Allow-Methods" to "GET, HEAD, OPTIONS",
        "Access-Control-Allow-Headers" to "*",
        "Cache-Control" to "no-store"
      )

      if (request.method.equals("OPTIONS", ignoreCase = true)) {
        return WebResourceResponse("text/plain", "UTF-8", 200, "OK", headers, "".byteInputStream())
      }

      val rawPath = url.path?.trimStart('/') ?: return null
      var assetPath = if (rawPath.startsWith("assets/")) rawPath.removePrefix("assets/") else rawPath
      if (assetPath == "favicon.ico" || assetPath.endsWith("/favicon.ico")) {
        assetPath = "kokboru/textures/emblem.jpg"
      }

      return try {
        val stream = context.assets.open(assetPath)
        val mime = guessMimeType(assetPath)
        val encoding = if (isTextMime(mime)) "UTF-8" else null
        WebResourceResponse(mime, encoding, 200, "OK", headers, stream)
      } catch (e: IOException) {
        if (assetPath.endsWith("emblem.jpg")) {
          return WebResourceResponse("text/plain", "UTF-8", 204, "No Content", headers, "".byteInputStream())
        }
        Log.e("KokboruWebView", "Missing asset: $assetPath", e)
        WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", headers, "Not Found: $assetPath".byteInputStream())
      }
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
      val host = request?.url?.host ?: return false
      return host != "appassets.androidplatform.net"
    }

    private fun isTextMime(mime: String): Boolean {
      return mime.startsWith("text/") || mime == "application/javascript" || mime == "application/json"
    }

    private fun guessMimeType(path: String): String {
      return when {
        path.endsWith(".html") -> "text/html"
        path.endsWith(".js") || path.endsWith(".mjs") -> "application/javascript"
        path.endsWith(".css") -> "text/css"
        path.endsWith(".json") -> "application/json"
        path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
        path.endsWith(".png") -> "image/png"
        path.endsWith(".webp") -> "image/webp"
        path.endsWith(".svg") -> "image/svg+xml"
        path.endsWith(".glb") -> "model/gltf-binary"
        path.endsWith(".gltf") -> "model/gltf+json"
        else -> "application/octet-stream"
      }
    }
  }

  private inner class AndroidBridge(
    private val context: Context,
    private val webView: WebView,
    private val uid: String,
    private val scope: CoroutineScope,
    private val repository: KokboruCloudRepository,
    private val viewModel: KokboruAppViewModel,
    private val downloader: ChunkedAssetDownloader,
    private val billingManager: PlayBillingManager,
    private val credentialManager: CredentialManager,
    private val onSignedOut: () -> Unit
  ) {
    private val prefs = context.getSharedPreferences("kokboru_elite_prefs", Context.MODE_PRIVATE)

    @JavascriptInterface
    fun saveGameData(json: String) {
      prefs.edit().putString("save_v1_$uid", json).apply()
    }

    @JavascriptInterface
    fun loadGameData(): String {
      return prefs.getString("save_v1_$uid", null) ?: prefs.getString("save_v1", "") ?: ""
    }

    @JavascriptInterface
    fun getDeviceTier(): String {
      return try {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
        val cores = Runtime.getRuntime().availableProcessors()
        if (totalGb >= 2.5 && cores >= 4) "HIGH" else "MEDIUM"
      } catch (_: Exception) {
        "MEDIUM"
      }
    }

    @JavascriptInterface
    fun vibrate(durationMs: Long) {
      val safeMs = durationMs.coerceIn(10L, 250L)
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
          vm.defaultVibrator.vibrate(VibrationEffect.createOneShot(safeMs, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
          @Suppress("DEPRECATION")
          val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createOneShot(safeMs, VibrationEffect.DEFAULT_AMPLITUDE))
          } else {
            @Suppress("DEPRECATION")
            v.vibrate(safeMs)
          }
        }
      } catch (_: Exception) {}
    }

    @JavascriptInterface
    fun keepScreenOn(enabled: Boolean) {
      runOnUiThread {
        if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
      }
    }

    @JavascriptInterface
    fun setImmersive(enabled: Boolean) {
      runOnUiThread { applyImmersiveMode(enabled) }
    }

    @JavascriptInterface
    fun getFirebaseAuthUserJson(): String {
      val user = FirebaseAuth.getInstance().currentUser
      return JSONObject()
        .put("uid", user?.uid ?: uid)
        .put("displayName", user?.displayName ?: "Чабандес")
        .put("email", user?.email ?: "")
        .put("photoUrl", user?.photoUrl?.toString() ?: "")
        .toString()
    }

    @JavascriptInterface
    fun getCloudSnapshotJson(): String {
      return viewModel.buildCloudSnapshotJson()
    }

    @JavascriptInterface
    fun requestFirebaseIdToken(callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val result = try {
          val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token ?: ""
          JSONObject().put("token", token).toString()
        } catch (e: Exception) {
          JSONObject().put("error", e.localizedMessage ?: "Token error").toString()
        }
        invokeBridgeCallback(callbackId, result)
      }
    }

    @JavascriptInterface
    fun syncAppearanceJson(json: String) {
      viewModel.syncAppearanceFromJson(json)
    }

    @JavascriptInterface
    fun saveTeamLoadoutsJson(json: String) {
      viewModel.saveTeamLoadoutsFromJson(json)
    }

    @JavascriptInterface
    fun searchPlayers(prefix: String, callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val res = repository.searchPlayersByNickname(prefix)
        val out = JSONObject()
        if (res.isSuccess) {
          val arr = JSONArray()
          res.getOrThrow().forEach { p ->
            arr.put(
              JSONObject()
                .put("userId", p.userId)
                .put("nickname", p.nickname)
                .put("rating", p.rating)
                .put("rankTier", p.rankTier)
                .put("online", p.online)
            )
          }
          out.put("ok", true).put("players", arr)
        } else {
          out.put("ok", false).put("error", res.exceptionOrNull()?.localizedMessage ?: "Search error")
        }
        invokeBridgeCallback(callbackId, out.toString())
      }
    }

    @JavascriptInterface
    fun sendFriendRequest(friendUid: String, friendNickname: String, callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val res = repository.sendFriendRequest(friendUid, friendNickname)
        val out = JSONObject()
          .put("ok", res.isSuccess)
          .put("error", res.exceptionOrNull()?.localizedMessage ?: "")
        invokeBridgeCallback(callbackId, out.toString())
      }
    }

    @JavascriptInterface
    fun respondInvite(inviteId: String, accept: Boolean) {
      scope.launch(Dispatchers.IO) {
        repository.respondToInvite(inviteId, accept)
      }
    }

    @JavascriptInterface
    fun getServerBaseUrl(): String {
      return prefs.getString("server_base_url", "http://10.0.2.2:2567") ?: "http://10.0.2.2:2567"
    }

    @JavascriptInterface
    fun setServerBaseUrl(url: String) {
      prefs.edit().putString("server_base_url", url.trim().trimEnd('/')).apply()
    }

    @JavascriptInterface
    fun getLocalAssetPacksJson(): String {
      return downloader.listLocalDownloadedPacks().toString()
    }

    @JavascriptInterface
    fun fetchServerLimits(callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val res = try {
          downloader.fetchLimits(getServerBaseUrl()).toString()
        } catch (e: Exception) {
          JSONObject().put("error", e.localizedMessage ?: "Сервер недоступен").toString()
        }
        invokeBridgeCallback(callbackId, res)
      }
    }

    @JavascriptInterface
    fun checkAssetManifestDiff(haveJson: String, callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val res = try {
          downloader.checkDifferentialManifest(getServerBaseUrl(), haveJson).toString()
        } catch (e: Exception) {
          JSONObject().put("error", e.localizedMessage ?: "Ошибка проверки обновлений").toString()
        }
        invokeBridgeCallback(callbackId, res)
      }
    }

    @JavascriptInterface
    fun downloadAssetPackResumable(packId: String, sha256: String, version: String, callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val out = try {
          val file = downloader.downloadPackResumable(
            serverBaseUrl = getServerBaseUrl(),
            packId = packId,
            expectedSha256 = sha256,
            expectedVersion = version
          ) { prog ->
            val pJson = JSONObject()
              .put("packId", prog.packId)
              .put("bytesDownloaded", prog.bytesDownloaded)
              .put("totalBytes", prog.totalBytes)
              .put("resumed", prog.resumed)
              .toString()
            webView.post {
              webView.evaluateJavascript(
                "window.KokboruCloudBridge && window.KokboruCloudBridge.onDownloadProgress(${JSONObject.quote(pJson)});",
                null
              )
            }
          }
          JSONObject().put("ok", true).put("localPath", file.absolutePath).put("sizeBytes", file.length())
        } catch (e: Exception) {
          JSONObject().put("ok", false).put("error", e.localizedMessage ?: "Ошибка скачивания")
        }
        invokeBridgeCallback(callbackId, out.toString())
      }
    }

    @JavascriptInterface
    fun queryPlayBillingProducts(skusJson: String, callbackId: String) {
      scope.launch(Dispatchers.IO) {
        val list = mutableListOf<String>()
        try {
          val arr = JSONArray(skusJson)
          for (i in 0 until arr.length()) list.add(arr.getString(i))
        } catch (_: Exception) {}
        val out = billingManager.queryProducts(list).toString()
        invokeBridgeCallback(callbackId, out)
      }
    }

    @JavascriptInterface
    fun launchPlayBillingPurchase(sku: String, callbackId: String) {
      scope.launch(Dispatchers.Main) {
        val act = context.findActivity()
        val out = billingManager.launchPurchase(act, sku).toString()
        invokeBridgeCallback(callbackId, out)
      }
    }

    @JavascriptInterface
    fun signOutGoogle() {
      GoogleAuthManager.signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
    }

    private fun invokeBridgeCallback(callbackId: String, jsonPayload: String) {
      webView.post {
        webView.evaluateJavascript(
          "window.KokboruCloudBridge && window.KokboruCloudBridge.resolveCallback(${JSONObject.quote(callbackId)}, ${JSONObject.quote(jsonPayload)});",
          null
        )
      }
    }
  }
}
