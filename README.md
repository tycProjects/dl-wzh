# VORTEX BOOST (Basic Edition) — by apizh

Game launcher / gaming hub bertema Black + Red Neon, landscape-only.
Bukan game booster performa: tidak ada klaim FPS atau optimasi palsu.

## Struktur
- `app/src/main/assets/` — UI (index.html, style.css, script.js)
- `app/src/main/java/com/apizh/vortexboost/MainActivity.kt` — WebView + Native Bridge
- `app/src/main/AndroidManifest.xml` — `<queries>` (package visibility), landscape lock

## Cara kerja
- Deteksi: `queryIntentActivities(MAIN/LAUNCHER)`; game = `ApplicationInfo.CATEGORY_GAME` / `FLAG_IS_GAME`. Game ditaruh paling atas; aplikasi lain bisa ditambah manual lewat tab "Semua aplikasi".
- Tanpa `QUERY_ALL_PACKAGES` — hanya `<queries>` untuk aplikasi ber-launcher.
- Ikon dilayani lewat `WebViewAssetLoader` (`/icon/<package>`).
- PLAY memakai `getLaunchIntentForPackage()`; game jalan sebagai aplikasi Android terpisah. Game yang sudah di-uninstall ditandai dan memunculkan notifikasi.
- Library disimpan di `localStorage` (DOM Storage) WebView.
- Keamanan: konten dimuat dari `https://appassets.androidplatform.net/assets/`, akses file dimatikan, navigasi ke origin lain diblokir sehingga bridge hanya bisa dipakai halaman lokal.

## Build APK
Prasyarat: Android Studio (Koala/Ladybug atau lebih baru), JDK 17.
1. Android Studio → **Open** → pilih folder `VORTEX_BOOST`.
2. Tunggu Gradle Sync (butuh internet untuk mengunduh dependensi; jika diminta, setujui pembuatan Gradle wrapper / pakai Gradle 8.7).
3. Debug APK: **Build → Build Bundle(s)/APK(s) → Build APK(s)**
   hasil: `app/build/outputs/apk/debug/app-debug.apk`.
4. Release: **Build → Generate Signed Bundle / APK** (buat keystore sendiri).
5. Lewat terminal (setelah wrapper dibuat): `./gradlew assembleDebug`.

Minimal Android 8.0 (API 26), target SDK 34.
