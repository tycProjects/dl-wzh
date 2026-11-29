# Vibra Music 7.1 — Native Android alpha

Migrasi bertahap dari `VibraMusic_v6.7.6_LOGIN_CLIENT_ID_FIX.zip` ke Kotlin + Jetpack Compose. Bukan Flutter. Nama dan applicationId lama tetap dipertahankan (`com.anzas.vibramusic`).

**Status:** source alpha, bukan APK atau release produksi. Lima file Kotlin lolos pemeriksaan parser sintaks; kompilasi Android, lint, dan pengujian perangkat belum dapat dijalankan. Gradle bootstrap gagal karena DNS `services.gradle.org` tidak tersedia di lingkungan pembuatan dan Android SDK tidak terpasang. Jangan menganggap fitur telah teruji pada HP.

## Yang tersedia di source
- UI Home/Search/Library/Settings, mini player dan Now Playing; floating glass navigation, translucent gradient, specular-style border, spring island dan fade/slide transition. Efek glass adalah pendekatan visual Android, bukan mesin refraksi Liquid Glass Apple.
- Spotify Authorization Code PKCE: loopback lama `http://127.0.0.1:8080/callback`, state validation, SHA-256, encrypted token store (Android Keystore AES-GCM), refresh token, login ulang, disconnect. Browser eksternal; kembali melalui tautan callback. Login harus diselesaikan dalam 5 menit dan proses aplikasi tetap hidup.
- Spotify Connect: search (10 hasil per halaman), saved tracks (50 awal), playlists (50 awal), playlist items (50 awal), device picker, play/pause/seek/skip. Playback sebenarnya dilakukan Spotify pada perangkat aktif; tidak mendownload/memutar stream Spotify secara mandiri. Akses endpoint dan Premium mengikuti ketentuan Spotify. Tidak ada pemalsuan token.
- Google Credential Manager: sign-in dengan pilihan akun Google dan profil lokal. Tidak menyimpan ID token, tidak ada backend/akun cloud terverifikasi. Google tidak otomatis memberikan akses Spotify atau YouTube Music.
- Local audio: import file via system picker, persistable URI permission, metadata, queue, foreground playback, notification dan widget. MediaPlaybackService dan VibraWidgetProvider berasal dari project lama; service masih berisi logic audio focus, crossfade, EQ dan bass, dan panel pengaturan EQ/crossfade dasar kini tersedia di Audio effects.
- Dynamic Island in-app: posisi awal tengah, auto membaca `DisplayCutout` Android 9+, fallback tengah jika tidak dilaporkan; X/Y, lebar, tinggi, toggle dan reset, konfigurasi tersimpan. Tap untuk memperluas, playback actions, buka Now Playing. Area sistem/status bar, posisi kamera fisik, dan rendering OEM tidak dapat dipindah. Belum overlay lintas aplikasi/lock screen.

## Build (Android Studio)
1. Ekstrak ZIP. Buka folder `VibraMusic_Native_Rebuild` sebagai project Gradle, bukan folder app.
2. Gunakan JDK 17, Android SDK Platform 35, Build Tools 35.0.0, Gradle 8.13; sync. Internet diperlukan untuk dependency Maven.
3. Linux/macOS: `./gradlew :app:assembleDebug`. Jika menggunakan Windows dengan Gradle terpasang: `gradle :app:assembleDebug`. Script Linux melakukan bootstrap Gradle jika wrapper JAR tidak tersedia. Windows script membutuhkan Gradle lokal jika JAR tidak ada.
4. APK yang berhasil di-build berada di `app/build/outputs/apk/debug/app-debug.apk`.
5. Alternatif: push isi project ke repository GitHub milik sendiri, jalankan workflow `Native Android debug APK`, download artifact jika sukses. Workflow menjalankan assembleDebug dan lintDebug.
6. Karena package sama dengan aplikasi lama, pemasangan sebagai update memerlukan signing key yang sama. Debug APK mungkin ditolak jika aplikasi lama ditandatangani berbeda. Backup data dulu; jangan hapus app lama bila masih perlu datanya. Preferensi/token Flutter lama tidak otomatis dimigrasikan.

## Spotify login
1. Buka https://developer.spotify.com/dashboard dan gunakan aplikasi Spotify Developer yang sudah dimiliki. Tambahkan redirect URI persis `http://127.0.0.1:8080/callback`.
2. Masukkan Spotify Client ID di Settings. Jangan masukkan client secret. Klik Log in with Spotify dan setujui izin di browser. Klik Return to Vibra pada callback.
3. Untuk app Development Mode, owner harus punya Premium aktif dan akun tester yang diizinkan. Playback Connect umumnya membutuhkan Spotify Premium, aplikasi resmi Spotify dan device aktif. Buka aplikasi Spotify dan putar lagu dulu, atau pilih perangkat di Settings.
4. Jika 403 cek allowlist/scopes/Premium; 404 cek device/endpoint; 429 ikuti waktu tunggu.

## Google sign-in
1. Buat/pilih Google Cloud project https://console.cloud.google.com/apis/credentials dan konfigurasi OAuth consent screen.
2. Tambahkan OAuth client tipe Android dengan package `com.anzas.vibramusic` dan SHA-1 sertifikat yang dipakai build. Ambil SHA-1 menggunakan `gradle :app:signingReport`.
3. Buat OAuth client tipe Web pada project yang sama, masukkan Web Client ID di Settings. Tidak perlu menaruh client secret di APK.
4. Uji di perangkat dengan Google Play services dan akun yang diperbolehkan consent screen. Login Google hanya untuk profil lokal; untuk akun cloud sungguhan perlu backend yang memverifikasi ID token, serta aturan account linking dan session management.

## Metrolist dan lingkup migrasi
Nama yang diasumsikan dari 'Metrolish' adalah Metrolist (https://github.com/MetrolistGroup/Metrolist), upstream klien YouTube Music. Repo tidak dapat di-clone/didownload di lingkungan ini. Karena itu versi ini tidak memakai source Metrolist asli dan bukan fork; hanya memakai arah desain/navigasi music app yang serupa. Tidak ada kode upstream yang diklaim diambil. Project Flutter lama tetap ada di ZIP asli.

Keputusan terbaru: rebuild sendiri mengikuti fitur proyek lama, tanpa fork Metrolist. Fitur tambahan 7.1: search podcast/episode, Smart DJ berbasis pencarian Spotify dan simpan mix ke playlist privat, riwayat lokal dan statistik sesi yang diamati saat aplikasi aktif, lirik LRCLIB sinkron/highlight/auto-scroll/tap-to-seek, offline center audio lokal, sleep timer berbasis proses aplikasi, tampilan remote queue dan tambah lagu, panel equalizer/preset/bass/crossfade lokal. Izin Spotify bertambah; lakukan reconnect. Fitur tidak sepenuhnya setara dengan versi Flutter: video, updater, taste profile, resume memory penuh, daily mix personal, queue reorder/clear Spotify, podcast saved shows/resume, detail album/artis, kode musik, dan rekomendasi adaptif belum dipindah. Lihat `MIGRATION.md`.

## Referensi resmi
- Spotify PKCE: https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow
- Spotify redirect: https://developer.spotify.com/documentation/web-api/concepts/redirect_uri
- Spotify 2026 API migration: https://developer.spotify.com/documentation/web-api/tutorials/february-2026-migration-guide
- Google Credential Manager: https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation
