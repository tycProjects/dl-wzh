package com.skyzenhub.apkbuilder;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import com.android.apksig.ApkSigner;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public class ApkBuilderEngine {

    public interface BuildLogger {
        void onLog(String line);
    }

    public static class BuildConfig {
        public Uri projectUri;
        public String projectFileName;
        public boolean isZip;
        public Uri iconUri;
        public String appName;
        public String packageName;
        public String versionName;
    }

    public static class BuildResult {
        public File internalApkFile;
        public String publicDisplayPath;
        public long fileSizeBytes;
    }

    private static class CountingOutputStream extends FilterOutputStream {
        private long count = 0;

        CountingOutputStream(OutputStream out) {
            super(out);
        }

        @Override
        public void write(int b) throws IOException {
            out.write(b);
            count++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            out.write(b, off, len);
            count += len;
        }

        long getBytesWritten() {
            return count;
        }
    }

    public static BuildResult buildApk(Context context, BuildConfig config, BuildLogger logger) throws Exception {
        logger.onLog("[1/5] Menyiapkan workspace & membaca stub APK...");
        File workDir = new File(context.getCacheDir(), "apk_build_" + System.currentTimeMillis());
        if (!workDir.mkdirs() && !workDir.exists()) {
            throw new IOException("Gagal membuat direktori kerja sementara.");
        }

        File unsignedApk = new File(workDir, "unsigned.apk");
        File buildsDir = new File(context.getExternalFilesDir(null), "builds");
        if (!buildsDir.exists()) buildsDir.mkdirs();

        String safeFileName = config.appName.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeFileName.isEmpty()) safeFileName = "SkyZenApp";
        String outApkName = safeFileName + "_v" + config.versionName.replaceAll("[^a-zA-Z0-9._-]", "_") + ".apk";
        File signedApk = new File(buildsDir, outApkName);

        byte[] customIconPng = null;
        if (config.iconUri != null) {
            logger.onLog("[2/5] Memproses ikon aplikasi kustom (192x192 PNG)...");
            customIconPng = loadAndResizeIcon(context.getContentResolver(), config.iconUri);
        } else {
            logger.onLog("[2/5] Menggunakan ikon default Manga SkyZenHub...");
        }

        Map<String, String> replacements = new HashMap<>();
        replacements.put("com.skyzenhub.webstub", config.packageName);
        replacements.put("SKYZENHUB_APP_NAME_PLACEHOLDER", config.appName);
        replacements.put("SKYZENHUB_VER_PLACEHOLDER", config.versionName);

        logger.onLog("[3/5] Mem-patch AndroidManifest.xml, resources.arsc & aset web...");
        Set<String> writtenEntries = new HashSet<>();

        CountingOutputStream countingOut = new CountingOutputStream(new FileOutputStream(unsignedApk));
        try (InputStream stubIn = context.getAssets().open("stub_base.apk");
             ZipInputStream zis = new ZipInputStream(stubIn);
             ZipOutputStream zos = new ZipOutputStream(countingOut)) {

            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) continue;

                // Skip old signatures and default stub web assets
                if (name.startsWith("META-INF/") || name.startsWith("assets/web/")) {
                    continue;
                }

                byte[] entryData = readAllBytes(zis);

                if (name.equals("AndroidManifest.xml")) {
                    entryData = AxmlStringPatcher.patchManifest(entryData, replacements);
                    writeDeflatedEntry(zos, name, entryData);
                } else if (name.equals("resources.arsc")) {
                    entryData = ArscStringPatcher.patchArsc(entryData, replacements);
                    writeAlignedStoredEntry(zos, countingOut, name, entryData);
                } else if (customIconPng != null && (name.endsWith("/ic_launcher.png") || name.endsWith("/ic_launcher.webp"))) {
                    writeDeflatedEntry(zos, name, customIconPng);
                } else if (entry.getMethod() == ZipEntry.STORED) {
                    writeAlignedStoredEntry(zos, countingOut, name, entryData);
                } else {
                    writeDeflatedEntry(zos, name, entryData);
                }
                writtenEntries.add(name);
            }

            // Inject user HTML or ZIP project into assets/web/
            if (config.isZip) {
                injectZipProject(context.getContentResolver(), config.projectUri, zos, writtenEntries, logger);
            } else {
                try (InputStream htmlIn = context.getContentResolver().openInputStream(config.projectUri)) {
                    if (htmlIn == null) throw new IOException("Gagal membuka file HTML.");
                    byte[] htmlBytes = readAllBytes(htmlIn);
                    writeDeflatedEntry(zos, "assets/web/index.html", htmlBytes);
                    writtenEntries.add("assets/web/index.html");
                    logger.onLog("    + assets/web/index.html (" + (htmlBytes.length / 1024) + " KB)");
                }
            }
        }

        logger.onLog("[4/5] Menandatangani APK (v1 + v2 + v3 APK Signature Scheme)...");
        signApk(context, unsignedApk, signedApk);

        logger.onLog("[5/5] Menyimpan ke folder Download/SkyZenHub_APK...");
        String publicPath = saveToDownloads(context, signedApk, outApkName);

        // Cleanup cache
        deleteRecursive(workDir);

        BuildResult result = new BuildResult();
        result.internalApkFile = signedApk;
        result.publicDisplayPath = publicPath;
        result.fileSizeBytes = signedApk.length();
        logger.onLog("SELESAI! APK siap dipasang (" + formatSize(result.fileSizeBytes) + ").");
        return result;
    }

    private static void injectZipProject(ContentResolver cr, Uri zipUri, ZipOutputStream zos, Set<String> writtenEntries, BuildLogger logger) throws IOException {
        // First pass: detect common single top-level folder
        List<String> allNames = new ArrayList<>();
        try (InputStream in = cr.openInputStream(zipUri);
             ZipInputStream zis = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (!e.isDirectory()) {
                    String n = e.getName().replace('\\', '/');
                    if (n.startsWith("/")) n = n.substring(1);
                    if (!n.startsWith("__MACOSX/") && !n.endsWith(".DS_Store") && !n.isEmpty()) {
                        allNames.add(n);
                    }
                }
            }
        }

        String stripPrefix = "";
        if (!allNames.isEmpty()) {
            boolean hasRootIndex = false;
            String firstTop = null;
            boolean allSameTop = true;
            for (String n : allNames) {
                if (n.equalsIgnoreCase("index.html")) {
                    hasRootIndex = true;
                    break;
                }
                int slash = n.indexOf('/');
                if (slash <= 0) {
                    allSameTop = false;
                    break;
                }
                String top = n.substring(0, slash + 1);
                if (firstTop == null) {
                    firstTop = top;
                } else if (!firstTop.equals(top)) {
                    allSameTop = false;
                    break;
                }
            }
            if (!hasRootIndex && allSameTop && firstTop != null) {
                stripPrefix = firstTop;
                logger.onLog("    Info: Menghapus prefix folder '" + stripPrefix + "' otomatis.");
            }
        }

        int count = 0;
        boolean hasIndexHtml = false;
        try (InputStream in = cr.openInputStream(zipUri);
             ZipInputStream zis = new ZipInputStream(in)) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                String n = e.getName().replace('\\', '/');
                if (n.startsWith("/")) n = n.substring(1);
                if (n.startsWith("__MACOSX/") || n.endsWith(".DS_Store")) continue;
                if (!stripPrefix.isEmpty() && n.startsWith(stripPrefix)) {
                    n = n.substring(stripPrefix.length());
                }
                if (n.isEmpty()) continue;
                String target = "assets/web/" + n;
                if (!writtenEntries.contains(target)) {
                    byte[] bytes = readAllBytes(zis);
                    writeDeflatedEntry(zos, target, bytes);
                    writtenEntries.add(target);
                    count++;
                    if (n.equalsIgnoreCase("index.html")) hasIndexHtml = true;
                }
            }
        }

        if (!hasIndexHtml) {
            logger.onLog("    PERINGATAN: index.html tidak ditemukan di root ZIP!");
        }
        logger.onLog("    + " + count + " file web berhasil dikemas ke assets/web/");
    }

    private static void signApk(Context context, File unsignedApk, File signedApk) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        try (InputStream ksIn = context.getAssets().open("skyzenhub_key.p12")) {
            ks.load(ksIn, "skyzenhub123".toCharArray());
        }
        String alias = "skyzenhub";
        PrivateKey privateKey = (PrivateKey) ks.getKey(alias, "skyzenhub123".toCharArray());
        Certificate[] chain = ks.getCertificateChain(alias);
        List<X509Certificate> certs = new ArrayList<>();
        for (Certificate c : chain) {
            certs.add((X509Certificate) c);
        }

        ApkSigner.SignerConfig signerConfig = new ApkSigner.SignerConfig.Builder("SKYZENHUB", privateKey, certs).build();
        ApkSigner signer = new ApkSigner.Builder(Collections.singletonList(signerConfig))
                .setInputApk(unsignedApk)
                .setOutputApk(signedApk)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setCreatedBy("SkyZenHub APK Builder")
                .build();
        signer.sign();
    }

    private static String saveToDownloads(Context context, File sourceApk, String fileName) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SkyZenHub_APK");
            ContentResolver cr = context.getContentResolver();
            Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri != null) {
                try (OutputStream out = cr.openOutputStream(uri);
                     FileInputStream in = new FileInputStream(sourceApk)) {
                    copyStream(in, out);
                }
                return "Download/SkyZenHub_APK/" + fileName;
            }
        }
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SkyZenHub_APK");
        if (!dir.exists()) dir.mkdirs();
        File dest = new File(dir, fileName);
        try (FileInputStream in = new FileInputStream(sourceApk);
             FileOutputStream out = new FileOutputStream(dest)) {
            copyStream(in, out);
        }
        return dest.getAbsolutePath();
    }

    private static byte[] loadAndResizeIcon(ContentResolver cr, Uri iconUri) throws IOException {
        try (InputStream in = cr.openInputStream(iconUri)) {
            Bitmap src = BitmapFactory.decodeStream(in);
            if (src == null) throw new IOException("Gagal membaca gambar ikon.");
            Bitmap scaled = Bitmap.createScaledBitmap(src, 192, 192, true);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out);
            if (scaled != src) scaled.recycle();
            src.recycle();
            return out.toByteArray();
        }
    }

    private static void writeDeflatedEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.DEFLATED);
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }

    private static void writeAlignedStoredEntry(ZipOutputStream zos, CountingOutputStream countingOut, String name, byte[] data) throws IOException {
        zos.flush();
        long currentOffset = countingOut.getBytesWritten();
        int nameLen = name.getBytes(StandardCharsets.UTF_8).length;
        // Local file header size = 30 + nameLen + extraLen
        long dataOffsetWithoutPad = currentOffset + 30 + nameLen;
        int pad = (int) ((4 - (dataOffsetWithoutPad % 4)) % 4);

        ZipEntry entry = new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(data.length);
        entry.setCompressedSize(data.length);
        CRC32 crc = new CRC32();
        crc.update(data);
        entry.setCrc(crc.getValue());
        if (pad > 0) {
            entry.setExtra(new byte[pad]);
        }
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }

    private static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] tmp = new byte[8192];
        int n;
        while ((n = in.read(tmp)) != -1) {
            buffer.write(tmp, 0, n);
        }
        return buffer.toByteArray();
    }

    private static void copyStream(InputStream in, OutputStream out) throws IOException {
        byte[] tmp = new byte[8192];
        int n;
        while ((n = in.read(tmp)) != -1) {
            out.write(tmp, 0, n);
        }
    }

    private static void deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File c : children) deleteRecursive(c);
            }
        }
        f.delete();
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }
}
