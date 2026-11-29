package com.generated.volleyclash;

import android.Manifest;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Dialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaScannerConnection;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebSettings;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import java.io.ByteArrayInputStream;
import java.io.File;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.media.MediaPlayer;
import android.view.TextureView;
import android.graphics.SurfaceTexture;
import android.view.Surface;
import android.graphics.Matrix;
import android.os.Vibrator;
import android.os.VibrationEffect;
import android.webkit.JavascriptInterface;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.core.content.FileProvider;
import androidx.core.view.WindowCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import androidx.core.app.NotificationCompat;
import com.google.firebase.messaging.FirebaseMessaging;
import android.os.CancellationSignal;
import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import org.json.JSONObject;

// Shows a themed loading screen (matching the app's dark background) the
// moment the app opens, and swaps it out for the WebView content only once
// the page has actually finished loading -- so opening the app never shows
// a blank white flash while the WebView engine spins up.
//
// Also wires up onShowFileChooser: a plain WebView does NOT respond to
// <input type="file"> clicks out of the box -- without this override,
// tapping a file-upload control silently does nothing, which is the most
// common "the button doesn't work" complaint for wrapped web apps that
// let the user pick a file.
//
// And a DownloadListener: a plain WebView also does NOT know what to do
// with a link to a downloadable file (an APK, a zip, etc) -- without this,
// tapping a "Download" link just fails to navigate anywhere and the app
// appears to do nothing / falls back to showing the page underneath it.
// Downloads are handed off to Android's own DownloadManager (see
// startDownload below), which shows a real system notification for
// progress and completion and makes the file findable afterward. If what
// finished downloading is itself a .apk, this also offers the system
// installer straight away (see requestInstall/launchInstall) instead of
// making the user go find the file themselves -- every other kind of
// download still just lands in the Downloads folder, same as before.
public class MainActivity extends AppCompatActivity {

    private static final int FILE_CHOOSER_REQUEST_CODE = 51426;
    private static final int STORAGE_PERMISSION_REQUEST_CODE = 51427;
    // Covers both getUserMedia() resources a page can ask for -- camera and
    // mic -- since a page can (and video-chat widgets often do) ask for
    // both in the same PermissionRequest; see onPermissionRequest below.
    private static final int WEB_MEDIA_PERMISSION_REQUEST_CODE = 51428;
    private static final int NOTIFICATION_PERMISSION_REQUEST_CODE = 51429;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 51430;
    // Handled the same way STORAGE_PERMISSION_REQUEST_CODE/pendingDownload
    // is above: Android 8+ requires the user to explicitly allow this app
    // to install packages before ACTION_VIEW on an APK does anything, so if
    // that's not granted yet this is parked here and resumed from
    // onActivityResult once the user comes back from that settings screen.
    private static final int INSTALL_PERMISSION_REQUEST_CODE = 51431;
    private Uri pendingInstallUri;
    // Synthetic https origin standing in for file:///android_asset/ now that
    // the wrapped site's files are compiled into EmbeddedAssets rather than
    // sitting in a real assets/ folder -- shouldInterceptRequest below
    // resolves anything under this origin by decoding the matching
    // EmbeddedAssets entry instead of the OS resolving it against disk.
    private static final String EMBED_HOST = UrlObfuscator.decode(new int[] { 71, 58, 25, 252, 216, 240, 198, 39, 66, 43, 7, 225, 199, 166, 132, 100, 49, 82, 50, 31, 250, 214, 246 }, 47);
    // Branded "page didn't load"/"no internet" screens, and the exit-dialog
    // text below -- all AES-encrypted and compiled straight into
    // libscreennative.so (see native/screennative.c, written by
    // writeNativeScreenModule in server.js), so none of it sits as plain
    // text -- or even as Java bytecode -- in the APK at all; only this
    // native call crosses into classes.dex. Decrypted once, on first use,
    // and cached -- nativeDecryptScreen() does real work (AES) each call,
    // not something to repeat on every WebView error.
    static { System.loadLibrary(UrlObfuscator.decode(new int[] { 51, 60, 12, 248, 217, 181, 148, 120, 76, 62, 0, 240 }, 64)); }
    private static native String nativeDecryptScreen(int id);
    private static final int ERROR_PAGE_HTML_ID = 0;
    private static final int NO_INTERNET_PAGE_HTML_ID = 1;
    private static final int EXIT_DIALOG_TITLE_ID = 2;
    private static final int EXIT_DIALOG_MESSAGE_ID = 3;
    private static final int EXIT_DIALOG_EXIT_BTN_ID = 4;
    private static final int EXIT_DIALOG_STAY_BTN_ID = 5;
    private static final int ZOOM_LOCK_JS_ID = 6;
    private static final int NATIVE_FEEL_JS_ID = 7;
    private static final int ELASTIC_PULL_JS_ID = 8;
    private static final int EXIT_THEME_JS_ID = 9;
    private static final int DOWNLOAD_NAME_JS_ID = 10;
    private static final int VIDEO_LOADER_JS_ID = 11;
    private static final int SHOW_OPEN_FILE_PICKER_POLYFILL_ID = 12;
    private static final int RESOURCE_ERROR_JS_ID = 13;
    private static final int CLICK_LOADER_JS_ID = 14;
    private String errorPageHtmlCache;
    private String noInternetPageHtmlCache;
    private String getErrorPageHtml() {
        if (errorPageHtmlCache == null) errorPageHtmlCache = nativeDecryptScreen(ERROR_PAGE_HTML_ID);
        return errorPageHtmlCache;
    }
    private String getNoInternetPageHtml() {
        if (noInternetPageHtmlCache == null) noInternetPageHtmlCache = nativeDecryptScreen(NO_INTERNET_PAGE_HTML_ID);
        return noInternetPageHtmlCache;
    }

    // Page-level script: placeholders for failed images / iframes, reload bar for
    // failed scripts and stylesheets (see RESOURCE_ERROR_JS in server.js) --
    // native-only now, like the fields above (see native/screennative.c).
    private static final String RESOURCE_ERROR_JS = nativeDecryptScreen(RESOURCE_ERROR_JS_ID);

    // True when the failure is about connectivity rather than a bad response:
    // the device has no usable network, or Chromium reported a network-level code.
    private boolean isOfflineError(String description) {
        try {
            if (connectivityManager != null) {
                Network n = connectivityManager.getActiveNetwork();
                NetworkCapabilities caps = n == null ? null : connectivityManager.getNetworkCapabilities(n);
                if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return true;
            }
        } catch (Exception ignored) {}
        if (description == null) return false;
        String d = description.toUpperCase();
        return d.contains(UrlObfuscator.decode(new int[] { 24, 62, 219, 235, 159, 162, 78, 126, 22, 44, 206, 245, 134, 171, 77, 108, 4, 35, 43, 219, 249 }, 81)) || d.contains(UrlObfuscator.decode(new int[] { 44, 192, 237, 250, 129, 179, 83, 111, 5, 43, 221, 228, 153, 185, 66, 118, 22 }, 98))
            || d.contains(UrlObfuscator.decode(new int[] { 61, 215, 229, 135, 160, 92, 102, 19, 40, 194, 232, 134, 160, 67, 97 }, 115)) || d.contains(UrlObfuscator.decode(new int[] { 199, 236, 140, 175, 69, 92, 106, 20, 51, 213, 229, 141, 177, 90, 115, 17, 43, 220, 231, 133 }, 132))
            || d.contains(UrlObfuscator.decode(new int[] { 212, 240, 151, 160, 84, 99, 28, 49, 216, 226, 153, 175, 72, 107, 15, 39, 199, 232, 134 }, 149)) || d.contains(UrlObfuscator.decode(new int[] { 246, 151, 171, 91, 123, 30, 35, 48, 208, 243, 153, 184, 78, 112, 23, 57, 201, 243, 149, 186, 94, 116, 20 }, 166));
    }

    // Friendly {title, message} for one failure ("HTTP 404", "ERR_...", ...).
    private String[] errorCopy(String code) {
        String c = code == null ? "" : code;
        if (c.startsWith(UrlObfuscator.decode(new int[] { 255, 130, 161, 68, 19 }, 183))) {
            int status = 0;
            try { status = Integer.parseInt(c.substring(5).trim()); } catch (Exception ignored) {}
            if (status == 404 || status == 410) {
                return new String[]{UrlObfuscator.decode(new int[] { 159, 130, 38, 70, 37, 13, 165, 213, 224, 185, 151, 115, 88, 123, 14, 241, 217, 163 }, 200),
                    UrlObfuscator.decode(new int[] { 142, 144, 118, 66, 117, 13, 252, 199, 246, 130, 106, 14, 33, 3, 228, 193, 160, 134, 96, 6, 35, 11, 241, 130, 168, 147, 145, 57, 73, 124, 19, 255, 203, 189, 217, 54, 124, 32, 83, 255, 208, 169, 207, 102, 76, 58, 14, 170, 203, 173, 130, 104, 5, 41, 12, 244, 196, 164, 255, 145, 111, 28, 41, 31, 244, 215, 161, 147, 113, 26 }, 217)};
            }
            if (status >= 500 || status == 408 || status == 429) {
                return new String[]{UrlObfuscator.decode(new int[] { 185, 102, 69, 34, 18, 237, 205, 173, 133, 33, 66, 77, 49, 22, 249 }, 234),
                    UrlObfuscator.decode(new int[] { 175, 114, 88, 44, 87, 249, 219, 177, 212, 97, 17, 63, 1, 174, 216, 191, 199, 42, 71, 39, 19, 166, 220, 171, 150, 44, 1, 25, 48, 11, 189, 223, 186, 148, 57, 72, 56, 29, 240, 148, 186, 134, 49, 81, 40, 15, 228, 194, 231, 202, 107, 93, 51, 70, 235, 203, 227, 146, 115, 79, 82, 55, 14, 249, 200, 244 }, 251)};
            }
            return new String[]{UrlObfuscator.decode(new int[] { 77, 72, 41, 12, 251, 212, 230, 129, 97, 77, 43, 4, 228 }, 268),
                UrlObfuscator.decode(new int[] { 68, 83, 46, 90, 253, 215, 185, 209, 97, 20, 59, 19, 231, 213, 239, 143, 110, 79, 46, 25, 250, 136, 179, 137, 37, 80, 43, 11, 242, 128, 205, 183, 154, 116, 79, 122, 23, 247, 192, 248 }, 285)};
        }
        return new String[]{UrlObfuscator.decode(new int[] { 96, 61, 28, 245, 219, 166, 132, 98, 76, 106, 30, 237, 201, 178, 197, 119, 74, 38, 4, 247, 254, 199, 174 }, 51),
            UrlObfuscator.decode(new int[] { 19, 6, 162, 194, 175, 170, 146, 121, 82, 124, 14, 185, 212, 184, 151, 113, 20, 39, 26, 248, 195, 239, 156, 100, 75, 35, 30, 169, 198, 168, 145, 43, 4, 26, 13, 244, 128, 220, 191, 147, 60, 75, 53, 18, 253, 151, 191, 129, 52, 82, 53, 16, 249, 193, 226, 205, 110, 94, 62, 73, 230, 200, 230, 149, 118, 76, 47, 8, 243, 250, 205, 243 }, 68)};
    }

    // Tells RESOURCE_ERROR_JS that a sub-resource failed, so a failed iframe can
    // swap in a small notice (iframes get no reliable error event of their own).
    private void reportFrameFailure(WebView view, String failedUrl) {
        try {
            view.evaluateJavascript(
                UrlObfuscator.decode(new int[] { 34, 29, 253, 214, 190, 135, 33, 113, 18, 24, 242, 236, 187, 137, 106, 67, 3, 5, 234, 206, 164, 132, 217, 56, 74, 53, 21, 254, 214, 175, 217, 73, 106, 32, 10, 212, 195, 177, 130, 107, 107, 45, 2, 230, 204, 172, 207 }, 85) + org.json.JSONObject.quote(failedUrl) + ")", null);
        } catch (Exception ignored) {}
    }

    // Picks and fills in the right error page for one specific failure.
    private String renderErrorPage(String description, String failingUrl) {
        if (isOfflineError(description)) {
            String appName = UrlObfuscator.decode(new int[] { 18, 237, 205, 176, 194, 96, 80, 79 }, 102);
            try {
                appName = getApplicationInfo().loadLabel(getPackageManager()).toString();
            } catch (Exception ignored) {}
            return getNoInternetPageHtml().replace(UrlObfuscator.decode(new int[] { 40, 201, 244, 132, 163, 77, 127, 17, 34, 203, 242, 147 }, 119), android.text.TextUtils.htmlEncode(appName));
        }
        String code = (description == null || description.trim().isEmpty() || UrlObfuscator.decode(new int[] { 230, 210, 170, 137 }, 136).equals(description))
            ? UrlObfuscator.decode(new int[] { 220, 234, 133, 169, 64, 122, 24, 60, 222, 231, 129 }, 153) : description.replace(UrlObfuscator.decode(new int[] { 196, 172, 156, 61, 28 }, 170), "").trim();
        // Raw codes (HTTP 404, net::ERR_...) and host names would give away that
        // this is a wrapped site, so the screen only shows an opaque reference
        // code. The real detail still goes to logcat for debugging.
        android.util.Log.w("AppError", code + " @ " + failingUrl);
        String shownCode;
        if (code.startsWith(UrlObfuscator.decode(new int[] { 243, 142, 173, 72, 23 }, 187))) {
            shownCode = "E" + code.substring(5).trim();
        } else {
            shownCode = String.format(java.util.Locale.US, UrlObfuscator.decode(new int[] { 137, 206, 58, 29, 16 }, 204), code.hashCode() & 0xFFFF);
        }
        String[] copy = errorCopy(code);
        return getErrorPageHtml()
            .replace(UrlObfuscator.decode(new int[] { 130, 163, 94, 104, 11, 39, 212, 249, 145, 177, 76, 109 }, 221), android.text.TextUtils.htmlEncode(shownCode))
            .replace(UrlObfuscator.decode(new int[] { 177, 82, 105, 25, 56, 214, 252, 142, 178, 73, 97, 28, 61 }, 238), android.text.TextUtils.htmlEncode(copy[0]))
            .replace(UrlObfuscator.decode(new int[] { 160, 65, 120, 14, 41, 197, 244, 139, 176, 73, 106 }, 255), android.text.TextUtils.htmlEncode(copy[1]))
            .replace(UrlObfuscator.decode(new int[] { 79, 112, 11, 63, 222, 244, 154, 187, 65, 106, 7, 55, 221, 252, 157 }, 272), UrlObfuscator.decode(new int[] { 113, 47, 52, 27, 189, 213, 175, 218, 120, 95, 54, 31, 251 }, 289))
            .replace(UrlObfuscator.decode(new int[] { 104, 9, 61, 219, 254, 151, 174, 69, 125, 2, 50, 211 }, 55), "");
    }

    private ValueCallback<Uri[]> filePathCallback;
    // See the WebViewCompat.addDocumentStartJavaScript call in onCreate and
    // the onPageStarted fallback below for why this exists in two places.
    private boolean documentStartScriptSupported = false;
    // Stops the *page itself* from being pinch-zoomed / double-tap-zoomed
    // like a browser tab, while leaving pages' OWN pinch gestures (maps,
    // image viewers, canvases, anything driven by JS touch/pointer
    // events) fully working. What it does, and deliberately doesn't do:
    //  - Forces a fixed-scale viewport tag as soon as <head> exists and
    //    keeps it forced (a MutationObserver scoped to <head> only), so a
    //    site can't re-enable page zoom after load. A viewport tag only
    //    controls zoom of the page; it never stops a map from receiving
    //    two-finger touch events and zooming itself.
    //  - Sets touch-action: manipulation at ZERO specificity (:where), so
    //    double-tap-zoom is off by default but any rule the site (or a map
    //    library) declares -- touch-action: none, pan-x pan-y, etc. --
    //    still wins on its own element. It's intentionally NOT pan-x
    //    pan-y: that value also strips pinch-zoom from a descendant that
    //    declares it, which is exactly how a zoomable widget would get
    //    broken. Elements/pages that need every gesture delivered to their
    //    own JS can add the attribute data-allow-zoom (or class
    //    allow-zoom) for touch-action: none on that element.
    //  - Runs in the top frame only. Embedded iframes (e.g. Google Maps
    //    embeds) are left completely alone, so they pinch-zoom normally.
    //  - Does NOT preventDefault any touch / wheel / gesture event, so
    //    nothing a page does with its own gestures can be intercepted.
    // Idempotent (__zoomLockBound), so injecting it from several places is
    // harmless.
    private static final String ZOOM_LOCK_JS = nativeDecryptScreen(ZOOM_LOCK_JS_ID);
    // Removes the grey tap flash, the long-press callout and accidental text
    // selection so the page behaves like a native screen. Inputs, textareas
    // and contenteditable stay fully selectable/typeable; a site can opt any
    // element back in with data-allow-select. Zero-specificity (:where), so
    // a site's own user-select rules still win. Idempotent.
    private static final String NATIVE_FEEL_JS = nativeDecryptScreen(NATIVE_FEEL_JS_ID);
    // Elastic pull for pages that scroll inside their own boxes (web-app style
    // layouts, drawers, lists, chats): the system's stretch only ever reaches the
    // page's own scroll, so a site whose content lives in an inner scroller got
    // none. Pulling past the top or bottom of such a scroller moves its content
    // with a rubber-band curve and springs it back on release; a fast fling into
    // an edge gives a small bump. Only the scroller's children are moved (the
    // scroller keeps clipping them), and only while a pull is active. Never
    // preventDefaults a touch, skips inputs, maps, canvas and video, and does
    // nothing when the page itself scrolls (the system's own stretch handles
    // that). A site can opt out with data-no-elastic on <html>. Idempotent.
    // Each piece below is deliberately over 500 characters: the String
    // protection pass rewrites shorter literals into runtime decode() calls,
    // and thousands of those in one static initializer fail with "code too
    // large". Longer pieces stay plain compile-time constants.
    private static final String ELASTIC_PULL_JS = nativeDecryptScreen(ELASTIC_PULL_JS_ID);
    // Reads the live page (background behind the screen centre, theme-color,
    // the first real button's color and corner radius) so the exit dialog can
    // be dressed to match whatever site the app wraps. Read-only; returns '{}'
    // on any error and the dialog falls back to the app's bar color.
    private static final String EXIT_THEME_JS = nativeDecryptScreen(EXIT_THEME_JS_ID);
    // Universal video loading indicator. Any <video> on any page that is
    // still fetching/buffering gets a spinner overlay (fades in, removed once
    // it can play), so the user never stares at a blank/grey box. Pure JS,
    // no per-site config; picks up videos added later too. Overlay is a
    // separate fixed element, so the page's own DOM/layout is untouched.
    // Idempotent (__vidLoaderBound).
    // Records the name a page gives an <a download="..."> link (also for
    // anchors clicked from script) so blob:/data: downloads keep it.
    private static final String DOWNLOAD_NAME_JS = nativeDecryptScreen(DOWNLOAD_NAME_JS_ID);
    private static final String VIDEO_LOADER_JS = nativeDecryptScreen(VIDEO_LOADER_JS_ID);
    private static final String CLICK_LOADER_JS = nativeDecryptScreen(CLICK_LOADER_JS_ID);
    // Best-effort polyfill for the File System Access API
    // (window.showOpenFilePicker), shared by both injection paths below.
    // Plain android.webkit.WebView has never implemented this API (it's
    // Chrome-desktop/modern-mobile-Chrome only -- see caniuse/MDN), so any
    // site written against it -- rather than the older
    // <input type="file"> + .click() pattern -- just throws
    // "showOpenFilePicker is not a function" the moment its own upload
    // button is tapped, which looks to the user exactly like the button
    // silently doing nothing. This reroutes that call through a real
    // hidden <input type=file> instead, which
    // WebChromeClient.onShowFileChooser below already knows how to handle.
    private static final String SHOW_OPEN_FILE_PICKER_POLYFILL = nativeDecryptScreen(SHOW_OPEN_FILE_PICKER_POLYFILL_ID);
    private String[] pendingDownload;
    // Field (not a local in onCreate) so onNewIntent -- fired for
    // shortcut taps / deep links / shares while the app's already running,
    // via the singleTask launch mode set in the manifest -- can act on the
    // same WebView instance instead of only being able to touch it from
    // inside onCreate.
    private WebView webView;
    private SwipeRefreshLayout swipeRefresh;
    // Safe-area plumbing (see applySafeArea / paintSystemBarScrims below).
    // The window is edge-to-edge; the WebView is inset by the system bars,
    // display cutout and on-screen keyboard, and these views paint the
    // status/navigation bar strips so they always match the page.
    private FrameLayout rootLayout;
    private SkeletonView navSkeletonRef;
    private BouncingDotsView navDotsRef;

    // Finds the layout recorded for a page the last time it finished loading,
    // keyed by origin + path (no query or fragment, no trailing slash) so the
    // same screen matches however it was reached. Null when never recorded.
    private String skeletonFor(String url) {
        if (url == null) return null;
        String k = url;
        int q = k.indexOf('?');
        if (q >= 0) k = k.substring(0, q);
        int hh = k.indexOf('#');
        if (hh >= 0) k = k.substring(0, hh);
        while (k.length() > 8 && k.endsWith("/")) k = k.substring(0, k.length() - 1);
        try {
            return getSharedPreferences(UrlObfuscator.decode(new int[] { 59, 12, 227, 201, 161, 151, 109, 79, 31, 41, 79 }, 72), MODE_PRIVATE).getString("p:" + k, null);
        } catch (Exception e) {
            return null;
        }
    }
    private View topScrim;
    private View bottomScrim;
    private View leftScrim;
    private View rightScrim;
    // Keyboard (IME) tracking -- see the insets listener in onCreate and
    // scrollFocusedFieldIntoView() below.
    private boolean imeWasVisible = false;
    private int lastImeBottom = 0;
    private final Runnable scrollFocusedFieldRunnable = new Runnable() {
        @Override public void run() { scrollFocusedFieldIntoView(); }
    };
    // Non-null once the page declares <meta name="theme-color">; then the
    // bar strips use that color instead of the page background.
    private Integer themeColorOverride = null;
    // Updated by AndroidBridge.reportScrollTop() below, driven by a
    // capture-phase JS scroll listener -- see the SwipeRefreshLayout
    // override above for why this exists instead of using the WebView's
    // own getScrollY().
    private volatile int lastKnownScrollTop = 0;
    // Whether the CURRENT drag started within the top "pull zone" (see
    // canChildScrollUp() override below). scrollTop alone can't tell a
    // page genuinely at its top apart from a dialog/sheet that just
    // opened and also happens to read scrollTop 0 -- a drag anywhere
    // inside that dialog would otherwise get read as "at the top, so
    // this must be a refresh pull" even though it's nowhere near the
    // actual top of the screen. Gating on where the gesture *started*
    // fixes that without needing the page to know anything about it.
    private volatile boolean lastTouchInPullZone = true;
    private Vibrator vibrator;
    // The project's OAuth Web client ID, pulled from google-services.json
    // at build time (see googleWebClientId in server.js) -- Credential
    // Manager needs this to know which Firebase/Google Cloud project to
    // ask for an ID token against; it is NOT a secret (it's the same ID
    // that ships inside any public web page's Firebase config) so baking
    // it in as a literal here is the same trust level as the rest of
    // google-services.json already being bundled into this build.
    private static final String GOOGLE_WEB_CLIENT_ID = UrlObfuscator.decode(new int[] { 49, 12, 227, 198, 166, 206, 60, 29, 104, 70, 187, 155, 251, 221, 58, 29, 123, 92, 179, 158, 232, 210, 96, 17, 48, 14, 25, 168, 210, 233, 157, 116, 81, 107, 4, 165, 195, 187, 199, 100, 93, 102, 90, 235, 220, 185, 216, 59, 17, 62, 94, 177, 194, 234, 130, 114, 81, 51, 113, 25, 242, 211, 188, 150, 124, 77, 36, 19, 231, 215, 188, 156, 101, 85, 33, 26, 163, 207, 164, 135 }, 89);
    private CredentialManager credentialManager;

    // The WebView's own in-progress camera/mic request (e.g. a QR scanner
    // or a video-chat widget using getUserMedia) while we go ask Android
    // for the runtime CAMERA/RECORD_AUDIO permission(s) -- resumed in
    // onRequestPermissionsResult once that answer comes back, see
    // onPermissionRequest below.
    private PermissionRequest pendingWebPermissionRequest;
    // Same idea for a page calling navigator.geolocation.getCurrentPosition/
    // watchPosition -- WebView surfaces that as
    // onGeolocationPermissionsShowPrompt rather than onPermissionRequest,
    // with its own callback type, so it needs its own pending pair instead
    // of reusing pendingWebPermissionRequest above.
    private String pendingGeoOrigin;
    private GeolocationPermissions.Callback pendingGeoCallback;

    // Used to auto-dismiss the offline screen the instant the OS reports a
    // connection is back, instead of making the user tap "retry" themselves.
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;
    // Explicitly re-triggers a media scan on every completed download (see
    // handleDownloadComplete below) -- MIUI/HyperOS (Xiaomi/POCO/Redmi) in
    // particular is known not to index files that a third-party app saved
    // to the shared Downloads folder via DownloadManager: the file is
    // genuinely on disk, it just never appears in their own Downloads/file
    // manager UI until something explicitly asks the OS to scan it.
    private BroadcastReceiver downloadCompleteReceiver;
    // The ID of the download THIS app most recently started, or -1 if none
    // is in flight. DownloadManager.ACTION_DOWNLOAD_COMPLETE is a system-
    // wide broadcast -- it fires for every download completing anywhere on
    // the device through the shared DownloadManager service, not just this
    // app's own. Without checking the completed download's ID against this
    // field, downloadCompleteReceiver would call notifyDownloadResult(true)
    // for ANY finished download (another app's, or a stray leftover from an
    // earlier tap), instantly marking the page's button "Downloaded" while
    // the actual file the user just requested was still genuinely
    // downloading in the system Download Manager -- this is what was fixed.
    private long pendingDownloadId = -1;

    // Tiny custom-drawn glyph for the offline screen: a signal dot with two
    // fading arcs above it, struck through -- avoids needing a drawable
    // resource just for one icon.
    // Flat, clean sad cat that peeks over the top edge of the exit dialog
    // (fits the "neko" theme). Drawn in a 100 x 64 unit box; the box's bottom
    // edge sits on the card's top edge, so the lower part of the head and the
    // paws are what rest on the card.
    private static class SadMascotView extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        SadMascotView(Context context) {
            super(context);
            fill.setStyle(Paint.Style.FILL);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 73, 185, 234, 246, 209, 49, 20 }, 106)));
        }

        private void shape(Canvas c, android.graphics.Path path, int color) {
            fill.setColor(color);
            c.drawPath(path, fill);
            c.drawPath(path, line);
        }

        @Override
        protected void onDraw(Canvas c) {
            float s = getWidth() / 100f;
            if (s <= 0) return;
            c.save();
            c.scale(s, s);
            int fur = Color.parseColor(UrlObfuscator.decode(new int[] { 88, 220, 141, 158, 194, 80, 119 }, 123));
            int pink = Color.parseColor(UrlObfuscator.decode(new int[] { 175, 237, 254, 168, 59, 100, 118 }, 140));
            line.setStrokeWidth(1.8f);

            android.graphics.Path earL = new android.graphics.Path();
            earL.moveTo(23, 36); earL.lineTo(26, 5); earL.lineTo(47, 20); earL.close();
            shape(c, earL, fur);
            android.graphics.Path earR = new android.graphics.Path();
            earR.moveTo(77, 36); earR.lineTo(74, 5); earR.lineTo(53, 20); earR.close();
            shape(c, earR, fur);
            android.graphics.Path inL = new android.graphics.Path();
            inL.moveTo(29, 28); inL.lineTo(30, 13); inL.lineTo(40, 21); inL.close();
            fill.setColor(pink); c.drawPath(inL, fill);
            android.graphics.Path inR = new android.graphics.Path();
            inR.moveTo(71, 28); inR.lineTo(70, 13); inR.lineTo(60, 21); inR.close();
            fill.setColor(pink); c.drawPath(inR, fill);

            android.graphics.Path head = new android.graphics.Path();
            head.addOval(new RectF(20, 18, 80, 72), android.graphics.Path.Direction.CW);
            shape(c, head, fur);

            fill.setColor(pink); c.drawPath(inL, fill);
            fill.setColor(pink); c.drawPath(inR, fill);

            line.setStrokeWidth(1.2f);
            line.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 190, 253, 158, 184, 33, 125, 103 }, 157)));
            c.drawLine(22, 47, 9, 44, line);
            c.drawLine(22, 52, 9, 53, line);
            c.drawLine(78, 47, 91, 44, line);
            c.drawLine(78, 52, 91, 53, line);
            line.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 141, 253, 174, 58, 29, 125, 88 }, 174)));

            fill.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 156, 239, 201, 46, 15, 111, 58 }, 191)));
            c.drawOval(new RectF(33.8f, 36.8f, 42.2f, 47.2f), fill);
            c.drawOval(new RectF(57.8f, 36.8f, 66.2f, 47.2f), fill);
            fill.setColor(Color.WHITE);
            c.drawCircle(36.8f, 40.4f, 1.7f, fill);
            c.drawCircle(60.8f, 40.4f, 1.7f, fill);
            c.drawCircle(39.6f, 44.4f, 0.9f, fill);
            c.drawCircle(63.6f, 44.4f, 0.9f, fill);

            line.setStrokeWidth(2.2f);
            c.drawLine(30.5f, 36.5f, 43.5f, 32.5f, line);
            c.drawLine(56.5f, 32.5f, 69.5f, 36.5f, line);

            line.setStrokeWidth(1.4f);
            android.graphics.Path tear = new android.graphics.Path();
            tear.moveTo(35.5f, 49f);
            tear.quadTo(31.5f, 55f, 35.5f, 58f);
            tear.quadTo(39.5f, 55f, 35.5f, 49f);
            shape(c, tear, Color.parseColor(UrlObfuscator.decode(new int[] { 243, 215, 75, 105, 116, 45, 178 }, 208)));

            android.graphics.Path nose = new android.graphics.Path();
            nose.moveTo(47.5f, 48f); nose.lineTo(52.5f, 48f); nose.lineTo(50f, 51f); nose.close();
            fill.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 194, 69, 39, 9, 104, 69, 222 }, 225))); c.drawPath(nose, fill);

            line.setStrokeWidth(1.8f);
            android.graphics.Path mouth = new android.graphics.Path();
            mouth.moveTo(50, 51); mouth.lineTo(50, 53.5f);
            mouth.moveTo(43.5f, 59f); mouth.quadTo(47f, 53.5f, 50, 53.5f);
            mouth.quadTo(53f, 53.5f, 56.5f, 59f);
            c.drawPath(mouth, line);

            line.setStrokeWidth(1.8f);
            for (int i = 0; i < 2; i++) {
                float px = i == 0 ? 31f : 69f;
                android.graphics.Path paw = new android.graphics.Path();
                paw.addOval(new RectF(px - 8f, 57f, px + 8f, 69f), android.graphics.Path.Direction.CW);
                shape(c, paw, fur);
                line.setStrokeWidth(1.2f);
                c.drawLine(px - 2.6f, 60f, px - 2.6f, 63.5f, line);
                c.drawLine(px + 2.6f, 60f, px + 2.6f, 63.5f, line);
                line.setStrokeWidth(1.8f);
            }
            c.restore();
        }
    }

    private static class SignalOffIcon extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        SignalOffIcon(Context context) {
            super(context);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h * 0.64f;
            float stroke = Math.max(w * 0.09f, 3f);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 209, 87, 2, 9, 92, 200, 233 }, 242)));
            canvas.drawCircle(cx, cy, stroke * 1.05f, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 32, 23, 36, 5, 30, 250, 137 }, 259)));
            float[] radii = {w * 0.24f, w * 0.38f};
            int[] alphas = {235, 130};
            for (int i = 0; i < radii.length; i++) {
                paint.setAlpha(alphas[i]);
                RectF arc = new RectF(cx - radii[i], cy - radii[i], cx + radii[i], cy + radii[i]);
                canvas.drawArc(arc, 208, 124, false, paint);
            }

            paint.setAlpha(255);
            paint.setColor(Color.parseColor(UrlObfuscator.decode(new int[] { 55, 117, 20, 71, 210, 154, 249 }, 276)));
            paint.setStrokeWidth(stroke * 1.1f);
            float pad = w * 0.14f;
            canvas.drawLine(pad, pad, w - pad, h - pad, paint);
        }
    }

    // Native-style indeterminate spinner for the nav-loading overlay and the
    // popup loader: a thin round-capped arc that grows and shrinks while it
    // rotates, the same motion as Material's circular progress indicator.
    // (Class keeps its old name so every call site picks it up unchanged.)
    private static class BouncingDotsView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcBox = new RectF();
        private int color;
        private float rotation = 0f;
        private ValueAnimator anim;

        BouncingDotsView(Context context, int color) {
            super(context);
            this.color = color;
            trackPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStyle(Paint.Style.STROKE);
            arcPaint.setStrokeCap(Paint.Cap.ROUND);
            setWillNotDraw(false);
            applyColor();
        }

        void setColor(int color) {
            this.color = color;
            applyColor();
            invalidate();
        }

        private void applyColor() {
            trackPaint.setColor(color);
            trackPaint.setAlpha(40);
            arcPaint.setColor(color);
            arcPaint.setShader(null);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            applyColor();
            int clear = Color.argb(0, Color.red(color), Color.green(color), Color.blue(color));
            arcPaint.setShader(new android.graphics.SweepGradient(
                w / 2f, h / 2f, new int[] { clear, color }, new float[] { 0f, 0.75f }));
        }

        // Only animates while actually on screen.
        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility == View.VISIBLE) {
                startAnim();
            } else {
                stopAnim();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            stopAnim();
        }

        private void startAnim() {
            if (anim != null) return;
            anim = ValueAnimator.ofFloat(0f, 360f);
            anim.setDuration(900);
            anim.setInterpolator(new android.view.animation.LinearInterpolator());
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(animator -> {
                rotation = (float) animator.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        private void stopAnim() {
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float size = Math.min(getWidth(), getHeight());
            if (size <= 0) return;
            float stroke = size * 0.07f;
            trackPaint.setStrokeWidth(stroke);
            arcPaint.setStrokeWidth(stroke);
            float d = size * 0.72f;
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            arcBox.set(cx - d / 2f, cy - d / 2f, cx + d / 2f, cy + d / 2f);
            canvas.drawOval(arcBox, trackPaint);
            canvas.save();
            canvas.rotate(rotation, cx, cy);
            canvas.drawArc(arcBox, 0f, 270f, false, arcPaint);
            canvas.restore();
        }
    }

    // Skeleton placeholder for the nav-loading overlay. It never invents a
    // layout: it only draws the block structure this device recorded the last
    // time that same page finished loading (see saveSkeleton in AndroidBridge).
    // A page the app hasn't seen yet has no recorded layout, so the overlay
    // shows just the page-colored screen with the spinner on top instead.
    // Colors come from the page's real background (setBase, called from
    // applyPageBackground): blocks are that color nudged toward white (dark
    // pages) or black (light pages), with one soft highlight band sweeping
    // across all of them together.
    private static class SkeletonView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        private final android.graphics.Matrix shaderMatrix = new android.graphics.Matrix();
        private android.graphics.LinearGradient shader;
        private float shaderBandW = -1f;
        private final int[] locA = new int[2];
        private final int[] locB = new int[2];
        private View target;
        private float[][] rects;
        private int baseColor, blockColor, glowColor;
        private float sweep = 0f;
        private ValueAnimator anim;

        SkeletonView(Context context, int base) {
            super(context);
            setWillNotDraw(false);
            setBase(base);
        }

        void setTarget(View v) {
            target = v;
        }

        private static int mix(int a, int b, float t) {
            int r = Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t);
            int g = Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t);
            int bl = Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
            return Color.rgb(r, g, bl);
        }

        void setBase(int base) {
            baseColor = base;
            float lum = 0.299f * Color.red(base) + 0.587f * Color.green(base) + 0.114f * Color.blue(base);
            boolean dark = lum < 140f;
            blockColor = mix(base, dark ? Color.WHITE : Color.BLACK, dark ? 0.08f : 0.07f);
            glowColor = mix(blockColor, Color.WHITE, dark ? 0.07f : 0.55f);
            shader = null;
            invalidate();
        }

        // Loads a recorded layout: a JSON array of [x, y, w, h, radius]
        // entries, all as fractions of the page viewport width/height.
        // Returns true when a usable layout was set, false (and clears any
        // old one) otherwise.
        boolean setLayoutJson(String json) {
            rects = null;
            if (json == null) return false;
            try {
                org.json.JSONArray arr = new org.json.JSONArray(json);
                int n = Math.min(arr.length(), 80);
                float[][] out = new float[n][];
                int k = 0;
                for (int i = 0; i < n; i++) {
                    org.json.JSONArray e = arr.optJSONArray(i);
                    if (e == null || e.length() < 5) continue;
                    out[k++] = new float[] {
                        (float) e.optDouble(0), (float) e.optDouble(1), (float) e.optDouble(2),
                        (float) e.optDouble(3), (float) e.optDouble(4)
                    };
                }
                if (k < 4) return false;
                rects = java.util.Arrays.copyOf(out, k);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, visibility);
            if (visibility == View.VISIBLE) {
                startAnim();
            } else {
                stopAnim();
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            stopAnim();
        }

        private void startAnim() {
            if (anim != null || rects == null) return;
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(1300);
            anim.setInterpolator(new android.view.animation.LinearInterpolator());
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(animator -> {
                sweep = (float) animator.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        private void stopAnim() {
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            if (w <= 0 || h <= 0) return;
            canvas.drawColor(baseColor);
            if (rects == null) return;

            float ox = 0f, oy = 0f, tw = w, th = h;
            if (target != null && target.getWidth() > 0 && target.getHeight() > 0) {
                target.getLocationInWindow(locA);
                getLocationInWindow(locB);
                ox = locA[0] - locB[0];
                oy = locA[1] - locB[1];
                tw = target.getWidth();
                th = target.getHeight();
            }

            float bandW = tw * 0.7f;
            if (shader == null || shaderBandW != bandW) {
                shader = new android.graphics.LinearGradient(0f, 0f, bandW, 0f,
                    new int[] { blockColor, glowColor, blockColor },
                    new float[] { 0f, 0.5f, 1f },
                    android.graphics.Shader.TileMode.CLAMP);
                shaderBandW = bandW;
            }
            shaderMatrix.setTranslate(ox - bandW + sweep * (tw + bandW), 0f);
            shader.setLocalMatrix(shaderMatrix);
            paint.setShader(shader);

            for (float[] r : rects) {
                float l = ox + r[0] * tw;
                float t = oy + r[1] * th;
                float rw = r[2] * tw;
                float rh = r[3] * th;
                if (rw < 2f || rh < 2f) continue;
                float rad = Math.min(r[4] * tw, Math.min(rw, rh) / 2f);
                box.set(l, t, l + rw, t + rh);
                canvas.drawRoundRect(box, rad, rad, paint);
            }
            paint.setShader(null);
        }
    }

    // Common contract for whatever's sitting in the splash slot -- either
    // the built-in text-animation view below (LoadingSplashView) or a
    // user-uploaded video/image (CustomSplashView, further down). Lets
    // onCreate hold either one behind a single 'loading' variable and just
    // call show()/hide() without caring which kind it actually got.
    private interface SplashController {
        void show();
        void hide();
        // Used only when the load has failed and the offline screen is
        // about to be shown in its place -- skips whatever grace period
        // (minimum display time / "let the intro video finish") hide()
        // normally respects for a successful load, so the splash can't
        // still be fading/playing underneath the offline UI.
        void hideImmediate();
    }

    // Startup loading screen -- five selectable ways the app's name
    // assembles itself on a near-black backdrop while the WebView loads
    // behind it: TUMBLE (letters drop, spin and spring into place), FADE
    // (the whole wordmark rises gently while it fades in), TYPEWRITER
    // (letters type in left-to-right behind a blinking cursor), PULSE
    // (expanding rings ping outward behind the name) and SLIDE (letters
    // glide in from alternating sides). Whichever style is picked, the
    // wordmark keeps a gentle breathing pulse once it's landed so a slow
    // connection still reads as "working" instead of stuck. Text size
    // scales up for short names so they don't look lost in the middle of
    // the screen.
    private static class LoadingSplashView extends FrameLayout implements SplashController {
        static final int STYLE_TUMBLE = 0;
        static final int STYLE_FADE = 1;
        static final int STYLE_TYPEWRITER = 2;
        static final int STYLE_PULSE = 3;
        static final int STYLE_SLIDE = 4;
        static final int STYLE_NONE = 5;

        // Flat speed multiplier baked in from the Options tab's Slow /
        // Normal / Fast choice (1.6 / 1.0 / 0.6) -- every entrance
        // duration and delay below is passed through sd()/sdi() so the
        // whole animation plays slower or faster without changing what
        // it actually does.
        static final float SPEED_MULT = 1f;

        private static long sd(long ms) { return Math.round(ms * SPEED_MULT); }
        private static int sdi(int ms) { return (int) Math.round(ms * SPEED_MULT); }

        private final int style;
        private final View[] letters;
        private final LinearLayout row;
        private final View cursor;
        private final View[] rings;
        private final View barTrack;
        private final View barFill;
        private View barWrap;
        private int barFillWidth;
        private int barTrackWidthPx;
        private ValueAnimator idlePulse;
        private ValueAnimator cursorBlink;
        private ValueAnimator barAnim;
        private final Handler ringHandler = new Handler(Looper.getMainLooper());
        private final Runnable ringLoop = this::runRingLoop;
        private final Handler hideHandler = new Handler(Looper.getMainLooper());
        // Wall-clock time show() was called, and how long the entrance
        // animation needs to fully play out (the per-style value returned by
        // showTumble/showFade/etc, in ms). The page behind this view -- often
        // a local file:///android_asset/ asset -- can finish loading in just
        // a few milliseconds, well before a multi-letter entrance (staggered
        // tumble/typewriter/slide) has visually completed. Without tracking
        // this, hide() would cancel those in-flight per-letter animations
        // immediately, so the name appears to snap or cut off mid-motion
        // instead of finishing. hide() uses these two fields to wait out
        // whatever's left of the entrance before it starts fading out.
        private long showStartTime;
        private long minDisplayMs;

        LoadingSplashView(Context context, int bgColor, String appName, int style) {
            super(context);
            this.style = style;
            // Flat black/gray only -- fixed near-black navy (#10151C, see
            // splashBgColor), no color tint from the site's own accent.
            setBackgroundColor(bgColor);
            setVisibility(View.INVISIBLE);
            setAlpha(0f);

            float density = context.getResources().getDisplayMetrics().density;
            String name = (appName == null || appName.trim().isEmpty()) ? UrlObfuscator.decode(new int[] { 100, 52, 19 }, 293) : appName.trim().toUpperCase();

            // Pulse-ring style gets a few concentric ring outlines behind
            // everything else, pinging outward on a loop -- every other
            // style skips this entirely (empty array, loop never starts).
            if (style == STYLE_PULSE) {
                rings = new View[3];
                for (int i = 0; i < rings.length; i++) {
                    View ring = new View(context);
                    GradientDrawable ringBg = new GradientDrawable();
                    ringBg.setShape(GradientDrawable.OVAL);
                    ringBg.setColor(Color.TRANSPARENT);
                    ringBg.setStroke((int) (1.6f * density), withAlpha(Color.WHITE, 110));
                    ring.setBackground(ringBg);
                    int ringSize = (int) (120 * density);
                    FrameLayout.LayoutParams ringParams = new FrameLayout.LayoutParams(ringSize, ringSize);
                    ringParams.gravity = Gravity.CENTER;
                    ring.setAlpha(0f);
                    addView(ring, ringParams);
                    rings[i] = ring;
                }
            } else {
                rings = new View[0];
            }

            // Everything else stacks vertically -- the wordmark, then a
            // slim loading bar underneath it -- centered as one unit.
            LinearLayout column = new LinearLayout(context);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams columnParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            columnParams.gravity = Gravity.CENTER;
            addView(column, columnParams);

            // The wordmark row that holds each letter -- see
            // buildLetterView() below for how each one is actually styled
            // (light system weight, wide tracking, soft glow -- a clean,
            // minimal, "quick loading" look rather than a heavy one).
            row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            column.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            float baseSize = letterSizeFor(name.length());
            int glowColor = Color.WHITE;
            letters = new View[name.length()];
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                boolean isFirst = i == 0;
                View letterView = buildLetterView(context, c, isFirst, baseSize, density, glowColor);
                letterView.setAlpha(0f);
                row.addView(letterView);
                letters[i] = letterView;
            }

            // A slim indeterminate loading bar under the wordmark -- a
            // faint track with a brighter segment that slides back and
            // forth the whole time the page is loading, instead of the
            // soft glow the splash used to sit on.
            int barTrackWidth = (int) (108 * density);
            int barHeight = (int) (3 * density);
            barFillWidth = (int) (38 * density);

            barTrack = new View(context);
            GradientDrawable trackBg = new GradientDrawable();
            trackBg.setShape(GradientDrawable.RECTANGLE);
            trackBg.setCornerRadius(barHeight / 2f);
            trackBg.setColor(withAlpha(Color.WHITE, 32));
            barTrack.setBackground(trackBg);

            barFill = new View(context);
            GradientDrawable fillBg = new GradientDrawable();
            fillBg.setShape(GradientDrawable.RECTANGLE);
            fillBg.setCornerRadius(barHeight / 2f);
            fillBg.setColor(Color.WHITE);
            barFill.setBackground(fillBg);

            FrameLayout barWrap = new FrameLayout(context);
            FrameLayout.LayoutParams trackLp = new FrameLayout.LayoutParams(barTrackWidth, barHeight);
            trackLp.gravity = Gravity.CENTER;
            barWrap.addView(barTrack, trackLp);
            FrameLayout.LayoutParams fillLp = new FrameLayout.LayoutParams(barFillWidth, barHeight);
            fillLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
            barWrap.addView(barFill, fillLp);
            barWrap.setAlpha(0f);

            LinearLayout.LayoutParams barWrapLp = new LinearLayout.LayoutParams(barTrackWidth, barHeight);
            barWrapLp.topMargin = (int) (24 * density);
            column.addView(barWrap, barWrapLp);
            this.barWrap = barWrap;
            barTrackWidthPx = barTrackWidth;

            // Typewriter style gets a thin blinking cursor bar right after
            // the last letter -- every other style never adds it to the row.
            if (style == STYLE_TYPEWRITER) {
                cursor = new View(context);
                cursor.setBackgroundColor(Color.WHITE);
                int cursorWidth = (int) (3 * density);
                int cursorHeight = (int) (baseSize * density * 0.95f);
                LinearLayout.LayoutParams cursorParams = new LinearLayout.LayoutParams(cursorWidth, cursorHeight);
                cursorParams.leftMargin = (int) (4 * density);
                cursor.setAlpha(0f);
                row.addView(cursor, cursorParams);
            } else {
                cursor = null;
            }
        }

        // Builds one letter as a single, lightweight TextView -- the
        // system's medium Roboto weight rather than a heavy bold, wide
        // letter-spacing, and just a soft white glow (no color tint, no
        // hard outline) -- the clean, minimal, quick-loading wordmark
        // feel of something like Facebook Lite's splash rather than a
        // bold caption-style treatment. Every letter matches the size,
        // weight and brightness the first letter used to have alone, so
        // the whole name reads as one consistently bold wordmark instead
        // of one emphasized letter followed by smaller ones.
        private static View buildLetterView(Context context, char c, boolean isFirst, float baseSize, float density, int glowColor) {
            String txt = c == ' ' ? " " : String.valueOf(c);
            TextView letter = new TextView(context);
            letter.setText(txt);
            letter.setTypeface(Typeface.create(UrlObfuscator.decode(new int[] { 72, 59, 23, 235, 154, 165, 144, 102, 90, 52, 92, 253, 202, 170, 132, 121, 70 }, 59), Typeface.NORMAL));
            letter.setTextSize(baseSize * 1.3f);
            letter.setLetterSpacing(0.14f);
            letter.setTextColor(Color.WHITE);
            letter.setShadowLayer(16f, 0f, 0f, withAlpha(glowColor, 110));
            return letter;
        }

        // Shorter names get noticeably bigger text -- a 3-4 letter name at
        // the same size as a long one would look lost in the middle of the
        // screen, so scale it up as the name gets shorter.
        private static float letterSizeFor(int nameLength) {
            if (nameLength <= 4) return 54f;
            if (nameLength <= 6) return 44f;
            if (nameLength <= 9) return 35f;
            if (nameLength <= 13) return 27f;
            return 22f;
        }

        private static int withAlpha(int color, int alpha) {
            return (color & 0x00FFFFFF) | (alpha << 24);
        }

        // Fades in the backdrop + loading bar, then hands off to whichever
        // entrance the chosen style uses for the letters. Safe to call
        // again after hide() -- resets every child first.
        public void show() {
            stopIdlePulse();
            hideHandler.removeCallbacksAndMessages(null);
            animate().cancel();
            barWrap.animate().cancel();
            setVisibility(View.VISIBLE);
            setAlpha(0f);
            barWrap.setAlpha(0f);

            animate().alpha(1f).setDuration(sd(360)).start();
            barWrap.animate().alpha(1f).setStartDelay(sd(160)).setDuration(sd(500)).start();
            startBarAnim();

            long idleStart;
            switch (style) {
                case STYLE_FADE:
                    idleStart = showFade();
                    break;
                case STYLE_TYPEWRITER:
                    idleStart = showTypewriter();
                    break;
                case STYLE_PULSE:
                    idleStart = showPulse();
                    break;
                case STYLE_SLIDE:
                    idleStart = showSlide();
                    break;
                case STYLE_NONE:
                    idleStart = showNone();
                    break;
                case STYLE_TUMBLE:
                default:
                    idleStart = showTumble();
                    break;
            }

            // Pulsing kicks in once the entrance has landed, and keeps
            // going -- it's only ever stopped by hide(), i.e. it runs for
            // as long as the page is still loading, however long that
            // ends up taking.
            postDelayed(this::startIdlePulse, idleStart);

            showStartTime = SystemClock.uptimeMillis();
            minDisplayMs = idleStart;
        }

        // Slides the bright segment of the loading bar back and forth
        // across the track on an infinite loop -- purely indeterminate
        // (not tied to real page-load percentage), just something visibly
        // "working" under the wordmark the whole time it's showing.
        private void startBarAnim() {
            if (barAnim != null) barAnim.cancel();
            float maxTranslation = barTrackWidthPx - barFillWidth;
            barAnim = ValueAnimator.ofFloat(0f, maxTranslation);
            barAnim.setDuration(sd(950));
            barAnim.setRepeatMode(ValueAnimator.REVERSE);
            barAnim.setRepeatCount(ValueAnimator.INFINITE);
            barAnim.addUpdateListener(a -> barFill.setTranslationX((float) a.getAnimatedValue()));
            barAnim.start();
        }

        private float density() {
            return getResources().getDisplayMetrics().density;
        }

        // TUMBLE: each letter drops, spins slightly off its axis and
        // springs back with a little scale overshoot as it lands -- more
        // like it's physically tumbling into place than just sliding on
        // one axis, staggered left to right so the name reads as being
        // assembled.
        private long showTumble() {
            float density = density();
            int letterStagger = sdi(80);
            for (int i = 0; i < letters.length; i++) {
                View letter = letters[i];
                letter.animate().cancel();
                letter.setAlpha(0f);
                letter.setTranslationX(0f);
                letter.setTranslationY(-56 * density);
                letter.setScaleX(0.3f);
                letter.setScaleY(0.3f);
                // Alternating tilt direction per letter, growing slightly
                // toward the middle letters, so the row doesn't read as a
                // mechanically identical repeat of the same motion.
                float tilt = (i % 2 == 0 ? -1f : 1f) * (16f + (i * 5f) % 14f);
                letter.setRotation(tilt);

                long delay = sd(200) + (long) i * letterStagger;

                ObjectAnimator fall = ObjectAnimator.ofFloat(letter, View.TRANSLATION_Y, -56 * density, 0f);
                fall.setDuration(sd(560));
                // Smoother single-settle landing instead of the multi-bounce
                // BounceInterpolator used to give -- still a snappy pop, but
                // one clean overshoot-and-settle reads as "smooth" rather
                // than jittery, closer to a slick caption-style entrance.
                fall.setInterpolator(new OvershootInterpolator(1.8f));

                ObjectAnimator spin = ObjectAnimator.ofFloat(letter, View.ROTATION, tilt, 0f);
                spin.setDuration(sd(520));
                spin.setInterpolator(new OvershootInterpolator(2.2f));

                ObjectAnimator growX = ObjectAnimator.ofFloat(letter, View.SCALE_X, 0.3f, 1f);
                ObjectAnimator growY = ObjectAnimator.ofFloat(letter, View.SCALE_Y, 0.3f, 1f);
                growX.setDuration(sd(480));
                growY.setDuration(sd(480));
                growX.setInterpolator(new OvershootInterpolator(3.4f));
                growY.setInterpolator(new OvershootInterpolator(3.4f));

                ObjectAnimator fadeIn = ObjectAnimator.ofFloat(letter, View.ALPHA, 0f, 1f);
                fadeIn.setDuration(sd(220));

                AnimatorSet letterIn = new AnimatorSet();
                letterIn.playTogether(fall, spin, growX, growY, fadeIn);
                letterIn.setStartDelay(delay);
                letterIn.start();
            }
            return sd(200) + (long) letters.length * letterStagger + sd(700);
        }

        // FADE & RISE: no per-letter stagger at all -- the whole wordmark
        // rises gently out of the backdrop as one block while it fades in,
        // the calmest of the five.
        private long showFade() {
            float density = density();
            for (View letter : letters) {
                letter.animate().cancel();
                letter.setAlpha(1f);
                letter.setScaleX(1f);
                letter.setScaleY(1f);
                letter.setTranslationX(0f);
                letter.setTranslationY(0f);
                letter.setRotation(0f);
            }
            row.animate().cancel();
            row.setAlpha(0f);
            row.setTranslationY(28 * density);
            row.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(sd(160))
                .setDuration(sd(700))
                .start();
            return sd(160) + sd(700);
        }

        // NONE: no per-letter animation at all. The name is placed in its
        // final resting state immediately -- the only motion on screen is
        // the plain backdrop fade-in that show() already does for every
        // style. Used when the user just wants a static loading screen.
        private long showNone() {
            for (View letter : letters) {
                letter.animate().cancel();
                letter.setAlpha(1f);
                letter.setScaleX(1f);
                letter.setScaleY(1f);
                letter.setTranslationX(0f);
                letter.setTranslationY(0f);
                letter.setRotation(0f);
            }
            row.animate().cancel();
            row.setAlpha(1f);
            row.setTranslationY(0f);
            if (cursor != null) {
                cursor.setAlpha(0f);
            }
            // Still matches the container's own 360ms fade-in so the splash
            // can't be hidden before it's even fully visible.
            return sd(360);
        }

        // TYPEWRITER: letters appear left to right with a quick fade + tiny
        // grow, no bounce or spin, behind a cursor bar that only appears
        // and starts blinking once typing finishes -- reads as the name
        // being typed out.
        private long showTypewriter() {
            if (cursor != null) {
                cursor.animate().cancel();
                cursor.setAlpha(0f);
            }
            int letterStagger = sdi(90);
            for (int i = 0; i < letters.length; i++) {
                View letter = letters[i];
                letter.animate().cancel();
                letter.setAlpha(0f);
                letter.setTranslationX(0f);
                letter.setTranslationY(0f);
                letter.setRotation(0f);
                letter.setScaleX(0.9f);
                letter.setScaleY(0.9f);

                long delay = sd(250) + (long) i * letterStagger;
                ObjectAnimator fadeIn = ObjectAnimator.ofFloat(letter, View.ALPHA, 0f, 1f);
                ObjectAnimator growX = ObjectAnimator.ofFloat(letter, View.SCALE_X, 0.9f, 1f);
                ObjectAnimator growY = ObjectAnimator.ofFloat(letter, View.SCALE_Y, 0.9f, 1f);
                fadeIn.setDuration(sd(160));
                growX.setDuration(sd(160));
                growY.setDuration(sd(160));
                AnimatorSet letterIn = new AnimatorSet();
                letterIn.playTogether(fadeIn, growX, growY);
                letterIn.setStartDelay(delay);
                letterIn.start();
            }
            long typedDone = sd(250) + (long) letters.length * letterStagger + sd(160);
            if (cursor != null) {
                postDelayed(() -> {
                    cursor.setAlpha(1f);
                    startCursorBlink();
                }, typedDone);
            }
            return typedDone + sd(300);
        }

        // PULSE RINGS: concentric ring outlines ping outward from center on
        // a repeating loop, starting immediately, while the wordmark fades
        // in as one block on top of them a beat later.
        private long showPulse() {
            for (View letter : letters) {
                letter.animate().cancel();
                letter.setAlpha(1f);
                letter.setScaleX(1f);
                letter.setScaleY(1f);
                letter.setTranslationX(0f);
                letter.setTranslationY(0f);
                letter.setRotation(0f);
            }
            row.animate().cancel();
            row.setAlpha(0f);
            row.animate().alpha(1f).setStartDelay(sd(360)).setDuration(sd(500)).start();

            for (View ring : rings) {
                ring.animate().cancel();
                ring.setScaleX(0.4f);
                ring.setScaleY(0.4f);
                ring.setAlpha(0f);
            }
            ringHandler.removeCallbacks(ringLoop);
            ringHandler.post(ringLoop);
            return sd(360) + sd(500);
        }

        // SLIDE IN: letters glide in horizontally from alternating sides
        // (odd from the left, even from the right) and settle with a small
        // overshoot -- a sideways counterpart to the vertical tumble, no
        // rotation or bounce.
        private long showSlide() {
            float density = density();
            int letterStagger = sdi(70);
            for (int i = 0; i < letters.length; i++) {
                View letter = letters[i];
                letter.animate().cancel();
                letter.setAlpha(0f);
                letter.setTranslationY(0f);
                letter.setRotation(0f);
                letter.setScaleX(1f);
                letter.setScaleY(1f);
                float startX = (i % 2 == 0 ? -1f : 1f) * 90 * density;
                letter.setTranslationX(startX);

                long delay = sd(180) + (long) i * letterStagger;
                ObjectAnimator slide = ObjectAnimator.ofFloat(letter, View.TRANSLATION_X, startX, 0f);
                slide.setDuration(sd(520));
                slide.setInterpolator(new OvershootInterpolator(1.6f));
                ObjectAnimator fadeIn = ObjectAnimator.ofFloat(letter, View.ALPHA, 0f, 1f);
                fadeIn.setDuration(sd(320));
                AnimatorSet letterIn = new AnimatorSet();
                letterIn.playTogether(slide, fadeIn);
                letterIn.setStartDelay(delay);
                letterIn.start();
            }
            return sd(180) + (long) letters.length * letterStagger + sd(520);
        }

        // One ping outward per ring, staggered, then reposts itself so the
        // sonar effect keeps going for as long as the splash is showing.
        private void runRingLoop() {
            for (int i = 0; i < rings.length; i++) {
                final View ring = rings[i];
                ring.animate().cancel();
                ring.setScaleX(0.4f);
                ring.setScaleY(0.4f);
                ring.setAlpha(0.8f);
                ring.animate()
                    .scaleX(1.6f).scaleY(1.6f).alpha(0f)
                    .setStartDelay((long) i * sd(260))
                    .setDuration(sd(1400))
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
            }
            ringHandler.postDelayed(ringLoop, sd(1600));
        }

        // Fades the view out and sets it GONE so the WebView underneath
        // takes over. Callers (onPageFinished, error handling, etc.) can
        // call this the instant the page is ready, which for a local
        // file:///android_asset/ page is often only a handful of
        // milliseconds after show() -- long before a staggered entrance
        // (tumble/typewriter/slide) has actually finished playing. Rather
        // than cutting that animation off mid-flight, wait out whatever's
        // left of minDisplayMs before starting the actual fade-out.
        public void hide() {
            hideHandler.removeCallbacksAndMessages(null);
            long elapsed = SystemClock.uptimeMillis() - showStartTime;
            long remaining = minDisplayMs - elapsed;
            if (remaining > 0) {
                hideHandler.postDelayed(this::doHide, remaining);
            } else {
                doHide();
            }
        }

        @Override
        public void hideImmediate() {
            hideHandler.removeCallbacksAndMessages(null);
            doHide();
        }

        private void doHide() {
            stopIdlePulse();
            ringHandler.removeCallbacks(ringLoop);
            if (barAnim != null) {
                barAnim.cancel();
                barAnim = null;
            }
            animate().cancel();
            animate()
                .alpha(0f)
                .setDuration(sd(320))
                .withEndAction(() -> setVisibility(View.GONE))
                .start();
        }

        // Gentle breathing on the wordmark -- a soft alpha + scale pulse --
        // runs continuously until hide() is called, so as long as the
        // WebView is still loading the name keeps visibly "alive" instead
        // of sitting static. Skipped for typewriter, which already has its
        // own blinking cursor doing that job.
        private void startIdlePulse() {
            if (idlePulse != null || style == STYLE_TYPEWRITER || style == STYLE_NONE) return;
            idlePulse = ValueAnimator.ofFloat(0f, 1f);
            idlePulse.setDuration(sd(1300));
            idlePulse.setRepeatMode(ValueAnimator.REVERSE);
            idlePulse.setRepeatCount(ValueAnimator.INFINITE);
            idlePulse.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                float pulseAlpha = 0.6f + 0.4f * t;
                float pulseScale = 1f + 0.035f * t;
                for (View letter : letters) {
                    letter.setAlpha(pulseAlpha);
                    letter.setScaleX(pulseScale);
                    letter.setScaleY(pulseScale);
                }
            });
            idlePulse.start();
        }

        // Blink loop for the typewriter cursor -- a plain alpha square-wave
        // rather than a smooth pulse, so it reads as a real text cursor.
        private void startCursorBlink() {
            if (cursorBlink != null || cursor == null) return;
            cursorBlink = ValueAnimator.ofFloat(0f, 1f);
            cursorBlink.setDuration(sd(530));
            cursorBlink.setRepeatMode(ValueAnimator.RESTART);
            cursorBlink.setRepeatCount(ValueAnimator.INFINITE);
            cursorBlink.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                cursor.setAlpha(t < 0.5f ? 1f : 0f);
            });
            cursorBlink.start();
        }

        private void stopIdlePulse() {
            if (idlePulse != null) {
                idlePulse.cancel();
                idlePulse = null;
            }
            if (cursorBlink != null) {
                cursorBlink.cancel();
                cursorBlink = null;
            }
        }
    }

    // A full-bleed, center-cropped video surface for the splash screen.
    //
    // This deliberately does NOT use android.widget.VideoView. VideoView
    // (backed by a SurfaceView) relies on
    // MediaPlayer.setVideoScalingMode(VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
    // to preserve aspect ratio while filling the screen -- and on a lot of
    // real devices that mode is silently ignored, so the video just gets
    // stretched to exactly fill the view (non-uniform scale), distorting
    // anything that isn't already the same aspect ratio as the screen.
    // That's a widely-reported VideoView/MediaPlayer quirk, not something
    // fixable by picking a different scaling-mode constant.
    //
    // TextureView sidesteps it: by default it *also* stretches its content
    // to exactly fill the view, but since we render into it manually we can
    // apply our own Matrix that compensates for that stretch and restores a
    // true uniform-scale-and-crop (the same visual result as ImageView's
    // CENTER_CROP), independent of device/OEM MediaPlayer behavior.
    private static class CropTextureView extends TextureView implements TextureView.SurfaceTextureListener {
        private int videoWidth = 0;
        private int videoHeight = 0;

        CropTextureView(Context context) {
            super(context);
            setSurfaceTextureListener(this);
        }

        void setVideoSize(int width, int height) {
            videoWidth = width;
            videoHeight = height;
            applyCropTransform();
        }

        private void applyCropTransform() {
            int viewWidth = getWidth();
            int viewHeight = getHeight();
            if (viewWidth == 0 || viewHeight == 0 || videoWidth == 0 || videoHeight == 0) return;

            // TextureView's default transform already stretches the buffer
            // non-uniformly to exactly fill (viewWidth x viewHeight). To turn
            // that into a center-crop, scale further around the center by
            // however much the video's aspect ratio differs from the view's.
            float viewRatio = viewWidth / (float) viewHeight;
            float videoRatio = videoWidth / (float) videoHeight;
            float scaleX = 1f, scaleY = 1f;
            if (videoRatio > viewRatio) {
                scaleX = videoRatio / viewRatio;
            } else {
                scaleY = viewRatio / videoRatio;
            }
            Matrix matrix = new Matrix();
            matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f);
            setTransform(matrix);
        }

        @Override
        public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
            applyCropTransform();
        }

        @Override
        public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
            applyCropTransform();
        }

        @Override
        public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
            return true;
        }

        @Override
        public void onSurfaceTextureUpdated(SurfaceTexture surface) {}
    }

    // Startup screen built from a user-uploaded file instead of one of the
    // built-in text animations: either a single-play video (custom_splash
    // in res/raw) or a still image (custom_splash in res/drawable).
    // Looked up by resource name at runtime via getIdentifier rather than a
    // generated R reference, since whether that resource even exists
    // depends entirely on whether this specific build actually shipped one.
    private static class CustomSplashView extends FrameLayout implements SplashController {
        private final boolean isVideo;
        private final CropTextureView textureView;
        private MediaPlayer mediaPlayer;
        private Surface playerSurface;
        // False only while an uploaded video still has playback left --
        // there's nothing to wait on for a still image, or when no video
        // resource actually got shipped, so those start out already "done".
        private boolean videoDone = true;
        private final boolean hasVideoSource;
        private final int videoResId;
        // hide() can be asked to close before the video's finished (the
        // WebView is done loading first, which is the common case) --
        // remember that it was asked, and actually close once
        // onCompletion/onError fires instead of cutting the clip off.
        private boolean pendingHide = false;
        // show() can be called before the SurfaceTexture is ready yet
        // (first launch, cold start) -- remember that playback was
        // requested and start it as soon as the surface actually shows up.
        private boolean pendingPlay = false;
        // Three-dot pulse shown ONLY while the clip has finished playing
        // but the page hasn't -- i.e. exactly the frozen-frame wait. Never
        // shown during normal playback, so it doesn't compete visually
        // with the video itself.
        private final LinearLayout waitDots;
        private final View[] waitDotViews = new View[3];
        private ValueAnimator waitDotsAnim;

        CustomSplashView(Context context, int bgColor, boolean isVideo) {
            super(context);
            this.isVideo = isVideo;
            setBackgroundColor(bgColor);
            setVisibility(View.INVISIBLE);
            setAlpha(0f);

            String pkg = context.getPackageName();
            FrameLayout.LayoutParams fill = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);

            if (isVideo) {
                videoResId = context.getResources().getIdentifier(UrlObfuscator.decode(new int[] { 47, 30, 249, 221, 167, 138, 89, 86, 52, 15, 227, 210, 168 }, 76), UrlObfuscator.decode(new int[] { 47, 29, 236 }, 93), pkg);
                hasVideoSource = videoResId != 0;
                CropTextureView tv = new CropTextureView(context);
                if (hasVideoSource) {
                    tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                        @Override
                        public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
                            tv.onSurfaceTextureAvailable(surface, width, height);
                            playerSurface = new Surface(surface);
                            preparePlayer(context);
                        }
                        @Override
                        public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
                            tv.onSurfaceTextureSizeChanged(surface, width, height);
                        }
                        @Override
                        public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
                            if (mediaPlayer != null) {
                                mediaPlayer.release();
                                mediaPlayer = null;
                            }
                            if (playerSurface != null) {
                                playerSurface.release();
                                playerSurface = null;
                            }
                            return tv.onSurfaceTextureDestroyed(surface);
                        }
                        @Override
                        public void onSurfaceTextureUpdated(SurfaceTexture surface) {
                            tv.onSurfaceTextureUpdated(surface);
                        }
                    });
                }
                textureView = tv;
                addView(textureView, fill);
            } else {
                textureView = null;
                hasVideoSource = false;
                videoResId = 0;
                ImageView iv = new ImageView(context);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                int resId = context.getResources().getIdentifier(UrlObfuscator.decode(new int[] { 13, 248, 223, 191, 133, 100, 119, 52, 22, 233, 197, 176, 138 }, 110), UrlObfuscator.decode(new int[] { 27, 236, 220, 171, 154, 120, 85, 61 }, 127), pkg);
                if (resId != 0) {
                    iv.setImageURI(Uri.parse(UrlObfuscator.decode(new int[] { 241, 193, 170, 159, 99, 66, 46, 71, 250, 194, 181, 138, 113, 81, 33, 4, 186, 176, 145 }, 144) + pkg + "/" + resId));
                }
                addView(iv, fill);
            }

            // Built once regardless of image/video -- only ever made
            // visible from the video branch's frozen-frame wait (see
            // onCompletion below), but harmless (and unused) for images.
            float density = context.getResources().getDisplayMetrics().density;
            int dotSize = Math.round(8 * density);
            int dotGap = Math.round(10 * density);
            waitDots = new LinearLayout(context);
            waitDots.setOrientation(LinearLayout.HORIZONTAL);
            waitDots.setAlpha(0f);
            waitDots.setVisibility(View.INVISIBLE);
            for (int i = 0; i < waitDotViews.length; i++) {
                View dot = new View(context);
                GradientDrawable dotBg = new GradientDrawable();
                dotBg.setShape(GradientDrawable.OVAL);
                dotBg.setColor(Color.WHITE);
                dot.setBackground(dotBg);
                LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dotSize, dotSize);
                if (i > 0) dotParams.leftMargin = dotGap;
                waitDots.addView(dot, dotParams);
                waitDotViews[i] = dot;
            }
            FrameLayout.LayoutParams dotsParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            dotsParams.gravity = Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM;
            dotsParams.bottomMargin = Math.round(64 * density);
            addView(waitDots, dotsParams);
        }

        // Starts (or is a no-op if already running) the staggered
        // pulse -- each dot fades/scales up and back down in its own
        // phase, looping until stopWaitDots() is called.
        private void startWaitDots() {
            if (waitDotsAnim != null) return;
            waitDots.setVisibility(View.VISIBLE);
            waitDots.animate().alpha(1f).setDuration(220).start();
            waitDotsAnim = ValueAnimator.ofFloat(0f, 1f);
            waitDotsAnim.setDuration(1000);
            waitDotsAnim.setRepeatCount(ValueAnimator.INFINITE);
            waitDotsAnim.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                for (int i = 0; i < waitDotViews.length; i++) {
                    // Each dot's own phase is offset by a third of the
                    // cycle so the pulse visibly travels left-to-right
                    // rather than all three dots moving in lockstep.
                    float phase = (t + (i / (float) waitDotViews.length)) % 1f;
                    float bump = (float) Math.sin(phase * Math.PI);
                    float scale = 0.7f + 0.3f * bump;
                    waitDotViews[i].setScaleX(scale);
                    waitDotViews[i].setScaleY(scale);
                    waitDotViews[i].setAlpha(0.4f + 0.6f * bump);
                }
            });
            waitDotsAnim.start();
        }

        private void stopWaitDots() {
            if (waitDotsAnim != null) {
                waitDotsAnim.cancel();
                waitDotsAnim = null;
            }
            waitDots.animate().cancel();
            waitDots.animate().alpha(0f).setDuration(160)
                .withEndAction(() -> waitDots.setVisibility(View.INVISIBLE))
                .start();
        }

        // Sets up the MediaPlayer once the TextureView's SurfaceTexture is
        // actually available -- can't render into it any earlier than that.
        private void preparePlayer(Context context) {
            if (mediaPlayer != null || playerSurface == null) return;
            String pkg = context.getPackageName();
            MediaPlayer mp = new MediaPlayer();
            mediaPlayer = mp;
            try {
                mp.setDataSource(context, Uri.parse(UrlObfuscator.decode(new int[] { 192, 174, 187, 140, 114, 85, 63, 84, 235, 221, 164, 153, 96, 70, 48, 23, 171, 159, 224 }, 161) + pkg + "/" + videoResId));
                mp.setSurface(playerSurface);
                // Single play, not looped -- see onCompletion below for
                // how the "video ends before the page is ready" case is
                // actually handled (freeze on the last frame, not repeat).
                mp.setLooping(false);
                mp.setOnPreparedListener(p -> {
                    textureView.setVideoSize(p.getVideoWidth(), p.getVideoHeight());
                    if (pendingPlay) {
                        pendingPlay = false;
                        videoDone = false;
                        p.seekTo(0);
                        p.start();
                    }
                });
                mp.setOnCompletionListener(p -> {
                    videoDone = true;
                    // If the page isn't ready yet, freeze on the clip's
                    // last frame instead of looping it (annoying to watch
                    // repeat) or leaving it black. Some devices clear the
                    // TextureView's buffer once MediaPlayer hits its
                    // PlaybackCompleted state -- re-seeking to just before
                    // the end forces a redraw so that last frame actually
                    // stays visible while we wait. The pulsing dots make
                    // it visually clear the app hasn't stalled.
                    if (pendingHide) {
                        doHide();
                    } else {
                        p.seekTo(Math.max(0, p.getDuration() - 33));
                        startWaitDots();
                    }
                });
                // A clip that can't actually play (bad codec, corrupt
                // upload, whatever) shouldn't leave the app stuck behind a
                // black screen forever -- treat a playback error the same
                // as having finished.
                mp.setOnErrorListener((p, what, extra) -> {
                    videoDone = true;
                    if (pendingHide) doHide();
                    return true;
                });
                mp.prepareAsync();
            } catch (Exception e) {
                videoDone = true;
                if (pendingHide) doHide();
            }
        }

        public void show() {
            animate().cancel();
            setVisibility(View.VISIBLE);
            setAlpha(0f);
            animate().alpha(1f).setDuration(280).start();
            pendingHide = false;
            stopWaitDots();
            if (hasVideoSource) {
                if (mediaPlayer != null) {
                    videoDone = false;
                    mediaPlayer.seekTo(0);
                    mediaPlayer.start();
                } else {
                    // Surface (and therefore the player) isn't ready yet --
                    // preparePlayer()'s onPrepared will start it instead.
                    pendingPlay = true;
                }
            }
        }

        public void hide() {
            if (hasVideoSource && !videoDone) {
                // The page is done loading, but the intro clip isn't --
                // let it play out before the WebView actually appears
                // instead of cutting it off mid-frame.
                pendingHide = true;
                return;
            }
            doHide();
        }

        @Override
        public void hideImmediate() {
            pendingHide = false;
            doHide();
        }

        private void doHide() {
            pendingHide = false;
            stopWaitDots();
            animate().cancel();
            animate()
                .alpha(0f)
                .setDuration(280)
                .withEndAction(() -> {
                    setVisibility(View.GONE);
                    if (isVideo && mediaPlayer != null) mediaPlayer.pause();
                })
                .start();
        }
    }

    // Default startup screen ("native" style). Behaves like a normal app
    // launch: the app's own icon sits centered on the site's theme color at
    // the exact size/spot of the OS launch screen (so the handoff from the OS
    // is invisible), holds for a short beat so it never flashes, then fades
    // away to reveal the page that is already drawn underneath. Nothing
    // animates while the load is quick. Only if the load is still running
    // after a moment does a small spinner fade in near the bottom.
    private static class NativeLaunchView extends FrameLayout implements SplashController {
        private static final long MIN_HOLD_MS = 350;
        private static final long SLOW_AFTER_MS = 1600;
        private final ImageView icon;
        private final BouncingDotsView spinner;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private long shownAt = 0;
        private boolean shownOnce = false;

        private final Runnable showSpinner = new Runnable() {
            @Override
            public void run() {
                if (getVisibility() != View.VISIBLE) return;
                spinner.setAlpha(0f);
                spinner.setVisibility(View.VISIBLE);
                spinner.animate().alpha(1f).setDuration(250).start();
            }
        };

        private final Runnable fadeOut = new Runnable() {
            @Override
            public void run() {
                handler.removeCallbacks(showSpinner);
                spinner.animate().cancel();
                spinner.animate().alpha(0f).setDuration(120).start();
                icon.animate().cancel();
                animate().cancel();
                if (variant == 1) {
                    // iOS-style: the whole launch screen zooms toward the
                    // viewer and fades, the page settles in underneath.
                    setPivotX(getWidth() / 2f);
                    setPivotY(getHeight() / 2f);
                    animate().scaleX(1.12f).scaleY(1.12f).alpha(0f).setDuration(380)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> finishHidden()).start();
                } else if (variant == 2) {
                    // The launch screen lifts up and off the top, uncovering the page.
                    animate().translationY(-getHeight()).setDuration(420)
                        .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                        .withEndAction(() -> finishHidden()).start();
                } else if (variant == 3) {
                    // The icon swells a touch, then collapses to nothing while
                    // the background fades out behind it.
                    icon.animate().scaleX(1.14f).scaleY(1.14f).setDuration(110)
                        .withEndAction(() -> icon.animate().scaleX(0f).scaleY(0f).alpha(0f).setDuration(220)
                            .setInterpolator(new android.view.animation.AccelerateInterpolator()).start())
                        .start();
                    animate().alpha(0f).setStartDelay(150).setDuration(260)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> finishHidden()).start();
                } else {
                    icon.animate().scaleX(1.06f).scaleY(1.06f).setDuration(280)
                        .setInterpolator(new DecelerateInterpolator()).start();
                    animate().alpha(0f).setDuration(280)
                        .setInterpolator(new DecelerateInterpolator())
                        .withEndAction(() -> finishHidden()).start();
                }
            }
        };

        private final int variant;

        NativeLaunchView(Context context, int bgColor, int spinnerColor, int variant) {
            super(context);
            this.variant = variant;
            setBackgroundColor(bgColor);
            setVisibility(View.INVISIBLE);
            setAlpha(0f);

            float density = context.getResources().getDisplayMetrics().density;
            int iconSize = Math.round(136 * density);
            icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int iconResId = context.getResources().getIdentifier(UrlObfuscator.decode(new int[] { 197, 171, 152, 80, 93, 61, 0, 234, 217, 161, 183, 107, 73, 34, 11 }, 178), UrlObfuscator.decode(new int[] { 167, 144, 96, 87, 94, 60, 17, 249 }, 195), context.getPackageName());
            boolean roundedAsset = iconResId != 0;
            if (iconResId == 0) iconResId = context.getResources().getIdentifier(UrlObfuscator.decode(new int[] { 189, 144, 77, 93, 49, 26, 224, 206, 164, 142, 120 }, 212), UrlObfuscator.decode(new int[] { 136, 109, 83, 47, 0, 240 }, 229), context.getPackageName());
            if (iconResId != 0) {
                icon.setImageResource(iconResId);
            }
            if (!roundedAsset && android.os.Build.VERSION.SDK_INT >= 21) {
                final int roundRadiusPx = Math.round(iconSize * 0.2237f);
                icon.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, android.graphics.Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), roundRadiusPx);
                    }
                });
                icon.setClipToOutline(true);
            }
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(iconSize, iconSize);
            iconParams.gravity = Gravity.CENTER;
            addView(icon, iconParams);

            spinner = new BouncingDotsView(context, spinnerColor);
            spinner.setVisibility(View.GONE);
            int spinSize = Math.round(26 * density);
            FrameLayout.LayoutParams spinParams = new FrameLayout.LayoutParams(spinSize, spinSize);
            spinParams.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            spinParams.bottomMargin = Math.round(88 * density);
            addView(spinner, spinParams);
        }

        private void resetLook() {
            animate().cancel();
            animate().setStartDelay(0);
            setScaleX(1f);
            setScaleY(1f);
            setTranslationY(0f);
            icon.setScaleX(1f);
            icon.setScaleY(1f);
            icon.setAlpha(1f);
            spinner.setAlpha(1f);
        }

        private void finishHidden() {
            setVisibility(View.GONE);
            resetLook();
            spinner.setVisibility(View.GONE);
        }

        public void show() {
            handler.removeCallbacks(fadeOut);
            handler.removeCallbacks(showSpinner);
            icon.animate().cancel();
            spinner.animate().cancel();
            resetLook();
            spinner.setVisibility(View.GONE);
            setVisibility(View.VISIBLE);
            shownAt = System.currentTimeMillis();
            if (!shownOnce) {
                // App launch: the OS launch screen underneath already shows
                // this icon in this spot, so appear instantly.
                shownOnce = true;
                setAlpha(1f);
            } else {
                setAlpha(0f);
                animate().alpha(1f).setDuration(200).start();
            }
            handler.postDelayed(showSpinner, SLOW_AFTER_MS);
        }

        public void hide() {
            handler.removeCallbacks(fadeOut);
            long wait = Math.max(0L, MIN_HOLD_MS - (System.currentTimeMillis() - shownAt));
            handler.postDelayed(fadeOut, wait);
        }

        @Override
        public void hideImmediate() {
            handler.removeCallbacks(fadeOut);
            handler.removeCallbacks(showSpinner);
            animate().cancel();
            icon.animate().cancel();
            setAlpha(0f);
            finishHidden();
        }
    }

    // Startup loading screen for when the Options tab's animation picker is
    // set to "off" or "none" (no animation) -- rather than showing nothing
    // while the page loads (which used to mean the WebView appeared the
    // instant it was created, flashing black before its own background even
    // painted), this shows the app's own launcher icon centered on the
    // splash background, completely static, and holds it until the page is
    // ready -- then hide() below swaps it out immediately, no minimum
    // display time and no loading bar, so it goes straight to the app the
    // moment the page finishes loading. "Off"/"none" mean no animated
    // entrance, not no splash.
    private static class StaticIconSplashView extends FrameLayout implements SplashController {
        StaticIconSplashView(Context context, int bgColor) {
            super(context);
            setBackgroundColor(bgColor);
            setVisibility(View.INVISIBLE);
            setAlpha(0f);

            float density = context.getResources().getDisplayMetrics().density;
            int iconSize = Math.round(136 * density);
            ImageView iv = new ImageView(context);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // Looked up by name (same pattern as CustomSplashView's
            // custom_splash asset above) rather than referenced as
            // R.mipmap.ic_launcher, since this generated source doesn't
            // otherwise depend on the built R class. ic_launcher is always
            // present -- either the uploaded logo or the generated default
            // -- so this should never come back 0.
            int iconResId = context.getResources().getIdentifier(UrlObfuscator.decode(new int[] { 129, 111, 92, 12, 1, 225, 220, 174, 157, 101, 115, 39, 5, 238, 199 }, 246), UrlObfuscator.decode(new int[] { 99, 84, 36, 19, 226, 192, 173, 133 }, 263), context.getPackageName());
            boolean roundedAsset = iconResId != 0;
            if (iconResId == 0) iconResId = context.getResources().getIdentifier(UrlObfuscator.decode(new int[] { 113, 84, 9, 25, 245, 198, 188, 146, 120, 74, 60 }, 280), UrlObfuscator.decode(new int[] { 68, 33, 23, 235, 196, 180 }, 297), context.getPackageName());
            if (iconResId != 0) {
                iv.setImageResource(iconResId);
            }
            if (!roundedAsset && android.os.Build.VERSION.SDK_INT >= 21) {
                final int roundRadiusPx = Math.round(iconSize * 0.2237f);
                iv.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override
                    public void getOutline(View view, android.graphics.Outline outline) {
                        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), roundRadiusPx);
                    }
                });
                iv.setClipToOutline(true);
            }
            FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(iconSize, iconSize);
            iconParams.gravity = Gravity.CENTER;
            addView(iv, iconParams);
        }

        private boolean shownOnce = false;

        public void show() {
            animate().cancel();
            setVisibility(View.VISIBLE);
            if (!shownOnce) {
                // First show is app launch: the OS launch screen underneath
                // already has this exact icon in this exact spot, so appear
                // instantly instead of fading in (a fade here would dip the
                // icon's brightness while the system screen fades out).
                shownOnce = true;
                setAlpha(1f);
                return;
            }
            setAlpha(0f);
            animate().alpha(1f).setDuration(220).start();
        }

        public void hide() {
            animate().cancel();
            animate().alpha(0f).setDuration(220)
                .withEndAction(() -> setVisibility(View.GONE))
                .start();
        }

        @Override
        public void hideImmediate() {
            animate().cancel();
            setAlpha(0f);
            setVisibility(View.GONE);
        }
    }

    // Used when the Options tab's startup loading is set to "off": no overlay
    // of any kind (no icon, no color, no animation). It exists only so the
    // 'loading' variable in onCreate still has something to call show()/hide()
    // on. The app's first frame is held back instead (see firstFrameHold in
    // onCreate), so the OS launch screen stays up until the page is ready.
    private static class NoSplashView extends View implements SplashController {
        NoSplashView(Context context) {
            super(context);
            setVisibility(View.GONE);
        }
        public void show() { }
        public void hide() { }
        @Override
        public void hideImmediate() { }
    }

    // Small helper the pulse loop below calls on each ring in turn: scales
    // a translucent circle up while fading it out, sonar-style. Kept as a
    // plain method (not a local lambda) since it doesn't need to capture
    // anything from onCreate.
    private void pulseOnce(View ring) {
        ring.animate().cancel();
        ring.setScaleX(0.5f);
        ring.setScaleY(0.5f);
        ring.setAlpha(0.5f);
        ring.animate()
            .scaleX(1.7f).scaleY(1.7f).alpha(0f)
            .setDuration(1400)
            .setInterpolator(new DecelerateInterpolator())
            .start();
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Android 12+: by default the system launch screen disappears with a
        // hard cut the moment the first frame is drawn. Fade it out instead
        // (must be registered here, before the first frame).
        if (Build.VERSION.SDK_INT >= 31) {
            getSplashScreen().setOnExitAnimationListener(splashScreenView -> {
                splashScreenView.animate().alpha(0f).setDuration(250)
                    .withEndAction(splashScreenView::remove).start();
            });
        }
        UpdateChecker.check(this);
        // Channel + runtime permission are needed for ANY notification --
        // local (AndroidBridge.showNotification, always available) as well
        // as Firebase push (only if google-services.json was provided) --
        // so both now run unconditionally rather than only when FCM is on.
        createNotificationChannel();
        requestNotificationPermissionIfNeeded();
        // Logged (see PushMessagingService.onNewToken too) so it's visible
        // via logcat -- a real backend needs this per-install token to be
        // able to target a push at this specific device.
        FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
            if (task.isSuccessful()) {
                android.util.Log.d(UrlObfuscator.decode(new int[] { 114, 63, 20, 242, 250, 185, 141, 113, 65, 63, 1, 237 }, 63), UrlObfuscator.decode(new int[] { 22, 44, 195, 141, 184, 132, 97, 76, 38, 93, 166 }, 80) + task.getResult());
            }
        });

        // Edge-to-edge + safe area. The app draws behind the system bars and
        // handles the insets itself (status bar, gesture/nav bar, camera
        // cutout, keyboard) -- see the insets listener after the WebView is
        // added below. Doing the keyboard through insets, instead of letting
        // the system resize the whole window, is what removes the black /
        // white flash: the strip that opens above the keyboard is now the
        // root layout, which is always painted the page's own color.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false);
        }
        // Landscape (locked or auto-rotated): hide the status/navigation
        // bars and draw into the camera-cutout area; a swipe from the edge
        // brings the bars back briefly. Portrait leaves them alone.
        applyImmersiveMode();
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        } else if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        FrameLayout root = new FrameLayout(this);
        rootLayout = root;
        root.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 66, 176, 175, 142, 237, 204, 43 }, 97)));

        webView = new WebView(this);
        // A freshly created WebView has no rendered frame yet -- its
        // underlying Surface starts out blank/black, and that shows through
        // for a beat even with setBackgroundColor(WHITE) set, because that
        // color is drawn BY the WebView, but the Surface itself hasn't
        // produced a first frame to draw it onto yet. Making the WebView
        // visible immediately -- which this used to do whenever startup
        // loading was set to "off" -- is exactly what let that black flash
        // reach the screen, often right before a second flash of the
        // WebView's own white background as the real page started painting.
        // Two mismatched flashes back to back is the "black then white"
        // effect.
        //
        // The fix: never show the WebView until it already has real content
        // to show. It now loads fully hidden behind this root FrameLayout's
        // solid near-black background (#050505 above) and only gets
        // revealed in revealWebView() (see onPageFinished below), which
        // runs unconditionally regardless of the splash setting. With
        // startup loading on, that reveal is the existing animated hand-off
        // from the splash overlay; with it set to "off", it's the same
        // reveal minus the overlay -- a plain near-black hold, then the
        // site, with nothing flashing in between.
        // White is only the default for pages that draw no background of their
        // own; once a page finishes loading, AndroidBridge.applyPageBackground
        // replaces it (and the window background) with the page's real color,
        // so resizing for the keyboard never exposes a mismatched color.
        webView.setBackgroundColor(Color.WHITE);
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        credentialManager = CredentialManager.create(this);

        webView.setVisibility(View.GONE);
        // Native launch: the page waits fully hidden under the launch
        // screen, then is switched on at full size and the launch screen
        // fades away over it. No scale, no bounce.
        webView.setAlpha(0f);
        FrameLayout.LayoutParams webParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        // Wrapping the WebView in a SwipeRefreshLayout gets a native
        // swipe-down-to-reload gesture almost for free -- BUT its default
        // canChildScrollUp() check only looks at the WebView's own
        // top-level document scroll offset. Plenty of real sites (chat
        // apps, feeds, anything with an inner "overflow-y: auto" panel)
        // never scroll the document itself -- an inner <div> scrolls
        // instead, so the WebView's own scrollY sits at 0 forever. That
        // makes SwipeRefreshLayout think the page is always "at the top,"
        // so it hijacks every downward drag anywhere on screen -- including
        // ones meant to scroll that inner panel -- as a refresh gesture,
        // which blocks the real scroll entirely. The capture-phase JS
        // listener registered in onPageFinished below reports the
        // scrollTop of whatever element actually just scrolled (scroll
        // events don't bubble, but they ARE observable via a capture
        // listener on window), and reportScrollTop() uses that -- not
        // webView.getScrollY() -- to decide whether a pull should refresh.
        //
        // That alone still isn't enough for dialogs/bottom sheets: one
        // that just opened (or was never scrolled) reads scrollTop 0,
        // identical to "genuinely at the top of the page" -- so dragging
        // anywhere inside it still reads as a refresh pull. Fixed below
        // by also gating on where the drag physically started: only a
        // drag beginning within a small band under the status bar (where
        // the real page content actually starts) is allowed to become a
        // refresh at all. A dialog sitting lower on screen -- which is
        // how virtually every bottom sheet / centered modal is laid out
        // -- never has its drags reach that band in the first place, so
        // it's excluded regardless of its own internal scroll state.
        swipeRefresh = new SwipeRefreshLayout(this) {
            @Override
            public boolean canChildScrollUp() {
                return lastKnownScrollTop > 0 || !lastTouchInPullZone;
            }
        };
        final int pullZonePx = (int) (72 * getResources().getDisplayMetrics().density);
        swipeRefresh.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                lastTouchInPullZone = event.getY() <= pullZonePx;
            } else if (event.getActionMasked() == MotionEvent.ACTION_POINTER_DOWN) {
                // A second finger means a pinch (e.g. zooming a map), never
                // a refresh pull -- don't let it get read as one.
                lastTouchInPullZone = false;
            }
            return false; // never consume -- this only samples the gesture's start point
        });
        swipeRefresh.setOnRefreshListener(() -> {
            // A pull-to-refresh is the user explicitly asking for the latest
            // version of the page -- a plain webView.reload() could just
            // serve back a cached copy (with 'fast' caching on) and make the
            // refresh gesture feel like it did nothing. Force one real
            // network round trip here, then restore whichever cache mode
            // this build was configured with for normal navigation.
            webView.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
            webView.reload();
            webView.getSettings().setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        });
        // Off by default -- the page's own JS can still turn it back on
        // at any point via AndroidBridge.setPullToRefreshEnabled(true).
        swipeRefresh.setEnabled(false);
        // The default Material pull-to-refresh circle (white disc, shadow, colored
        // arc) is hidden on purpose: the gesture still reloads the page, but no
        // spinner is drawn for it. Child 0 is SwipeRefreshLayout's own circle
        // view (it is added in the constructor, before the WebView).
        if (swipeRefresh.getChildCount() > 0) {
            swipeRefresh.getChildAt(0).setAlpha(0f);
        }
        swipeRefresh.setColorSchemeColors(Color.parseColor(UrlObfuscator.decode(new int[] { 81, 163, 244, 249, 173, 73, 106 }, 114)));
        swipeRefresh.addView(webView, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(swipeRefresh, webParams);

        // Status-bar and navigation-bar strips. Added before the splash /
        // error / navigation overlays so those still cover the whole screen.
        // Side strips (added first so the top and bottom strips draw over
        // them -- the status bar color then runs across the corners too).
        // Side strips: the camera cutout / nav bar area when the phone is
        // sideways. Painted with the page's own color at that edge so the
        // app looks full screen while content stays inside the safe zone.
        leftScrim = new View(this);
        leftScrim.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 160, 146, 244, 208, 202, 46, 8 }, 131)));
        root.addView(leftScrim, new FrameLayout.LayoutParams(
            0, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.LEFT));
        rightScrim = new View(this);
        rightScrim.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 183, 131, 231, 193, 37, 31, 123 }, 148)));
        root.addView(rightScrim, new FrameLayout.LayoutParams(
            0, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.RIGHT));
        topScrim = new View(this);
        topScrim.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 134, 244, 214, 50, 20, 112, 106 }, 165)));
        root.addView(topScrim, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, 0, Gravity.TOP));
        bottomScrim = new View(this);
        bottomScrim.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 149, 229, 193, 35, 7, 97, 69 }, 182)));
        root.addView(bottomScrim, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, 0, Gravity.BOTTOM));
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            androidx.core.graphics.Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            // Some devices report a zero top inset while the status bar is
            // plainly on screen, which let the page slide under the clock and
            // battery. If the system says the status bar is visible but the
            // combined inset is 0, fall back to the status bar's own height
            // (its inset ignoring visibility, then the framework dimen).
            int topInset = bars.top;
            if (topInset == 0 && fsView == null
                    && insets.isVisible(WindowInsetsCompat.Type.statusBars())) {
                topInset = Math.max(
                    insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top,
                    statusBarHeightFallback());
            }
            boolean edgeToEdge = fsView == null && shouldBeImmersive();
            applySafeArea(edgeToEdge ? 0 : bars.left, topInset, edgeToEdge ? 0 : bars.right, bars.bottom, ime.bottom);
            // Keyboard just opened, or its height changed (suggestion strip,
            // emoji panel, split/floating keyboard on tablets and foldables):
            // once the WebView has finished resizing, nudge the focused field
            // into view. Two passes -- the second catches keyboards that
            // report their final height a beat late.
            boolean imeNow = ime.bottom > 0;
            if (imeNow && (!imeWasVisible || ime.bottom != lastImeBottom)) {
                v.removeCallbacks(scrollFocusedFieldRunnable);
                v.postDelayed(scrollFocusedFieldRunnable, 120);
                v.postDelayed(scrollFocusedFieldRunnable, 420);
            }
            if (imeNow) {
                final int imeB = ime.bottom, barsB = bars.bottom;
                v.postDelayed(() -> panFocusedFieldAboveKeyboard(imeB, barsB), 150);
            } else if (imeWasVisible) {
                panFocusedFieldAboveKeyboard(0, bars.bottom);
            }
            imeWasVisible = imeNow;
            lastImeBottom = ime.bottom;
            return WindowInsetsCompat.CONSUMED;
        });
        // Ask for a fresh inset pass now that the listener exists, and
        // double-check shortly after launch: if no inset has been applied
        // yet (WebView still flush with the top of the screen) while the
        // status bar is showing, inset by the status bar's height so the
        // page never starts underneath the clock and battery. Any later real
        // inset callback overrides this with the exact values.
        ViewCompat.requestApplyInsets(root);
        root.postDelayed(() -> {
            try {
                if (swipeRefresh == null || fsView != null) return;
                FrameLayout.LayoutParams wlp = (FrameLayout.LayoutParams) swipeRefresh.getLayoutParams();
                if (wlp.topMargin != 0) return;
                WindowInsetsCompat ri = ViewCompat.getRootWindowInsets(root);
                if (ri == null || !ri.isVisible(WindowInsetsCompat.Type.statusBars())) return;
                int h = Math.max(
                    ri.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top,
                    statusBarHeightFallback());
                if (h > 0) applySafeArea(wlp.leftMargin, h, wlp.rightMargin, wlp.bottomMargin, 0);
            } catch (Exception ignored) {
            }
        }, 600);

        final SplashController loading = new NativeLaunchView(this, Color.parseColor(UrlObfuscator.decode(new int[] { 228, 214, 53, 20, 115, 82, 177 }, 199)), Color.parseColor(UrlObfuscator.decode(new int[] { 251, 177, 36, 115, 102, 54, 215 }, 216)), 0);
        FrameLayout.LayoutParams loadingParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView((View) loading, loadingParams);
        // Always shown, animated styles and "off"/"none" alike -- "off" and
        // "none" just mean the static-icon splash above instead of an
        // animated wordmark, not no splash at all. Either way it holds the
        // screen until revealWebView (see onPageFinished below) swaps it
        // for the site -- and for the static-icon case that swap happens
        // the instant the page is ready, with no forced minimum hold and
        // no loading bar (see StaticIconSplashView.hide() -- no
        // minDisplayMs wait like LoadingSplashView.hide() has).
        loading.show();

        // Shown instead of the WebView's own built-in error page when the
        // main frame fails to load (see onReceivedError below) -- a bare
        // WebView renders Chromium's default "Webpage not available /
        // net::ERR_NAME_NOT_RESOLVED" page, which looks like a broken
        // browser rather than part of this app. Tapping it retries the load.
        // Also auto-retries the moment the OS reports connectivity back
        // (see the ConnectivityManager callback near the bottom of
        // onCreate), so on most devices the user never has to tap anything.
        //
        // Styled as a native system-alert card (title / message / full-width
        // action) rather than a full-bleed branded screen. Colors are pulled
        // at runtime from the phone's own light/dark setting -- not baked
        // into the build -- so this always matches whatever mode the rest of
        // the OS is in. The one exception is the action label, which is
        // tinted with this app's own accent color (see offlineAccentColor)
        // the same way iOS/Android tint a dialog's default action with the
        // app's brand color, so the alert still reads as part of THIS app.
        final boolean offlineIsNightMode =
            (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        final String offlineScrimColor = offlineIsNightMode ? UrlObfuscator.decode(new int[] { 202, 49, 30, 118, 85, 180, 147, 242, 209 }, 233) : UrlObfuscator.decode(new int[] { 217, 47, 14, 103, 70, 165, 132, 227, 194 }, 250);
        // Slightly translucent (not fully opaque) card/button fills, so a
        // hint of the dimmed scrim behind still shows through -- a cheap
        // stand-in for a true frosted-glass blur, which would need
        // RenderEffect (API 31+) and a snapshot of whatever's behind the
        // card to do for real.
        final String offlineCardBg = offlineIsNightMode ? UrlObfuscator.decode(new int[] { 40, 111, 113, 90, 196, 148, 128, 215, 51 }, 267) : UrlObfuscator.decode(new int[] { 63, 121, 98, 63, 170, 241, 228, 179, 38 }, 284);
        final String offlineTitleColor = offlineIsNightMode ? UrlObfuscator.decode(new int[] { 17, 23, 54, 201, 232, 139, 170 }, 50) : UrlObfuscator.decode(new int[] { 96, 82, 177, 144, 143, 238, 205 }, 67);
        final String offlineSubtitleColor = offlineIsNightMode ? UrlObfuscator.decode(new int[] { 119, 49, 170, 243, 232, 173, 74 }, 84) : UrlObfuscator.decode(new int[] { 70, 177, 225, 247, 163, 53, 90 }, 101);
        final String offlineButtonBg = offlineIsNightMode ? UrlObfuscator.decode(new int[] { 85, 173, 247, 231, 202, 37, 8, 123, 47 }, 118) : UrlObfuscator.decode(new int[] { 164, 158, 134, 160, 53, 102, 119, 36, 62 }, 135);
        final float offlineDensity = getResources().getDisplayMetrics().density;

        // Outer full-screen scrim so the card reads as a dialog sitting on
        // top of the app, matching how a native "no connection" alert
        // dims everything behind it.
        final FrameLayout errorView = new FrameLayout(this);
        errorView.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 187, 135, 151, 197, 85, 3, 16 }, 152)));
        errorView.setVisibility(View.GONE);

        // The error screen is the branded HTML page in ERROR_PAGE_HTML,
        // rendered in its own small WebView that fills errorView. Its
        // Retry / Back buttons call back into native code through the
        // AndroidError interface (registered below, once doRetry exists).
        // Navigation inside it is blocked so it can only ever show that page.
        final WebView errorWeb = new WebView(this);
        errorWeb.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 138, 248, 166, 54, 100, 116, 33 }, 169)));
        errorWeb.setOverScrollMode(View.OVER_SCROLL_NEVER);
        errorWeb.setVerticalScrollBarEnabled(false);
        errorWeb.getSettings().setJavaScriptEnabled(true);
        errorWeb.getSettings().setAllowFileAccess(false);
        errorWeb.getSettings().setAllowContentAccess(false);
        errorWeb.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return true;
            }
        });
        errorView.addView(errorWeb, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        FrameLayout.LayoutParams errorParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(errorView, errorParams);

        // Lightweight cover for every navigation AFTER the first one --
        // e.g. tapping a link/button that loads a brand-new page. Without
        // this, the WebView briefly shows its own blank white/black frame
        // between the old page unloading and the new one's first paint.
        // The very first load doesn't need this: the full splash above is
        // already covering that gap.
        final FrameLayout navOverlay = new FrameLayout(this);
        navOverlay.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 153, 233, 200, 39, 6, 101, 68 }, 186)));
        navOverlay.setVisibility(View.GONE);
        final SkeletonView navSkeleton = new SkeletonView(this, Color.parseColor(UrlObfuscator.decode(new int[] { 232, 218, 57, 24, 119, 86, 181 }, 203)));
        navSkeleton.setTarget(webView);
        navSkeletonRef = navSkeleton;
        navOverlay.addView(navSkeleton, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        final BouncingDotsView navDots = new BouncingDotsView(this, Color.parseColor(UrlObfuscator.decode(new int[] { 255, 189, 40, 127, 106, 50, 211 }, 220)));
        navDotsRef = navDots;
        int navDotsSize = (int) (44 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams navDotsParams = new FrameLayout.LayoutParams(navDotsSize, navDotsSize);
        navDotsParams.gravity = Gravity.CENTER;
        navOverlay.addView(navDots, navDotsParams);
        FrameLayout.LayoutParams navOverlayParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        root.addView(navOverlay, navOverlayParams);
        // Flips true right after the first successful page load -- used to
        // skip navOverlay on that first load only (the splash already has
        // it covered) and show it on every navigation after that.
        final boolean[] hasLoadedOnce = { false };
        // The cover only appears if a navigation is still running after a
        // short beat, so quick page changes don't flash a screen at all, and
        // it fades in instead of popping on.
        final Runnable revealNavOverlay = () -> {
            navOverlay.animate().cancel();
            navOverlay.setAlpha(0f);
            navOverlay.setVisibility(View.VISIBLE);
            navOverlay.animate().alpha(1f).setDuration(120).start();
        };
        // Only reveal the cover when the page really has nothing to show (empty
        // body: no text, no images/video/canvas/svg/iframe). A page that already
        // has content never gets a spinner on top of it.
        final Runnable showNavOverlay = () -> {
            webView.evaluateJavascript(
                UrlObfuscator.decode(new int[] { 197, 106, 94, 36, 10, 252, 206, 169, 139, 44, 10, 57, 21, 242, 230, 197, 171, 157, 105, 26, 59, 69, 243, 217, 182, 129, 126, 87, 63, 4, 161, 204, 162, 136, 114, 17, 32, 14, 175, 135, 167, 205, 113, 71, 53, 21, 13, 240, 157, 168, 137, 111, 92, 99 }, 237)
                + UrlObfuscator.decode(new int[] { 151, 123, 20, 115, 24, 183, 209, 185, 152, 112, 70, 7, 23, 233, 196, 179, 146, 42, 11, 98, 68, 253, 218, 174, 139, 45, 13, 109, 14, 228, 206, 216, 170, 149, 34, 11, 115, 11, 253, 195, 163, 135, 122, 19, 52, 16, 252, 220, 171, 214 }, 254)
                + UrlObfuscator.decode(new int[] { 125, 75, 57, 25, 249, 196, 233, 138, 41, 87, 48, 1, 241, 219, 146, 133, 147, 123, 94, 40, 20, 232, 248, 180, 155, 62, 18, 61, 30, 245, 157, 166, 134, 106, 72, 35, 71, 233, 200, 166, 145, 103, 86, 104, 16, 244, 198, 236, 182, 152, 111, 93, 54, 31, 181, 209, 185, 134, 96, 64, 127, 16, 228, 196, 187, 129, 99, 11, 98, 68, 229, 205, 169, 129, 113, 76, 126, 95, 188, 144, 132, 163 }, 271)
                + UrlObfuscator.decode(new int[] { 67, 94, 42, 30, 244, 147, 191, 208, 99, 69, 51, 1, 225, 193, 188, 209, 118, 78, 34, 30, 233, 144, 183, 148, 33, 15, 111 }, 288),
                value -> {
                    if (UrlObfuscator.decode(new int[] { 66, 39, 1, 246 }, 54).equals(value)) revealNavOverlay.run();
                });
        };

        setContentView(root);

        // Holds this window's first frame until the page is ready (or 10s
        // pass, or the offline screen needs to show), so whatever the OS shows
        // while an app opens (the system launch screen on Android 12+) just
        // stays up instead of an in-app black/white/icon screen appearing
        // first. Released by revealWebView / showOffline / the timeout below.
        final boolean[] firstFrameReleased = { false };
        final android.view.ViewTreeObserver.OnPreDrawListener firstFrameHold =
            new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    return firstFrameReleased[0];
                }
            };
        final Runnable releaseFirstFrame = () -> {
            if (firstFrameReleased[0]) return;
            firstFrameReleased[0] = true;
            try {
                root.getViewTreeObserver().removeOnPreDrawListener(firstFrameHold);
            } catch (Exception ignored) {
            }
            root.invalidate();
        };
        

        // Makes the system back button/gesture navigate the WebView's own
        // history first (like a real browser back) instead of immediately
        // closing the Activity/exiting the app. Only falls through to the
        // default "exit" behavior once there's no more WebView history to
        // go back to. Implemented via OnBackPressedCallback (not the older
        // onBackPressed() override) so it also plays nicely with Android
        // 13+'s predictive-back swipe gesture, not just a hardware/nav-bar
        // back button press.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (fsView != null) {
                    exitVideoFullscreen();
                    return;
                }
                if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    // Nothing left to go back to: this back press would close
                    // the app, so ask first. Never shown while navigating
                    // back through pages or leaving fullscreen video.
                    if (exitDialogPending || (exitDialog != null && exitDialog.isShowing())) return;
                    if (!canShowDialog()) {
                        setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                        return;
                    }
                    showThemedExitDialog(() -> {
                        setEnabled(false);
                        getOnBackPressedDispatcher().onBackPressed();
                    });
                }
            }
        });

        // Shared retry path for the tap target AND the auto-retry-on-
        // reconnect callback below -- plays a quick shrink-and-fade exit
        // before actually reloading, instead of just vanishing. Only the
        // card shrinks; the scrim behind it just fades out with it.
        final Runnable[] doRetry = new Runnable[1];
        doRetry[0] = () -> {
            loading.show();
            // A retry (whether tapped manually or fired automatically when
            // connectivity comes back) means the previous attempt failed --
            // there's no good cached success response to speed this up with,
            // so this should always be a genuine network attempt rather than
            // risking a cache hit on a stale/incomplete response.
            webView.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
            webView.reload();
            webView.getSettings().setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
            errorView.animate()
                .alpha(0f)
                .setDuration(180)
                .withEndAction(() -> {
                    errorView.setVisibility(View.GONE);
                    errorView.setAlpha(1f);
                }).start();
        };

        // Buttons on the branded error page (ERROR_PAGE_HTML) call these.
        errorWeb.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void retry() {
                runOnUiThread(() -> doRetry[0].run());
            }

            @JavascriptInterface
            public void back() {
                runOnUiThread(() -> getOnBackPressedDispatcher().onBackPressed());
            }
        }, UrlObfuscator.decode(new int[] { 6, 8, 225, 214, 172, 139, 101, 101, 77, 44, 18, 238 }, 71));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        // Off by default in WebView -- without this, a page calling
        // navigator.geolocation never even reaches
        // onGeolocationPermissionsShowPrompt below, it just fails silently.
        settings.setGeolocationEnabled(true);
        // Chromium needs a hardware-composited layer to decode and paint a
        // video's first frame -- without this, <video> elements still play
        // fine on tap (audio/duration both work), but the thumbnail/poster
        // frame never renders and falls back to a generic placeholder icon
        // instead of an actual preview. android:hardwareAccelerated="true"
        // on <application> (see AndroidManifest.xml) covers the window as a
        // whole, but WebView's own layer type can still default to
        // software on some OEM builds, so it's set explicitly here too.
        // No <video> found in this site: leave the WebView on its default layer type (smoother scrolling/animation; forcing a hardware layer is only needed for video poster frames).
        // Matches how a normal mobile browser tab handles inline video
        // (autoplay muted, no tap-to-start-decoding required) -- without
        // this, WebView can leave a video's decoder totally uninitialized
        // until playback is explicitly requested, which is the other half
        // of why the poster frame never showed up.
        settings.setMediaPlaybackRequiresUserGesture(false);
        // Without these two, WebView ignores the page's own
        // <meta name="viewport"> tag and lays it out at a fixed desktop
        // width (980px) instead, then scales the result to fit -- which is
        // exactly what produces oversized icons/buttons and title text
        // that overflows off the right edge instead of wrapping, since the
        // page's responsive CSS never actually saw a phone-width viewport.
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setTextZoom(100);
        // Google's own sign-in pages detect the "; wv)" token (and the
        // "Version/X.X " segment) that stock WebView adds to its user-agent
        // and use it to silently block OAuth inside embedded WebViews -- the
        // page loads fine but the sign-in form's JS just no-ops, so tapping
        // "Next" appears to do nothing. Stripping those two markers from an
        // otherwise-real device UA (rather than hardcoding a fake one) is
        // the standard workaround: it still looks like a legitimate mobile
        // Chrome UA, just without the tell.
        //
        // Heads up: this is not a real fix, it's evading a detection Google
        // runs specifically to prevent embedded WebViews from harvesting
        // Google credentials. It can stop working with no warning on any
        // Chrome/WebView update, and if Google's backend flags the traffic
        // anyway, the consequence isn't just this failing again -- it's the
        // app's OAuth client getting throttled or suspended. The only path
        // Google actually guarantees is native sign-in via Credential
        // Manager (see googleSignInEnabled above), which needs nothing more
        // than a free Web Client ID.
        String defaultUA = settings.getUserAgentString();
        String spoofedUA = defaultUA.replace(UrlObfuscator.decode(new int[] { 99, 87, 225, 195 }, 88), "").replaceAll("Version/[0-9.]+\s", "");
        settings.setUserAgentString(spoofedUA);
        // Needed for Google/Firebase-style "sign in with popup" flows: that JS
        // calls window.open() on the auth provider's URL, and Chrome/Firebase
        // then closes that popup itself once sign-in finishes. Without these
        // two, WebView either can't open the popup at all or opens it detached
        // from the parent page's session, so the auth handler gets a request
        // it can't reconcile and shows "The requested action is invalid".
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        // A raw WebView lets the user pinch-zoom and shows on-screen zoom
        // controls like a browser tab -- fine for browsing a random site,
        // but it's the biggest tell that "this is just a web page" for an
        // app that's supposed to read as native. The page's own
        // <meta name="viewport"> (handled above) is what actually controls
        // layout sizing; this only turns off the *manual* pinch/zoom-button
        // affordance on top of that.
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        // A long-press on selectable page text opens Android's native
        // text-selection action mode (the Translate / Copy / Share / more
        // popup) -- another dead giveaway it's a WebView, and it can get
        // stuck sitting on top of the page since nothing in a normal wrapped
        // app ever dismisses it for the user. setLongClickable(false) alone
        // isn't enough on its own to stop Chromium from starting selection
        // (it still owns long-press internally), so this also swallows the
        // long-click event at the View level and returns true to mark it
        // consumed -- taps, scrolling, links, and buttons on the page are
        // untouched since those aren't long-clicks.
        //
        // EDIT_TEXT_TYPE is the one exception: that's the hit-test result
        // for a focused/editable field, and the exact same ActionMode this
        // is built to suppress is also what draws the text-insertion handle
        // and the "paste from clipboard" bubble over a text input. Blanket-
        // consuming every long-click was taking that down too, so a form
        // field's own clipboard tray/suggestion would highlight on tap but
        // never actually insert anything -- returning false here for editable
        // hits lets Chromium handle those long-clicks normally while every
        // other long-click on the page (the actual giveaway) stays swallowed.
        webView.setLongClickable(false);
        webView.setOnLongClickListener(v -> {
            // A focused text field (keyboard up) must never have its long-press
            // swallowed, or the Paste bubble can't appear. The hit-test type
            // alone isn't reliable for that on every WebView version, so the
            // WebView's own "a text editor is active" flag counts too.
            if (webView.onCheckIsTextEditor()) return false;
            WebView.HitTestResult result = webView.getHitTestResult();
            return result == null || result.getType() != WebView.HitTestResult.EDIT_TEXT_TYPE;
        });
        webView.setHapticFeedbackEnabled(false);
        // Chrome's blue overscroll glow at the top/bottom edges is another
        // dead giveaway it's a WebView -- native views don't do that. On
        // Android 12+ (API 31) though, overscroll isn't a glow any more: it's
        // the system's native stretch animation, the exact same elastic
        // pull every native scroll view gets at the top/bottom. So there it's
        // switched ON; older versions would only get the blue glow, so they
        // keep it OFF.
        webView.setOverScrollMode(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ? View.OVER_SCROLL_ALWAYS
            : View.OVER_SCROLL_NEVER);
        // Same idea for the thin scrollbar indicator that flashes on the
        // right edge while scrolling -- that's Android's default browser
        // chrome, not something a native screen shows. Content still
        // scrolls completely normally; this only hides the indicator
        // itself, not the scrolling behavior.
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        // Local assets don't need HTTP cache tuning (they load straight off
        // disk already), but any fetch()/XHR calls the page makes to a real
        // backend do. This build uses 'fast': serves a cached response instantly, skipping the network check -- quicker, but can go stale until evicted or refreshed
        // (see the SwipeRefreshLayout listener above, which forces a real
        // network reload either way). setDatabaseEnabled covers older
        // WebSQL-based storage some libraries still fall back to.
        settings.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        settings.setDatabaseEnabled(true);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        // Exposes vibrate() (used for a light haptic tap on buttons/links,
        // see the injected click-listener script in onPageFinished below)
        // and applyThemeColor() (reads the page's own
        // <meta name="theme-color">, if it has one, and recolors the
        // status/nav bars to match instead of leaving them a fixed color
        // that may clash with the page). Safe to expose here specifically
        // because this WebView only ever loads this app's own bundled
        // local assets, never arbitrary third-party pages.
        webView.addJavascriptInterface(new AndroidBridge(), UrlObfuscator.decode(new int[] { 40, 230, 195, 180, 138, 109, 71, 0, 19, 233, 251, 217, 184 }, 105));

        // Auto-retry the moment the OS reports a usable connection again,
        // so the offline screen clears itself on most devices without
        // waiting for a tap. Falls back to manual "Tap to retry" if this
        // can't register (missing ACCESS_NETWORK_STATE on some OEM ROMs).
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (connectivityManager != null) {
            NetworkRequest networkRequest = new NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build();
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override
                public void onAvailable(Network network) {
                    super.onAvailable(network);
                    runOnUiThread(() -> {
                        if (errorView.getVisibility() == View.VISIBLE) {
                            doRetry[0].run();
                        }
                    });
                }
            };
            try {
                connectivityManager.registerNetworkCallback(networkRequest, networkCallback);
            } catch (SecurityException ignored) {
            }
        }


        // Brings the WebView in with a little life instead of just
        // flipping it to VISIBLE at full size the instant the splash
        // clears -- a quick scale/fade/settle so the site's first frame
        // feels like it's arriving, not just appearing.
        final Runnable revealWebView = () -> {
            loading.hide();
            releaseFirstFrame.run();
            webView.setVisibility(View.VISIBLE);
            webView.animate().cancel();
            webView.setAlpha(1f);
            webView.setTranslationY(0f);
            webView.setScaleX(1f);
            webView.setScaleY(1f);
        };

        // First load only: the launch screen (icon on the site colour, or
        // the splash) stays up until the page has real content on screen,
        // instead of revealing a blank page with loading dots. Gives up
        // after 2.5 s and reveals anyway, so a page that stays empty on
        // purpose can never be held back.
        final boolean[] revealWaiting = { false };
        final long[] revealDeadline = { 0L };
        final Runnable[] revealPoll = new Runnable[1];
        revealPoll[0] = () -> {
            webView.evaluateJavascript(
                UrlObfuscator.decode(new int[] { 82, 255, 205, 185, 149, 97, 93, 60, 28, 185, 153, 180, 154, 127, 85, 48, 28, 232, 218, 231, 132, 56, 64, 44, 1, 244, 205, 218, 176, 137, 50, 89, 53, 29, 225, 140, 191, 147, 60, 18, 48, 88, 226, 202, 186, 152, 126, 69, 106, 89, 179 }, 122) +
                UrlObfuscator.decode(new int[] { 226, 204, 225, 192, 101, 8, 44, 10, 237, 199, 179, 180, 154, 102, 73, 32, 7, 189, 158, 241, 217, 98, 71, 61, 30, 186, 152, 254, 131, 107, 67, 43, 31, 226, 151, 248, 206, 116, 64, 48, 22, 240, 207, 224, 238, 197 }, 139) +
                UrlObfuscator.decode(new int[] { 234, 218, 168, 217, 105, 10, 52, 91, 229, 198, 183, 131, 105, 124, 43, 1, 233, 200, 190, 134, 122, 102, 42, 9, 172, 132, 171, 140, 103, 51, 72, 52, 24, 254, 213, 245, 155, 118, 88, 35, 21, 224, 158, 162, 134, 104, 2, 36, 10, 249, 203, 164, 141, 43, 79, 43, 20, 246, 214, 237, 130, 138, 106, 73, 51, 21, 189, 144, 227 }, 156) +
                UrlObfuscator.decode(new int[] { 203, 163, 153, 34, 95, 41, 21, 166, 204, 249, 211, 57, 72, 124, 46, 80, 241, 217, 181, 157, 109, 80, 113, 80, 252, 136, 231, 194, 42, 89, 100, 69, 164, 215, 189, 139, 123, 8, 53, 91, 244, 255, 170, 191, 47, 71, 90, 42, 63, 243, 206, 180, 157, 113, 89, 49, 54, 248, 218, 183, 159, 100, 125, 43, 14, 248, 131, 227, 210 }, 173) +
                UrlObfuscator.decode(new int[] { 215, 187, 212, 105, 20, 46, 17, 243, 194, 189, 202, 46, 10, 119, 86, 253, 128, 165, 137, 98, 77, 33, 28, 185, 155, 253, 205, 113, 71, 53, 21, 13, 240, 157, 237, 192, 103, 75, 61, 3, 227, 199, 186, 211, 34, 10, 45, 12, 239, 217, 175, 131, 34, 76, 97, 28, 244, 192, 176, 150, 112, 79, 96, 110, 69, 224, 193, 242, 210, 48 }, 190),
                value -> {
                    if ("1".equals(value) || System.currentTimeMillis() >= revealDeadline[0]) {
                        revealWaiting[0] = false;
                        revealWebView.run();
                    } else {
                        webView.postDelayed(revealPoll[0], 100);
                    }
                });
        };

        // Guaranteed-first-script injection where the installed WebView
        // supports it (Chromium ~M94+, i.e. the large majority of real
        // devices) -- runs before ANY of the page's own scripts, on every
        // navigation, automatically. Falls back to the best-effort
        // onPageStarted injection below on older WebView versions that
        // don't support this feature at all.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            documentStartScriptSupported = true;
            WebViewCompat.addDocumentStartJavaScript(
                webView, SHOW_OPEN_FILE_PICKER_POLYFILL, java.util.Collections.singleton("*"));
            // Zoom lock at document start, so the very first layout already
            // uses the locked mobile viewport instead of the site's own.
            WebViewCompat.addDocumentStartJavaScript(
                webView, ZOOM_LOCK_JS, java.util.Collections.singleton("*"));
            WebViewCompat.addDocumentStartJavaScript(
                webView, VIDEO_LOADER_JS, java.util.Collections.singleton("*"));
            WebViewCompat.addDocumentStartJavaScript(
                webView, CLICK_LOADER_JS, java.util.Collections.singleton("*"));
            WebViewCompat.addDocumentStartJavaScript(
                webView, ELASTIC_PULL_JS, java.util.Collections.singleton("*"));
            WebViewCompat.addDocumentStartJavaScript(
                webView, NATIVE_FEEL_JS, java.util.Collections.singleton("*"));
            WebViewCompat.addDocumentStartJavaScript(
                webView, RESOURCE_ERROR_JS, java.util.Collections.singleton("*"));
        }

        webView.setWebViewClient(new WebViewClient() {
            // True once the current navigation has failed, so onPageFinished
            // (which WebView still calls after an error) knows not to reveal
            // the WebView underneath the error screen.
            private boolean hasError = false;

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                hasError = false;
                view.evaluateJavascript(ZOOM_LOCK_JS, null);
                view.evaluateJavascript(VIDEO_LOADER_JS, null);
                view.evaluateJavascript(CLICK_LOADER_JS, null);
                view.evaluateJavascript(DOWNLOAD_NAME_JS, null);
                view.evaluateJavascript(NATIVE_FEEL_JS, null);
                view.evaluateJavascript(ELASTIC_PULL_JS, null);
                view.evaluateJavascript(RESOURCE_ERROR_JS, null);
                // Only needed as a fallback here: if
                // WebViewCompat.addDocumentStartJavaScript (see onCreate)
                // was supported on this device, the polyfill is already
                // guaranteed to run before the page's own scripts and
                // doesn't need re-injecting on every navigation. Where it
                // isn't supported (older WebView versions), this
                // evaluateJavascript call is best-effort -- it usually wins
                // the race against the page's own inline scripts, but
                // isn't a hard guarantee the way the document-start path
                // is.
                if (!documentStartScriptSupported) {
                    view.evaluateJavascript(SHOW_OPEN_FILE_PICKER_POLYFILL, null);
                }
                if (hasLoadedOnce[0] && true) {
                    boolean knownLayout = navSkeleton.setLayoutJson(skeletonFor(url));
                    navDots.setVisibility(knownLayout ? View.GONE : View.VISIBLE);
                    navOverlay.removeCallbacks(showNavOverlay);
                    navOverlay.postDelayed(showNavOverlay, 600);
                }
            }
            // Hands non-web links (mailto:, tel:, sms:, geo:, market:, tg:,
            // intent://, ...) to the system instead of letting the WebView
            // show ERR_UNKNOWN_URL_SCHEME. Plain web/file/data/blob links stay
            // in the WebView. A subframe without a user gesture is never
            // allowed to launch another app (stops ad iframes doing it).
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!request.isForMainFrame() && !request.hasGesture()) return false;
                return handleExternalScheme(uri, view);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                swipeRefresh.setRefreshing(false);
                refreshDialogTheme();
                navOverlay.removeCallbacks(showNavOverlay);
                navOverlay.animate().cancel();
                navOverlay.animate().alpha(0f).setDuration(180)
                    .withEndAction(() -> navOverlay.setVisibility(View.GONE)).start();
                if (hasError) return;
                if (hasLoadedOnce[0]) {
                    revealWebView.run();
                } else if (!revealWaiting[0]) {
                    revealWaiting[0] = true;
                    revealDeadline[0] = System.currentTimeMillis() + 2500L;
                    revealPoll[0].run();
                }
                // Short slide-in in the direction of travel (forward from the
                // right, back from the left) on every later navigation.
                // Translation only, on the container; the first load keeps
                // its own reveal animation, and reloads/redirects (same
                // history index) don't animate.
                try {
                    int navIdx = view.copyBackForwardList().getCurrentIndex();
                    if (hasLoadedOnce[0] && lastNavIndex >= 0 && navIdx != lastNavIndex) {
                        float slide = getResources().getDisplayMetrics().density * 28f;
                        float from = navIdx > lastNavIndex ? slide : -slide;
                        android.animation.ObjectAnimator slideIn =
                            android.animation.ObjectAnimator.ofFloat(swipeRefresh, View.TRANSLATION_X, from, 0f);
                        slideIn.setDuration(220);
                        slideIn.setInterpolator(new android.view.animation.DecelerateInterpolator());
                        slideIn.start();
                    }
                    lastNavIndex = navIdx;
                } catch (Exception ignored) {}
                hasLoadedOnce[0] = true;
                if (true) {
                    view.evaluateJavascript(
                        UrlObfuscator.decode(new int[] { 187, 156, 116, 87, 34, 12, 161, 223, 174, 136, 97, 75, 52, 76, 192, 206, 219, 172, 146, 117, 95, 24, 11, 241, 211, 177, 144, 50, 21, 19, 31, 244, 221, 161, 132, 104, 105, 56, 0, 236, 192, 163, 203, 119, 66, 52, 4, 211, 244, 219, 177, 153, 111, 85, 55, 94, 177, 151, 162, 157, 125, 86, 62, 7, 161, 241, 146, 159, 96, 79, 37, 42, 232, 211, 171, 128, 42, 89, 54, 9, 17, 250, 210, 171, 213, 69, 102, 43, 28, 243, 217, 150, 156, 103, 95, 52, 82, 250, 223, 185, 142, 49 }, 207) +
                        UrlObfuscator.decode(new int[] { 150, 158, 108, 29, 63, 26, 234, 132, 190, 130, 120, 86, 32, 26, 253, 223, 248, 198, 117, 89, 62, 18, 241 }, 224) +
                        UrlObfuscator.decode(new int[] { 152, 118, 7, 57, 4, 226, 207, 165, 158, 38, 84, 37, 23, 235, 207, 174, 184, 62, 41, 14, 116, 14, 254, 206, 172, 138, 121, 13 }, 241) +
                        UrlObfuscator.decode(new int[] { 116, 64, 50, 127, 41, 160, 203, 178, 148, 125, 87, 32, 88, 252, 218, 189, 151, 99, 103, 38, 10, 249, 196, 231, 162, 52, 95, 46, 8, 225, 203, 180, 204, 104, 78, 81, 59, 15, 212, 222, 179, 158, 112, 67, 109, 28, 242, 155, 243, 166, 108, 83, 111, 37, 165, 217, 175, 157, 125, 85, 40, 94 }, 258) +
                        UrlObfuscator.decode(new int[] { 101, 83, 35, 80, 224, 219, 185, 209, 80, 119, 114 }, 275) +
                        UrlObfuscator.decode(new int[] { 82, 34, 16, 161, 208, 202, 173, 149, 33, 93, 47, 23, 251, 195, 191, 154, 122, 27, 62, 93, 228, 131, 185, 193, 100, 7, 56, 8, 236, 142, 189, 138, 113, 87, 108, 17, 245, 236, 214, 245, 167, 48, 18, 53, 87, 192, 159, 251, 128, 124, 116, 56, 8, 234, 202, 229, 216, 34, 6, 98, 64, 243, 137, 141, 205, 45, 86, 46, 38, 22, 230, 216, 184, 211, 46, 16, 116, 92, 190, 194, 251, 164, 59, 31, 36, 0, 200, 196, 180, 142, 110, 1, 124, 78, 170, 142, 236, 139, 45, 105, 105, 113, 10, 242, 250, 178, 130, 124, 92, 127, 66, 188, 152, 248, 218, 99, 81, 43, 65, 218, 133, 229, 158, 102, 110, 46, 30, 224, 192, 235, 214, 40, 125, 22, 101, 0, 167 }, 292) +
                        UrlObfuscator.decode(new int[] { 76, 56, 10, 183, 222, 180, 135, 71, 87, 41, 4, 178, 200, 184, 130, 104, 94, 32, 7, 233, 142, 160, 136, 42, 89, 39, 15, 13, 182, 203, 189, 137, 58, 80, 101, 71, 173, 220, 232, 150, 126, 31, 51, 7, 231, 193, 168, 165, 101, 77, 45, 20, 168, 201, 161, 141, 101, 85, 40, 100, 23, 182, 151, 242, 129, 111, 89, 37, 86, 251, 137, 182, 158, 63, 83, 39, 7, 225, 200, 133, 133, 109, 77, 52, 61, 236, 249, 248, 139, 103, 8, 81, 112, 19, 243, 223, 191, 173, 97, 71, 51, 72, 169, 142, 225, 215, 54, 65, 96, 3, 227, 207, 175, 191, 105, 75, 51, 0, 170, 215, 176, 136, 109, 55, 23, 115, 16, 254, 212, 190, 140, 127, 8, 101, 93, 225, 215, 165, 133, 125, 64, 109, 24, 249, 223, 172, 211, 122, 84, 32, 16, 246, 208, 175, 192, 153, 127, 81, 47, 30, 161, 196, 227 }, 58) +
                        UrlObfuscator.decode(new int[] { 61, 11, 251, 136, 169, 137, 97, 65, 48, 95, 229, 207, 220, 171, 144, 121, 85, 46, 87, 233, 194, 179, 135, 109, 96, 55, 29, 245, 204, 186, 130, 126, 106, 38, 5, 160, 128, 175, 136, 99, 15, 52, 8, 228, 250, 209, 241, 159, 122, 84, 47, 25, 228, 154, 166, 130, 116, 30, 51, 5, 251, 218, 162, 130, 39, 67, 39, 24, 242, 210, 233, 151, 102, 78, 36, 3, 11, 178, 201, 185, 131, 110, 88, 42, 18, 247, 153, 143, 129, 125, 93, 53, 82, 236, 216, 184, 159, 101, 71, 21, 75, 238, 148, 232, 139, 48, 13, 40, 108, 82, 245, 136, 247, 138, 53, 84, 62, 90, 244, 152, 160, 130, 112, 94, 99, 2, 236, 206, 174, 134, 46, 1, 124 }, 75) +
                        UrlObfuscator.decode(new int[] { 58, 20, 232, 145, 174, 150, 100, 21, 61, 78, 162, 138, 185, 211, 96, 66, 40, 14, 249, 135, 164, 130, 104, 66, 48, 11, 164, 135, 175, 170, 138, 51, 80, 62, 20, 254, 204, 191, 202, 36, 6, 99, 73, 248, 155, 228, 199, 118 }, 92) +
                        UrlObfuscator.decode(new int[] { 27, 237, 217, 234, 140, 100, 26, 40, 10, 224, 198, 177, 186, 105, 66, 5, 43, 29, 233, 154, 171, 197, 114, 90, 123, 19, 246, 198, 147, 159, 122, 64, 41, 5, 229, 205, 138, 132, 110, 67, 43, 16, 209, 199, 162, 148, 215, 55, 6 }, 109) +
                        UrlObfuscator.decode(new int[] { 23, 251, 148, 169, 212, 110, 81, 51, 2, 253, 136, 225, 194, 109, 76, 61, 64, 229, 201, 162, 141, 97, 92, 123, 94, 249, 216, 177, 204, 99, 79, 75, 42, 18, 241, 135, 231, 201, 100, 75, 36, 91, 224, 220, 162, 207, 45, 103, 50, 17, 254, 133, 184, 128, 111, 79, 50, 89, 185, 147, 190, 157, 114, 49, 82, 56, 26, 239, 132, 228, 175, 62, 85, 58, 26, 231, 219, 191, 133, 106, 21 }, 126) +
                        UrlObfuscator.decode(new int[] { 230, 200, 229, 158, 37, 93, 32, 12, 243, 206, 239, 150, 45, 74, 36, 9, 24, 246, 201, 226, 203, 52, 12, 114, 32, 188, 253, 253, 144, 125, 95, 36, 6, 224, 216, 169, 208 }, 143) +
                        UrlObfuscator.decode(new int[] { 214, 222, 172, 221, 127, 72, 103, 30, 253, 195, 149, 154, 121, 67, 39, 5, 245, 203, 157, 153, 117, 71, 47, 65, 237, 203, 239, 222 }, 160) +
                        UrlObfuscator.decode(new int[] { 216, 182, 199, 109, 94, 98, 15, 227, 218, 184, 139, 103, 92, 121, 94, 191, 134, 174, 176, 144, 120, 27, 39, 6, 250, 203, 249, 128, 124, 71, 58, 16, 248, 220, 166, 154, 116, 17, 118, 87, 174, 192, 174, 130, 97, 65, 45, 69, 253, 220, 207, 191, 143, 111, 94, 28, 21, 247, 214, 162, 221, 119, 64, 124, 30, 224, 206, 173, 132, 120, 82, 54, 21, 175, 150, 225, 204, 56, 19, 108, 81, 181, 182, 221, 178, 146, 111, 83, 55, 13, 242, 141 }, 177) +
                        UrlObfuscator.decode(new int[] { 180, 128, 114, 63, 74, 60, 27, 166, 223, 181, 214, 99, 87, 50, 58, 242, 223, 180, 222, 123, 65, 1, 3, 252, 207, 187, 171, 102, 85, 32, 76, 170, 153 }, 194) +
                        UrlObfuscator.decode(new int[] { 165, 147, 99, 16, 38, 29, 217, 201, 179, 158, 52, 0, 51, 7, 226, 153, 254, 223, 38, 72, 14, 121, 1, 224, 207, 187, 158, 37, 10, 107, 82, 252, 129, 245, 141, 108, 91, 47, 10, 177, 150, 247, 206, 96, 20, 97, 25, 248, 215, 163, 134, 61, 34, 3, 122, 20, 175, 157, 165, 132, 99, 87, 50, 73, 174, 143, 246, 128, 40, 82, 49, 24, 234, 205, 244, 213, 58, 1, 41, 13, 164, 222, 189, 148, 158, 121, 0, 97, 70, 189, 216, 255, 139, 106, 65, 53, 20, 175, 140, 237, 200, 125, 93, 45, 5, 173, 213, 180, 147, 103, 66, 121, 94, 191, 134, 172, 190, 156, 120, 80, 124, 83, 162 }, 211) +
                        UrlObfuscator.decode(new int[] { 141, 101, 10, 40, 19, 43, 251, 197, 168, 210, 97 }, 228) +
                        UrlObfuscator.decode(new int[] { 156, 114, 27, 115, 25, 241, 220, 154, 136, 116, 95, 98, 12, 228, 142, 239, 134, 107, 77, 54, 8, 238, 234, 219, 230 }, 245) +
                        UrlObfuscator.decode(new int[] { 112, 68, 54, 67, 228, 210, 253, 175, 159, 111, 79, 62, 60, 245, 215, 182, 130, 61, 87, 32, 92, 247, 223, 161, 154, 94, 69, 49, 15, 160, 212, 187, 215, 51, 31, 53, 3, 243, 128, 211, 182, 192, 108, 90, 40, 10, 253, 241, 186, 154, 117, 71, 122, 18, 227, 129, 162, 132, 98, 78, 2, 12, 225, 192, 174, 145, 45, 24, 43, 7, 168, 190, 210, 181, 128, 103, 86, 49, 68, 241, 197, 252, 152, 123, 15, 55, 3, 165, 159, 227, 223, 48 }, 262) +
                        UrlObfuscator.decode(new int[] { 97, 87, 39, 84, 255, 219, 191, 149, 124, 19, 0, 13, 255, 194, 231, 133, 102, 94, 109, 85, 175, 239, 160, 148, 151, 48, 80, 53, 21, 178, 138, 244, 186, 119, 65, 60, 93, 224, 222, 165, 129, 106, 5, 62, 69, 226, 204, 161, 128, 110, 81, 107, 15, 234, 136, 233, 246, 197 }, 279) +
                        UrlObfuscator.decode(new int[] { 94, 38, 20, 165, 198, 171, 223, 76, 65, 75, 54, 83, 241, 218, 162, 209, 32, 27, 48, 6, 190, 131, 252, 201, 37, 6, 117, 27, 237, 217, 234, 133, 109, 65, 50, 88, 246, 141, 174, 132, 102, 107, 5, 43, 29, 233, 154, 174, 200, 42, 68, 123, 3, 250, 214, 165, 152, 52 }, 296) +
                        UrlObfuscator.decode(new int[] { 87, 59, 84, 247, 211, 183, 157, 100, 11, 104, 73, 162, 155, 170, 132, 125, 87, 54, 26, 234, 216, 233, 154, 96, 27, 33, 11, 224, 215, 172, 133, 145, 106, 19, 63, 9, 255, 216, 172, 146, 68, 84, 58, 20, 247, 153, 249, 212, 124, 74, 98, 24, 239, 197, 173, 132, 114, 107, 43, 7, 231, 226, 175, 177, 138, 120, 82, 47, 9, 177, 221, 187, 223, 46, 66, 50, 0, 177, 194, 189, 211, 127, 75, 101, 13, 236, 220, 133, 137, 112, 74, 39, 11, 239, 199, 252, 178, 148, 121, 85, 46, 43, 253, 212, 162, 221, 61, 8, 59, 23, 184, 221, 188, 195, 123, 66, 46, 29, 224, 153, 254, 204, 127, 79, 39, 7, 244, 162, 204, 175, 210, 119, 95, 63, 12, 172, 193, 229, 201, 94, 83, 37, 24, 161, 195, 164, 130, 35, 88, 103, 31, 238, 194, 177, 140, 47, 80, 51, 78, 8, 247, 217, 168, 147, 51, 2, 37, 10, 245, 212, 160, 144, 122, 25, 53, 70, 245, 208, 177 }, 62) +
                        UrlObfuscator.decode(new int[] { 41, 1, 255, 132, 189, 139, 123, 8, 45, 91, 181, 159, 169, 222, 109, 73, 81, 59, 14, 167, 209, 241, 210, 49, 76, 38, 0, 231, 219, 250, 157, 117, 73, 58, 65, 254, 133, 190, 134, 120, 12, 44, 79, 232, 203, 233, 201, 108, 119, 19, 63, 20, 178, 149, 235, 212, 63, 90, 60, 26, 246, 193, 239, 193, 41, 8, 39, 81, 182, 151, 165, 129, 105, 67, 54, 73, 178, 139, 254, 151, 207, 52, 13, 114, 77, 168, 131, 175, 199, 58, 87, 60, 95, 166, 152, 235, 146 }, 79) +
                        UrlObfuscator.decode(new int[] { 29, 26, 242, 206, 185, 128 }, 96) +
                        UrlObfuscator.decode(new int[] { 7, 241, 221, 238, 143, 126, 22, 58, 8, 250, 212, 163, 163, 104, 76, 35, 21, 168, 252, 205, 243, 158, 116, 72, 61, 29, 229, 226, 186, 132, 95, 87, 55, 4, 221, 207, 169, 133, 126, 89, 96, 20, 251, 150, 254 }, 113) +
                        UrlObfuscator.decode(new int[] { 235, 199, 232, 140, 138, 111, 85, 53, 29, 177, 219, 164, 216, 119, 91, 33, 22, 244, 194, 155, 129, 125, 96, 46, 12, 253, 250, 166, 130, 108, 81, 48, 75, 175, 201, 209, 186, 152, 100, 116, 60, 81, 191, 146, 241, 220, 42, 14, 98, 88, 242, 221, 243, 143, 126, 4, 123, 89, 184, 141, 139, 132, 112, 75, 108, 12, 233, 241, 150, 175, 210, 108, 83, 61, 12, 255, 154, 167, 218, 123, 87, 56, 23, 231, 218, 228, 215 }, 130) +
                        UrlObfuscator.decode(new int[] { 227, 199, 162, 152, 39, 92, 99, 0, 238, 204, 189, 196, 117, 8, 49, 11, 243, 142, 179, 206, 136, 119, 89, 40, 19, 182, 203, 246, 159, 115, 92, 51, 27, 230, 157, 178, 157, 39, 22 }, 147) +
                        "}}" +
                        UrlObfuscator.decode(new int[] { 205, 165, 202, 110, 85, 75, 112, 17, 249, 213, 189, 141, 112, 11, 98, 92, 230, 214, 166, 132, 98, 65, 117 }, 164) +
                        UrlObfuscator.decode(new int[] { 218, 161, 135, 60, 66, 63, 29, 250, 133, 170, 158, 100, 74, 60, 14, 233, 203, 236, 130, 46, 67, 105, 36, 12, 248, 200, 174, 136, 119, 24, 54, 45, 164, 233, 254, 144, 74, 1, 18, 85, 240, 133, 240 }, 181) +
                        UrlObfuscator.decode(new int[] { 175, 131, 44, 76, 55, 21, 174, 243, 219, 179, 155, 111, 82, 103, 64, 167, 159, 186, 129, 103, 28, 61, 21, 225, 201, 185, 132, 54, 18, 121, 83 }, 198) +
                        UrlObfuscator.decode(new int[] { 161, 151, 103, 20, 56, 79, 253, 223, 172, 143, 121, 69, 36, 4, 167, 199, 181, 143, 98, 77, 45, 73, 237, 207, 220, 191, 137, 117, 84, 52, 87, 232, 214, 162, 157, 122, 82, 63, 20, 171 }, 215) +
                        UrlObfuscator.decode(new int[] { 159, 111, 79, 41, 1, 171, 201, 239, 140, 154, 112, 90, 40, 19, 164, 129, 254, 209, 125, 27, 55, 27, 243, 195, 145, 155, 38, 70, 98, 7, 239, 199, 175, 147, 110, 8, 117, 74, 191, 156, 253, 248, 209, 58, 21, 48, 71, 242, 150, 164, 131, 119, 71, 39, 0, 248, 222, 168, 198, 61, 0, 32, 68, 229, 205, 169, 129, 113, 76, 110, 83, 168, 155 }, 232) +
                        UrlObfuscator.decode(new int[] { 184, 118, 83, 36, 26, 253, 215, 144, 131, 121, 75, 41, 8, 162, 216, 171, 159, 109, 116, 45, 0, 232, 198, 182, 142, 110, 55, 85, 113, 54, 200, 245, 151, 214, 100, 66, 39, 29, 253, 213, 184, 150, 118, 6, 34, 25, 255, 131, 224, 211 }, 249) +
                        UrlObfuscator.decode(new int[] { 119, 74, 41, 19, 229, 205, 236, 134, 43, 90, 61, 34, 69 }, 266) +
                        UrlObfuscator.decode(new int[] { 104, 95, 45, 44, 254, 219, 176, 155, 102, 70, 121, 19, 238, 222, 225, 213, 59, 26, 96, 83, 244, 195, 177, 176, 106, 79, 36, 15, 10, 234, 149, 191, 154, 106, 21, 106, 79, 166, 133, 253, 200 }, 283) +
                        UrlObfuscator.decode(new int[] { 76, 45, 12, 239, 217, 175, 131, 34, 76, 97, 28, 251 }, 49), null);
                }
                view.evaluateJavascript(ZOOM_LOCK_JS, null);
                view.evaluateJavascript(VIDEO_LOADER_JS, null);
                view.evaluateJavascript(CLICK_LOADER_JS, null);
                view.evaluateJavascript(DOWNLOAD_NAME_JS, null);
                view.evaluateJavascript(NATIVE_FEEL_JS, null);
                view.evaluateJavascript(ELASTIC_PULL_JS, null);
                // Picks up the page's <meta name="theme-color"> (if it has
                // one) to recolor the system bars, and wires up a light
                // haptic tap on buttons/links -- both no-ops wrapped in
                // try/catch so a page that doesn't have a theme-color tag,
                // or that runs somewhere AndroidBridge isn't defined (the
                // popup WebView below doesn't get it), just silently skips
                // rather than throwing a JS error.
                view.evaluateJavascript(
                    UrlObfuscator.decode(new int[] { 106, 7, 245, 241, 221, 169, 149, 116, 84, 113, 81, 236 }, 66) +
                    // Forces correct mobile scaling regardless of what the
                    // wrapped site itself declares. setUseWideViewPort/
                    // setLoadWithOverviewMode (see WebSettings above) handle
                    // the common case of a page with NO viewport tag at all,
                    // but a page whose own tag is present yet wrong (a
                    // leftover desktop width, a bad initial-scale, or CSS
                    // that just ignores the viewport and sets a fixed pixel
                    // width somewhere) can still render oversized and
                    // overflow off both edges -- exactly what makes a
                    // wrapped site read as "a website, not a native app".
                    // Rewriting the tag to a known-good mobile value, and
                    // clamping the root elements so nothing can force page
                    // width past the viewport, covers those cases too.
                    UrlObfuscator.decode(new int[] { 39, 0, 232, 203 }, 83) +
                    "var vp=document.querySelector('meta[name=\"viewport\"]');" +
                    UrlObfuscator.decode(new int[] { 13, 229, 138, 224, 150, 143, 55, 70, 42, 11, 167, 221, 183, 148, 99, 88, 49, 29, 230, 159, 179, 157, 107, 76, 56, 14, 207, 197, 173, 138, 99, 75, 48, 75, 165, 204, 165, 171, 159, 58, 21, 96, 12, 233, 150, 164, 147, 97, 117, 39, 6, 227, 217, 173, 155, 121, 73, 99, 77, 231, 201, 170, 131, 34, 8, 100, 20, 232, 197, 200, 174, 146, 110, 79, 125, 80, 163, 211, 185, 150, 97, 94, 55, 31, 228, 129, 166, 136, 109, 79, 100, 8, 248, 215, 163, 139, 96, 96, 42, 8, 236, 251, 150, 171, 140, 50, 1, 36 }, 100) +
                    UrlObfuscator.decode(new int[] { 28, 242, 155, 243, 149, 127, 76, 59, 0, 233, 197, 190, 199, 111, 66, 50, 32, 232, 198, 175, 132, 110, 107, 124, 36, 53, 255, 146, 254, 167, 72, 87, 59, 16, 225, 221, 184, 148, 89, 71, 40, 27, 251, 197, 187, 156, 65, 79, 61, 67, 170, 139, 186 }, 117) +
                    UrlObfuscator.decode(new int[] { 240, 196, 182, 195, 113, 85, 125, 59, 17, 254, 201, 182, 159, 119, 76, 121, 21, 231, 209, 178, 134, 116, 117, 35, 11, 224, 201, 165, 158, 33, 15, 52, 18, 252, 200, 166, 197, 40, 27, 76, 42, 83, 245, 223, 231, 222, 71, 104, 55, 27, 240, 193, 189, 152, 116, 121, 39, 8, 251, 219, 165, 155, 124, 97, 47, 29, 163, 152 }, 134) +
                    UrlObfuscator.decode(new int[] { 228, 194, 251, 128, 118, 74, 37, 51, 224, 192, 185, 137, 101, 94, 116, 79, 239, 210, 168, 136, 47, 64, 46, 4, 6, 229, 144, 171, 158, 120, 82, 49, 3, 187, 193, 177, 139, 102, 28, 35, 6, 244, 200, 225, 138, 110, 67, 61, 20, 242, 159, 245, 211, 50, 4, 97, 54, 19, 237, 211, 169, 142, 120, 86, 35, 77, 225, 209, 171, 134, 60, 67, 38, 20, 232, 129, 170, 142, 99, 93, 52, 18, 191, 149, 243, 210, 36, 1, 86, 51, 13, 243, 201, 174, 152, 118, 67, 109, 8, 179, 136 }, 151) +
                    UrlObfuscator.decode(new int[] { 204, 168, 133, 112, 73, 38, 12, 245, 142, 215, 187, 156, 120, 21, 59, 9, 232, 210, 184, 145, 87, 91, 59, 29, 244, 135, 189, 153, 37, 16, 55 }, 168) +
                    UrlObfuscator.decode(new int[] { 196, 187, 150, 98, 86, 60, 91, 247, 152, 171, 146 }, 185) +
                    "try{var m=document.querySelector('meta[name=\"theme-color\"]');" +
                    UrlObfuscator.decode(new int[] { 163, 143, 32, 74, 96, 67, 243, 202, 172, 133, 111, 104, 16, 28, 18, 255, 200, 182, 145, 115, 116, 39, 29, 247, 213, 180, 214, 41, 111, 35, 8, 249, 197, 160, 140, 69, 84, 44, 0, 228, 199, 239, 129, 143, 110, 81, 37, 47, 242, 220, 181, 146, 85, 90, 56, 28, 224, 152, 171, 174, 96, 73, 62, 4, 227, 205, 138, 149, 111, 65, 35, 6, 172, 192, 176, 175, 146, 100, 104, 51, 31, 244, 221, 148, 153, 121, 91, 33, 90, 252, 158, 168, 139, 121, 109, 63, 30, 251, 193, 165, 147, 113, 65, 107, 69, 226, 207, 209, 170, 152, 114, 79, 125, 80, 228, 203, 241, 210, 61, 8, 47 }, 202) +
                    UrlObfuscator.decode(new int[] { 166, 153, 120, 76, 52, 30, 189, 209, 250, 137, 108 }, 219) +
                    UrlObfuscator.decode(new int[] { 152, 121, 83, 50, 1, 225, 142, 178, 141, 109, 70, 46, 23, 81, 223, 211, 184, 137, 117, 80, 60, 53, 228, 220, 176, 148, 119, 23, 118, 46, 224, 201, 190, 132, 99, 77, 10, 21, 239, 193, 163, 134, 44, 64, 48, 47, 18, 228, 236, 186, 157, 124, 122, 54, 21, 254, 211, 161, 157, 100, 94, 43, 71, 246 }, 236) +
                    UrlObfuscator.decode(new int[] { 139, 125, 73, 122, 9, 241, 212, 189, 183, 115, 14, 52, 4, 254, 204, 186, 132, 99, 69, 98, 25, 240, 139, 182, 156, 45, 88 }, 253) +
                    UrlObfuscator.decode(new int[] { 120, 76, 62, 75, 233, 193, 169, 142, 104, 24, 31, 62, 185, 215, 161, 173, 222, 120, 1, 63, 21, 250, 205, 186, 147, 123, 64, 125, 23, 253, 213, 162, 139, 99, 88, 13, 24, 230, 197, 151, 137, 108, 74, 55, 74, 241, 216, 130, 227, 147, 105, 87, 54, 70, 213, 214, 162, 157, 58, 85, 62, 30, 255, 221, 230, 154, 101, 69, 46, 6, 255, 137, 175, 139, 106, 70, 48, 54, 233, 251, 202, 181, 211, 41, 19, 99, 8, 239, 154, 165, 141, 46, 15, 63, 5, 227, 194, 242, 155, 98, 68, 45, 7, 240, 136, 172, 138, 109, 71, 51, 40, 26, 247, 218, 180, 143, 55, 11, 98, 7, 239, 156, 239 }, 270) +
                    UrlObfuscator.decode(new int[] { 104, 86, 52, 16, 254, 146, 188, 209, 108, 85, 61, 21, 250, 220, 255, 128, 122, 93, 37, 68, 238, 131, 242, 141, 58, 67, 107, 20, 226, 208, 164, 142, 139, 91, 81, 57, 22, 255, 215, 172, 204, 107 }, 287) +
                    UrlObfuscator.decode(new int[] { 92, 50, 91, 246, 222, 179, 154, 99, 72, 34, 31, 164, 203, 167, 131, 127, 3, 98, 0, 234, 192, 169, 177, 208, 116, 82, 63, 31, 225, 247, 177, 222, 113, 91, 48, 7, 252, 213, 161, 154, 35, 78, 36, 14, 240, 129, 251, 214, 44, 71, 43, 3, 232, 206, 145, 174, 136, 111, 83, 114, 29, 247, 212, 163, 152, 113, 93, 38, 95, 242, 192, 170, 148, 37, 16 }, 53) +
                    UrlObfuscator.decode(new int[] { 47, 3, 172, 192, 170, 128, 105, 113, 16, 52, 18, 255, 223, 161, 183, 113, 30, 49, 27, 240, 199, 188, 149, 97, 90, 99, 8, 228, 201, 188, 133, 98, 72, 49, 33, 239, 199, 172, 133, 145, 106, 20, 96, 75, 179, 218, 176, 150, 127, 91, 122, 3, 231, 194, 184, 199, 106, 66, 47, 30, 231, 204, 166, 147, 40, 65, 43, 0, 247, 204, 165, 177, 138, 88, 80, 62, 23, 252, 214, 163, 223, 46 }, 70) +
                    UrlObfuscator.decode(new int[] { 33, 23, 231, 148, 163, 147, 99, 67, 42, 83, 235, 217, 165, 137, 125, 65, 40, 8, 173, 215, 234, 153, 104, 70, 23, 127, 14, 181, 201, 191, 141, 109, 69, 56, 85, 250, 198, 190, 157, 43, 89, 47, 31, 172, 202, 247, 154, 38, 78, 40, 1, 225, 219, 141, 135, 40, 56, 22, 122, 85, 160, 204, 184, 138, 55, 84, 104, 7, 189, 219, 191, 148, 106, 86, 2, 10, 163, 141, 224, 207, 46, 29, 44, 2, 171, 195, 253, 208, 131, 98, 95, 96, 75, 179, 203, 189, 131, 99, 71, 58, 83, 252, 196, 188, 131, 53 }, 87) +
                    UrlObfuscator.decode(new int[] { 30, 230, 212, 229, 146, 62, 81, 111, 19, 10, 252, 206, 168, 137, 115, 87, 63, 95, 247, 158, 229, 223, 112, 24, 126, 28, 254, 193, 165, 159, 34, 14, 100, 64, 175, 158, 173, 133, 42, 87, 110, 51, 27, 243, 219, 175, 146, 37, 11, 126, 4, 240, 192, 166, 128, 127, 16, 33, 27, 225, 192, 240 }, 104) +
                    UrlObfuscator.decode(new int[] { 15, 249, 197, 246, 148, 120, 14, 36, 95, 252, 202, 160, 138, 120, 67, 116, 90, 183, 215, 167, 151, 119, 70, 4, 13, 239, 254, 202, 245, 138, 64, 9, 4, 81, 173, 135, 238, 130, 114, 64, 113, 2, 178, 222, 172, 158, 120, 79, 0, 6, 243, 142, 179, 191, 51, 127, 109, 81, 79, 183, 145, 187, 198, 106, 88, 42, 4, 243, 252, 186, 135, 58, 71, 11, 94, 211, 129, 253, 219, 35, 5, 42, 11, 187, 213, 165, 145, 113, 68, 9, 49, 10, 181, 202, 128, 200, 68, 20, 102, 70, 188, 143 }, 121) +
                    UrlObfuscator.decode(new int[] { 227, 207, 224, 142, 117, 107, 37, 45, 170, 211, 233, 163, 130, 116, 79, 21, 27, 215, 144, 176, 223, 105, 72, 58, 1, 223, 209, 129, 198, 111, 64, 98, 67, 251, 205, 179, 147, 119, 74, 99, 12, 244, 204, 211, 229, 143, 121, 79, 47, 11, 246, 204, 164, 207, 102, 31, 53, 75, 247, 131, 172, 215, 110, 71, 102, 8, 178, 198, 170, 152, 63, 94, 121 }, 138) +
                    UrlObfuscator.decode(new int[] { 237, 219, 171, 216, 127, 83, 45, 73, 245, 199, 191, 147, 123, 71, 34, 2, 163, 201, 224, 147, 113, 71, 55, 68, 235, 159, 167, 149, 145, 125, 73, 53, 20, 244, 145, 182, 222, 109, 91, 105, 62, 243, 197, 184, 193, 99, 76, 52, 67, 186, 133, 133, 134, 114, 77, 106, 14, 235, 207, 232, 237, 203, 40, 16, 53, 83, 176, 131, 165, 147, 97, 65, 33, 28, 177, 152, 161, 210, 60, 26, 116, 77, 185, 143, 253, 193, 34, 13, 104, 12, 175, 212, 208, 141, 137, 110, 82, 52, 30, 176, 134, 224, 220, 47, 78, 105, 3, 245, 219, 187, 159, 98, 11, 109, 74, 175, 140, 174, 205, 103, 13, 48, 72, 171, 247, 150, 190, 210, 124, 19, 114, 16, 191, 213, 251, 150, 58, 9, 44, 75 }, 155) +
                    UrlObfuscator.decode(new int[] { 202, 164, 152, 33, 94, 38, 20, 165, 207, 254, 210, 58, 75, 3, 61, 21, 253, 210, 180, 215, 116, 82, 56, 18, 224, 219, 233, 154, 59, 4, 103, 22, 250, 202, 184, 201, 107, 26, 54, 4, 246, 208, 167, 201, 103, 122, 74, 30, 19, 246, 202, 172, 140, 114, 82, 6, 0, 234, 222, 180, 216, 108, 70, 44, 5, 229, 241, 162, 181, 46, 8, 39, 5, 224, 201, 166, 146, 144, 107, 83, 56, 56, 245, 213, 183, 133, 63, 14, 61, 21, 186, 210, 246, 201, 109, 3, 45, 85, 183, 153, 230, 222, 63, 12, 54, 6, 246, 212, 178, 177, 222, 117, 89, 35, 82, 250, 145, 236, 139 }, 172) +
                    UrlObfuscator.decode(new int[] { 203, 189, 137, 58, 77, 101, 7, 247, 199, 167, 150, 58, 86, 53, 27, 205, 194, 161, 155, 127, 93, 45, 3, 213, 209, 189, 143, 103, 9, 36, 48, 29, 232, 209, 190, 148, 109, 22, 53, 25, 241, 205, 175, 142, 117, 95, 44, 27, 224, 201, 165, 158, 39, 76, 40, 5, 240, 201, 166, 140, 117, 101, 83, 59, 16, 249, 213, 174, 208, 54, 84, 57, 25, 251, 193, 251, 202 }, 189) +
                    UrlObfuscator.decode(new int[] { 167, 139, 36, 95, 108, 79, 160, 151, 232, 215, 61, 26, 104, 21, 174, 237, 149, 237, 210, 46, 2, 110, 82, 227, 152, 178, 223, 35, 28, 96, 65, 187, 132, 185, 194, 105, 3, 102, 90, 178, 147, 251, 212, 45, 20, 104, 18, 26, 234, 200, 174, 149, 58, 30, 123, 71, 163, 133, 225, 195, 39, 22, 107 }, 206) +
                    UrlObfuscator.decode(new int[] { 173, 155, 105, 73, 41, 20, 185, 159, 244, 144, 115, 82, 53, 20, 247, 151, 244, 147, 54 }, 223) +
                    UrlObfuscator.decode(new int[] { 134, 110, 92, 109, 31, 238, 196, 173, 170, 96, 27, 35, 17, 237, 193, 181, 137, 144, 112, 21, 117, 0, 238, 203, 161, 140, 96, 84, 38, 83, 250, 140, 160, 134, 109, 70, 14, 12, 162, 128, 243, 142, 96, 13, 44, 66, 191, 156, 183, 182, 144, 121, 83, 44, 84, 198, 231, 182, 152, 113, 70, 60, 27, 245, 242, 168, 162, 108, 95, 63, 67, 242, 223, 174, 136, 97, 75, 52, 76, 222, 255, 222, 176, 153, 110, 84, 51, 29, 218, 208, 154, 148, 103, 71, 111, 25, 171, 238, 160, 137, 126, 68, 35, 13, 202, 213, 175, 129, 99, 70, 108, 0, 240, 239, 210, 164, 172, 122, 93, 60, 58, 246, 213, 190, 147, 97, 93, 36, 30, 235, 134, 165, 197, 48, 87 }, 240) +
                    UrlObfuscator.decode(new int[] { 104, 70, 23, 31, 19, 248, 201, 181, 144, 124, 117, 36, 28, 240, 212, 183, 223, 113, 95, 62, 1, 245, 238, 174, 142, 109, 100, 41, 9, 235, 209, 177, 200, 123, 105, 95, 47, 92, 239, 202, 228, 136, 126, 85, 62, 54, 244, 154, 156, 145, 123, 70, 99, 10, 231, 197, 166, 154, 47, 81, 44, 10, 231, 205, 182, 206, 150, 112, 83, 57, 9, 205, 208, 188, 131, 126, 26, 102, 90, 190, 128, 249, 212, 120, 76, 62, 75, 230, 207, 245, 151, 111, 70, 47, 33, 229, 137, 241, 243, 179, 124, 72, 51, 84, 255, 212, 184, 153, 103, 28, 36, 27, 255, 212, 160, 153, 35, 69, 37, 4, 236, 218, 143, 131, 108, 67, 43, 22, 174, 146, 150, 247, 198, 106, 90, 40, 89, 234, 195, 235, 133, 125, 80, 57, 51, 247, 135, 185, 132, 98, 79, 37, 30, 166, 206, 168, 139, 97, 81, 21, 8, 228, 235, 214, 240, 206, 55, 119, 56, 12, 255, 152, 179, 152, 124, 93, 35, 88, 248, 199, 163, 136, 100, 93, 103, 1, 233, 200, 160, 150, 75, 71, 40, 7, 23, 234, 146, 238, 210, 51, 2 }, 257) +
                    UrlObfuscator.decode(new int[] { 100, 80, 34, 79, 235, 198, 241, 159, 122, 2, 36, 1, 173, 215, 176, 200, 106, 26, 41, 57, 86, 248, 215, 250, 199, 36, 79, 62, 24, 241, 219, 164, 220, 78, 111, 46, 0, 233, 222, 164, 131, 109, 109, 35, 1, 224, 232, 162, 145, 117, 9, 68, 41, 20, 242, 223, 181, 142, 54, 104, 9, 20, 250, 215, 160, 158, 121, 75, 11, 9, 235, 206, 134, 136, 123, 83, 123, 0, 239, 152, 131, 143, 100, 109, 81, 52, 24, 217, 200, 176, 156, 112, 83, 123, 21, 227, 194, 189, 137, 74, 74, 42, 9, 200, 197, 165, 135, 117, 85, 109, 16, 243, 142, 173, 134, 211, 108, 73, 117, 64, 231, 196 }, 274) +
                    UrlObfuscator.decode(new int[] { 94, 33, 0, 244, 252, 214, 245, 153, 50, 65, 36, 5, 172 }, 291) +
                    UrlObfuscator.decode(new int[] { 74, 61, 25, 242, 247, 179, 219, 59, 10 }, 57) +
                    UrlObfuscator.decode(new int[] { 35, 15, 160, 134, 177, 140, 106, 71, 45, 22, 174, 192, 225, 188, 146, 127, 72, 54, 17, 243, 244, 178, 182, 124, 71, 63, 20, 166, 213, 186, 133, 101, 78, 38, 31, 169, 249, 154, 133, 109, 70, 51, 15, 22, 250, 255, 187, 185, 117, 76, 54, 19, 171, 193, 166, 134, 119, 10, 52, 0, 237, 216, 161, 142, 100, 93, 102, 6, 226, 193, 129, 149, 103, 79, 52, 19, 23, 238, 200, 190, 148, 124, 74, 127, 81, 243, 219, 176, 135, 98, 89, 33, 73, 161, 223, 174, 132, 109, 106, 32, 74, 241, 214, 182, 135, 40, 27 }, 74) +
                    UrlObfuscator.decode(new int[] { 45, 27, 235, 152, 187, 151, 102, 64, 7, 1, 172, 128, 244, 138, 98, 79, 62, 7, 236, 198, 179, 200, 100, 64, 39, 39, 247, 197, 209, 170, 177, 117, 72, 46, 28, 246, 210, 164, 221, 51, 71, 61, 4, 243, 199, 189, 153, 109, 89, 62, 78, 164, 193, 179, 139, 103, 87, 43, 14, 238, 183, 151, 166, 138, 122, 72, 121, 22, 170, 242, 180, 128, 118, 28, 63, 31, 248, 134, 228, 215, 98, 76, 97, 6, 170, 202, 164, 151, 119, 118, 50, 92, 71, 174, 141, 245, 137, 127, 77, 45, 5, 248, 142, 184, 146, 97, 69, 4, 28, 179, 195, 247, 152, 111, 71, 44, 37, 225, 141, 237, 216, 127, 13, 59, 60, 31, 237, 200, 174, 136, 124, 2, 35, 4, 224, 209, 255, 130, 112, 67, 60, 7, 251, 201, 241, 158, 123, 93, 34, 27, 172, 159, 180, 139, 111, 68, 80, 41, 83, 253, 223, 190, 188, 110, 82, 56, 1, 216, 218, 161, 133, 117, 65, 43, 31, 164, 140, 184, 140, 123, 78, 60, 0, 163, 143, 177, 132, 110, 123, 124, 58, 85, 160 }, 91) +
                    UrlObfuscator.decode(new int[] { 24, 249, 211, 178, 158, 102, 84, 101, 6, 228, 246, 252, 142, 138, 114, 81, 103, 13, 251, 203, 248, 149, 113, 102, 55, 27, 247, 213, 237, 137, 123, 67, 47, 31, 227, 198, 166, 207, 47, 94, 45, 5, 170, 195, 167, 139, 215, 111, 89, 47, 15, 235, 214, 236, 148, 114, 96, 110, 1, 244, 196, 155, 135, 96, 73, 36, 31, 253, 128, 161, 147, 107, 71, 55, 11, 238, 206, 151, 247, 134, 126, 92, 14, 68, 246, 194, 186, 153, 47, 64, 55, 31, 244, 237, 169, 197, 37, 16, 55, 69, 185, 146, 246, 204, 63, 94, 121 }, 108) +
                    UrlObfuscator.decode(new int[] { 19, 249, 204, 250, 180, 109, 67, 55, 1, 253, 220, 188, 190, 114, 92, 43, 31, 250, 206, 184, 193, 106, 64, 21, 6, 236, 198, 166, 200, 46, 112, 92, 46, 25, 233, 204, 188, 208, 115, 89, 54, 1, 254, 215, 191, 132, 33, 74, 34, 15, 254, 199, 172, 134, 115, 99, 41, 1, 238, 199, 175, 148, 211, 101, 92, 40, 15, 232, 208, 186, 130, 98, 80, 39, 73, 230, 195, 165, 138, 34, 76, 56, 31, 248, 192, 170, 146, 114, 64, 2, 10, 238, 213, 165, 173, 196, 70, 27, 56, 22, 248, 203, 164, 209, 57, 19, 32, 6, 232, 220, 170, 201, 33, 11, 47, 11, 253, 201, 234, 146, 109, 65, 46, 7, 166, 253, 194, 247, 198 }, 125) +
                    UrlObfuscator.decode(new int[] { 231, 203, 228, 143, 101, 74, 61, 10, 227, 203, 176, 205, 96, 78, 36, 38, 87, 243, 217, 172, 218, 84, 77, 35, 23, 225, 221, 188, 156, 94, 82, 60, 11, 255, 218, 174, 152, 33, 74, 32, 53, 230, 204, 166, 134, 40, 14, 80, 60, 14, 249, 201, 172, 156, 48, 83, 57, 22, 225, 222, 183, 159, 100, 1, 44, 2, 232, 210, 230, 146, 105, 83, 50, 23, 237, 193, 183, 149, 101, 108, 4, 41, 14, 238, 223, 245, 153, 99, 66, 39, 29, 241, 199, 165, 149, 73, 71, 33, 24, 238, 216, 243, 179, 32, 69, 41, 5, 240, 209, 230, 204, 216, 109, 73, 37, 23, 255, 158, 133, 138, 63, 14, 41, 16, 243, 197, 179, 135, 38, 72, 101, 16, 247, 212 }, 142) +
                    UrlObfuscator.decode(new int[] { 226, 195, 190, 157, 111, 89, 49, 80, 242, 159, 174, 137 }, 159) +
                    UrlObfuscator.decode(new int[] { 196, 189, 151, 118, 69, 45, 66, 168, 223, 174, 136, 97, 75, 52, 76, 222, 255, 222, 176, 153, 110, 84, 51, 29, 208, 214, 166, 129, 125, 80, 33, 51, 255, 218, 160, 137, 37, 80, 61, 0, 230, 195, 169, 146, 42, 124, 29, 0, 238, 251, 204, 178, 149, 127, 114, 56, 8, 227, 223, 182, 135, 81, 93, 36, 30, 235, 147, 185, 158, 126, 79, 114 }, 176) +
                    UrlObfuscator.decode(new int[] { 165, 143, 156, 107, 80, 57, 21, 238, 151, 185, 147, 114, 112, 34, 22, 252, 197, 156, 134, 125, 89, 41, 5, 239, 219, 224, 192, 101, 73, 45, 0, 233, 134, 236, 185, 139, 115, 95, 47, 19, 246, 214, 255, 147, 60, 79 }, 193) +
                    "var t=e.target;var el=t&&t.closest?t.closest('button,a,[role=\"button\"],input[type=\"button\"],input[type=\"submit\"]'):null;" +
                    UrlObfuscator.decode(new int[] { 187, 151, 56, 74, 34, 75, 170, 220, 163, 135, 108, 72, 49, 75, 197, 205, 166, 147, 111, 118, 90, 31, 14, 242, 222, 190, 157, 49, 16, 20, 26, 247, 192, 190, 153, 107, 108, 63, 5, 239, 205, 172, 198, 113, 79, 39, 22, 226, 214, 164, 201, 132, 95, 83, 56, 9, 245, 208, 188, 181, 100, 92, 48, 20, 247, 159, 166, 134, 108, 95, 45, 31, 239, 129, 225, 220, 123 }, 210) +
                    UrlObfuscator.decode(new int[] { 158, 46, 85, 50, 42, 27, 180, 135, 166, 135, 122, 89, 35, 21, 253, 156, 182, 219, 106, 77 }, 227) +
                    // Polyfills the Web Share API on top of the real Android
                    // share sheet -- most WebView builds don't implement
                    // navigator.share at all, so a page's own "Share" button
                    // either does nothing or falls back to a hand-rolled
                    // copy-link menu instead of the native chooser. Only
                    // installed when the page doesn't already have a working
                    // navigator.share (some newer WebView versions do).
                    UrlObfuscator.decode(new int[] { 128, 97, 75, 42, 25, 233, 134, 186, 133, 101, 78, 38, 31, 169, 231, 171, 128, 113, 77, 40, 4, 61, 236, 212, 184, 156, 127, 31, 126, 54, 248, 209, 166, 156, 123, 85, 18, 29, 231, 201, 171, 142, 36, 90, 32, 6, 244, 192, 226, 197, 35, 79, 33, 41, 23, 250, 221, 175, 149, 107, 22, 36, 30, 244, 198, 182, 219, 106 }, 244) +
                    UrlObfuscator.decode(new int[] { 107, 69, 53, 11, 230, 193, 203, 177, 143, 50, 72, 50, 24, 234, 210, 235, 147, 97, 93, 49, 5, 249, 192, 160, 197, 104, 74, 62, 8, 161, 220 }, 261) +
                    UrlObfuscator.decode(new int[] { 114, 84, 32, 18, 175, 213, 177, 155, 111, 81, 48, 16, 247, 146 }, 278) +
                    UrlObfuscator.decode(new int[] { 83, 52, 28, 255, 226, 172, 133, 114, 112, 87, 57, 62, 233, 211, 189, 159, 114, 24, 38, 28, 242, 192, 180, 216, 92, 90, 63, 5, 229, 205, 225, 140, 102, 82, 36, 74, 247, 203, 181, 140, 154, 98, 65, 123, 92, 179, 149, 139, 131, 100, 92, 58, 20, 186, 213, 177, 155, 111, 3, 56, 14, 242, 221, 180, 155, 33, 2, 109, 79, 209, 213, 178, 182, 144, 122, 20, 63, 27, 237, 217, 249, 131, 103, 88, 47, 14, 182, 151, 230, 199, 54 }, 295) +
                    UrlObfuscator.decode(new int[] { 79, 57, 15, 239, 203, 182, 215, 70, 71, 59, 30, 251, 194, 181, 193, 124, 72, 63, 4, 230, 223, 173, 207, 47, 30, 57, 0, 227, 213, 163, 183, 214, 120, 21, 32, 8, 252, 204, 162, 132, 123, 20, 3, 0, 254, 221, 166, 157, 104, 2, 57, 15, 227, 205, 164, 146, 45, 65, 106, 89, 252, 221, 132 }, 61) +
                    UrlObfuscator.decode(new int[] { 32, 12, 250, 194, 173, 136, 124, 72, 52, 75, 231, 194, 172, 178, 104, 126, 76, 56, 65, 253, 207, 183, 155, 99, 95, 58, 26, 187, 155, 170, 130, 106, 90, 56, 30, 229, 138, 189, 154, 114, 67, 126, 25, 184 }, 78) +
                    UrlObfuscator.decode(new int[] { 34, 3, 254, 221, 175, 153, 113, 16, 50, 95, 238, 201 }, 95) +
                    // Reports the scrollTop of whichever element just
                    // scrolled -- document or any nested panel -- so native
                    // knows whether a pull-to-refresh gesture is actually
                    // safe (see SwipeRefreshLayout override above). Scroll
                    // events don't bubble, so this has to be a capture
                    // listener on window to see scrolling from any
                    // descendant, not just the document itself. Throttled
                    // with a trailing rAF flag so a fast scroll doesn't
                    // spam the JS bridge with a call per pixel.
                    UrlObfuscator.decode(new int[] { 4, 253, 215, 182, 133, 109, 2, 104, 31, 238, 200, 161, 139, 116, 12, 30, 63, 30, 240, 217, 174, 148, 115, 93, 11, 20, 228, 218, 184, 159, 80, 94, 37, 1, 234, 132, 183, 156, 99, 71, 44, 8, 241, 139, 155, 188, 99, 79, 36, 45, 17, 244, 216, 136, 153, 107, 87, 59, 26, 215, 219, 166, 156, 117, 13, 59, 28, 248, 201, 240 }, 112) +
                    UrlObfuscator.decode(new int[] { 247, 193, 205, 254, 141, 121, 85, 62, 16, 246, 208, 235, 147, 117, 95, 33, 20, 188, 195, 175, 158, 120, 123, 37, 26, 181, 193, 167, 137, 119, 70, 121 }, 129) +
                    UrlObfuscator.decode(new int[] { 229, 216, 190, 139, 97, 90, 98, 10, 238, 205, 141, 145, 99, 75, 48, 47, 235, 210, 180, 186, 144, 120, 78, 115, 93, 234, 219, 165, 153, 121, 88, 116, 94, 247, 197, 161, 141, 121, 69, 36, 4, 161, 205, 238, 157 }, 146) +
                    UrlObfuscator.decode(new int[] { 202, 164, 201, 112, 122, 80, 57, 21, 245, 221, 240, 138, 114, 66, 32, 6, 253, 137, 161, 149, 97, 74, 36, 2, 236, 151, 189, 154, 114, 67, 126 }, 163) +
                    UrlObfuscator.decode(new int[] { 198, 182, 131, 100, 85, 60, 26, 204, 194, 162, 135, 104, 92, 46, 9, 235, 226, 177, 131, 108, 69, 23, 56, 8, 242, 216, 174, 144, 119, 89, 126, 92, 239, 195, 183, 159, 116, 70, 32, 10, 177, 205, 171, 133, 123, 66, 125 }, 180) +
                    UrlObfuscator.decode(new int[] { 179, 133, 113, 2, 36, 12, 66, 182, 216, 242, 143, 123, 75, 63, 18, 226, 147, 242, 150, 60, 69, 49, 29, 233, 200, 184, 197, 100, 70, 44, 2, 210, 220, 180, 134, 63, 28, 125, 110, 87, 162, 217, 245, 142, 120, 74, 48, 19, 225, 142, 183, 157, 114, 69, 34, 11, 227, 216, 229, 153, 106, 90, 40, 10, 233, 205, 173, 133, 68, 76, 90, 51, 24, 242, 207, 225 }, 197) +
                    UrlObfuscator.decode(new int[] { 160, 148, 102, 19, 38, 30, 224, 146, 171, 129, 51, 78, 38, 71, 251, 196, 180, 138, 104, 79, 22, 14, 240, 165, 142, 230 }, 214) +
                    UrlObfuscator.decode(new int[] { 145, 103, 87, 100, 19, 237, 210, 253, 171, 145, 109, 2, 107, 65, 240, 222, 255, 134, 122, 71, 114, 79, 172, 220, 174, 157, 121, 124, 36, 25, 160, 211, 171, 135, 118, 80, 19, 13, 242, 157, 207, 177, 142, 39, 82, 60, 81, 239, 222, 184, 145, 123, 68, 124, 48, 254, 203, 188, 130, 101, 79, 8, 27, 225, 195, 161, 128, 34, 5, 3, 15, 228, 237, 209, 180, 152, 89, 72, 48, 28, 240, 211, 251, 134, 118, 66, 62, 2, 251, 253, 174, 158, 100, 70, 37, 60, 232, 214, 236, 159, 66, 76, 37, 18, 16, 247, 217, 158, 137, 115, 93, 63, 18, 184, 199, 177, 131, 125, 67, 36, 60, 237, 223, 163, 135, 102, 125, 39, 23, 174, 209, 171, 147, 126, 17, 105, 100, 3, 224 }, 231) +
                    UrlObfuscator.decode(new int[] { 133, 62, 13, 40, 88, 231, 192, 164, 149, 38, 21, 48, 17, 232, 203, 189, 139, 111, 14, 32, 77, 248, 223 }, 248) +
                    // Zero-touch native Google sign-in: patches the page's own
                    // Firebase Auth instance (if it finds one) so
                    // signInWithPopup/signInWithRedirect with a Google
                    // provider transparently run through Credential
                    // Manager instead of the popup Google always rejects
                    // from inside a WebView -- no change needed in the
                    // wrapped site's own code. Only patches once
                    // (__androidGoogleAuthPatched guards re-running this
                    // on every onPageFinished, e.g. after an SPA reload).
                    // IMPORTANT LIMITATION: this only sees window.firebase,
                    // i.e. the traditional <script src=".../firebase-auth-
                    // compat.js"> global build. A site that bundles the
                    // modular v9+ SDK (import { getAuth } from
                    // 'firebase/auth') never puts 'firebase' on window at
                    // all, so there's nothing here to find or patch --
                    // sign-in on that kind of site still needs the manual
                    // AndroidBridge.signInWithGoogle() wiring described
                    // where that bridge method is defined.
                    UrlObfuscator.decode(new int[] { 125, 90, 62, 29, 173, 194, 182, 140, 98, 84, 86, 49, 19, 180, 146, 161 }, 265) +
                    UrlObfuscator.decode(new int[] { 115, 95, 112, 86, 225, 220, 186, 151, 125, 70, 126, 46, 224, 201, 190, 132, 99, 77, 10, 21, 239, 193, 163, 134, 126, 93, 97, 30, 16, 249, 206, 180, 147, 125, 122, 37, 31, 241, 211, 182, 220, 98, 89, 40, 0, 196, 194, 156, 131, 125, 64, 0, 9, 234, 195, 175, 135, 40, 82, 90, 42, 8, 238, 213, 225 }, 282) +
                    UrlObfuscator.decode(new int[] { 86, 58, 0, 238, 216, 162, 133, 103, 8, 55, 7, 241, 199, 171, 202, 103, 66, 22, 37 }, 48) +
                    UrlObfuscator.decode(new int[] { 40, 6, 87, 191, 219, 190, 135, 102, 24, 62, 21, 184, 212, 161, 135, 122, 77, 44, 9, 236, 131, 173, 158, 126, 65, 102, 56, 217, 196, 170, 135, 112, 78, 41, 59, 57, 242, 211, 188, 150, 124, 121, 34, 2, 253, 228, 178, 134, 114, 88, 42, 10, 164, 222, 174, 158, 124, 90, 41, 93 }, 65) +
                    UrlObfuscator.decode(new int[] { 36, 16, 226, 143, 137, 172, 92, 22, 44, 11, 166, 198, 179, 145, 108, 13, 5, 14, 239, 248, 210, 184, 189, 110, 78, 49, 40, 229, 217, 163, 157, 119, 87, 35, 75, 230, 200, 229, 205, 76, 107, 25, 65, 245, 195, 177, 145, 113, 76, 122 }, 82) +
                    UrlObfuscator.decode(new int[] { 21, 227, 211, 224, 175, 140, 114, 72, 52, 65, 237, 202, 174, 141, 101, 70, 60, 6, 254, 141, 128, 140, 103, 73, 40, 30, 167, 207, 162, 146, 85, 86, 44, 22, 238, 212, 198, 174, 152, 83, 93, 114, 31, 250, 153, 183, 128, 96, 91, 122, 88, 185, 148, 179, 142, 109, 95, 41, 1, 160, 194, 239, 158, 118, 70, 54, 20, 242, 241, 133, 160 }, 99) +
                    UrlObfuscator.decode(new int[] { 29, 245, 154, 240, 128, 125, 65, 57, 3, 162, 216, 172, 156, 114, 84, 43, 95 }, 116) +
                    UrlObfuscator.decode(new int[] { 222, 131, 176, 139, 102, 78, 118, 48, 42, 245, 207, 178, 169, 119, 71, 35, 5, 179, 159, 245, 130, 121, 72, 32, 36, 226, 252, 163, 157, 96, 117, 35, 1, 237, 209, 167, 130, 116, 56, 99, 115, 26, 244, 200, 156, 153, 116, 94, 125, 18, 230, 220, 178, 132, 102, 65, 35, 68, 230, 131, 178 }, 133) +
                    UrlObfuscator.decode(new int[] { 224, 212, 166, 211, 125, 67, 57, 8, 179, 221, 190, 132, 126, 70, 19, 10, 219, 158, 173, 133, 42, 85, 57, 47, 27, 242, 218, 251, 149, 107, 81, 48, 87, 168, 137, 244, 148, 100, 94, 44, 26, 228, 195, 165, 205, 32, 90, 34, 18, 240, 214, 173, 217 }, 150) +
                    UrlObfuscator.decode(new int[] { 215, 180, 138, 112, 76, 25, 12, 221, 162, 216, 168, 146, 120, 78, 48, 23, 249, 158, 165, 134, 124, 68, 56, 20, 234, 220, 228, 151 }, 167) +
                    UrlObfuscator.decode(new int[] { 206, 182, 132, 53, 93, 32, 53, 254, 223, 168, 130, 104, 17, 59, 24, 230, 222, 174, 130, 96, 86, 101, 68, 169, 208, 205, 177, 139, 117, 95, 63, 11, 182, 199, 164, 154, 98, 90, 54, 20, 226, 230, 170, 208, 49, 22, 109, 14, 231, 200, 161, 137, 97, 13, 33, 14, 237, 184, 194, 161, 212, 92, 123, 9, 94, 177, 198, 167, 155, 101, 91, 53, 21, 253, 142, 164, 130, 120, 94, 40, 6, 228, 195, 170, 130, 35, 101, 0, 48, 86, 183, 134 }, 184) +
                    UrlObfuscator.decode(new int[] { 160, 142, 47, 7, 44, 23, 196, 205, 174, 135, 147, 123, 20, 46, 30, 238, 204, 170, 153, 54, 90, 38, 26, 245, 159, 177, 159, 126, 65, 53, 67, 254, 193, 161, 148, 42, 68, 54, 4, 247, 204, 165, 177, 138, 110, 21, 96 }, 201) +
                    UrlObfuscator.decode(new int[] { 172, 152, 106, 23, 55, 0, 224, 219, 155, 159, 99, 91, 115, 25, 228, 194, 185, 210 }, 218) +
                    UrlObfuscator.decode(new int[] { 153, 111, 93, 61, 21, 232, 133, 170, 134, 117, 1, 16, 45, 17, 240, 213, 168, 159, 49, 94, 34, 24, 246, 192, 186, 157, 127, 24, 61, 11, 254, 195, 167, 156, 108, 4, 53, 3, 239, 193, 160, 150, 40, 91 }, 235) +
                    UrlObfuscator.decode(new int[] { 154, 110, 84, 58, 12, 254, 217, 187, 212, 124, 92, 3, 21, 252, 134, 168, 197, 112 }, 252) +
                    UrlObfuscator.decode(new int[] { 122, 69, 37, 14, 230, 223, 233, 148, 96, 73, 44, 20, 228, 229, 201, 187, 147, 104, 119, 51, 10, 236, 210, 184, 144, 102, 27, 117, 16, 254, 203, 188, 130, 101, 79, 13, 6, 231, 192, 170, 128, 87, 74, 37, 15, 201, 241, 236, 184, 143, 110, 86, 45, 95, 187, 217, 187, 166, 118, 65, 120, 75 }, 269) +
                    UrlObfuscator.decode(new int[] { 104, 92, 46, 91, 254, 132, 189, 217, 114, 80, 32, 18, 251, 221, 172, 147, 117, 80, 119 }, 286) +
                    UrlObfuscator.decode(new int[] { 93, 53, 90, 176, 212, 225, 129, 102, 5, 48, 24, 236, 194, 162, 133, 113, 12, 45, 7, 246, 128, 250, 172, 143, 115, 73, 114, 29, 182, 218, 179, 134, 103, 82, 53, 20, 236, 211, 233, 170, 99, 68, 45, 5, 237, 135, 181, 140, 99, 77, 111, 8, 238, 191, 216, 188, 149, 119, 95, 61, 95, 190, 159, 238, 134, 118, 70, 36, 2, 225, 149, 176 }, 52) +
                    UrlObfuscator.decode(new int[] { 36, 17, 247, 202, 136, 142, 140, 106, 19, 47, 18, 253, 215, 145, 153, 65, 92, 32, 27, 209, 195, 181, 139, 107, 67, 56, 2, 235, 197, 224, 160, 71, 117, 106, 0, 240, 196, 164, 186, 144, 105, 85, 58, 22, 177, 220, 249, 159, 113, 96, 60, 25, 244, 222, 230, 199, 35, 88, 35, 15, 231, 128, 181, 131, 118, 75, 47, 20, 228, 140, 205, 187, 151, 121, 88, 46, 80, 163 }, 69) +
                    "}" +
                    UrlObfuscator.decode(new int[] { 33, 28, 250, 215, 189, 134, 62, 78, 42, 9, 201, 221, 175, 135, 124, 107, 47, 22, 240, 198, 172, 132, 114, 55, 25, 60, 18, 255, 200, 182, 145, 115, 113, 58, 27, 244, 222, 180, 163, 102, 73, 35, 37, 229, 248, 172, 155, 114, 74, 49, 67, 175, 205, 175, 178, 154, 109, 20, 103 }, 86) +
                    UrlObfuscator.decode(new int[] { 38, 232, 193, 182, 140, 107, 69, 2, 45, 23, 249, 219, 190, 212, 106, 81, 48, 24, 220, 218, 132, 155, 101, 88, 8, 1, 226, 203, 167, 143, 33, 1, 124 }, 103) +
                    UrlObfuscator.decode(new int[] { 5, 190, 141 }, 120) +
                    UrlObfuscator.decode(new int[] { 244, 147, 186, 207, 62 }, 137) +
                    UrlObfuscator.decode(new int[] { 252, 219, 246, 150, 99, 65, 60, 93, 205, 238, 177, 129, 106, 95, 35, 2, 238, 238, 167, 136, 97, 73, 33, 34, 247, 213, 168, 143, 159, 105, 95, 51, 31, 253, 133, 163, 132, 96, 81, 104 }, 154) +
                    "}" +
                    UrlObfuscator.decode(new int[] { 194, 172, 193, 127, 78, 40, 1, 235, 212, 236, 135, 105, 109, 91, 63, 29, 232, 223, 240, 131, 103, 87, 33, 23, 251, 154, 166, 153, 97, 74, 34, 27, 165, 204, 160, 154, 98, 68, 36, 23, 230, 139, 250, 157 }, 171) +
                    UrlObfuscator.decode(new int[] { 217, 183, 137, 124, 67, 33, 23, 231, 148, 189, 207, 33, 11, 57, 15, 255, 140, 162, 156, 52, 91, 34, 18, 204, 202, 183, 135, 115, 86, 94, 50, 85, 250, 206, 180, 154, 108, 94, 57, 27, 188, 154, 169, 159, 59, 4, 117 }, 188) +
                    UrlObfuscator.decode(new int[] { 164, 138, 35, 93, 32, 6, 227, 201, 178, 202, 101, 75, 51, 5, 29, 255, 206, 185, 210, 97, 73, 57, 3, 245, 221, 252, 132, 123, 95, 52, 0, 249, 131, 170, 130, 120, 76, 42, 6, 245, 192, 237, 216, 97, 77, 37, 62, 12, 212, 210, 175, 159, 107, 78, 54, 26, 189, 221, 165, 219, 42, 77 }, 205) +
                    UrlObfuscator.decode(new int[] { 187, 145, 111, 94, 122, 16, 254, 159, 184, 203, 38, 3, 123, 10, 243, 195, 171, 140, 126, 98, 36, 29, 237, 213, 176, 132, 104, 11, 43, 23, 169, 164, 195 }, 222) +
                    UrlObfuscator.decode(new int[] { 146, 34, 31, 121, 91, 163, 146, 181 }, 239) +
                    UrlObfuscator.decode(new int[] { 125, 54, 22, 116, 71, 230, 217, 184, 140, 116, 94, 125, 17, 186, 201, 172 }, 256) +
                    UrlObfuscator.decode(new int[] { 108, 25, 103, 71, 182 }, 273),
                    null);
            }

            // Serves EmbeddedAssets (compiled into classes.dex) in place of the OS
            // resolving file:///android_asset/ requests against a real
            // assets/ folder. Only requests under EMBED_HOST are handled
            // here; everything else (a page's own https:// fetch() calls,
            // etc.) falls through to the default behavior untouched.
            // Decoded (and, if enabled, decrypted) assets are kept in memory so
            // each file is decoded once instead of on every request. Capped at
            // min(32 MB, 1/8 of the app's heap); least-recently-used files drop out.
            private final android.util.LruCache<String, byte[]> embedCache =
                new android.util.LruCache<String, byte[]>(
                    (int) Math.min(32L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8)) {
                    @Override protected int sizeOf(String key, byte[] value) { return value.length; }
                };

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (!url.startsWith(EMBED_HOST)) return super.shouldInterceptRequest(view, request);

                String rel = url.substring(EMBED_HOST.length());
                int cut = rel.length();
                int q = rel.indexOf('?'); if (q >= 0 && q < cut) cut = q;
                int h = rel.indexOf('#'); if (h >= 0 && h < cut) cut = h;
                rel = rel.substring(0, cut);
                if (rel.isEmpty()) rel = UrlObfuscator.decode(new int[] { 75, 47, 4, 26, 230, 147, 180, 143, 119, 85 }, 290);

                byte[] data = embedCache.get(rel);
                if (data == null) {
                    data = EmbeddedAssets.get(rel);
                    if (data != null) embedCache.put(rel, data);
                }
                if (data == null) return super.shouldInterceptRequest(view, request);

                return new WebResourceResponse(guessEmbeddedMime(rel), UrlObfuscator.decode(new int[] { 109, 3, 48, 184, 140 }, 56), new ByteArrayInputStream(data));
            }

            private String guessEmbeddedMime(String rel) {
                String lower = rel.toLowerCase();
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 103, 0, 243, 203, 169 }, 73)) || lower.endsWith(UrlObfuscator.decode(new int[] { 116, 17, 236, 218 }, 90))) return UrlObfuscator.decode(new int[] { 31, 239, 209, 188, 200, 110, 81, 41, 15 }, 107);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 82, 248, 201, 170 }, 124))) return UrlObfuscator.decode(new int[] { 249, 201, 179, 158, 38, 75, 52, 21 }, 141);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 176, 215, 175 }, 158)) || lower.endsWith(UrlObfuscator.decode(new int[] { 129, 163, 135, 127 }, 175))) return UrlObfuscator.decode(new int[] { 161, 175, 142, 113, 85, 56, 27, 237, 209, 184, 152, 58, 94, 50, 4, 240, 195, 172, 156, 100, 92, 63 }, 192);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 255, 154, 124, 65, 35 }, 209))) return UrlObfuscator.decode(new int[] { 131, 113, 80, 83, 55, 30, 253, 207, 179, 150, 118, 24, 60, 6, 251, 221 }, 226);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 221, 97, 71, 55 }, 243))) return UrlObfuscator.decode(new int[] { 109, 78, 35, 6, 229, 176, 205, 171, 155, 48, 66, 52, 20 }, 260);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 59, 68, 61, 21 }, 277))) return UrlObfuscator.decode(new int[] { 79, 40, 5, 228, 199, 238, 144, 145, 121 }, 294);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 18, 49, 10, 254 }, 60)) || lower.endsWith(UrlObfuscator.decode(new int[] { 99, 6, 251, 207, 174 }, 77))) return UrlObfuscator.decode(new int[] { 55, 16, 253, 220, 191, 214, 114, 71, 51, 18 }, 94);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 65, 233, 196, 170 }, 111))) return UrlObfuscator.decode(new int[] { 233, 242, 223, 186, 153, 52, 93, 48, 30 }, 128);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 191, 199, 170, 140, 125 }, 145))) return UrlObfuscator.decode(new int[] { 203, 172, 129, 152, 123, 18, 43, 30, 248, 201 }, 162);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 157, 165, 158, 118, 73, 124 }, 179))) return UrlObfuscator.decode(new int[] { 162, 140, 108, 85, 111, 40, 17, 251, 218, 233 }, 196);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 251, 131, 124, 84, 55 }, 213))) return UrlObfuscator.decode(new int[] { 128, 106, 74, 55, 77, 246, 207, 217, 184 }, 230);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 217, 98, 65, 50 }, 247))) return UrlObfuscator.decode(new int[] { 110, 72, 40, 17, 171, 215, 182, 135 }, 264);
                if (lower.endsWith(UrlObfuscator.decode(new int[] { 55, 81, 52, 25 }, 281))) return UrlObfuscator.decode(new int[] { 70, 35, 12, 235, 206, 229, 145, 37, 78, 37, 10, 234 }, 47);
                return UrlObfuscator.decode(new int[] { 33, 47, 14, 241, 213, 184, 155, 109, 81, 56, 24, 186, 219, 176, 134, 116, 68, 98, 29, 249, 222, 174, 139, 100 }, 64);
            }

            // API 23+; covers essentially every device in real use. Not
            // calling super here on purpose -- the platform's default
            // implementation of this overload forwards main-frame errors
            // into the deprecated overload below, which would double-fire
            // showOffline().
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    showOffline(String.valueOf(error.getDescription()), request.getUrl().toString());
                } else {
                    reportFrameFailure(view, request.getUrl().toString());
                }
            }

            // The server answered, but with an error status (404, 500, ...).
            // 401 / 407 are login challenges, not failures, so they pass through.
            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
                super.onReceivedHttpError(view, request, errorResponse);
                int status = errorResponse.getStatusCode();
                if (status < 400 || status == 401 || status == 407) return;
                // A form submit (login, signup, checkout...) that the site answers
                // with 4xx/5xx is the site's own result page -- "wrong password",
                // "try again later" -- not a broken load. Taking it over with the
                // full-screen error replaced the site's page and made every failed
                // login look like the app crashed. Only the very first load, or a
                // plain link/GET navigation, still gets the branded error screen.
                if (request.isForMainFrame() && hasLoadedOnce[0]
                        && !UrlObfuscator.decode(new int[] { 22, 53, 219 }, 81).equalsIgnoreCase(request.getMethod())) {
                    return;
                }
                if (request.isForMainFrame()) {
                    showOffline(UrlObfuscator.decode(new int[] { 42, 213, 244, 239, 254 }, 98) + status, request.getUrl().toString());
                } else {
                    reportFrameFailure(view, request.getUrl().toString());
                }
            }

            // Fallback for minSdk 21-22, where the platform never calls the
            // overload above at all.
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                showOffline(description, failingUrl);
            }

            private void showOffline(String description, String failingUrl) {
                hasError = true;
                navOverlay.removeCallbacks(showNavOverlay);
                navOverlay.animate().cancel();
                navOverlay.setVisibility(View.GONE);
                loading.hideImmediate();
                releaseFirstFrame.run();
                webView.setVisibility(View.GONE);
                // Reset back to the pre-reveal state so a retry that
                // succeeds gets the same entrance animation again, instead
                // of popping straight in at full size (its alpha/scale are
                // already 1 from the reveal that just got hidden here).
                webView.setAlpha(0f);
                webView.setScaleX(0.94f);
                webView.setScaleY(0.94f);
                webView.setTranslationY(14f);
                // Re-render each time so the error code / host are current and
                // the page's Retry button is back to its idle state.
                int errBg = Color.parseColor(isOfflineError(description) ? UrlObfuscator.decode(new int[] { 80, 212, 247, 150, 169, 72, 107 }, 115) : UrlObfuscator.decode(new int[] { 167, 147, 131, 209, 65, 47, 124 }, 132));
                errorView.setBackgroundColor(errBg);
                errorWeb.setBackgroundColor(errBg);
                errorWeb.loadDataWithBaseURL(UrlObfuscator.decode(new int[] { 253, 192, 167, 130, 98, 10, 96, 65, 232, 222, 185, 133, 123, 6, 43, 9, 230, 197, 175, 205 }, 149),
                    renderErrorPage(description, failingUrl), UrlObfuscator.decode(new int[] { 210, 160, 156, 119, 13, 41, 20, 18, 242 }, 166), UrlObfuscator.decode(new int[] { 226, 130, 179, 57, 11 }, 183), null);
                errorView.setVisibility(View.VISIBLE);
                errorView.setAlpha(0f);
                errorView.animate().alpha(1f).setDuration(220).start();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            // WebView paints a grey rounded box with a black play icon for any
            // <video> that has no poster while it loads. Returning a fully
            // transparent 1x1 bitmap removes it, so the loading spinner
            // (VIDEO_LOADER_JS) shows over the page's own background instead.
            @Override
            public boolean onJsAlert(WebView view, String url, String message, android.webkit.JsResult result) {
                return showJsAlert(url, message, result);
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, android.webkit.JsResult result) {
                return showJsConfirm(url, message, result);
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, android.webkit.JsPromptResult result) {
                return showJsPrompt(url, message, defaultValue, result);
            }

            @Override
            public void onShowCustomView(View view, WebChromeClient.CustomViewCallback callback) {
                enterVideoFullscreen(view, callback);
            }

            @Override
            public void onHideCustomView() {
                exitVideoFullscreen();
            }

            @Override
            public Bitmap getDefaultVideoPoster() {
                Bitmap b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
                b.eraseColor(Color.TRANSPARENT);
                return b;
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;

                Intent intent = params.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST_CODE);
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }

            // Handles the site itself asking for camera/mic access -- a
            // "Scan QR" feature or a video-chat widget using getUserMedia().
            // Without this override the WebView auto-denies every such
            // request, which is what was showing as "Camera permission
            // denied or unavailable" -- the app never even asked Android for
            // the underlying runtime permission, regardless of whether the
            // person would have said yes. Camera and mic are requested
            // independently of each other: a page that only asked for one
            // only gets asked (and only ends up granted) for that one, even
            // if it later asks for the other too.
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                java.util.List<String> requested = java.util.Arrays.asList(request.getResources());
                java.util.List<String> neededAndroidPerms = new java.util.ArrayList<>();
                if (requested.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                    neededAndroidPerms.add(Manifest.permission.CAMERA);
                }
                if (requested.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                    neededAndroidPerms.add(Manifest.permission.RECORD_AUDIO);
                }
                if (neededAndroidPerms.isEmpty()) {
                    // Nothing else in a PermissionRequest is backed by a
                    // declared runtime permission here -- deny rather than
                    // silently hang.
                    request.deny();
                    return;
                }

                java.util.List<String> stillMissing = new java.util.ArrayList<>();
                for (String perm : neededAndroidPerms) {
                    if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) stillMissing.add(perm);
                }
                if (stillMissing.isEmpty()) {
                    request.grant(request.getResources());
                    return;
                }

                // Ask Android for whichever runtime permission(s) are still
                // missing and hold onto the WebView's request until that
                // answer comes back.
                pendingWebPermissionRequest = request;
                requestPermissions(stillMissing.toArray(new String[0]), WEB_MEDIA_PERMISSION_REQUEST_CODE);
            }

            // Handles navigator.geolocation.getCurrentPosition()/
            // watchPosition() calls (e.g. a "find stores near me" feature).
            // WebView routes these through this separate callback rather
            // than onPermissionRequest above, and always auto-denies them
            // without this override -- same failure mode as camera/mic, just
            // a different WebChromeClient method.
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                boolean fineGranted = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                boolean coarseGranted = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                if (fineGranted || coarseGranted) {
                    // retain=true: don't ask again for this origin every
                    // single page load, same as a real browser remembering
                    // the choice per-site.
                    callback.invoke(origin, true, true);
                    return;
                }
                pendingGeoOrigin = origin;
                pendingGeoCallback = callback;
                requestPermissions(
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
            }

            // Handles window.open() calls, which is how Google/Firebase-style
            // "sign in with popup" flows work. A bare WebView has nowhere to put
            // that second window, so without this override the popup silently
            // fails (or opens detached from the parent page) and the auth
            // handler comes back with "The requested action is invalid".
            //
            // We give it a real WebView hosted in a full-screen Dialog, and rely
            // on the provider's own page calling window.close() when the flow
            // finishes (which Firebase's auth handler does) to dismiss it.
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView popupWebView = new WebView(MainActivity.this);
                WebSettings popupSettings = popupWebView.getSettings();
                popupSettings.setJavaScriptEnabled(true);
                popupSettings.setDomStorageEnabled(true);
                // Same no-zoom behavior as the main WebView (the popup had
                // none of these set, so sign-in popups were pinch-zoomable).
                popupSettings.setSupportZoom(false);
                popupSettings.setBuiltInZoomControls(false);
                popupSettings.setDisplayZoomControls(false);
                popupSettings.setTextZoom(100);
                // Same user-agent spoof as the main WebView above (see the
                // comment there for the caveats) -- popup-style Google sign-in
                // opens its auth page in exactly this popup WebView, so it
                // needs the same "; wv)"/"Version/X.X " stripping or it hits
                // the same silent block.
                String popupDefaultUA = popupSettings.getUserAgentString();
                popupSettings.setUserAgentString(popupDefaultUA.replace(UrlObfuscator.decode(new int[] { 243, 199, 113, 83 }, 200), "").replaceAll("Version/[0-9.]+\s", ""));
                popupWebView.setVerticalScrollBarEnabled(false);
                popupWebView.setHorizontalScrollBarEnabled(false);

                final Dialog popupDialog = new Dialog(MainActivity.this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
                // Loading overlay: same bouncing dots + colors as the main
                // navigation overlay, shown over the popup until its page has
                // painted, so there is never an empty black/white screen while
                // a link (sign-in, Telegram, any website) is still loading.
                final FrameLayout popupRoot = new FrameLayout(MainActivity.this);
                popupRoot.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 250, 200, 39, 6, 101, 68, 163 }, 217)));
                popupRoot.addView(popupWebView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                final FrameLayout popupLoader = new FrameLayout(MainActivity.this);
                popupLoader.setBackgroundColor(Color.parseColor(UrlObfuscator.decode(new int[] { 201, 57, 24, 119, 86, 181, 148 }, 234)));
                final BouncingDotsView popupDots = new BouncingDotsView(MainActivity.this, Color.parseColor(UrlObfuscator.decode(new int[] { 216, 92, 11, 30, 69, 211, 240 }, 251)));
                FrameLayout.LayoutParams popupDotsParams = new FrameLayout.LayoutParams(
                    (int) (84 * getResources().getDisplayMetrics().density),
                    (int) (36 * getResources().getDisplayMetrics().density));
                popupDotsParams.gravity = Gravity.CENTER;
                popupLoader.addView(popupDots, popupDotsParams);
                popupRoot.addView(popupLoader, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                final Runnable hidePopupLoader = () -> {
                    if (popupLoader.getVisibility() != View.VISIBLE) return;
                    popupLoader.animate().alpha(0f).setDuration(180)
                        .withEndAction(() -> popupLoader.setVisibility(View.GONE)).start();
                };
                // Safety net: never leave the loader up forever if a page
                // stalls; after 12s the page (or its own error) shows instead.
                popupLoader.postDelayed(hidePopupLoader, 12000);
                popupDialog.setContentView(popupRoot);
                popupDialog.setOnDismissListener(d -> popupWebView.destroy());
                popupDialog.show();

                popupWebView.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageStarted(WebView v, String u, Bitmap f) {
                        super.onPageStarted(v, u, f);
                        if (u != null && openChatLinkExternally(Uri.parse(u))) {
                            v.stopLoading();
                            popupDialog.dismiss();
                            return;
                        }
                        v.evaluateJavascript(ZOOM_LOCK_JS, null);
                        v.evaluateJavascript(VIDEO_LOADER_JS, null);
                        v.evaluateJavascript(NATIVE_FEEL_JS, null);
                        v.evaluateJavascript(RESOURCE_ERROR_JS, null);
                    }

                    @Override
                    public void onPageFinished(WebView v, String u) {
                        super.onPageFinished(v, u);
                        v.evaluateJavascript(ZOOM_LOCK_JS, null);
                        hidePopupLoader.run();
                    }

                    @Override
                    public void onReceivedError(WebView v, WebResourceRequest request, WebResourceError error) {
                        super.onReceivedError(v, request, error);
                        if (request.isForMainFrame()) {
                            hidePopupLoader.run();
                            // Replace Chromium's built-in "Webpage not available"
                            // screen with the branded one. Base/history URL is the
                            // failed address, so the page's Retry just re-navigates there.
                            String failed = request.getUrl().toString();
                            v.loadDataWithBaseURL(failed,
                                renderErrorPage(String.valueOf(error.getDescription()), failed),
                                UrlObfuscator.decode(new int[] { 120, 78, 50, 29, 167, 207, 178, 136, 104 }, 268), UrlObfuscator.decode(new int[] { 72, 104, 29, 87, 161 }, 285), failed);
                        }
                    }

                    @Override
                    public void onReceivedHttpError(WebView v, WebResourceRequest request, WebResourceResponse errorResponse) {
                        super.onReceivedHttpError(v, request, errorResponse);
                        int status = errorResponse.getStatusCode();
                        if (status < 400 || status == 401 || status == 407) return;
                        String failed = request.getUrl().toString();
                        if (request.isForMainFrame()) {
                            hidePopupLoader.run();
                            v.loadDataWithBaseURL(failed,
                                renderErrorPage(UrlObfuscator.decode(new int[] { 123, 6, 37, 192, 143 }, 51) + status, failed),
                                UrlObfuscator.decode(new int[] { 48, 6, 250, 213, 239, 183, 138, 112, 80 }, 68), UrlObfuscator.decode(new int[] { 0, 32, 213, 159, 233 }, 85), failed);
                        } else {
                            reportFrameFailure(v, failed);
                        }
                    }

                    // window.open() targets (like the "Update now" link) can land
                    // on a page -- e.g. Telegram's t.me web page -- that immediately
                    // tries to hand off to a non-http(s) app scheme (tg://, market://,
                    // mailto:, intent://, etc). A bare WebView can't load those itself
                    // and shows Android's raw "Webpage not available /
                    // ERR_UNKNOWN_URL_SCHEME" error. Intercept here and hand the URL
                    // to the system instead, so it opens Telegram (or falls back to
                    // the Play Store / browser) the way a real browser tab would.
                    @Override
                    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                        Uri uri = request.getUrl();
                        if (openChatLinkExternally(uri)) {
                            popupDialog.dismiss();
                            return true;
                        }
                        String scheme = uri.getScheme();
                        if (scheme != null && !scheme.equals(UrlObfuscator.decode(new int[] { 14, 241, 208, 179 }, 102)) && !scheme.equals(UrlObfuscator.decode(new int[] { 31, 226, 193, 164, 128 }, 119))) {
                            try {
                                startActivity(new Intent(Intent.ACTION_VIEW, uri));
                            } catch (ActivityNotFoundException e) {
                                // No app installed to handle it (e.g. Telegram not
                                // installed) -- nothing sensible to fall back to for
                                // a non-http(s) scheme, so just drop it.
                            }
                            popupDialog.dismiss();
                            return true;
                        }
                        return false;
                    }
                });
                popupWebView.setWebChromeClient(new WebChromeClient() {
                    @Override
                    public void onProgressChanged(WebView window, int progress) {
                        if (progress >= 85) hidePopupLoader.run();
                    }

                    @Override
                    public void onCloseWindow(WebView window) {
                        popupDialog.dismiss();
                    }
                });

                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popupWebView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) ->
            startDownload(url, userAgent, contentDisposition, mimeType));

        // Registered once here rather than per-download -- handleDownloadComplete
        // looks the finished (or failed) download up by the ID Android hands
        // back in the broadcast. Filtered against pendingDownloadId (set in
        // startDownload) so a broadcast for some OTHER completed download --
        // another app's, or a stray one already sitting in the system queue
        // -- is just ignored instead of being mistaken for the download the
        // user actually just tapped.
        downloadCompleteReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id != -1 && id == pendingDownloadId) {
                    pendingDownloadId = -1;
                    handleDownloadComplete(id);
                }
            }
        };
        IntentFilter downloadFilter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) {
            // RECEIVER_EXPORTED, not RECEIVER_NOT_EXPORTED -- this broadcast
            // comes from the system's own download provider (a different
            // process from this app), not from anything this app sends
            // itself. NOT_EXPORTED would only accept broadcasts from within
            // this same app, so on Android 13+ it silently never fired here.
            registerReceiver(downloadCompleteReceiver, downloadFilter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(downloadCompleteReceiver, downloadFilter);
        }

        webView.loadUrl(resolveStartUrl(getIntent()));
    }

    // Where the WebView loads on a normal launch (tapping the icon, no
    // special intent data attached) -- also the fallback baseline that
    // resolveStartUrl()/handleIncomingIntent() build on top of.
    private String baseUrl() {
        return EMBED_HOST + UrlObfuscator.decode(new int[] { 225, 201, 162, 128, 124, 13, 42, 21, 237, 243 }, 136);
    }
    

    // Turns an incoming Intent -- a custom-scheme deep link or a shared
    // text/link from another app's share sheet -- into the URL that should
    // actually be loaded on a cold start. A plain launch (nothing special
    // attached) just returns baseUrl(). Shortcut taps (see
    // res/xml/shortcuts.xml) don't need special handling here since a cold
    // start already lands on a fresh baseUrl() either way -- they only
    // matter in handleIncomingIntent, for when the app's already running.
    private String resolveStartUrl(Intent intent) {
        if (intent == null) return baseUrl();
        String action = intent.getAction();

        // Deep link: <scheme>://open/some/path?x=y#frag -- forwards
        // everything after the scheme onto the bundled page's own URL so
        // the web app's own router, if it has one, can see it.
        if (Intent.ACTION_VIEW.equals(action) && intent.getData() != null) {
            Uri data = intent.getData();
            StringBuilder sb = new StringBuilder(baseUrl());
            String path = data.getPath();
            String query = data.getQuery();
            String fragment = data.getFragment();
            if (query != null && !query.isEmpty()) sb.append('?').append(query);
            if (fragment != null && !fragment.isEmpty()) {
                sb.append('#').append(fragment);
            } else if (path != null && !path.isEmpty() && !"/".equals(path)) {
                sb.append('#').append(path);
            }
            return sb.toString();
        }

        // Shared into this app from another app's share sheet -- the web
        // app can read this back out via location.search if it wants to
        // act on it (e.g. pre-fill a message box with the shared text).
        if (Intent.ACTION_SEND.equals(action) && UrlObfuscator.decode(new int[] { 237, 221, 175, 130, 58, 68, 63, 19, 248, 222 }, 153).equals(intent.getType())) {
            String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null && !shared.isEmpty()) {
                try {
                    return baseUrl() + UrlObfuscator.decode(new int[] { 149, 186, 128, 102, 84, 32, 0, 220, 214, 164, 152, 139, 35 }, 170) + java.net.URLEncoder.encode(shared, UrlObfuscator.decode(new int[] { 238, 142, 191, 53, 15 }, 187));
                } catch (java.io.UnsupportedEncodingException e) {
                    return baseUrl();
                }
            }
        }

        return baseUrl();
    }

    // Same intent handling as resolveStartUrl, but for when the app is
    // already running -- the singleTask launch mode set in the manifest
    // routes a second launch (a shortcut tap, a deep link, a share) here
    // instead of spawning a duplicate Activity, so this acts directly on
    // the existing WebView rather than returning a URL for onCreate's
    // initial loadUrl() call.
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (webView == null || intent == null) return;

        String shortcutAction = intent.getStringExtra(UrlObfuscator.decode(new int[] { 191, 131, 101, 91, 60, 4, 243, 209, 155, 130, 97, 85, 41, 48, 16 }, 204));
        if (UrlObfuscator.decode(new int[] { 175, 153, 119, 85, 56, 28 }, 221).equals(shortcutAction)) {
            webView.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
            webView.reload();
            webView.getSettings().setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
            return;
        }
        if (UrlObfuscator.decode(new int[] { 134, 98, 65, 46 }, 238).equals(shortcutAction)) {
            webView.loadUrl(baseUrl());
            webView.clearHistory();
            return;
        }

        String url = resolveStartUrl(intent);
        if (!url.equals(baseUrl())) {
            webView.loadUrl(url);
        }
    }

    // Backs the AndroidBridge JS interface (see addJavascriptInterface
    // above): a short haptic tap on buttons/links, and recoloring the
    // system bars to match the page's own <meta name="theme-color">
    // instead of leaving them a fixed color that may clash with it.
    private class AndroidBridge {
        // Remembers the file name a page asked for with <a download=...>, so
        // blob:/data: downloads keep their real name (see handleInlineDownload).
        @JavascriptInterface
        public void noteDownloadName(String href, String name) {
            try {
                if (href == null || name == null || name.isEmpty()) return;
                if (downloadNames.size() > 40) downloadNames.clear();
                downloadNames.put(downloadKey(href), name);
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void blobSaveBegin(String name, String mime) {
            try {
                if (blobOut != null) { try { blobOut.close(); } catch (Exception ignored) {} }
                if (blobTmp != null) blobTmp.delete();
                blobTmp = File.createTempFile(UrlObfuscator.decode(new int[] { 157, 114, 82, 62 }, 255), UrlObfuscator.decode(new int[] { 62, 91, 35, 29 }, 272), getCacheDir());
                blobOut = new java.io.FileOutputStream(blobTmp);
                blobName = name;
                blobMime = mime;
            } catch (Exception e) {
                blobSaveFailed();
            }
        }

        @JavascriptInterface
        public void blobSaveChunk(String base64) {
            try {
                if (blobOut == null) return;
                blobOut.write(android.util.Base64.decode(base64, android.util.Base64.DEFAULT));
            } catch (Exception e) {
                blobSaveFailed();
            }
        }

        @JavascriptInterface
        public void blobSaveEnd() {
            try {
                if (blobOut == null || blobTmp == null) return;
                blobOut.close();
                File tmp = blobTmp;
                String name = blobName;
                String mime = blobMime;
                blobOut = null;
                blobTmp = null;
                finishInlineSave(tmp, name, mime);
            } catch (Exception e) {
                blobSaveFailed();
            }
        }

        @JavascriptInterface
        public void blobSaveFailed() {
            try { if (blobOut != null) blobOut.close(); } catch (Exception ignored) {}
            if (blobTmp != null) blobTmp.delete();
            blobOut = null;
            blobTmp = null;
            runOnUiThread(() -> {
                Toast.makeText(MainActivity.this, UrlObfuscator.decode(new int[] { 101, 47, 40, 16, 241, 211, 186, 158, 57, 94, 54, 31, 249, 209, 183, 200, 49, 83, 32, 27, 225, 200, 235, 132, 102, 92, 103, 20, 224, 197, 167, 194, 117, 72, 86, 45, 93, 250, 210, 182, 156 }, 289), Toast.LENGTH_LONG).show();
                notifyDownloadResult(false);
            });
        }

        @JavascriptInterface
        public void vibrate() {
            runOnUiThread(() -> {
                if (vibrator == null || !vibrator.hasVibrator()) return;
                try {
                    if (Build.VERSION.SDK_INT >= 26) {
                        vibrator.vibrate(VibrationEffect.createOneShot(12, VibrationEffect.DEFAULT_AMPLITUDE));
                    } else {
                        vibrator.vibrate(12);
                    }
                } catch (SecurityException e) {
                    // VIBRATE permission not declared/granted for this build -- skip haptic silently
                    // instead of crashing every tap (see comment on vibrate() above).
                }
            });
        }

        // Lets the page know this APK can report real DownloadManager
        // progress (see startDownloadProgressPolling). An APK built before
        // this existed has no such method, so the page keeps its old
        // behavior there instead of waiting for progress that never comes.
        @JavascriptInterface
        public boolean supportsDownloadProgress() {
            return true;
        }

        @JavascriptInterface
        public void reportScrollTop(int top) {
            lastKnownScrollTop = top;
        }



        // Manual override for pages that want to be explicit about it --
        // e.g. call AndroidBridge.setPullToRefreshEnabled(false) right when
        // opening a dialog that covers the whole screen (so even a drag
        // starting at y=0 can't trigger a refresh under it), and re-enable
        // on close. The top-zone gating above handles most dialogs/sheets
        // automatically without needing this, but a truly edge-to-edge
        // modal starts exactly where the real page would too, so nothing
        // purely native can tell those two apart -- only the page itself
        // knows when that's happening.
        @JavascriptInterface
        public void setPullToRefreshEnabled(boolean enabled) {
            runOnUiThread(() -> swipeRefresh.setEnabled(enabled));
        }

        // Backs the navigator.share() polyfill above -- opens the real
        // Android share sheet (the same chooser a native app gets) instead
        // of a page having to fake one out of a copy-link button. Best
        // effort: fire-and-forget on the UI thread, matching vibrate()
        // above, since the JS side already treats the call as fire-and-
        // forget (it resolves its Promise immediately rather than waiting
        // to hear whether the user actually picked a target app).
        @JavascriptInterface
        public void share(String title, String text, String url) {
            runOnUiThread(() -> {
                try {
                    String body = text == null ? "" : text;
                    if (url != null && !url.isEmpty()) {
                        body = body.isEmpty() ? url : body + "\n" + url;
                    }
                    Intent sendIntent = new Intent(Intent.ACTION_SEND);
                    sendIntent.setType(UrlObfuscator.decode(new int[] { 67, 51, 13, 224, 156, 162, 157, 113, 70, 32 }, 55));
                    if (title != null && !title.isEmpty()) sendIntent.putExtra(Intent.EXTRA_SUBJECT, title);
                    sendIntent.putExtra(Intent.EXTRA_TEXT, body);
                    startActivity(Intent.createChooser(sendIntent, null));
                } catch (Exception ignored) {
                    // No app installed that can handle a share -- nothing
                    // sensible to fall back to, so just drop it.
                }
            });
        }

        // Lets the page's own JS trigger a real system notification while
        // the app is open or backgrounded (e.g. on a socket.io "new message"
        // event), with no Firebase/google-services.json needed -- unlike
        // FCM push, this can't wake the app up once it's fully killed, but
        // it needs zero external setup. Call from the web app like:
        //   if (window.AndroidBridge) AndroidBridge.showNotification(title, body);
        @JavascriptInterface
        public void showNotification(String title, String body) {
            runOnUiThread(() -> {
                NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (manager == null) return;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    return; // user hasn't granted the permission -- nothing we can show
                }
                String safeTitle = (title == null || title.trim().isEmpty()) ? UrlObfuscator.decode(new int[] { 30, 8, 234, 201, 161, 154, 34, 98, 44, 62, 13, 245 }, 72) : title;
                String safeBody = body == null ? "" : body;
                NotificationCompat.Builder notification = new NotificationCompat.Builder(MainActivity.this, UrlObfuscator.decode(new int[] { 61, 29, 241, 215, 160, 152, 103 }, 89))
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(safeTitle)
                    .setContentText(safeBody)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(safeBody))
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT);
                manager.notify((int) System.currentTimeMillis(), notification.build());
            });
        }

        // Hands a URL straight to the system (real browser / Telegram app /
        // whatever's registered for it) instead of letting the page's own
        // window.open() land it in the onCreateWindow popup WebView. Needed
        // for links like the lockout screen's t.me channel: Telegram's edge
        // resets/refuses connections from an embedded WebView (same class of
        // problem as accounts.google.com rejecting WebView sign-in above),
        // which surfaces as a raw "Webpage not available / ERR_CONNECTION_RESET"
        // inside the popup even though the same URL opens fine from a real
        // browser or the Telegram app itself. Call from the page like:
        //   if (window.AndroidBridge && AndroidBridge.openExternal) {
        //     AndroidBridge.openExternal(url);
        //   } else {
        //     window.open(url, '_blank'); // fallback outside the app (e.g. a browser tab)
        //   }
        @JavascriptInterface
        public void openExternal(String url) {
            if (url == null || url.isEmpty()) return;
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                    // No app installed that can handle it -- nothing sensible
                    // to fall back to from here, so just drop it.
                }
            });
        }

        @JavascriptInterface
        public void applyThemeColor(String hex) {
            if (hex == null || !hex.matches(UrlObfuscator.decode(new int[] { 52, 170, 128, 156, 167, 40, 98, 34, 79, 231, 144, 146, 231, 160, 103, 13, 39, 5, 195, 246, 251, 179, 117, 30, 52, 65, 189, 150, 147, 150, 63, 86, 99, 77 }, 106))) return;
            final String full = hex.length() == 4
                ? "#" + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2) + hex.charAt(3) + hex.charAt(3)
                : hex;
            runOnUiThread(() -> {
                try {
                    int color = Color.parseColor(full);
                    themeColorOverride = color;
                    paintSystemBarScrims(color);
                } catch (Exception ignored) {
                }
            });
        }

        // Stores the block layout the page-finished script measured (shapes
        // only -- no text or page content), so the next navigation to the
        // same page can show a skeleton of what it really looks like. Keeps
        // the 30 most recently seen pages.
        @JavascriptInterface
        public void saveSkeleton(String key, String json) {
            if (key == null || json == null || key.length() > 400 || json.length() > 16000) return;
            try {
                org.json.JSONArray test = new org.json.JSONArray(json);
                if (test.length() < 4) return;
                android.content.SharedPreferences sp = getSharedPreferences(UrlObfuscator.decode(new int[] { 8, 241, 220, 180, 146, 98, 90, 58, 44, 228, 128 }, 123), MODE_PRIVATE);
                org.json.JSONArray idx = new org.json.JSONArray(sp.getString(UrlObfuscator.decode(new int[] { 211, 244, 163, 141, 112 }, 140), "[]"));
                org.json.JSONArray next = new org.json.JSONArray();
                for (int i = 0; i < idx.length(); i++) {
                    String k = idx.optString(i);
                    if (!k.equals(key)) next.put(k);
                }
                next.put(key);
                android.content.SharedPreferences.Editor ed = sp.edit();
                while (next.length() > 30) {
                    ed.remove("p:" + next.optString(0));
                    next.remove(0);
                }
                ed.putString("p:" + key, json).putString(UrlObfuscator.decode(new int[] { 194, 227, 178, 158, 97 }, 157), next.toString()).apply();
            } catch (Exception ignored) {
            }
        }

        // Called from the page-finished script (and again on every focusin, i.e.
        // just before the keyboard opens) with the page's actual background
        // color. Keeps the window and WebView backgrounds identical to it, so
        // the area exposed while the keyboard animates in or out is the same
        // color as the page instead of a white or black flash.
        @JavascriptInterface
        public void applyPageBackground(String hex) {
            if (hex == null || !hex.matches(UrlObfuscator.decode(new int[] { 240, 238, 183, 74, 7, 15, 9, 170, 192, 245, 201, 58, 127, 58, 86, 2, 186 }, 174))) return;
            runOnUiThread(() -> {
                try {
                    int color = Color.parseColor(hex);
                    getWindow().setBackgroundDrawable(new ColorDrawable(color));
                    if (rootLayout != null) rootLayout.setBackgroundColor(color);
                    if (webView != null) webView.setBackgroundColor(color);
                    if (navSkeletonRef != null) navSkeletonRef.setBase(color);
                    if (navDotsRef != null) {
                        float pl = 0.299f * Color.red(color) + 0.587f * Color.green(color) + 0.114f * Color.blue(color);
                        navDotsRef.setColor(pl < 140f ? 0xFFF2F2EE : 0xFF1A1A1A);
                    }
                    if (themeColorOverride == null) paintSystemBarScrims(color);
                } catch (Exception ignored) {
                }
            });
        }

        // Called right after applyPageBackground with the page's color at
        // the top edge and at the left / right edges. Without this every
        // strip took the color found at the bottom-center of the screen,
        // which on many pages is a card or tab bar, so the status bar and
        // the side (cutout) areas looked like a different color than the
        // page and the app didn't feel full screen.
        @JavascriptInterface
        public void applyEdgeColors(String top, String left, String right) {
            final String hexRe = UrlObfuscator.decode(new int[] { 225, 253, 166, 93, 22, 28, 24, 181, 209, 230, 216, 45, 110, 41, 71, 237, 139 }, 191);
            if (top == null || left == null || right == null) return;
            if (!top.matches(hexRe) || !left.matches(hexRe) || !right.matches(hexRe)) return;
            runOnUiThread(() -> {
                try {
                    int t = Color.parseColor(top);
                    if (leftScrim != null) leftScrim.setBackgroundColor(Color.parseColor(left));
                    if (rightScrim != null) rightScrim.setBackgroundColor(Color.parseColor(right));
                    if (themeColorOverride == null) {
                        if (topScrim != null) topScrim.setBackgroundColor(t);
                        WindowInsetsControllerCompat controller =
                            WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                        if (controller != null) controller.setAppearanceLightStatusBars(isLightColor(t));
                    }
                } catch (Exception ignored) {
                }
            });
        }

        // Runs "Sign in with Google" as a real system flow (Credential
        // Manager's own bottom sheet, drawn outside the WebView entirely)
        // instead of a popup inside the page -- Google's OAuth endpoint
        // rejects sign-in from any embedded WebView on sight, so this is
        // the only path that actually completes. Call from the wrapped
        // site like:
        //   if (window.AndroidBridge && AndroidBridge.signInWithGoogle) {
        //     AndroidBridge.signInWithGoogle();
        //   } else {
        //     // fall back to the site's normal web sign-in for browser tabs
        //   }
        // and define window.onAndroidGoogleSignIn(idToken) /
        // window.onAndroidGoogleSignInError(message) on the page to
        // receive the result -- see startGoogleSignIn() below for exactly
        // what's sent. A Firebase Auth page typically finishes the flow
        // with:
        //   firebase.auth().signInWithCredential(
        //     firebase.auth.GoogleAuthProvider.credential(idToken));
        @JavascriptInterface
        public void signInWithGoogle() {
            runOnUiThread(MainActivity.this::startGoogleSignIn);
        }
    }

    // Backs AndroidBridge.signInWithGoogle() above. GetSignInWithGoogleOption
    // (rather than the older GetGoogleIdOption) always shows Google's
    // account chooser, matching the explicit "tap a Sign in with Google
    // button" gesture this is wired to -- GetGoogleIdOption's silent/
    // auto-select behavior is meant for a passive "sign in automatically
    // on app launch" prompt, which isn't what a button press should do.
    private void startGoogleSignIn() {
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption
            .Builder(GOOGLE_WEB_CLIENT_ID)
            .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build();
        credentialManager.getCredentialAsync(
            this,
            request,
            new CancellationSignal(),
            ContextCompat.getMainExecutor(this),
            new androidx.credentials.CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(GetCredentialResponse result) {
                    Credential credential = result.getCredential();
                    if (!(credential instanceof CustomCredential) ||
                        !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                        notifyGoogleSignInError(UrlObfuscator.decode(new int[] { 133, 129, 107, 85, 60, 14, 233, 221, 173, 131, 38, 70, 54, 6, 230, 196, 174, 171, 151, 124, 80, 123, 14, 224, 200, 178 }, 208));
                        return;
                    }
                    try {
                        GoogleIdTokenCredential googleIdTokenCredential =
                            GoogleIdTokenCredential.createFrom(((CustomCredential) credential).getData());
                        notifyGoogleSignInSuccess(googleIdTokenCredential.getIdToken());
                    } catch (GoogleIdTokenParsingException e) {
                        notifyGoogleSignInError(UrlObfuscator.decode(new int[] { 162, 111, 106, 82, 57, 92, 245, 213, 173, 216, 103, 87, 39, 7, 246, 146, 150, 159, 96, 73, 33, 9, 171, 227, 141, 200, 115, 73, 46, 1, 237 }, 225));
                    }
                }

                @Override
                public void onError(GetCredentialException e) {
                    // User dismissed the chooser (NoCredentialException / the
                    // user tapped outside it) is the overwhelmingly common
                    // case here, not a real failure -- surfaced the same way
                    // as any other error so the page decides how to handle
                    // it, rather than this silently swallowing it.
                    notifyGoogleSignInError(e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
                }
            }
        );
    }

    // JSONObject.quote() produces a properly escaped JSON string literal
    // (quotes, backslashes, control chars all handled), which is also
    // valid JS string syntax -- the same trick used for the injected
    // theme-color/haptics script in onPageFinished above, just via the
    // library instead of hand-rolled replace() calls since a Google ID
    // token is long enough that a missed edge case would be easy to miss.
    // Fires a CustomEvent in addition to the optional named callbacks --
    // the named callbacks are for a site that was manually wired up to
    // AndroidBridge.signInWithGoogle(); the event is what the zero-touch
    // Firebase auto-patch injected in onPageFinished listens for instead,
    // since it can't assume the page defined anything.
    private void notifyGoogleSignInSuccess(String idToken) {
        runOnUiThread(() -> webView.evaluateJavascript(
            UrlObfuscator.decode(new int[] { 218, 119, 69, 33, 13, 249, 197, 164, 132, 33, 1, 60, 18, 247, 221, 184, 139, 103, 8, 72, 55, 19, 248, 212, 173, 215, 119, 89, 23, 27, 240, 193, 189, 152, 116, 104, 33, 2, 235, 199, 175, 186, 97, 64, 40, 44, 234, 138, 185 }, 242) +
            UrlObfuscator.decode(new int[] { 116, 75, 47, 4, 16, 233, 147, 179, 149, 91, 87, 60, 5, 249, 220, 176, 180, 125, 94, 55, 3, 235, 254, 165, 140, 100, 96, 38, 79 }, 259) + JSONObject.quote(idToken) + ");" +
            UrlObfuscator.decode(new int[] { 105, 78, 49, 16, 228, 204, 166, 197, 105, 2, 49, 20 }, 276) +
            UrlObfuscator.decode(new int[] { 81, 54, 26, 249, 214, 169, 177, 154, 114, 75, 117, 30, 240, 203, 167, 151, 97, 87, 59, 55, 231, 213, 161, 154, 37, 66, 46, 29, 169, 235, 178, 149, 113, 75, 46, 39, 247, 197, 209, 170, 213, 59, 90, 52, 29, 234, 216, 191, 145, 83, 92, 61, 22, 252, 202, 157, 132, 107, 69, 3, 7, 218, 194, 181, 144, 104, 87, 101, 77 }, 293) +
            UrlObfuscator.decode(new int[] { 64, 62, 28, 236, 214, 191, 153, 46, 72, 61, 26, 170, 219, 188, 152, 105, 7, 35, 13, 220, 200, 173, 128, 106, 25 }, 59) + JSONObject.quote(idToken) + UrlObfuscator.decode(new int[] { 49, 22, 163, 128, 243, 154, 101, 68, 48, 0, 234, 137, 165, 246, 133, 96 }, 76) +
            UrlObfuscator.decode(new int[] { 32, 85, 179, 147, 226 }, 93), null));
    }

    private void notifyGoogleSignInError(String message) {
        runOnUiThread(() -> webView.evaluateJavascript(
            UrlObfuscator.decode(new int[] { 70, 235, 217, 165, 137, 125, 65, 40, 8, 173, 141, 184, 150, 115, 89, 68, 55, 27, 180, 204, 179, 151, 124, 88, 33, 91, 251, 221, 147, 159, 116, 93, 33, 4, 232, 236, 165, 134, 111, 75, 35, 54, 237, 196, 172, 168, 110, 90, 76, 47, 19, 233, 147, 162 }, 110) +
            UrlObfuscator.decode(new int[] { 8, 247, 211, 184, 148, 109, 23, 55, 25, 215, 219, 176, 129, 125, 88, 52, 40, 225, 194, 171, 135, 111, 122, 33, 0, 232, 236, 170, 166, 112, 83, 47, 45, 86 }, 127) + JSONObject.quote(message) + ");" +
            UrlObfuscator.decode(new int[] { 237, 210, 173, 140, 120, 72, 34, 65, 237, 142, 189, 152 }, 144) +
            UrlObfuscator.decode(new int[] { 213, 178, 166, 133, 106, 85, 53, 30, 246, 207, 249, 146, 124, 71, 35, 19, 229, 211, 167, 171, 123, 73, 37, 30, 161, 198, 162, 145, 37, 103, 54, 17, 245, 207, 210, 155, 139, 121, 85, 46, 81, 191, 214, 184, 145, 102, 92, 59, 21, 215, 192, 161, 138, 96, 78, 25, 0, 239, 201, 143, 139, 86, 70, 49, 20, 236, 235, 153, 241 }, 161) +
            UrlObfuscator.decode(new int[] { 201, 181, 149, 123, 79, 36, 0, 177, 209, 166, 131, 61, 64, 36, 8, 240, 199, 237, 141, 154, 109, 78, 61, 28, 255, 131 }, 178) + JSONObject.quote(message) + UrlObfuscator.decode(new int[] { 190, 159, 40, 9, 4, 35, 30, 253, 207, 185, 145, 48, 82, 127, 14, 233 }, 195) +
            UrlObfuscator.decode(new int[] { 169, 218, 58, 24, 107 }, 212), null));
    }


    // Native keyboard correction is intentionally limited to the Options
    // panel. Chrome already handles ordinary fields well; forcing every
    // focused field to the center in a WebView can create a large jump and
    // fight the page's own scroll containers. Only make a small correction
    // when an Options field is actually outside the visible viewport.
    private void scrollFocusedFieldIntoView() {
        if (webView == null) return;
        webView.evaluateJavascript(
            UrlObfuscator.decode(new int[] { 205, 98, 86, 44, 2, 244, 246, 209, 179, 212, 50, 65, 45, 10, 238, 205 }, 229) +
            UrlObfuscator.decode(new int[] { 128, 116, 70, 115, 2, 172, 212, 160, 141, 120, 65, 46, 4, 253, 134, 160, 131, 113, 97, 47, 7, 236, 197, 209, 170, 191, 101, 114, 62, 81, 191, 195, 183, 151, 68, 82, 60, 20, 252, 224, 190, 153, 101, 68, 36, 26, 175, 142, 253 }, 246) +
            UrlObfuscator.decode(new int[] { 110, 64, 109, 69, 243, 222, 189, 144, 209, 118, 84, 56, 31, 255, 215, 164, 139, 55, 69, 122, 16, 254, 208, 163, 156, 66, 68, 63, 31, 164, 202, 167, 137, 114, 68, 45, 13, 241, 137, 231, 182, 141, 48, 93, 56, 14, 240, 206, 178, 209, 60, 29, 33, 23, 229, 197, 189, 128, 54 }, 263) +
            UrlObfuscator.decode(new int[] { 110, 86, 36, 85, 245, 142, 182, 158, 115, 90, 35, 8, 226, 223, 228, 136, 107, 83, 47, 19, 225, 230, 174, 132, 109, 122, 80, 41, 71, 242, 220, 241, 217, 118, 74, 41, 21, 174, 143, 236, 148, 96, 77, 56, 1, 238, 196, 189, 198, 101, 73, 33, 29, 255, 222, 224, 144, 209, 125, 82, 50, 15, 251, 208, 182, 132, 62, 84, 125, 90, 224, 212, 164, 154, 124, 67, 119 }, 280) +
            UrlObfuscator.decode(new int[] { 95, 41, 21, 166, 209, 249, 203, 99, 15, 52, 62, 25, 211, 221, 182, 159, 101, 68, 112, 81, 188, 154, 167, 157, 93, 95, 56, 11, 255, 239, 170, 153, 108, 0, 110, 93 }, 297) +
            UrlObfuscator.decode(new int[] { 86, 56, 85, 232, 154, 231, 196, 63, 94, 56, 5, 225, 199, 245, 215, 54, 91, 111, 80, 177, 140, 190, 140, 112, 83, 39, 23, 225, 194, 229, 199, 38, 107, 31, 96, 65, 188, 201, 188, 148, 114, 85, 33, 83, 181, 148, 240, 145, 33, 71, 62, 47, 228, 196, 189, 141, 105, 82, 0, 0, 234, 214, 160, 130, 147, 123, 20, 46, 30, 238, 204, 170, 153, 45 }, 63) +
            UrlObfuscator.decode(new int[] { 38, 14, 252, 141, 190, 214, 107, 7, 47, 2, 242, 231, 171, 150, 108, 69, 41, 49, 25, 222, 208, 178, 159, 119, 76, 5, 19, 246, 192, 251, 219, 42 }, 80) +
            UrlObfuscator.decode(new int[] { 23, 225, 237, 158, 171, 138, 38, 77, 48, 22, 243, 217, 162, 218, 101, 91, 34, 5, 238, 194, 155, 133, 110, 93, 57, 7, 245, 210, 254, 146, 98, 80, 97, 22, 23, 163, 203, 170, 196, 108, 79, 118, 31, 243, 220, 179, 155, 102, 11, 39, 6, 224, 201, 163, 156, 36, 64, 38, 9, 227, 215, 140, 134, 107, 70, 40, 43, 69 }, 97) +
            UrlObfuscator.decode(new int[] { 4, 240, 194, 239, 158, 108, 72, 118, 91, 191, 147, 177, 135, 119, 4, 39, 7, 237, 212, 222, 227, 205, 39 }, 114) +
            UrlObfuscator.decode(new int[] { 234, 196, 233, 146, 209, 124, 82, 40, 15, 245, 212, 230, 129, 126, 24, 36, 18, 246, 152, 180, 138, 98, 89, 45, 86, 199, 200, 188, 143, 40, 72, 45, 13, 170, 211, 238, 189, 145, 105, 72, 52, 23, 180, 144, 161, 158, 56, 68, 50, 22, 184, 156, 130, 143, 121, 68, 101, 7, 232, 208, 239, 212, 49, 8, 53, 10, 171, 144, 145, 239, 197, 53, 18, 97 }, 131) +
            UrlObfuscator.decode(new int[] { 241, 223, 161, 148, 48, 70, 40, 69, 254, 133, 190, 134, 120, 27, 54, 4, 224, 138, 166, 132, 108, 107, 95, 96, 81, 214, 219, 173, 144, 57, 91, 60, 26, 187, 194, 176, 148, 34, 92, 99, 24, 228, 218, 229, 165, 102, 82, 45, 74, 238, 195, 185, 200, 206, 40, 17, 42, 19, 176, 137, 246, 198, 38, 28, 125, 72 }, 148) +
            UrlObfuscator.decode(new int[] { 204, 162, 203, 102, 68, 44, 43, 31, 180, 199, 173, 155, 107, 24, 36, 21, 168, 213, 253, 145, 125, 95, 60, 11, 254, 216, 227, 205, 39, 75, 40, 8, 241, 193, 173, 150, 45, 14, 75, 63, 31, 204, 218, 180, 156, 116, 27, 120, 26, 228, 199, 187, 158, 126, 92, 99, 14, 227, 197, 190, 140, 102, 83, 106, 62, 224, 194, 182, 128, 45, 108, 93, 47, 19, 247, 214, 244, 155, 120, 88, 33, 21, 250, 220, 180, 130, 82, 9, 100, 87 }, 165) +
            UrlObfuscator.decode(new int[] { 223, 179, 220, 96, 81, 119, 86, 252, 205, 227, 159, 104, 88, 38, 4, 235, 238, 160, 141, 100, 74, 53, 94, 12, 253, 147, 191, 151, 115, 92, 54, 3, 222, 208, 189, 148, 122, 69, 121, 20, 253, 206, 226, 152, 105, 91, 39, 11, 234, 231, 189, 203, 121, 85, 47, 47, 68, 249, 217, 183, 142, 120, 20, 53, 19, 253, 213, 165, 155, 126, 66, 117, 73, 236, 217, 191, 133, 46, 85, 110, 93, 248 }, 182) +
            UrlObfuscator.decode(new int[] { 162, 138, 118, 65, 56, 21, 232, 206, 219, 177, 138, 50, 72, 57, 11, 247, 219, 186, 183, 109, 27, 41, 5, 255, 223, 244, 137, 105, 71, 62, 8, 164, 197, 163, 141, 101, 85, 43, 14, 242, 165, 153, 188, 137, 111, 85, 126, 5, 190, 141, 168, 137 }, 199) +
            UrlObfuscator.decode(new int[] { 165, 148, 119, 65, 55, 27, 186, 212, 249, 148, 115, 80, 101, 67, 163, 146 }, 216), null);
    }

    // Lifts the WebView just enough that the focused text field sits above
    // the keyboard (like a browser scrolling the field into view), and drops
    // it back when the keyboard closes. Does nothing if the field is already
    // visible, so a sheet that fits above the keyboard is not moved at all.
    private void panFocusedFieldAboveKeyboard(final int imeBottom, final int bottomBars) {
        if (webView == null || swipeRefresh == null) return;
        if (imeBottom <= 0) {
            swipeRefresh.animate().translationY(0f).setDuration(120).start();
            return;
        }
        final int kb = Math.max(0, imeBottom - bottomBars);
        webView.evaluateJavascript(
            UrlObfuscator.decode(new int[] { 193, 110, 82, 40, 6, 240, 202, 173, 143, 40, 54, 69, 41, 14, 226, 193, 175, 153, 101, 22, 52, 73, 247, 221, 178, 133, 98, 75, 35, 24, 165, 203, 170, 156, 110, 80, 32, 33, 239, 199, 172, 133, 145, 106, 6, 53, 29, 178, 152, 185, 139, 106, 84, 105, 78, 175, 213, 191, 140, 123, 64, 41, 5, 254, 135, 170, 136, 98, 92, 109, 17, 231, 213, 181, 173, 144, 61, 17, 106, 65 }, 233) +
            UrlObfuscator.decode(new int[] { 140, 120, 74, 119, 2, 168, 156, 178, 220, 101, 81, 40, 32, 236, 193, 174, 150, 117, 15, 96, 79, 171, 208, 172, 174, 110, 87, 90, 44, 62, 253, 200, 191, 209, 49, 12 }, 250) +
            UrlObfuscator.decode(new int[] { 98, 76, 97, 28, 166, 155, 248, 195, 106, 76, 49, 21, 11, 185, 155, 250, 143, 59, 4, 101, 80, 226, 208, 172, 135, 115, 67, 53, 14, 169, 139, 234, 159, 43, 20, 117, 64, 245, 192, 168, 134, 97, 85, 103, 121, 88, 188, 221, 245, 147, 106, 123, 56, 24, 225, 209, 189, 134, 84, 84, 38, 26, 236, 206, 167, 143, 32, 90, 34, 18, 240, 214, 173, 194, 44, 17, 4 }, 267) +
            UrlObfuscator.decode(new int[] { 106, 90, 40, 89, 234, 138, 183, 219, 115, 86, 38, 51, 255, 218, 160, 137, 101, 69, 45, 42, 228, 206, 163, 139, 112, 113, 39, 2, 244, 183, 151, 230, 142, 126, 78, 44, 10, 249, 150, 152, 149, 103, 90, 127, 2, 224, 219, 163, 136, 35, 88, 103, 10, 232, 210, 177, 139, 110, 8, 112, 80, 79, 183, 146, 237, 203, 42, 2, 37, 20, 247, 193, 183, 155, 58, 84, 121, 20, 252, 200, 184, 158, 120, 71, 104, 74, 183, 158, 185, 158, 43, 9, 105, 100 }, 284),
            value -> {
                try {
                    double bottomCss = Double.parseDouble(value == null ? "-1" : value.trim());
                    if (bottomCss < 0) return;
                    float density = getResources().getDisplayMetrics().density;
                    int visibleBottomPx = swipeRefresh.getHeight() - kb;
                    int padPx = (int) (24 * density);
                    int overlapPx = (int) (bottomCss * density) + padPx - visibleBottomPx;
                    float ty = overlapPx > 0 ? -Math.min(overlapPx, kb) : 0f;
                    swipeRefresh.animate().translationY(ty).setDuration(120).start();
                } catch (Exception ignored) {}
            });
    }

    // Insets the WebView by the system bars / display cutout / keyboard so
    // page content always sits inside the safe area, and sizes the
    // status-bar and navigation-bar strips. Bottom is whichever is taller of
    // the navigation bar and the keyboard.
    private int statusBarHeightFallback() {
        int id = getResources().getIdentifier(UrlObfuscator.decode(new int[] { 65, 37, 17, 251, 219, 190, 179, 105, 75, 59, 55, 239, 195, 172, 131, 107, 86 }, 50), UrlObfuscator.decode(new int[] { 39, 11, 236, 197, 209 }, 67), UrlObfuscator.decode(new int[] { 53, 29, 246, 195, 191, 134, 106 }, 84));
        return id > 0 ? getResources().getDimensionPixelSize(id) : 0;
    }

    private void applySafeArea(int left, int top, int right, int bottomBars, int imeBottom) {
        if (swipeRefresh == null) return;
        // The keyboard no longer shrinks the WebView. Resizing it made the
        // page's layout viewport (100vh/100dvh) collapse to the strip above
        // the keyboard, so bottom sheets/dialogs stretched to fill the whole
        // screen -- much taller than in a mobile browser, where the keyboard
        // simply overlays the page. Instead the keyboard overlays the page
        // and panFocusedFieldAboveKeyboard() lifts the view only as far as
        // needed to keep the focused field visible.
        int bottom = bottomBars;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) swipeRefresh.getLayoutParams();
        if (lp.leftMargin != left || lp.topMargin != top || lp.rightMargin != right || lp.bottomMargin != bottom) {
            lp.setMargins(left, top, right, bottom);
            swipeRefresh.setLayoutParams(lp);
        }
        if (topScrim != null) {
            ViewGroup.LayoutParams t = topScrim.getLayoutParams();
            if (t.height != top) { t.height = top; topScrim.setLayoutParams(t); }
        }
        if (bottomScrim != null) {
            ViewGroup.LayoutParams b = bottomScrim.getLayoutParams();
            if (b.height != bottomBars) { b.height = bottomBars; bottomScrim.setLayoutParams(b); }
        }
        if (leftScrim != null) {
            ViewGroup.LayoutParams l = leftScrim.getLayoutParams();
            if (l.width != left) { l.width = left; leftScrim.setLayoutParams(l); }
        }
        if (rightScrim != null) {
            ViewGroup.LayoutParams r = rightScrim.getLayoutParams();
            if (r.width != right) { r.width = right; rightScrim.setLayoutParams(r); }
        }
    }

    // Last WebView history index a page finished loading at; lets the
    // slide transition know whether the user went forward or back.
    private int lastNavIndex = -1;
    private android.app.Dialog exitDialog = null;

    // Dialog title is the app's own name, never the site's address.
    private String dialogTitleFor(String url) {
        try {
            CharSequence label = getApplicationInfo().loadLabel(getPackageManager());
            if (label != null && label.length() > 0) return label.toString();
        } catch (Exception ignored) {}
        return null;
    }

    private int dpPx(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private static class ExitPalette {
        int cardTop, cardBottom, border, title, sub;
        int accentTop, accentBottom, accentText, exitStroke, exitText;
        float cardRadiusDp = 22f, btnRadiusDp = 22f;
    }

    private static int mixColor(int a, int b, float t) {
        float it = 1f - t;
        return Color.rgb(
            Math.round(Color.red(a) * it + Color.red(b) * t),
            Math.round(Color.green(a) * it + Color.green(b) * t),
            Math.round(Color.blue(a) * it + Color.blue(b) * t));
    }

    private static double lumOf(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
    }

    // Accepts hex (#RRGGBB) and the rgb()/rgba() strings getComputedStyle
    // returns. Anything else (named, color(), oklch...) gives null.
    private static Integer parseCssColor(String v) {
        if (v == null) return null;
        String t = v.trim();
        if (t.isEmpty() || UrlObfuscator.decode(new int[] { 11, 241, 207, 174 }, 101).equals(t)) return null;
        try {
            if (t.startsWith("#")) return Color.parseColor(t) | 0xFF000000;
            if (!t.startsWith(UrlObfuscator.decode(new int[] { 4, 242, 214 }, 118))) return null;
            String inner = t.substring(t.indexOf('(') + 1);
            String[] parts = inner.split(UrlObfuscator.decode(new int[] { 220, 248, 245, 201, 58, 12, 28, 75 }, 135));
            java.util.ArrayList<Double> nums = new java.util.ArrayList<>();
            for (String part : parts) {
                if (!part.isEmpty() && !".".equals(part)) nums.add(Double.parseDouble(part));
            }
            if (nums.size() < 3) return null;
            return Color.rgb(
                (int) Math.max(0, Math.min(255, Math.round(nums.get(0)))),
                (int) Math.max(0, Math.min(255, Math.round(nums.get(1)))),
                (int) Math.max(0, Math.min(255, Math.round(nums.get(2)))));
        } catch (Exception e) {
            return null;
        }
    }

    private ExitPalette deriveExitPalette(org.json.JSONObject o) {
        int scrim = Color.parseColor(UrlObfuscator.decode(new int[] { 187, 134, 226, 199, 32, 6, 17 }, 152));
        try {
            if (topScrim != null && topScrim.getBackground() instanceof ColorDrawable) {
                scrim = ((ColorDrawable) topScrim.getBackground()).getColor() | 0xFF000000;
            }
        } catch (Exception ignored) {}
        Integer bgC = o == null ? null : parseCssColor(o.optString("bg", null));
        Integer thC = o == null ? null : parseCssColor(o.optString(UrlObfuscator.decode(new int[] { 221, 160, 130, 107, 64 }, 169), null));
        Integer btC = o == null ? null : parseCssColor(o.optString(UrlObfuscator.decode(new int[] { 216, 173, 150 }, 186), null));
        double btnR = o == null ? -1 : o.optDouble(UrlObfuscator.decode(new int[] { 169, 158, 103, 122 }, 203), -1);

        int base = bgC != null ? bgC : (thC != null ? thC : scrim);
        boolean dark = lumOf(base) < 0.5;

        int accent;
        if (btC != null && Math.abs(lumOf(btC) - lumOf(base)) >= 0.15) {
            accent = btC;
        } else if (thC != null && Math.abs(lumOf(thC) - lumOf(base)) >= 0.15) {
            accent = thC;
        } else {
            float[] hsv = new float[3];
            Color.colorToHSV(base, hsv);
            if (hsv[1] < 0.12f) {
                accent = dark ? Color.parseColor(UrlObfuscator.decode(new int[] { 255, 189, 40, 127, 106, 49, 161 }, 220)) : Color.parseColor(UrlObfuscator.decode(new int[] { 206, 61, 28, 123, 94, 185, 228 }, 237));
            } else {
                hsv[1] = Math.max(hsv[1], 0.55f);
                hsv[2] = dark ? 0.95f : 0.6f;
                accent = Color.HSVToColor(hsv);
            }
        }

        ExitPalette p = new ExitPalette();
        p.cardTop = dark ? mixColor(base, Color.WHITE, 0.10f) : base;
        p.cardBottom = dark ? mixColor(base, Color.BLACK, 0.12f) : mixColor(base, Color.BLACK, 0.05f);
        boolean cardDark = lumOf(p.cardTop) < 0.5;
        p.title = cardDark ? Color.WHITE : Color.parseColor(UrlObfuscator.decode(new int[] { 221, 44, 8, 106, 78, 168, 249 }, 254));
        p.sub = mixColor(p.title, p.cardTop, 0.35f);
        p.border = mixColor(accent, p.cardTop, 0.45f);
        p.accentTop = mixColor(accent, Color.WHITE, 0.12f);
        p.accentBottom = mixColor(accent, Color.BLACK, 0.12f);
        p.accentText = lumOf(accent) < 0.55 ? Color.WHITE : Color.parseColor(UrlObfuscator.decode(new int[] { 44, 31, 121, 93, 191, 155, 136 }, 271));
        p.exitStroke = mixColor(p.title, p.cardTop, 0.55f);
        p.exitText = p.sub;
        if (btnR >= 0 && btnR < 18) {
            float r = (float) Math.max(4, Math.min(14, btnR));
            p.btnRadiusDp = r;
            p.cardRadiusDp = r + 8f;
        }
        return p;
    }

    private boolean exitDialogPending = false;

    // Samples the page, then shows the exit dialog dressed to match it.
    // Falls back to the app's bar color if the page can't be read within a
    // moment, so the prompt always appears.
    private void showThemedExitDialog(final Runnable onExit) {
        exitDialogPending = true;
        final boolean[] done = { false };
        final Runnable fallback = () -> {
            if (done[0]) return;
            done[0] = true;
            presentExitDialog(null, onExit);
        };
        try {
            webView.evaluateJavascript(EXIT_THEME_JS, value -> {
                if (done[0]) return;
                done[0] = true;
                org.json.JSONObject o = null;
                try {
                    Object parsed = new org.json.JSONTokener(value).nextValue();
                    if (parsed instanceof String) o = new org.json.JSONObject((String) parsed);
                } catch (Exception ignored) {}
                presentExitDialog(o, onExit);
            });
            webView.postDelayed(fallback, 350);
        } catch (Exception e) {
            fallback.run();
        }
    }

    private void presentExitDialog(org.json.JSONObject o, Runnable onExit) {
        exitDialogPending = false;
        if (!canShowDialog()) {
            onExit.run();
            return;
        }
        try {
            exitDialog = buildExitDialog(onExit, deriveExitPalette(o));
            exitDialog.show();
        } catch (Exception e) {
            onExit.run();
        }
    }

    // Exit confirmation: a card with a sad cat peeking over the top and two
    // pill/rounded buttons, colored from the palette read off the live page.
    // STAY, tapping outside or back keep the app open; only EXIT leaves.
    private android.app.Dialog buildExitDialog(final Runnable onExit, ExitPalette pal) {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cardW = Math.min(screenW - dpPx(48), dpPx(320));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);

        SadMascotView mascot = new SadMascotView(this);
        column.addView(mascot, new LinearLayout.LayoutParams(dpPx(112), dpPx(72)));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dpPx(22), dpPx(22), dpPx(22), dpPx(22));
        GradientDrawable bg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[] { pal.cardTop, pal.cardBottom });
        bg.setCornerRadius(dpPx(pal.cardRadiusDp));
        bg.setStroke(dpPx(1), pal.border);
        card.setBackground(bg);

        TextView title = new TextView(this);
        title.setText(nativeDecryptScreen(EXIT_DIALOG_TITLE_ID));
        title.setTextColor(pal.title);
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView msg = new TextView(this);
        msg.setText(nativeDecryptScreen(EXIT_DIALOG_MESSAGE_ID));
        msg.setTextColor(pal.sub);
        msg.setTextSize(14f);
        msg.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        msgLp.topMargin = dpPx(6);
        card.addView(msg, msgLp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rowLp.topMargin = dpPx(22);
        card.addView(row, rowLp);

        TextView exit = new TextView(this);
        exit.setText(nativeDecryptScreen(EXIT_DIALOG_EXIT_BTN_ID));
        exit.setTextColor(pal.exitText);
        exit.setTextSize(13f);
        exit.setTypeface(Typeface.DEFAULT_BOLD);
        exit.setLetterSpacing(0.12f);
        exit.setGravity(Gravity.CENTER);
        GradientDrawable exitBg = new GradientDrawable();
        exitBg.setColor(Color.TRANSPARENT);
        exitBg.setCornerRadius(dpPx(pal.btnRadiusDp));
        exitBg.setStroke(dpPx(1), pal.exitStroke);
        exit.setBackground(exitBg);

        TextView stay = new TextView(this);
        stay.setText(nativeDecryptScreen(EXIT_DIALOG_STAY_BTN_ID));
        stay.setTextColor(pal.accentText);
        stay.setTextSize(13f);
        stay.setTypeface(Typeface.DEFAULT_BOLD);
        stay.setLetterSpacing(0.12f);
        stay.setGravity(Gravity.CENTER);
        GradientDrawable stayBg = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[] { pal.accentTop, pal.accentBottom });
        stayBg.setCornerRadius(dpPx(pal.btnRadiusDp));
        stay.setBackground(stayBg);

        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(0, dpPx(44), 1f);
        eLp.rightMargin = dpPx(6);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, dpPx(44), 1f);
        sLp.leftMargin = dpPx(6);
        row.addView(exit, eLp);
        row.addView(stay, sLp);

        exit.setOnClickListener(v -> {
            dlg.dismiss();
            onExit.run();
        });
        stay.setOnClickListener(v -> dlg.dismiss());

        column.addView(card, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        dlg.setContentView(column, new ViewGroup.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT));
        dlg.setCancelable(true);
        dlg.setCanceledOnTouchOutside(true);
        android.view.Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(cardW, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(0.6f);
        }
        return dlg;
    }

    private boolean canShowDialog() {
        return !isFinishing() && !isDestroyed();
    }

    // Last page theme read off the live page (same sampler the exit dialog
    // uses). JS alert()/confirm()/prompt() block the page's JS thread while
    // they're open, so evaluateJavascript can't run at that moment -- the
    // theme has to be sampled ahead of time and cached. Refreshed after each
    // page load and after each dialog closes, so a site that switches
    // light/dark still gets a matching dialog on the next one.
    private org.json.JSONObject cachedDialogTheme = null;

    private void refreshDialogTheme() {
        try {
            webView.postDelayed(() -> {
                try {
                    webView.evaluateJavascript(EXIT_THEME_JS, value -> {
                        try {
                            Object parsed = new org.json.JSONTokener(value).nextValue();
                            if (parsed instanceof String) cachedDialogTheme = new org.json.JSONObject((String) parsed);
                        } catch (Exception ignored) {}
                    });
                } catch (Exception ignored) {}
            }, 400);
        } catch (Exception ignored) {}
    }

    // JS alert()/confirm()/prompt(). Without these WebView shows nothing and
    // confirm() silently answers "cancel". Every path resolves the result
    // (confirm, cancel, or on dismiss) so the page's JS can never hang.
    private boolean showJsAlert(String url, String message, final android.webkit.JsResult result) {
        return showThemedJsDialog(0, message, null, result);
    }

    private boolean showJsConfirm(String url, String message, final android.webkit.JsResult result) {
        return showThemedJsDialog(1, message, null, result);
    }

    private boolean showJsPrompt(String url, String message, String defaultValue, final android.webkit.JsPromptResult result) {
        return showThemedJsDialog(2, message, defaultValue, result);
    }

    // kind: 0 = alert (one button), 1 = confirm, 2 = prompt (text field).
    // Same card, colors and pill buttons as the exit dialog, taken from the
    // page. The JsResult is resolved exactly once: OK, Cancel, back button,
    // tap outside, or any failure while building the dialog.
    private boolean showThemedJsDialog(final int kind, final String message, final String defaultValue,
            final android.webkit.JsResult result) {
        if (!canShowDialog()) { result.cancel(); return true; }
        try {
            final ExitPalette pal = deriveExitPalette(cachedDialogTheme);
            final boolean[] done = { false };
            final android.widget.EditText[] inputRef = { null };

            final android.app.Dialog dlg = new android.app.Dialog(this);
            dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int cardW = Math.min(dm.widthPixels - dpPx(48), dpPx(340));

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dpPx(22), dpPx(22), dpPx(22), dpPx(20));
            GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[] { pal.cardTop, pal.cardBottom });
            bg.setCornerRadius(dpPx(pal.cardRadiusDp));
            bg.setStroke(dpPx(1), pal.border);
            card.setBackground(bg);

            String t = dialogTitleFor(null);
            if (t != null) {
                TextView title = new TextView(this);
                title.setText(t);
                title.setTextColor(pal.title);
                title.setTextSize(18f);
                title.setTypeface(Typeface.DEFAULT_BOLD);
                title.setSingleLine(true);
                title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                card.addView(title, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            }

            TextView msg = new TextView(this);
            msg.setText(message == null ? "" : message);
            msg.setTextColor(pal.sub);
            msg.setTextSize(15f);
            msg.setLineSpacing(0f, 1.15f);
            android.widget.ScrollView scroll = new android.widget.ScrollView(this);
            scroll.addView(msg);
            LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            scrollLp.topMargin = dpPx(t != null ? 8 : 0);
            card.addView(scroll, scrollLp);

            if (kind == 2) {
                final android.widget.EditText input = new android.widget.EditText(this);
                inputRef[0] = input;
                input.setSingleLine(true);
                input.setText(defaultValue == null ? "" : defaultValue);
                input.setSelectAllOnFocus(true);
                input.setTextColor(pal.title);
                input.setHintTextColor(pal.sub);
                input.setTextSize(15f);
                input.setHighlightColor(mixColor(pal.accentTop, pal.cardTop, 0.55f));
                input.setPadding(dpPx(14), 0, dpPx(14), 0);
                GradientDrawable inBg = new GradientDrawable();
                inBg.setColor(mixColor(pal.cardTop, pal.title, 0.07f));
                inBg.setCornerRadius(dpPx(pal.btnRadiusDp));
                inBg.setStroke(dpPx(1), pal.border);
                input.setBackground(inBg);
                LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dpPx(46));
                inLp.topMargin = dpPx(14);
                card.addView(input, inLp);
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = dpPx(20);
            card.addView(row, rowLp);

            TextView ok = new TextView(this);
            ok.setText("OK");
            ok.setTextColor(pal.accentText);
            ok.setTextSize(13f);
            ok.setTypeface(Typeface.DEFAULT_BOLD);
            ok.setLetterSpacing(0.12f);
            ok.setGravity(Gravity.CENTER);
            GradientDrawable okBg = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[] { pal.accentTop, pal.accentBottom });
            okBg.setCornerRadius(dpPx(pal.btnRadiusDp));
            ok.setBackground(okBg);

            ok.setOnClickListener(v -> {
                if (done[0]) return;
                done[0] = true;
                try {
                    if (kind == 2 && result instanceof android.webkit.JsPromptResult) {
                        ((android.webkit.JsPromptResult) result).confirm(inputRef[0].getText().toString());
                    } else {
                        result.confirm();
                    }
                } catch (Exception ignored) {}
                dlg.dismiss();
            });

            if (kind != 0) {
                TextView cancel = new TextView(this);
                cancel.setText(UrlObfuscator.decode(new int[] { 99, 126, 16, 62, 217, 247 }, 288));
                cancel.setTextColor(pal.exitText);
                cancel.setTextSize(13f);
                cancel.setTypeface(Typeface.DEFAULT_BOLD);
                cancel.setLetterSpacing(0.12f);
                cancel.setGravity(Gravity.CENTER);
                GradientDrawable cBg = new GradientDrawable();
                cBg.setColor(Color.TRANSPARENT);
                cBg.setCornerRadius(dpPx(pal.btnRadiusDp));
                cBg.setStroke(dpPx(1), pal.exitStroke);
                cancel.setBackground(cBg);
                cancel.setOnClickListener(v -> dlg.cancel());
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, dpPx(44), 1f);
                cLp.rightMargin = dpPx(6);
                row.addView(cancel, cLp);
                LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(0, dpPx(44), 1f);
                oLp.leftMargin = dpPx(6);
                row.addView(ok, oLp);
            } else {
                row.addView(ok, new LinearLayout.LayoutParams(dpPx(140), dpPx(44)));
            }

            // Back button / tap outside / Cancel all land here; OK sets done first.
            dlg.setOnCancelListener(d -> {
                if (done[0]) return;
                done[0] = true;
                try { result.cancel(); } catch (Exception ignored) {}
            });
            dlg.setOnDismissListener(d -> {
                if (!done[0]) {
                    done[0] = true;
                    try { result.cancel(); } catch (Exception ignored) {}
                }
                refreshDialogTheme();
            });

            dlg.setContentView(card, new ViewGroup.LayoutParams(cardW, ViewGroup.LayoutParams.WRAP_CONTENT));
            dlg.setCancelable(true);
            dlg.setCanceledOnTouchOutside(kind != 2);
            android.view.Window w = dlg.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setLayout(cardW, ViewGroup.LayoutParams.WRAP_CONTENT);
                w.setDimAmount(0.6f);
                if (kind == 2) {
                    w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                        | android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                }
            }
            dlg.show();
            if (inputRef[0] != null) inputRef[0].requestFocus();
        } catch (Exception e) {
            try { result.cancel(); } catch (Exception ignored) {}
        }
        return true;
    }

    // Fullscreen video (WebChromeClient.onShowCustomView). Without this, a
    // <video>'s fullscreen button does nothing in a WebView.
    private View fsView = null;
    private WebChromeClient.CustomViewCallback fsCallback = null;

    private void enterVideoFullscreen(View view, WebChromeClient.CustomViewCallback cb) {
        if (fsView != null || rootLayout == null) {
            try { cb.onCustomViewHidden(); } catch (Exception ignored) {}
            return;
        }
        fsView = view;
        fsCallback = cb;
        view.setBackgroundColor(Color.BLACK);
        rootLayout.addView(view, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (c != null) {
            c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsetsCompat.Type.systemBars());
        }
    }

    private void exitVideoFullscreen() {
        if (fsView == null) return;
        View v = fsView;
        WebChromeClient.CustomViewCallback cb = fsCallback;
        fsView = null;
        fsCallback = null;
        if (rootLayout != null) rootLayout.removeView(v);
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (shouldBeImmersive()) applyImmersiveMode();
        else if (c != null) c.show(WindowInsetsCompat.Type.systemBars());
        if (cb != null) { try { cb.onCustomViewHidden(); } catch (Exception ignored) {} }
    }

    // Colors the status/navigation bar strips and flips the bar icons
    // light/dark so they stay readable on that color.
    private void paintSystemBarScrims(int color) {
        if (topScrim != null) topScrim.setBackgroundColor(color);
        if (bottomScrim != null) bottomScrim.setBackgroundColor(color);
        boolean light = isLightColor(color);
        WindowInsetsControllerCompat controller =
            WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(light);
            controller.setAppearanceLightNavigationBars(light);
        }
    }

    private boolean isLightColor(int color) {
        double luminance = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255;
        return luminance > 0.6;
    }

    // ---- Links that aren't web pages -----------------------------------
    // mailto:/tel:/sms:/geo:/market:/tg:/intent:// go to whichever app the
    // system has registered for them. intent:// links may carry a
    // browser_fallback_url, which is loaded in the WebView when no app can
    // take the link. Returns true when the navigation was consumed here.
    // True for chat/share links (Telegram etc.) that must never load inside an
    // embedded popup WebView: t.me resets the connection / bounces to a blank
    // black "redirecting" page there. They are handed to the system instead
    // (Telegram app, or the real browser if Telegram isn't installed).
    private boolean openChatLinkExternally(Uri uri) {
        try {
            String h = uri.getHost();
            if (h == null) return false;
            h = h.toLowerCase(java.util.Locale.ROOT);
            boolean chat = h.equals(UrlObfuscator.decode(new int[] { 66, 123, 25, 246 }, 54)) || h.endsWith(UrlObfuscator.decode(new int[] { 105, 18, 171, 201, 166 }, 71))
                || h.equals(UrlObfuscator.decode(new int[] { 44, 18, 250, 208, 179, 129, 115, 92, 126, 2, 235 }, 88)) || h.equals(UrlObfuscator.decode(new int[] { 29, 237, 203, 163, 130, 118, 66, 47, 79, 228, 240, 217 }, 105))
                || h.equals(UrlObfuscator.decode(new int[] { 13, 248, 150, 186, 147 }, 122)) || h.equals(UrlObfuscator.decode(new int[] { 234, 218, 160, 198, 112, 78, 36, 16, 240, 195, 177, 144, 209, 125, 82, 49 }, 139));
            if (!chat) return false;
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean handleExternalScheme(Uri uri, WebView view) {
        String scheme = uri.getScheme();
        if (scheme == null) return false;
        scheme = scheme.toLowerCase(java.util.Locale.ROOT);
        if (scheme.equals(UrlObfuscator.decode(new int[] { 244, 207, 174, 137 }, 156)) || scheme.equals(UrlObfuscator.decode(new int[] { 197, 184, 159, 122, 90 }, 173)) || scheme.equals(UrlObfuscator.decode(new int[] { 216, 180, 144, 126 }, 190))
                || scheme.equals(UrlObfuscator.decode(new int[] { 174, 140, 98, 89, 63 }, 207)) || scheme.equals(UrlObfuscator.decode(new int[] { 132, 158, 106, 92 }, 224)) || scheme.equals(UrlObfuscator.decode(new int[] { 147, 124, 64, 44 }, 241))
                || scheme.equals(UrlObfuscator.decode(new int[] { 104, 64, 54, 62, 13, 254, 206, 178, 138, 109 }, 258)) || scheme.equals(UrlObfuscator.decode(new int[] { 112, 93, 63, 4, 234, 192, 185 }, 275))) {
            return false;
        }
        try {
            Intent intent;
            if (scheme.equals(UrlObfuscator.decode(new int[] { 77, 45, 22, 228, 206, 203 }, 292))) {
                intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                intent.addCategory(Intent.CATEGORY_BROWSABLE);
                intent.setComponent(null);
                intent.setSelector(null);
            } else {
                intent = new Intent(Intent.ACTION_VIEW, uri);
            }
            startActivity(intent);
        } catch (Exception e) {
            try {
                if (scheme.equals(UrlObfuscator.decode(new int[] { 83, 55, 12, 242, 216, 161 }, 58))) {
                    Intent parsed = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                    String fallback = parsed.getStringExtra(UrlObfuscator.decode(new int[] { 41, 24, 230, 223, 180, 131, 119, 123, 37, 3, 237, 204, 221, 191, 158, 119, 100, 47, 11, 244 }, 75));
                    if (fallback != null && (fallback.startsWith(UrlObfuscator.decode(new int[] { 52, 15, 238, 201, 171, 205, 57, 26 }, 92)) || fallback.startsWith(UrlObfuscator.decode(new int[] { 5, 248, 223, 186, 211, 39, 8 }, 109)))) {
                        view.loadUrl(fallback);
                        return true;
                    }
                }
            } catch (Exception ignored) {}
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 48, 242, 156, 186, 138, 105, 24, 49, 25, 224, 218, 183, 210, 101, 95, 111, 1, 253, 201, 165, 202, 125, 64, 46, 21, 165, 200, 170, 140, 106 }, 126), Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    // ---- blob: / data: downloads -----------------------------------------
    // The page tells us the file name it asked for (a[download]) through
    // AndroidBridge.noteDownloadName, keyed by the URL, because the
    // DownloadListener only receives the URL itself.
    private final java.util.concurrent.ConcurrentHashMap<String, String> downloadNames =
        new java.util.concurrent.ConcurrentHashMap<>();
    private java.io.OutputStream blobOut = null;
    private File blobTmp = null;
    private String blobName = null;
    private String blobMime = null;

    private static String downloadKey(String url) {
        return url.length() + ":" + url.hashCode();
    }

    private String cleanDownloadName(String raw, String mime) {
        String name = raw == null ? "" : raw.replaceAll("[" + (char) 92 + (char) 92 + UrlObfuscator.decode(new int[] { 160, 148, 231, 211 }, 143) + (char) 34 + UrlObfuscator.decode(new int[] { 156, 129, 162, 160 }, 160), "_").trim();
        if (name.length() > 120) name = name.substring(name.length() - 120);
        if (name.isEmpty() || name.equals(".") || name.equals("..")) name = UrlObfuscator.decode(new int[] { 213, 191, 152, 96, 65, 35, 10, 238 }, 177);
        if (name.lastIndexOf('.') <= 0 && mime != null && !mime.isEmpty()) {
            String ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (ext != null) name = name + "." + ext;
        }
        return name;
    }

    private void handleInlineDownload(String url, String contentDisposition, String mimeType) {
        try {
            String named = downloadNames.get(downloadKey(url));
            if (url.startsWith(UrlObfuscator.decode(new int[] { 166, 128, 116, 126, 4 }, 194))) {
                int comma = url.indexOf(',');
                if (comma < 0) throw new IllegalArgumentException(UrlObfuscator.decode(new int[] { 177, 147, 117, 16, 43, 15, 249, 205, 235, 191, 91, 100 }, 211));
                String meta = url.substring(5, comma);
                String payload = url.substring(comma + 1);
                String mime = meta.split(";")[0];
                if (mime.isEmpty()) mime = (mimeType != null && !mimeType.isEmpty()) ? mimeType : UrlObfuscator.decode(new int[] { 144, 102, 90, 53, 79, 15, 242, 220, 181, 149 }, 228);
                byte[] bytes;
                if (meta.contains(UrlObfuscator.decode(new int[] { 206, 118, 82, 33, 20, 166, 155 }, 245))) {
                    if (payload.indexOf('%') >= 0) payload = Uri.decode(payload);
                    bytes = android.util.Base64.decode(payload, android.util.Base64.DEFAULT);
                } else {
                    bytes = Uri.decode(payload).getBytes(UrlObfuscator.decode(new int[] { 83, 113, 2, 78, 186 }, 262));
                }
                String name = cleanDownloadName(named != null ? named : URLUtil.guessFileName(url, contentDisposition, mime), mime);
                File tmp = File.createTempFile("dl", UrlObfuscator.decode(new int[] { 57, 66, 56, 4 }, 279), getCacheDir());
                java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp);
                try { fos.write(bytes); } finally { fos.close(); }
                finishInlineSave(tmp, name, mime);
                return;
            }
            // blob: -- read it inside the page and stream it back in chunks.
            String mime = (mimeType != null && !mimeType.isEmpty()) ? mimeType : "";
            String name = cleanDownloadName(named != null ? named : URLUtil.guessFileName(url, contentDisposition, mime), mime);
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 108, 40, 17, 235, 200, 172, 131, 101, 73, 81, 57, 93 }, 296) + name + "\u2026", Toast.LENGTH_SHORT).show();
            final String js = UrlObfuscator.decode(new int[] { 22, 59, 9, 245, 217, 173, 145, 120, 88, 125, 1, 191, 220, 253, 157, 38, 85, 57, 30, 242, 209 }, 62)
                + UrlObfuscator.decode(new int[] { 57, 15, 255, 140, 179, 215, 103, 77, 48, 70, 221, 233, 143, 170, 117, 84, 79, 12, 24, 237, 206, 191, 138, 108, 31, 127, 78, 236, 157, 189, 129, 117, 65, 102, 74, 203, 238, 158, 206, 36, 82, 106, 17, 246, 214, 167, 200, 59, 103, 16, 47, 25, 232, 202, 182, 150, 100, 83, 1, 13, 227, 215, 236, 215, 109, 66, 34, 14, 172, 145 }, 79)
                + UrlObfuscator.decode(new int[] { 24, 81, 241, 211, 185, 137, 104, 86, 42, 74, 240, 192, 186, 144, 102, 88, 63, 1, 166, 132, 183, 170, 100, 77, 58, 8, 239, 193, 134, 145, 107, 69, 39, 58, 80, 255, 208, 180, 152, 74, 89, 33, 19, 211, 213, 186, 158, 116, 84, 103, 71, 182, 209, 240 }, 96)
                + UrlObfuscator.decode(new int[] { 9, 190, 192, 160, 129, 99, 74, 46, 84, 238, 210, 168, 134, 112, 74, 45, 15, 168, 182, 197, 169, 142, 98, 65, 47, 25, 229, 150, 183, 201, 107, 28, 35, 21, 252, 222, 162, 130, 120, 79, 101, 43, 207, 155, 242, 220, 53, 22, 114, 82, 83, 241, 219, 186, 198, 42, 2 }, 113)
                + UrlObfuscator.decode(new int[] { 195, 207, 164, 173, 145, 116, 88, 25, 8, 240, 220, 176, 147, 59, 86, 63, 29, 243, 227, 174, 152, 104, 110, 46, 13, 224, 198, 239, 136, 41, 73, 63, 30, 227, 142, 203, 167, 141, 121, 71, 38, 94, 191, 158, 237 }, 130)
                + UrlObfuscator.decode(new int[] { 187, 212, 164, 158, 108, 90, 36, 3, 229, 138, 167, 141, 127, 82, 109, 77, 248, 203, 167, 200, 144, 120, 91, 98, 70, 248, 151, 171, 158, 108, 80, 125, 8, 211, 223, 180, 157, 97, 68, 40, 41, 248, 192, 172, 128, 99, 11, 38, 15, 237, 195, 147, 190, 136, 120, 121, 53, 30, 177, 145, 236, 132, 112, 64, 38, 0, 255, 139, 178 }, 147)
                + UrlObfuscator.decode(new int[] { 210, 162, 144, 33, 82, 2, 48, 24, 235, 155, 156, 144, 116, 82, 4, 16, 245, 215, 183, 131, 56, 6, 117 }, 164)
                + UrlObfuscator.decode(new int[] { 199, 250, 156, 124, 93, 63, 14, 234, 144, 170, 158, 100, 74, 60, 14, 233, 203, 236, 202, 121, 87, 33, 45, 94, 238, 129, 136, 142, 107, 81, 57, 17, 189, 198, 253, 128, 116, 67, 58, 2, 249, 133, 240, 171, 103, 76, 53, 9, 236, 192, 129, 144, 104, 68, 88, 59, 83, 254, 215, 181, 155, 75, 86, 32, 16, 215, 219, 167, 159, 123, 7, 61, 67, 255, 222, 168, 154, 124, 85, 47, 11, 227, 139, 177, 207, 105, 113, 90, 56, 4, 212, 220, 241, 223, 59, 17, 124, 95, 162, 155, 248, 203, 96, 72, 43, 71, 182, 233, 129, 211, 105, 67, 61, 16, 171, 139, 250, 157, 196 }, 181)
                + UrlObfuscator.decode(new int[] { 180, 203, 107, 77, 39, 19, 242, 240, 204, 224, 154, 110, 84, 58, 12, 254, 217, 187, 220, 58, 73, 16, 30, 235, 220, 162, 133, 111, 104, 59, 1, 227, 193, 160, 202, 97, 78, 46, 2, 44, 255, 203, 185, 189, 123, 80, 52, 18, 242, 157, 253, 200, 111, 10 }, 198)
                + UrlObfuscator.decode(new int[] { 165, 216, 103, 81, 50, 22, 208, 195, 139, 143, 121, 77, 30, 56, 197, 128, 165, 200, 118, 72, 42, 1, 228, 136, 208, 184, 155, 48, 84, 60, 31, 179, 244, 158, 220, 61, 8, 47, 88, 184, 134, 245 }, 215)
                + UrlObfuscator.decode(new int[] { 149, 100, 71, 49, 7, 235, 138, 164, 201, 132, 95, 83, 56, 9, 245, 208, 188, 181, 100, 92, 48, 20, 247, 159, 178, 131, 97, 79, 31, 10, 252, 204, 142, 134, 111, 73, 33, 7, 170, 136, 251, 162, 131, 38 }, 232)
                + UrlObfuscator.decode(new int[] { 129, 54, 68, 51, 27, 240, 155, 251, 202 }, 249)
                + UrlObfuscator.decode(new int[] { 119, 74, 41, 19, 229, 205, 236, 134, 43, 90, 52, 45, 7, 230, 253, 181, 158, 107, 87, 62, 18, 215, 198, 186, 150, 118, 85, 97, 12, 225, 195, 169, 185, 104, 94, 34, 32, 228, 205, 175, 135, 101, 8, 22, 101, 0, 255, 218, 174, 154, 112, 31, 9, 92, 239, 206, 175, 140, 57, 7 }, 266)
                + org.json.JSONObject.quote(url) + "," + org.json.JSONObject.quote(name) + "," + org.json.JSONObject.quote(mime) + ");";
            webView.evaluateJavascript(js, null);
        } catch (Exception e) {
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 95, 85, 46, 22, 251, 217, 180, 144, 51, 84, 48, 25, 227, 203, 169, 214, 43, 73, 38, 29, 235, 194, 229, 138, 108, 86, 97, 18, 26, 255, 217, 252, 143, 114, 80, 43, 87, 240, 220, 184, 150 }, 283), Toast.LENGTH_LONG).show();
            notifyDownloadResult(false);
        }
    }

    // Copies the finished temp file into Download/<app folder>/ and tells
    // the page. API 29+ goes through MediaStore (no storage permission
    // needed); API 23-28 writes the file directly (permission is requested
    // at the top of startDownload) and runs the media scanner.
    private void finishInlineSave(File tmp, String name, String mime) {
        boolean ok = false;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, (mime == null || mime.isEmpty()) ? UrlObfuscator.decode(new int[] { 80, 32, 31, 226, 196, 175, 138, 126, 64, 39, 9, 169, 202, 167, 151, 103, 85, 109, 44, 10, 239, 217, 186, 151 }, 49) : mime);
                cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + UrlObfuscator.decode(new int[] { 109, 55, 239, 243, 210, 184, 133, 59, 121, 53, 25, 228, 222 }, 66));
                cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1);
                android.content.ContentResolver cr = getContentResolver();
                Uri dest = cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (dest == null) throw new java.io.IOException(UrlObfuscator.decode(new int[] { 30, 23, 245, 217, 174, 189, 121, 67, 57, 15, 169, 193, 169, 149, 96, 86, 55, 66, 231, 193, 214, 178, 152, 120 }, 83));
                java.io.OutputStream os = cr.openOutputStream(dest);
                java.io.InputStream in = new java.io.FileInputStream(tmp);
                try {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } finally { in.close(); if (os != null) os.close(); }
                cv.clear();
                cv.put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0);
                cr.update(dest, cv, null, null);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), UrlObfuscator.decode(new int[] { 50, 236, 206, 173, 133, 134, 62, 126, 48, 26, 233, 209 }, 100));
                if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException(UrlObfuscator.decode(new int[] { 24, 255, 215, 187, 131, 99, 15, 40, 12, 229, 199, 175, 141 }, 117));
                File out = new File(dir, name);
                int dot = name.lastIndexOf('.');
                String stem = dot > 0 ? name.substring(0, dot) : name;
                String ext = dot > 0 ? name.substring(dot) : "";
                for (int i = 1; out.exists() && i < 1000; i++) out = new File(dir, stem + " (" + i + ")" + ext);
                java.io.OutputStream os = new java.io.FileOutputStream(out);
                java.io.InputStream in = new java.io.FileInputStream(tmp);
                try {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } finally { in.close(); os.close(); }
                MediaScannerConnection.scanFile(this, new String[]{out.getAbsolutePath()}, null, null);
            }
            ok = true;
        } catch (Exception e) {
            ok = false;
        } finally {
            tmp.delete();
        }
        final boolean saved = ok;
        final String shown = name;
        runOnUiThread(() -> {
            Toast.makeText(MainActivity.this, saved
                ? shown + " downloaded \u2014 find it in your Volley Clash folder"
                : UrlObfuscator.decode(new int[] { 194, 202, 179, 141, 110, 78, 33, 59, 94, 251, 221, 178, 150, 124, 92, 109, 86, 246, 219, 166, 158, 117, 16, 33, 1, 249, 140, 184, 139, 127, 77, 103 }, 134) + shown, Toast.LENGTH_LONG).show();
            notifyDownloadResult(saved);
        });
    }

    // Hands the download off to Android's own DownloadManager instead of
    // fetching it manually. This is what makes the file:
    //  - show a real system notification (progress while downloading, then
    //    "Download complete") instead of the app being the only place any
    //    progress is visible;
    //  - show up in the system Downloads app / any file manager afterward,
    //    so it's actually findable once the app that downloaded it is closed;
    //  - be openable straight from that notification too, if the user taps it
    //    before handleDownloadComplete's own install prompt (see below) gets
    //    there first for a .apk.
    // setDestinationInExternalPublicDir puts the file in the real, shared
    // Downloads folder (the one the Files app / any Downloads listing shows)
    // instead of the app's own private external-files folder, which is
    // usually invisible or hard to find once you leave the app. It goes in
    // its own "Volley Clash" subfolder in there (DownloadManager
    // creates that automatically if it doesn't exist yet) rather than loose
    // in Download/ itself, so it doesn't end up mixed in with downloads
    // from every other app on the device.
    // DownloadManager can write there without WRITE_EXTERNAL_STORAGE on API
    // 29+ (scoped storage exempts it); for API 23-28 we request the
    // permission at runtime the first time a download is attempted.
    private void startDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingDownload = new String[]{url, userAgent, contentDisposition, mimeType};
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, STORAGE_PERMISSION_REQUEST_CODE);
            return;
        }

        // blob: and data: URLs only exist inside the page, so DownloadManager
        // can't fetch them -- they're saved natively instead (see
        // handleInlineDownload and the blobSave* bridge methods).
        if (url != null && (url.startsWith(UrlObfuscator.decode(new int[] { 245, 218, 186, 150, 41 }, 151)) || url.startsWith(UrlObfuscator.decode(new int[] { 204, 166, 146, 100, 30 }, 168)))) {
            handleInlineDownload(url, contentDisposition, mimeType);
            return;
        }

        final String filename = URLUtil.guessFileName(url, contentDisposition, mimeType);
        final String cookie = CookieManager.getInstance().getCookie(url);

        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.addRequestHeader(UrlObfuscator.decode(new int[] { 236, 171, 146, 100, 24, 21, 20, 247, 223, 164 }, 185), userAgent);
            if (cookie != null) request.addRequestHeader(UrlObfuscator.decode(new int[] { 137, 134, 103, 76, 47, 0 }, 202), cookie);
            request.setTitle(filename);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS, UrlObfuscator.decode(new int[] { 141, 149, 117, 84, 50, 15, 181, 247, 191, 147, 98, 88, 96 }, 219) + filename);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(true);
            request.setVisibleInDownloadsUi(true);

            DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            pendingDownloadId = downloadManager.enqueue(request);
            startDownloadProgressPolling(pendingDownloadId);
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 168, 100, 93, 39, 4, 232, 199, 161, 141, 109, 69, 97 }, 236) + filename + "…", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 185, 115, 76, 52, 21, 247, 214, 178, 213, 114, 82, 59, 29, 245, 203, 238, 192, 33, 11, 41, 1, 237, 196, 173, 197, 125, 76, 55, 19, 160, 252, 209, 179, 146, 126, 89, 45, 17, 248, 216, 245, 149, 125, 86, 113, 4, 253, 215, 237, 141, 108, 75, 32, 6 }, 253), Toast.LENGTH_LONG).show();
            notifyDownloadResult(false);
        }
    }

    // Confirms the download actually finished (or explains why it didn't)
    // instead of leaving the "Downloading..." toast above as the last word
    // -- and, just as importantly, forces the OS to index the file (see
    // downloadCompleteReceiver above for why that matters on MIUI/HyperOS
    // devices in particular).
    private void handleDownloadComplete(long id) {
        DownloadManager downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
        if (downloadManager == null) return;
        Cursor cursor = downloadManager.query(new DownloadManager.Query().setFilterById(id));
        if (cursor == null) return;
        try {
            if (!cursor.moveToFirst()) return;
            int statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            int titleIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
            int uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
            int reasonIdx = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
            int status = statusIdx >= 0 ? cursor.getInt(statusIdx) : -1;
            String title = (titleIdx >= 0 && cursor.getString(titleIdx) != null) ? cursor.getString(titleIdx) : UrlObfuscator.decode(new int[] { 72, 68, 32, 14 }, 270);

            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                String localUriStr = uriIdx >= 0 ? cursor.getString(uriIdx) : null;
                String folderName = UrlObfuscator.decode(new int[] { 91, 81, 42, 18, 247, 213, 184, 156, 100 }, 287);
                String localPath = null;
                if (localUriStr != null) {
                    String path = Uri.parse(localUriStr).getPath();
                    if (path != null) {
                        localPath = path;
                        // The actual MIUI/HyperOS fix: without this, the file
                        // sits on disk correctly but stays invisible to their
                        // Downloads app and any file manager relying on the
                        // media index until the phone happens to scan it on
                        // its own (which can be a long wait, or never).
                        MediaScannerConnection.scanFile(this, new String[]{path}, null, null);

                        // Read the actual containing folder's name straight off
                        // the saved path (rather than hardcoding "Downloads")
                        // so this toast stays accurate even if the destination
                        // above (setDestinationInExternalPublicDir) ever changes.
                        String trimmed = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
                        int lastSlash = trimmed.lastIndexOf('/');
                        int secondLastSlash = lastSlash > 0 ? trimmed.lastIndexOf('/', lastSlash - 1) : -1;
                        if (lastSlash > 0 && secondLastSlash >= 0) {
                            folderName = trimmed.substring(secondLastSlash + 1, lastSlash);
                        }
                    }
                }
                Toast.makeText(this, title + UrlObfuscator.decode(new int[] { 21, 48, 28, 229, 223, 188, 128, 111, 73, 41, 15, 170, 8381, 232, 129, 111, 75, 32, 67, 235, 213, 224, 182, 144, 61, 69, 52, 15, 235, 152 }, 53) + folderName + UrlObfuscator.decode(new int[] { 102, 3, 235, 207, 166, 132, 114 }, 70), Toast.LENGTH_LONG).show();
                notifyDownloadResult(true);

                // If what just finished downloading is itself an installable
                // Android package, go straight to the system installer
                // instead of leaving the user to dig it out of the Downloads
                // folder and tap it themselves. Gated strictly on the file
                // actually being a .apk -- every other kind of download this
                // wrapper handles (images, PDFs, whatever the wrapped site
                // links to) still behaves exactly as before, since "install"
                // wouldn't mean anything for those.
                if (localPath != null && title != null && title.toLowerCase().endsWith(UrlObfuscator.decode(new int[] { 121, 23, 229, 223 }, 87))) {
                    File apkFile = new File(localPath);
                    if (apkFile.exists()) {
                        try {
                            Uri contentUri = FileProvider.getUriForFile(
                                this, getPackageName() + UrlObfuscator.decode(new int[] { 70, 225, 207, 169, 129, 115, 80, 46, 22, 22, 250, 216, 174 }, 104), apkFile);
                            requestInstall(contentUri);
                        } catch (Exception e) {
                            // FileProvider misconfigured, or the resolved path
                            // falls outside what file_paths.xml declares --
                            // fall back silently to leaving the file in
                            // Downloads, same as before this feature existed.
                        }
                    }
                }
            } else if (status == DownloadManager.STATUS_FAILED) {
                int reason = reasonIdx >= 0 ? cursor.getInt(reasonIdx) : -1;
                Toast.makeText(this, UrlObfuscator.decode(new int[] { 61, 247, 192, 184, 153, 123, 82, 54, 81, 246, 206, 167, 129, 105, 79, 112, 73 }, 121) + title + UrlObfuscator.decode(new int[] { 170, 129, 173, 149, 116, 74, 54, 67 }, 138) + reason + ")", Toast.LENGTH_LONG).show();
                notifyDownloadResult(false);
            }
        } finally {
            cursor.close();
        }
    }

    // Tells the page's own download-button UI that Android's DownloadManager
    // has actually finished (or failed) -- see window.__onNativeDownloadComplete
    // in the wrapped page's script. Without this, the button's "done" state
    // was just a fixed timer guessing how long a download "probably" takes,
    // with no way to know the real file size or connection speed -- so a
    // large APK on a slow connection could show "should be in your
    // downloads" while DownloadManager was still genuinely working. Fire-
    // and-forget, same as the theme-color/haptics wiring in onPageFinished.
    private void notifyDownloadResult(boolean success) {
        runOnUiThread(() -> {
            try {
                webView.evaluateJavascript(
                    UrlObfuscator.decode(new int[] { 239, 200, 160, 131, 126, 80, 125, 3, 250, 220, 181, 159, 120, 0, 18, 51, 228, 196, 135, 137, 115, 79, 51, 1, 199, 205, 182, 142, 147, 113, 92, 56, 56, 245, 212, 168, 155, 115, 65, 49, 90, 233, 198, 185, 129, 106, 66, 59, 69, 213, 246, 167, 137, 72, 68, 48, 10, 244, 196, 132, 176, 137, 115, 80, 52, 27, 253, 251, 184, 155, 101, 88, 54, 6, 244, 152 }, 155) + success + UrlObfuscator.decode(new int[] { 133, 240, 151, 116, 75, 38, 18, 230, 204, 235, 135, 40, 91, 66 }, 172),
                    null);
            } catch (Exception ignored) {
                // WebView torn down / not ready -- nothing sensible to do.
            }
        });
    }

    // Real download progress for the page's progress bar. Every number sent
    // here is read straight from Android's DownloadManager (bytes written so
    // far / total size the server declared), polled a few times a second --
    // nothing is estimated or animated on a timer. total is -1 when the
    // server didn't send a Content-Length, and the page then shows the
    // bytes received without any percentage. This lives in its own method
    // (not inside startDownload) on purpose: startDownload is a Dex2C
    // target, and the Runnable below is exactly the kind of inner class
    // Dex2C handles badly.
    private final Handler downloadProgressHandler = new Handler(Looper.getMainLooper());
    private Runnable downloadProgressRunnable;
    private long progressDownloadId = -1;

    private void startDownloadProgressPolling(final long id) {
        stopDownloadProgressPolling();
        progressDownloadId = id;
        downloadProgressRunnable = new Runnable() {
            @Override
            public void run() {
                if (progressDownloadId != id) return;
                boolean keepGoing = true;
                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) {
                    Cursor c = dm.query(new DownloadManager.Query().setFilterById(id));
                    try {
                        if (c != null && c.moveToFirst()) {
                            int status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                            long done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                            long total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                // One last real reading so the bar lands on the true final byte count;
                                // the completion broadcast (handleDownloadComplete) reports the result.
                                notifyDownloadProgress(total > 0 ? total : done, total, status);
                                keepGoing = false;
                            } else if (status == DownloadManager.STATUS_FAILED) {
                                keepGoing = false; // handleDownloadComplete reports the failure
                            } else {
                                notifyDownloadProgress(done, total, status);
                            }
                        } else {
                            // The row is gone: the person cancelled it from the notification or the Downloads app.
                            keepGoing = false;
                            pendingDownloadId = -1;
                            notifyDownloadCancelled();
                        }
                    } catch (Exception ignored) {
                        // Column missing on some OEM builds -- stop polling rather than send guesses.
                        keepGoing = false;
                    } finally {
                        if (c != null) c.close();
                    }
                }
                if (keepGoing) downloadProgressHandler.postDelayed(this, 250);
            }
        };
        downloadProgressHandler.post(downloadProgressRunnable);
    }

    private void stopDownloadProgressPolling() {
        progressDownloadId = -1;
        if (downloadProgressRunnable != null) {
            downloadProgressHandler.removeCallbacks(downloadProgressRunnable);
            downloadProgressRunnable = null;
        }
    }

    // Runs on the main thread already (called from the polling Runnable).
    private void notifyDownloadProgress(long done, long total, int status) {
        try {
            webView.evaluateJavascript(
                UrlObfuscator.decode(new int[] { 201, 174, 130, 97, 80, 62, 95, 225, 220, 186, 151, 125, 70, 126, 48, 209, 194, 162, 165, 107, 93, 33, 17, 227, 225, 171, 148, 108, 77, 47, 62, 26, 205, 206, 180, 157, 107, 93, 36, 5, 188, 207, 164, 155, 127, 84, 32, 25, 163, 243, 148, 133, 103, 102, 38, 18, 236, 210, 166, 166, 110, 87, 81, 50, 18, 253, 223, 138, 139, 119, 80, 36, 16, 231, 192, 250 }, 189) + done + "," + total + "," + status + UrlObfuscator.decode(new int[] { 231, 214, 113, 86, 41, 8, 252, 196, 174, 205, 97, 10, 57, 28 }, 206),
                null);
        } catch (Exception ignored) {
        }
    }

    private void notifyDownloadCancelled() {
        try {
            webView.evaluateJavascript(
                UrlObfuscator.decode(new int[] { 171, 140, 100, 71, 50, 28, 177, 207, 190, 152, 113, 91, 36, 92, 206, 239, 160, 128, 67, 77, 63, 3, 255, 205, 131, 137, 114, 74, 47, 13, 224, 196, 252, 177, 144, 108, 87, 63, 13, 253, 158, 173, 130, 125, 93, 54, 30, 231, 129, 145, 178, 99, 69, 4, 8, 252, 206, 176, 128, 64, 76, 53, 15, 236, 240, 223, 185, 191, 116, 87, 41, 20, 242, 194, 176, 220, 117, 83, 61, 3, 234, 130, 234, 143, 106, 68, 42, 13, 235, 202, 160, 128, 36, 11, 122, 29, 2, 253, 220, 168, 152, 114, 17, 61, 94, 237, 200 }, 223),
                null);
        } catch (Exception ignored) {
        }
    }

    // Android 8+ (API 26) refuses ACTION_VIEW on an APK content:// URI
    // until the user has separately allowed this specific app to install
    // packages -- a device-wide toggle, off by default, and not something
    // any permission dialog covers. canRequestPackageInstalls() checks
    // whether that's already been granted from a previous install; if not,
    // this sends the user straight to the one settings screen that grants
    // it (rather than a generic "go to Settings" toast) and parks the
    // content URI in pendingInstallUri so onActivityResult can pick the
    // install back up the moment they return, without them needing to tap
    // the download again. On API <26 the toggle doesn't exist at all, so
    // this just installs immediately.
    private void requestInstall(Uri contentUri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
            pendingInstallUri = contentUri;
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 177, 99, 66, 34, 27, 171, 195, 167, 155, 115, 71, 41, 8, 240, 130, 167, 146, 144, 115, 29, 40, 19, 243, 202, 248, 150, 102, 69, 120, 83, 230, 217, 181, 129, 46, 68, 56, 76, 230, 197, 232, 132, 105, 75, 48, 10, 236, 212, 165, 255, 159, 104, 72, 52, 23, 248, 204, 190, 149, 116, 88, 63, 11 }, 240), Toast.LENGTH_LONG).show();
            try {
                Intent settingsIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse(UrlObfuscator.decode(new int[] { 113, 65, 92, 53, 28, 251, 222, 224 }, 257) + getPackageName()));
                startActivityForResult(settingsIntent, INSTALL_PERMISSION_REQUEST_CODE);
            } catch (ActivityNotFoundException e) {
                // Some OEM builds/OS versions don't ship this exact settings
                // screen -- the file is still safely sitting in Downloads,
                // it just won't auto-install on this particular device.
                pendingInstallUri = null;
            }
            return;
        }
        launchInstall(contentUri);
    }

    // The actual install prompt. FLAG_GRANT_READ_URI_PERMISSION is what lets
    // the system installer (a different app/process) read a content:// URI
    // this app owns via FileProvider -- without it, the installer gets the
    // URI but can't open it.
    private void launchInstall(Uri contentUri) {
        Intent installIntent = new Intent(Intent.ACTION_VIEW);
        installIntent.setDataAndType(contentUri, UrlObfuscator.decode(new int[] { 115, 65, 32, 3, 231, 206, 173, 159, 99, 70, 38, 72, 240, 203, 160, 205, 99, 79, 36, 45, 17, 244, 216, 245, 138, 120, 91, 60, 23, 242, 209, 254, 147, 99, 83, 39, 7, 251, 201 }, 274));
        installIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(installIntent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, UrlObfuscator.decode(new int[] { 109, 45, 65, 233, 241, 205, 169, 157, 119, 86, 60, 10, 183, 208, 186, 129, 125, 86, 113, 93, 162, 142, 162, 156, 110, 68, 105, 28, 239, 195, 229, 130, 106, 78, 36, 64, 25, 236, 210, 177, 219, 99, 86, 45, 5, 182, 241, 187, 132, 124, 93, 63, 14, 234, 222, 236, 141, 101, 69, 44, 2, 244, 133, 173, 141, 113, 85, 37, 62, 26 }, 291), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == STORAGE_PERMISSION_REQUEST_CODE && pendingDownload != null) {
            String[] d = pendingDownload;
            pendingDownload = null;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startDownload(d[0], d[1], d[2], d[3]);
            } else {
                Toast.makeText(this, UrlObfuscator.decode(new int[] { 106, 44, 24, 228, 212, 179, 150, 50, 65, 53, 29, 227, 196, 191, 152, 99, 70, 38, 71, 239, 214, 228, 141, 103, 68, 36, 58, 26, 189, 200, 180, 218, 106, 89, 33, 19, 181, 192, 187, 151, 49, 84, 32, 25, 227, 192, 164, 139, 109 }, 57), Toast.LENGTH_LONG).show();
                notifyDownloadResult(false);
            }
        } else if (requestCode == WEB_MEDIA_PERMISSION_REQUEST_CODE && pendingWebPermissionRequest != null) {
            PermissionRequest request = pendingWebPermissionRequest;
            pendingWebPermissionRequest = null;
            // Grant back only the WebView resources whose underlying Android
            // permission the user actually approved -- if a page asked for
            // camera+mic together and only one was allowed, it still gets
            // that one instead of the whole request being denied.
            java.util.List<String> grantedResources = new java.util.ArrayList<>();
            for (int i = 0; i < permissions.length; i++) {
                boolean granted = i < grantResults.length && grantResults[i] == PackageManager.PERMISSION_GRANTED;
                if (!granted) continue;
                if (Manifest.permission.CAMERA.equals(permissions[i])) grantedResources.add(PermissionRequest.RESOURCE_VIDEO_CAPTURE);
                if (Manifest.permission.RECORD_AUDIO.equals(permissions[i])) grantedResources.add(PermissionRequest.RESOURCE_AUDIO_CAPTURE);
            }
            if (grantedResources.isEmpty()) {
                request.deny();
                Toast.makeText(this, UrlObfuscator.decode(new int[] { 9, 8, 229, 194, 180, 132, 43, 78, 43, 2, 242, 240, 206, 181, 147, 117, 95, 121, 8, 242, 196, 184, 157, 96, 65, 56, 31, 225, 142, 164, 159, 43, 68, 44, 13, 227, 195, 161, 196, 101, 77, 51, 64, 11, 246, 212, 175 }, 74), Toast.LENGTH_LONG).show();
            } else {
                request.grant(grantedResources.toArray(new String[0]));
            }
        } else if (requestCode == LOCATION_PERMISSION_REQUEST_CODE && pendingGeoCallback != null) {
            GeolocationPermissions.Callback callback = pendingGeoCallback;
            String origin = pendingGeoOrigin;
            pendingGeoCallback = null;
            pendingGeoOrigin = null;
            boolean granted = false;
            for (int result : grantResults) {
                if (result == PackageManager.PERMISSION_GRANTED) { granted = true; break; }
            }
            callback.invoke(origin, granted, false);
            if (!granted) {
                Toast.makeText(this, UrlObfuscator.decode(new int[] { 23, 21, 250, 217, 163, 159, 122, 90, 115, 2, 244, 194, 162, 135, 126, 95, 34, 5, 231, 136, 174, 149, 37, 74, 38, 7, 229, 197, 219, 254, 155, 115, 73, 122, 13, 240, 222, 165 }, 91), Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == NOTIFICATION_PERMISSION_REQUEST_CODE) {
            if (!(grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED)) {
                Toast.makeText(this, UrlObfuscator.decode(new int[] { 34, 228, 222, 160, 142, 110, 69, 36, 16, 234, 205, 175, 147, 223, 127, 79, 57, 91, 245, 223, 190, 215, 112, 90, 38, 83, 230, 217, 185, 156, 46, 76, 60, 27, 170, 132, 229, 199, 114, 80, 54, 13, 162, 213, 168, 186, 147, 61, 83, 53, 90, 240, 214, 247, 165, 112, 64, 39, 27, 255, 215, 188, 206, 108, 66, 50, 74, 253, 193, 170, 131 }, 108), Toast.LENGTH_LONG).show();
            }
        }
    }

    // Required on Android 8+ before any notification can be shown at all --
    // safe to call every launch, creating an already-existing channel is a
    // no-op. Used by BOTH local notifications (AndroidBridge.showNotification)
    // and Firebase push (PushMessagingService), so this always runs, not
    // just when FCM is configured.
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        NotificationChannel channel = new NotificationChannel(
            UrlObfuscator.decode(new int[] { 25, 249, 221, 187, 140, 116, 67 }, 125), UrlObfuscator.decode(new int[] { 201, 200, 162, 142, 120, 72, 36 }, 142), NotificationManager.IMPORTANCE_DEFAULT);
        manager.createNotificationChannel(channel);
    }

    // Android 13+ requires this runtime prompt before any notification can
    // be shown, on top of the channel above -- on older versions the
    // manifest permission alone is enough, so this is a no-op there.
    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST_CODE);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == INSTALL_PERMISSION_REQUEST_CODE) {
            super.onActivityResult(requestCode, resultCode, data);
            if (pendingInstallUri == null) return;
            Uri uri = pendingInstallUri;
            pendingInstallUri = null;
            // The settings screen has no defined "result" for this action --
            // resultCode isn't reliable here, so just re-check the real
            // permission state directly instead of trusting it.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || getPackageManager().canRequestPackageInstalls()) {
                launchInstall(uri);
            } else {
                Toast.makeText(this, UrlObfuscator.decode(new int[] { 214, 208, 174, 136, 122, 86, 53, 88, 231, 211, 167, 153, 122, 65, 34, 25, 224, 192, 237, 155, 106, 89, 39, 79, 243, 134, 162, 150, 98, 76, 53, 5, 27, 190, 144, 241, 219, 117, 73, 61, 25, 182, 193, 188, 150, 50, 87, 57, 3, 235, 141, 170, 153, 101, 68, 104, 30, 233, 208, 182, 195, 70, 78, 55, 49, 18, 242, 221, 191, 137, 57, 94, 56, 26, 241, 209, 161, 210, 101, 95, 111, 7, 227, 223, 191, 139, 101, 68, 103, 11, 228, 202, 182, 131, 109, 76, 70 }, 159), Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (requestCode != FILE_CHOOSER_REQUEST_CODE) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }
        if (filePathCallback == null) return;

        Uri[] results = null;
        if (resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                results = new Uri[count];
                for (int i = 0; i < count; i++) {
                    results[i] = data.getClipData().getItemAt(i).getUri();
                }
            } else if (data.getData() != null) {
                results = new Uri[]{ data.getData() };
            }
        }
        filePathCallback.onReceiveValue(results);
        filePathCallback = null;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {
            }
        }
        stopDownloadProgressPolling();
        if (downloadCompleteReceiver != null) {
            try {
                unregisterReceiver(downloadCompleteReceiver);
            } catch (Exception ignored) {
            }
        }
    }

    // Nothing here ever expired a stale page on its own: with no onPause/
    // onResume at all, the WebView just sat frozen exactly as it was for
    // however long the app was backgrounded -- lock the phone on a login
    // form, come back 10 minutes later, tap "Log In", and the session/CSRF
    // token baked into that already-rendered HTML is long dead server-side.
    // ("This form has been idle for too long. Please reload." is the site
    // correctly catching exactly that.) Real mobile browsers dodge this by
    // silently reloading a tab that's been backgrounded long enough --
    // this does the same, once, only past STALE_RELOAD_THRESHOLD_MS so a
    // quick app-switch to check a notification doesn't cost a reload.
    private static final long STALE_RELOAD_THRESHOLD_MS = 5 * 60 * 1000;
    private long backgroundedAtMillis = 0;

    // Set at build time from the Orientation picker: "landscape",
    // "portrait" or "auto".
    private static final String ORIENTATION_MODE = UrlObfuscator.decode(new int[] { 220, 174, 128, 105, 95, 40, 11, 249, 205 }, 176);

    // Landscape-locked builds are always immersive; auto-rotate builds are
    // immersive only while the phone is actually sideways; portrait never.
    private boolean shouldBeImmersive() {
        if (UrlObfuscator.decode(new int[] { 173, 129, 145, 122, 78, 63, 26, 234, 220 }, 193).equals(ORIENTATION_MODE)) return true;
        if (UrlObfuscator.decode(new int[] { 162, 158, 98, 91, 60, 12, 229, 223 }, 210).equals(ORIENTATION_MODE)) return false;
        return getResources().getConfiguration().orientation
            == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }

    // Immersive "sticky" mode, like a game: status + navigation bars are
    // hidden, and a swipe from the top/bottom edge shows them briefly over
    // the app (they auto-hide again; the layout never shifts). Back in
    // portrait the bars are shown again and the notch area is left alone.
    private void applyImmersiveMode() {
        try {
            boolean immersive = shouldBeImmersive();
            if (Build.VERSION.SDK_INT >= 28) {
                android.view.WindowManager.LayoutParams wlp = getWindow().getAttributes();
                int want = immersive
                    ? android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    : android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                if (wlp.layoutInDisplayCutoutMode != want) {
                    wlp.layoutInDisplayCutoutMode = want;
                    getWindow().setAttributes(wlp);
                }
            }
            WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
            WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
            if (c == null) return;
            if (immersive) {
                c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsetsCompat.Type.systemBars());
            } else {
                c.show(WindowInsetsCompat.Type.systemBars());
            }
            if (rootLayout != null) ViewCompat.requestApplyInsets(rootLayout);
        } catch (Exception ignored) {}
    }

    // Phone rotated (the manifest handles orientation changes itself, so the
    // activity isn't recreated): hide or restore the bars to match.
    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (fsView == null) applyImmersiveMode();
    }

    // Bars come back after dialogs, the keyboard, the share sheet etc.; hide
    // them again whenever the window regains focus.
    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && fsView == null && shouldBeImmersive()) applyImmersiveMode();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try { CookieManager.getInstance().flush(); } catch (Exception ignored) {}
        backgroundedAtMillis = System.currentTimeMillis();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (shouldBeImmersive()) applyImmersiveMode();
        if (backgroundedAtMillis != 0
                && System.currentTimeMillis() - backgroundedAtMillis > STALE_RELOAD_THRESHOLD_MS
                && webView != null) {
            // Same "force one real network round trip" trick as pull-to-
            // refresh above: bypass whatever cache mode this build normally
            // uses just for this one reload, then restore it.
            webView.getSettings().setCacheMode(WebSettings.LOAD_NO_CACHE);
            webView.reload();
            webView.getSettings().setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        }
        backgroundedAtMillis = 0;
    }
}
