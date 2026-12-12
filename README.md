# CodeMapper

Project Android native (Kotlin) untuk memetakan tombol fisik menjadi aksi Android.
Nama tampilan aplikasi: **CodeMapper**.

## Fitur

- Profil mapping global (`*`) dan profil per package aplikasi.
- Profil aplikasi mewarisi mapping global; mapping khusus aplikasi mengganti tombol yang sama tanpa menghapus tombol global lain.
- Pemicu dari KeyEvent yang didukung Android: gamepad, keyboard USB/Bluetooth, tombol fungsi, navigasi, media, serta tombol volume jika diteruskan Android.
- Deteksi otomatis satu tombol: tekan tombol saat CodeMapper terbuka untuk menambah key code yang belum dikenal ke daftar.
- Daftar tombol manual mencakup tombol gamepad, DPAD, huruf, angka, tombol fungsi, modifier, media, navigasi, dan volume.
- Aksi: tap, double tap, long press, swipe 4 arah, scroll 2 arah, Back, Home, Recents, notifikasi, Quick Settings, power menu, screenshot, lock screen, split screen, volume, media control, buka Settings, dan buka ulang aplikasi aktif.
- Koordinat awal/akhir untuk gestur, serta durasi gestur yang dapat diatur.
- Preset rekomendasi lokal yang tidak menimpa mapping yang sudah ada.
- Dashboard diagnostik: jumlah mapping, profil, status Accessibility Service, dan perangkat input.
- Deteksi sumbu analog saat CodeMapper terbuka. Event analog tidak dikonsumsi oleh layar konfigurasi.
- Accessibility Service untuk menerima event tombol yang diizinkan Android dan mengirim gestur lintas aplikasi.

## Build

1. Buka folder project `CodeMapper` menggunakan Android Studio versi baru.
2. Pastikan Android SDK Platform 35 dan JDK 17 atau lebih baru tersedia.
3. Sync Gradle, lalu pilih **Build > Build APK(s)**.
4. Jalankan task `assembleDebug` (atau `gradle assembleDebug` dari terminal).
5. APK debug biasanya berada di `app/build/outputs/apk/debug/app-debug.apk`.

Gunakan Gradle 8.9 untuk Android Gradle Plugin 8.7.3. Gradle Wrapper tidak disertakan pada source ZIP ini. Gunakan Android Studio atau Gradle lokal yang sesuai dengan Android Gradle Plugin 8.7.3.

## Aktivasi

1. Pasang APK dan buka CodeMapper.
2. Tekan **Aktifkan layanan pemetaan**.
3. Di Pengaturan Aksesibilitas Android, aktifkan **CodeMapper - Pemetaan Sistem**.
4. Kembali ke CodeMapper, pilih profil aplikasi dan tombol pemicu, lalu simpan aksi.
5. Sambungkan perangkat input dan uji pada aplikasi yang kompatibel.

## Data dan kompatibilitas

- Application ID dan namespace tetap `com.irham.gamepadmapper` agar instalasi pembaruan tetap dianggap aplikasi yang sama.
- Nama preference penyimpanan tetap `gamepad_mapper` sehingga profil lama tetap terbaca setelah penggantian nama menjadi CodeMapper.
- Mapping per aplikasi meng-override tombol yang sama dari profil global; tombol global lain tetap diwarisi.
- Mapping lama yang hanya menyimpan koordinat X/Y tetap menggunakan perilaku swipe arah bawaan; format penyimpanan baru menandai versi koordinat.

## Batasan Android

- Tidak ada aplikasi biasa yang dapat menjamin menangkap semua tombol fisik. Tombol Power, Home, kombinasi keamanan, sebagian tombol volume/media, dan tombol yang ditangani firmware/OEM dapat ditahan oleh sistem.
- AccessibilityService hanya menerima event tombol yang Android teruskan ke layanan setelah pengguna mengaktifkan izin Aksesibilitas.
- Input keyboard, perangkat USB/Bluetooth, dan gamepad bergantung pada driver dan cara perangkat mengirim KeyEvent.
- Sumbu analog/joystick dibaca saat CodeMapper sedang terbuka. Android AccessibilityService tidak menyediakan aliran analog universal lintas aplikasi.
- Sebagian game mengambil alih input atau menolak gestur Accessibility; dukungan per game tidak dapat dijamin.
- Aksi seperti membuka aplikasi dari background dapat dibatasi Android/OEM.
- Fitur preset/saran bersifat lokal berbasis aturan, bukan model AI cloud.

## Pemeriksaan kualitas

Source sudah diperbarui dan diperiksa secara statis untuk konsistensi aksi, parsing profil, pemrosesan tombol turun/naik, koordinat gestur, deklarasi service, serta kompatibilitas data lama. Build APK dan pengujian pada perangkat Android nyata belum dapat dijalankan di lingkungan ini karena Android SDK dan Gradle tidak tersedia. Karena itu project ini tidak diklaim bebas bug atau sudah teruji pada semua perangkat.
