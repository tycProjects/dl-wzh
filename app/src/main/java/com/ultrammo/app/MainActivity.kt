package com.ultrammo.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.launch
import org.json.JSONObject

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private lateinit var auth: FirebaseAuth
    private lateinit var credentialManager: CredentialManager

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()
        credentialManager = CredentialManager.create(this)

        webView = WebView(this)
        setContentView(webView)

        val assetLoader = WebViewAssetLoader.Builder()
            .setDomain("appassets.androidplatform.net")
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = false
            allowContentAccess = false
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidNative")
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                return assetLoader.shouldInterceptRequest(request.url)
            }
        }

        webView.loadUrl("https://appassets.androidplatform.net/assets/www/index.html")

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun signInWithGoogle() {
            val webClientId = getString(R.string.default_web_client_id)
            if (webClientId.startsWith("YOUR_WEB_CLIENT_ID")) {
                sendAuthResult(false, "Chưa cấu hình default_web_client_id trong strings.xml & google-services.json", null)
                return
            }
            lifecycleScope.launch {
                try {
                    val googleIdOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(webClientId)
                        .build()
                    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
                    val result = credentialManager.getCredential(this@MainActivity, request)
                    val tokenCred = GoogleIdTokenCredential.createFrom(result.credential.data)
                    val firebaseCred = GoogleAuthProvider.getCredential(tokenCred.idToken, null)

                    auth.signInWithCredential(firebaseCred).addOnSuccessListener { authRes ->
                        val u = authRes.user
                        val userJson = JSONObject().apply {
                            put("uid", u?.uid ?: "")
                            put("name", u?.displayName ?: "User")
                            put("email", u?.email ?: "")
                            put("photo", u?.photoUrl?.toString() ?: "")
                        }
                        sendAuthResult(true, "Đăng nhập Google thành công", userJson)
                    }.addOnFailureListener { e ->
                        sendAuthResult(false, "Lỗi Firebase Auth: ${e.message}", null)
                    }
                } catch (e: Exception) {
                    sendAuthResult(false, "Lỗi Credential Manager: ${e.message}", null)
                }
            }
        }

        @JavascriptInterface
        fun signOut() { auth.signOut() }

        @JavascriptInterface
        fun isAndroidApp(): Boolean = true
    }

    private fun sendAuthResult(success: Boolean, message: String, user: JSONObject?) {
        val payload = JSONObject().apply {
            put("success", success)
            put("message", message)
            if (user != null) put("user", user)
        }
        webView.post { webView.evaluateJavascript("window.onAndroidGoogleAuth && window.onAndroidGoogleAuth($payload);", null) }
    }
}
