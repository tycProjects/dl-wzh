package com.example.merge;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.database.Cursor;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import android.widget.Toast;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private static final int PICK_LIB = 701;
    private static final int CREATE_PATCHED_COPY = 702;
    private static final int CREATE_LIBRARY_COPY = 703;
    private static final int MAX_PATCH_SOURCE = 150 * 1024 * 1024;
    private static final String STORAGE_AUTHORITY = "com.android.externalstorage.documents";
    private WebView webView;
    private Uri selectedLibraryUri;
    private byte[] pendingPatchedBytes;
    private boolean pendingOriginalCopy = false;
    private String pendingOutputName = "JM2K_patched_library.so";
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF12274E);
        getWindow().setNavigationBarColor(0xFF030814);
        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.setBackgroundColor(0xFF030814);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new Bridge(), "Android");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }
    private class Bridge {
        @JavascriptInterface public void chooseLibrary() { runOnUiThread(() -> openPicker()); }
        @JavascriptInterface public void saveLibraryCopy() {
            Uri source = selectedLibraryUri;
            if (source == null) { runOnUiThread(() -> Toast.makeText(MainActivity.this, "Select a LIB first.", Toast.LENGTH_LONG).show()); return; }
            pendingOriginalCopy = true;
            pendingOutputName = "JM2K_" + getDisplayName(source).replaceAll("[^A-Za-z0-9._-]", "_").replaceAll("(?i)\\.so$", "") + "_copy.so";
            runOnUiThread(() -> {
                Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                create.addCategory(Intent.CATEGORY_OPENABLE);
                create.setType("application/octet-stream");
                create.putExtra(Intent.EXTRA_TITLE, pendingOutputName);
                startActivityForResult(create, CREATE_LIBRARY_COPY);
            });
        }
        @JavascriptInterface public void createPatchedCopy(String offsetText, String originalHex, String replacementHex) {
            try {
                Uri source = selectedLibraryUri;
                if (source == null) throw new Exception("Select a LIB first.");
                long offset = offsetText != null && offsetText.toLowerCase().startsWith("0x")
                    ? Long.parseLong(offsetText.substring(2), 16) : Long.parseLong(offsetText);
                byte[] original = parseHexBytes(originalHex), replacement = parseHexBytes(replacementHex);
                if (offset < 0 || original.length == 0 || original.length != replacement.length || original.length > 256)
                    throw new Exception("Invalid patch range or byte length.");
                byte[] sourceBytes;
                try (InputStream in = getContentResolver().openInputStream(source);
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    if (in == null) throw new Exception("Cannot open source LIB.");
                    byte[] buffer = new byte[32768]; int n;
                    while ((n = in.read(buffer)) != -1) {
                        if (out.size() + n > MAX_PATCH_SOURCE) throw new Exception("LIB exceeds 150 MiB safety limit.");
                        out.write(buffer, 0, n);
                    }
                    sourceBytes = out.toByteArray();
                }
                if (offset > sourceBytes.length || original.length > sourceBytes.length - offset)
                    throw new Exception("Patch address is outside the LIB file.");
                for (int i = 0; i < original.length; i++) {
                    if (sourceBytes[(int)offset + i] != original[i])
                        throw new Exception("Original bytes do not match at offset 0x" + Long.toHexString(offset) + ". No changes saved.");
                }
                System.arraycopy(replacement, 0, sourceBytes, (int)offset, replacement.length);
                pendingPatchedBytes = sourceBytes;
                pendingOutputName = "JM2K_" + getDisplayName(source).replaceAll("[^A-Za-z0-9._-]", "_").replaceAll("(?i)\\.so$", "") + "_patched.so";
                runOnUiThread(() -> {
                    Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    create.addCategory(Intent.CATEGORY_OPENABLE);
                    create.setType("application/octet-stream");
                    create.putExtra(Intent.EXTRA_TITLE, pendingOutputName);
                    startActivityForResult(create, CREATE_PATCHED_COPY);
                });
            } catch (Exception e) {
                String message = e.getMessage() == null ? "Patch failed." : e.getMessage();
                runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show());
            }
        }
    }
    private void openPicker() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            try { i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,
                DocumentsContract.buildDocumentUri(STORAGE_AUTHORITY, "primary:")); } catch(Exception ignored) {}
        }
        try { startActivityForResult(i, PICK_LIB); }
        catch(ActivityNotFoundException e) { Toast.makeText(this,"Android file picker is unavailable.",Toast.LENGTH_LONG).show(); }
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CREATE_LIBRARY_COPY) {
            Uri outputUri = (resultCode == RESULT_OK && data != null) ? data.getData() : null;
            if (outputUri != null && selectedLibraryUri != null) {
                try (InputStream in = getContentResolver().openInputStream(selectedLibraryUri);
                     OutputStream out = getContentResolver().openOutputStream(outputUri, "w")) {
                    if (in == null || out == null) throw new Exception("Cannot open source or destination.");
                    byte[] buffer = new byte[32768]; int n; long total = 0;
                    while ((n = in.read(buffer)) != -1) { total += n; if (total > 160L * 1024 * 1024) throw new Exception("LIB exceeds 160 MiB safety limit."); out.write(buffer, 0, n); }
                    out.flush();
                    Toast.makeText(this, "LIB copy saved. Original unchanged.", Toast.LENGTH_LONG).show();
                } catch (Exception e) { Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            }
            pendingOriginalCopy = false;
            return;
        }
        if (requestCode == CREATE_PATCHED_COPY) {
            Uri outputUri = (resultCode == RESULT_OK && data != null) ? data.getData() : null;
            if (outputUri != null && pendingPatchedBytes != null) {
                try (OutputStream out = getContentResolver().openOutputStream(outputUri, "w")) {
                    if (out == null) throw new Exception("Cannot create output file.");
                    out.write(pendingPatchedBytes); out.flush();
                    Toast.makeText(this, "Patched copy saved. Original LIB unchanged.", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
            pendingPatchedBytes = null;
            return;
        }
        if (requestCode != PICK_LIB || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        selectedLibraryUri = uri;
        try { getContentResolver().takePersistableUriPermission(uri, data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch(Exception ignored) {}
        String name = getDisplayName(uri);
        String report = LibReader.inspect(getContentResolver(), uri);
        String js = "showLibrary(" + JSONObject.quote(name) + "," + JSONObject.quote(report) + ");";
        webView.post(() -> webView.evaluateJavascript(js, null));
    }
    private static byte[] parseHexBytes(String hex) throws Exception {
        if (hex == null || hex.length() == 0 || (hex.length() & 1) != 0 || !hex.matches("(?i)[0-9a-f]+"))
            throw new Exception("HEX must contain complete byte pairs.");
        byte[] out = new byte[hex.length() / 2];
        for (int i = 0; i < out.length; i++) out[i] = (byte)Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        return out;
    }
    private String getDisplayName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                int col = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (col >= 0) return c.getString(col);
            }
        } catch (Exception ignored) {
        } finally { if (c != null) c.close(); }
        String last = uri.getLastPathSegment();
        return last == null ? "Selected library" : last;
    }
}
