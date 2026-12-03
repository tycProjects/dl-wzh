package com.studio.offline;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Exposed to pages loaded from the studio's own host as window.AndroidStudio.
 * Saves exports straight into the phone's gallery (Movies/Studio or Pictures/Studio).
 * Methods run on a background thread, so file writes happen off the UI thread.
 */
public class NativeBridge {

    /** Where exports are saved: /storage/emulated/0/DCIM/Facebook (visible in the gallery). */
    static final String SAVE_SUBDIR = "DCIM/Facebook";

    private static class Pending {
        OutputStream os;
        Uri uri;      // Android 10+ (MediaStore)
        File file;    // Android 7-9 (app folder, then scanned into the gallery)
        String mime;
    }

    private final MainActivity activity;
    private final Map<String, Pending> pending = new HashMap<>();

    NativeBridge(MainActivity activity) {
        this.activity = activity;
    }

    /** Starts a save into the gallery and returns a request id, or an empty string on failure. */
    @JavascriptInterface
    public String openGallerySave(String name, String mime) {
        try {
            String safeName = (name == null || name.isEmpty()) ? "studio.mp4" : name.replaceAll("[\\\/:*?\"<>|]", "_");
            String type = (mime == null || mime.isEmpty()) ? "video/mp4" : mime;
            Pending p = new Pending();
            p.mime = type;

            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver cr = activity.getContentResolver();
                ContentValues values = new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                values.put(MediaStore.MediaColumns.MIME_TYPE, type);
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, SAVE_SUBDIR);
                values.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri collection = type.startsWith("video")
                        ? MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        : MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
                p.uri = cr.insert(collection, values);
                if (p.uri == null) return "";
                p.os = cr.openOutputStream(p.uri, "w");
            } else {
                // Android 7-9: direct path, needs WRITE_EXTERNAL_STORAGE (requested at launch).
                File dir = new File(Environment.getExternalStorageDirectory(), SAVE_SUBDIR);
                if (!dir.exists() && !dir.mkdirs()) {
                    activity.toast("لا توجد صلاحية الكتابة في التخزين");
                    return "";
                }
                File target = new File(dir, safeName);
                for (int i = 1; target.exists(); i++) {
                    String base = safeName.replaceFirst("\\.[^.]+$", "");
                    String ext = safeName.contains(".") ? safeName.substring(safeName.lastIndexOf('.')) : "";
                    target = new File(dir, base + " (" + i + ")" + ext);
                }
                p.file = target;
                p.os = new FileOutputStream(p.file);
            }
            if (p.os == null) return "";

            String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            synchronized (this) {
                pending.put(id, p);
            }
            return id;
        } catch (Exception e) {
            return "";
        }
    }

    /** Appends one base64-encoded chunk to the file being saved. */
    @JavascriptInterface
    public boolean writeChunk(String id, String base64) {
        Pending p;
        synchronized (this) {
            p = pending.get(id);
        }
        if (p == null || p.os == null) return false;
        try {
            p.os.write(Base64.decode(base64, Base64.DEFAULT));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Finishes the save: makes the file visible in the gallery. */
    @JavascriptInterface
    public boolean closeSave(String id) {
        Pending p;
        synchronized (this) {
            p = pending.remove(id);
        }
        if (p == null) return false;
        try {
            p.os.flush();
            p.os.close();
            if (p.uri != null) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                activity.getContentResolver().update(p.uri, done, null, null);
            }
            if (p.file != null) {
                MediaScannerConnection.scanFile(activity,
                        new String[]{p.file.getAbsolutePath()}, new String[]{p.mime}, null);
            }
            activity.toast("تم الحفظ في DCIM/Facebook");
            return true;
        } catch (Exception e) {
            if (p.uri != null) {
                try {
                    activity.getContentResolver().delete(p.uri, null, null);
                } catch (Exception ignored) {
                }
            }
            activity.toast("تعذّر حفظ الفيديو في المعرض");
            return false;
        }
    }

    /** Used by the offline page's retry button. */
    @JavascriptInterface
    public void retry() {
        activity.reloadStudio();
    }

    @JavascriptInterface
    public void toast(String message) {
        activity.toast(message);
    }

    @JavascriptInterface
    public String appVersion() {
        return "1.1";
    }

    void closeAll() {
        synchronized (this) {
            for (Pending p : pending.values()) {
                try {
                    if (p.os != null) p.os.close();
                } catch (Exception ignored) {
                }
            }
            pending.clear();
        }
    }
}
