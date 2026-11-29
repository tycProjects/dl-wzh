package com.nexora.studio;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.os.Handler;
import android.os.Looper;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebStorage;
import org.json.JSONObject;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hosts the Nexora UI (assets/index.html).
 * To load the UI from your own hosting instead, set HOME_URL to your https address.
 * Only use a host you control: the page gets the NexoraBridge object.
 */
public class MainActivity extends AppCompatActivity {

    private static final String HOME_URL = "file:///android_asset/index.html";

    private static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";

    private static final String PROFILE_JS = """
(function(){
 try{
  var el=document.getElementById("__UNIVERSAL_DATA_FOR_REHYDRATION__");
  if(!el)return null;
  var d=JSON.parse(el.textContent);
  function find(o,n){
    if(!o||typeof o!=="object"||n>7)return null;
    if(o.userInfo&&o.userInfo.stats&&o.userInfo.user)return o.userInfo;
    for(var k in o){var r=find(o[k],n+1);if(r)return r}
    return null
  }
  var ui=find(d,0);
  if(ui){
    var u=ui.user,s=ui.stats;
    return {ok:true,id:u.uniqueId||"",name:u.nickname||u.uniqueId||"",avatar:u.avatarLarger||u.avatarMedium||u.avatarThumb||"",bio:u.signature||"",verified:!!u.verified,followers:s.followerCount||0,following:s.followingCount||0,likes:s.heartCount||s.heart||0,videos:s.videoCount||0}
  }
  var sc=d.__DEFAULT_SCOPE__||{};
  var ac=sc["webapp.app-context"];
  var me=ac&&ac.user;
  if(me&&me.uniqueId&&location.pathname.indexOf("/@")!==0)return {go:"https://www.tiktok.com/@"+encodeURIComponent(me.uniqueId)};
  return null
 }catch(e){return null}
})()
""";

    private WebView web;
    private WebView profileWeb;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private ValueCallback<Uri[]> chooser;
    private final Map<String, SaveSession> sessions = new ConcurrentHashMap<>();

    private static class SaveSession {
        OutputStream out;
        Uri uri;
        File file;
    }

    private final ActivityResultLauncher<Intent> picker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Uri[] uris = WebChromeClient.FileChooserParams.parseResult(
                        result.getResultCode(), result.getData());
                if (chooser != null) {
                    chooser.onReceiveValue(uris);
                    chooser = null;
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT < 29
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
        }

        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);

        web.addJavascriptInterface(new Bridge(), "NexoraBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String scheme = u.getScheme() == null ? "" : u.getScheme();
                if (scheme.equals("file")) return false;
                if (scheme.equals("http") || scheme.equals("https")) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, u));
                    } catch (ActivityNotFoundException ignored) { }
                }
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (chooser != null) chooser.onReceiveValue(null);
                chooser = callback;
                try {
                    picker.launch(params.createIntent());
                } catch (ActivityNotFoundException e) {
                    chooser = null;
                    return false;
                }
                return true;
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                final OnBackPressedCallback self = this;
                web.evaluateJavascript("window.nxBack ? window.nxBack() : false", value -> {
                    if (!"true".equals(value)) {
                        self.setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                    }
                });
            }
        });

        web.loadUrl(HOME_URL);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.evaluateJavascript("window.nxResume && window.nxResume()", null);
    }

    @Override
    protected void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (profileWeb != null) {
            profileWeb.destroy();
            profileWeb = null;
        }
        for (SaveSession s : sessions.values()) {
            try { if (s.out != null) s.out.close(); } catch (Exception ignored) { }
        }
        sessions.clear();
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }

    /** Loads the logged-in TikTok profile page in a hidden WebView and reads the profile data. */
    private void loadProfile() {
        ui.removeCallbacksAndMessages(null);
        if (profileWeb != null) {
            profileWeb.destroy();
            profileWeb = null;
        }
        final WebView w = new WebView(this);
        profileWeb = w;
        WebSettings st = w.getSettings();
        st.setJavaScriptEnabled(true);
        st.setDomStorageEnabled(true);
        st.setUserAgentString(DESKTOP_UA);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String sc = request.getUrl().getScheme();
                return sc == null || !(sc.equals("http") || sc.equals("https"));
            }
        });
        w.loadUrl("https://www.tiktok.com/profile");

        final int[] tries = {0};
        ui.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (profileWeb != w) return;
                tries[0]++;
                w.evaluateJavascript(PROFILE_JS, value -> {
                    if (profileWeb != w) return;
                    boolean done = false;
                    if (value != null && value.startsWith("{")) {
                        try {
                            JSONObject o = new JSONObject(value);
                            if (o.optBoolean("ok")) {
                                web.evaluateJavascript("window.nxProfile && window.nxProfile(" + value + ")", null);
                                done = true;
                            } else if (o.has("go")) {
                                w.loadUrl(o.getString("go"));
                            }
                        } catch (Exception ignored) { }
                    }
                    if (done) {
                        w.destroy();
                        profileWeb = null;
                    } else if (tries[0] >= 20) {
                        web.evaluateJavascript("window.nxProfile && window.nxProfile(null)", null);
                        w.destroy();
                        profileWeb = null;
                    } else {
                        ui.postDelayed(this, 1000);
                    }
                });
            }
        }, 2000);
    }

    /** Methods the page can call through window.NexoraBridge */
    private class Bridge {

        /** NexoraBridge.openStudio('upload' | 'login') opens TikTok Studio in desktop mode. */
        @JavascriptInterface
        public void openStudio(String mode) {
            runOnUiThread(() -> {
                Intent i = new Intent(MainActivity.this, StudioActivity.class);
                i.putExtra("mode", mode);
                startActivity(i);
            });
        }

        /** True when a TikTok session (login) exists. */
        @JavascriptInterface
        public boolean isLoggedIn() {
            return StudioActivity.isLoggedIn();
        }

        /** Reads the TikTok profile; the result arrives in window.nxProfile(...). */
        @JavascriptInterface
        public void fetchProfile() {
            runOnUiThread(MainActivity.this::loadProfile);
        }

        /** Signs out of TikTok inside the app. */
        @JavascriptInterface
        public void logout() {
            runOnUiThread(() -> {
                CookieManager cm = CookieManager.getInstance();
                cm.removeAllCookies(null);
                cm.flush();
                WebStorage.getInstance().deleteAllData();
            });
        }

        /** Starts saving a video into Gallery (Movies/Nexora). Returns a session id or "ERR ...". */
        @JavascriptInterface
        public String beginSave(String name) {
            try {
                String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
                SaveSession s = new SaveSession();
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver cr = getContentResolver();
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Video.Media.DISPLAY_NAME, safe);
                    v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
                    v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Nexora");
                    v.put(MediaStore.Video.Media.IS_PENDING, 1);
                    s.uri = cr.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
                    if (s.uri == null) return "ERR could not create file";
                    s.out = cr.openOutputStream(s.uri);
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(
                            Environment.DIRECTORY_MOVIES), "Nexora");
                    if (!dir.exists() && !dir.mkdirs()) return "ERR storage permission needed";
                    s.file = new File(dir, safe);
                    s.out = new FileOutputStream(s.file);
                }
                if (s.out == null) return "ERR could not open file";
                String id = UUID.randomUUID().toString();
                sessions.put(id, s);
                return id;
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Appends one base64 chunk. Returns "ok" or "ERR ...". */
        @JavascriptInterface
        public String writeChunk(String id, String b64) {
            SaveSession s = sessions.get(id);
            if (s == null) return "ERR no session";
            try {
                s.out.write(Base64.decode(b64, Base64.DEFAULT));
                return "ok";
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Finishes the file and makes it visible in Gallery. Returns "ok" or "ERR ...". */
        @JavascriptInterface
        public String endSave(String id) {
            SaveSession s = sessions.remove(id);
            if (s == null) return "ERR no session";
            try {
                s.out.flush();
                s.out.close();
                if (s.uri != null) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Video.Media.IS_PENDING, 0);
                    getContentResolver().update(s.uri, v, null, null);
                } else if (s.file != null) {
                    MediaScannerConnection.scanFile(MainActivity.this,
                            new String[]{s.file.getAbsolutePath()}, new String[]{"video/mp4"}, null);
                }
                return "ok";
            } catch (Exception e) {
                return "ERR " + e.getMessage();
            }
        }

        /** Cancels a save and removes the partial file. */
        @JavascriptInterface
        public void abortSave(String id) {
            SaveSession s = sessions.remove(id);
            if (s == null) return;
            try { if (s.out != null) s.out.close(); } catch (Exception ignored) { }
            try {
                if (s.uri != null) getContentResolver().delete(s.uri, null, null);
                if (s.file != null) s.file.delete();
            } catch (Exception ignored) { }
        }
    }
}
