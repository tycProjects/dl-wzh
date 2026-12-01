# Motion Studio untuk Android (satu paket)

Isi: proyek Android lengkap. Halaman web Motion Studio ada di `app/src/main/assets/index.html`, dibungkus WebView, plus bubble overlay agen dan kemampuan agen membuka aplikasi lain.

## Cara mendapat APK

### Cara A: GitHub (tanpa Android Studio)
1. Buat repositori baru di GitHub, unggah seluruh isi folder ini (termasuk folder `.github`).
2. Buka tab Actions, pilih "Build APK", ketuk Run workflow.
3. Setelah selesai (sekitar 5 menit), unduh artefak `MotionStudio-apk`, lalu pasang `app-debug.apk`.

### Cara B: Android Studio
1. File, Open, pilih folder ini. Tunggu Sync selesai.
2. Build, Build APK(s). Hasilnya ada di `app/build/outputs/apk/debug/`.

## Memakai overlay agen
1. Buka Motion Studio, menu Info, kartu "Overlay agen".
2. Ketuk "Izinkan tampil di atas aplikasi lain", aktifkan Motion Studio di layar yang terbuka, lalu kembali.
3. Ketuk "Aktifkan overlay". Bubble "AI" muncul dan bisa digeser.
4. Ketuk bubble, lalu ketik misalnya `buka WhatsApp` atau `buka YouTube`. Perintah "buka ..." langsung membuka aplikasinya tanpa memanggil AI, jadi tidak memakai kuota API. Perintah lain dikirim ke agen AI.

Perintah "buka ..." juga bekerja dari kolom chat Agen AI di dalam aplikasi.

## Unduhan dan bagikan
Video, ZIP, dan berkas lain disimpan ke folder Unduhan lewat MediaStore. Tombol Bagikan membuka menu bagikan Android (pilih TikTok, YouTube, dan sebagainya).

## Catatan
- Aplikasi ini memakai CDN (React, Babel, font), jadi butuh internet saat dibuka.
- Alamat aplikasi di dalam WebView berbeda dari APK pembungkus sebelumnya, jadi data lama tidak ikut. Pakai fitur Cadangan data di aplikasi lama untuk ekspor, lalu impor di sini.
- Mengganti web app: timpa `app/src/main/assets/index.html` dengan versi terbaru, lalu build ulang.
- Mengubah nama paket: ganti `com.motionstudio.app` di `app/build.gradle.kts`, AndroidManifest, dan baris `package` di 3 berkas Kotlin, lalu pindahkan foldernya.
- APK debug ditandatangani kunci debug. Untuk rilis resmi, buat keystore sendiri.
- Batas overlay: berhenti kalau proses dihentikan paksa atau dimatikan sistem. Xiaomi, Oppo, Vivo, Huawei, dan Samsung tertentu butuh izin "pop-up", "mulai otomatis", dan "tanpa batasan baterai".
- Kode ini belum pernah dikompilasi atau dicoba di perangkat.
