# ForgeAPK Studio

Studio pembuat APK yang berjalan **langsung di Android**: bungkus ZIP/Web jadi APK bertanda tangan, dan sekarang dilengkapi **AI Studio** untuk membuat, memperbaiki, dan memodifikasi proyek memakai API key milikmu sendiri.

## Fitur

| Tab | Fungsi |
|---|---|
| **ZIP ke APK** | Analisis ZIP (web/HTML5, raw APK, proyek Gradle) → APK bertanda tangan v1+v2, atau ZIP Gradle siap build |
| **Web Builder** | URL → APK, Gradle ZIP, atau arsip web offline |
| **AI Studio** | Buat aplikasi dari deskripsi/referensi, atau unggah ZIP agar AI memperbaiki & memodifikasinya, lalu build & pasang APK |
| **Riwayat** | Semua hasil build + hash SHA-256, simpan/bagikan/**pasang** |

## AI Studio

1. Buka tab **AI Studio** → isi **API key** (Gemini, Claude, atau OpenAI/kompatibel seperti OpenRouter/DeepSeek lewat Base URL). Tekan **Tes koneksi**.
2. **Buat dari nol:** ketik deskripsi aplikasi (boleh tambah URL situs referensi dan/atau gambar desain) → **Buat dengan AI**. Dengan "Build APK otomatis" aktif, APK langsung jadi → tekan **Pasang**.
3. **Perbaiki/modifikasi ZIP:** **Unggah ZIP** → AI membaca struktur dan isi file → tulis perintah, mis. *"periksa dan perbaiki file yang kurang"* atau *"ganti tema jadi biru"*. Perubahan diterapkan ke proyek di memori; lanjutkan percakapan untuk iterasi, lalu **Build & Sign APK** atau **Simpan sebagai ZIP**.

### Batasan yang perlu diketahui
- APK buatan AI adalah **aplikasi web (HTML/CSS/JS) dalam WebView**, bukan aplikasi Kotlin native — Android tidak bisa mengompilasi Kotlin/Gradle di perangkat. Proyek Gradle native tetap bisa diedit AI dan diekspor ke ZIP untuk dibuild di Android Studio / GitHub Actions (workflow sudah disertakan).
- Konteks AI terbatas (~90 ribu karakter): file yang namanya kamu sebut di perintah diprioritaskan; file besar dipotong dan hanya boleh diedit lewat *replace*.
- Isi proyek yang kamu minta diproses dikirim ke provider AI pilihanmu. API key disimpan terenkripsi (Android Keystore) dan dikecualikan dari backup.
- Memasang APK butuh izin **"Pasang dari sumber ini"**; aplikasi akan membuka halaman pengaturannya saat pertama kali.
- Build ulang aplikasi AI dengan Package ID sama akan memperbarui versi terpasang (versionCode naik otomatis). Jika kamu **Buat Ulang Kunci** di tab Riwayat, update ke aplikasi lama gagal karena tanda tangan berbeda — uninstall dulu.

## Menjalankan proyek

1. Buka folder ini di Android Studio (Narwhal atau lebih baru), biarkan Gradle sync. Wrapper (`gradlew`/jar) akan dibuat ulang otomatis oleh Android Studio.
2. Jalankan di emulator/perangkat (minSdk 26).
3. Tidak perlu `.env`: API key dimasukkan lewat aplikasi.
4. Tes: `./gradlew testDebugUnitTest`

Versi toolchain: AGP 8.10.1, Kotlin 2.0.21, Gradle 8.11.1, compileSdk 36. Jika Android Studio menyarankan versi lain, ikuti sarannya.
