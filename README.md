# Gamepad Mapper

Project Android native (Kotlin) untuk pemetaan tombol gamepad. Judul aplikasi dipertahankan: **Gamepad Mapper**.

## Fitur yang tersedia di source
- Profil mapping global (`*`) atau per package aplikasi.
- Tombol gamepad, keyboard USB/Bluetooth, tombol fungsi, navigasi, media, dan tombol volume yang diteruskan Android.
- Mode deteksi otomatis: tekan tombol saat layar aplikasi terbuka untuk menambahkan kode tombol yang belum dikenal ke daftar pemetaan.
- Aksi: tap, double tap, long press, swipe 4 arah, scroll, Back, Home, Recents, notifikasi, Quick Settings, power menu, screenshot, lock screen, split screen, volume, media control, buka Settings.
- Preset rekomendasi lokal dan dashboard diagnostik.
- Deteksi tombol serta pembacaan analog ketika Gamepad Mapper sedang terbuka.
- Layanan Accessibility untuk menerima event tombol dan mengirim gestur saat aplikasi lain berada di depan.

## Build
1. Buka folder ini menggunakan Android Studio versi baru.
2. Pastikan Android SDK Platform 35 dan JDK 17 tersedia.
3. Sync Gradle, lalu pilih **Build > Build APK(s)**.
4. APK debug biasanya berada di `app/build/outputs/apk/debug/app-debug.apk`.

## Aktivasi
1. Pasang APK.
2. Buka Gamepad Mapper.
3. Tekan **Aktifkan Layanan Pemetaan**.
4. Di Pengaturan Aksesibilitas, aktifkan layanan **Gamepad Mapper - Pemetaan Sistem**.
5. Sambungkan gamepad, buat profil, lalu uji pada aplikasi yang kompatibel.

## Batasan Android yang perlu diketahui
- Aksi tap/swipe lintas aplikasi menggunakan AccessibilityService dan hanya bekerja ketika Android mengizinkan layanan aksesibilitas.
- Filter tombol hardware berlaku untuk event tombol yang Android teruskan ke AccessibilityService. Tombol Power, Home, kombinasi keamanan, dan sebagian tombol volume dapat ditahan oleh sistem atau vendor; tidak ada aplikasi biasa yang bisa menjamin menangkap semuanya. Keyboard fisik dan tombol media juga bergantung pada driver/perangkat. Beberapa game dapat menolak atau mengambil alih input.
- Analog/joystick dibaca di dalam aplikasi ini; Android AccessibilityService tidak menyediakan stream sumbu analog universal lintas aplikasi.
- Mapping tombol menjadi key event virtual untuk game lain tidak dapat dijamin tanpa API sistem/OEM atau akses root. APK ini tidak melakukan root dan tidak menjanjikan kompatibilitas universal.
- Fitur AI pada versi ini berupa preset/saran lokal berbasis aturan, bukan model AI cloud. Dashboard adalah diagnostik lokal, bukan panel admin server.
- Beberapa aksi global memerlukan versi Android tertentu. Layanan aksesibilitas menampilkan izin sistem secara eksplisit.

## Pemeriksaan kualitas
Source diperiksa secara statis untuk konsistensi nama aksi, penyimpanan profil, deklarasi service, dan pemetaan keycode. Build APK belum dijalankan di lingkungan ini karena Android SDK/Gradle tidak tersedia; karena itu belum bisa diklaim bebas bug atau teruji di perangkat nyata.
