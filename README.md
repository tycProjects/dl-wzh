# AM Preset XML — Neo-Brutalism

Project Android Studio berbasis Java + WebView.

## Fitur
- Input link HTTPS preset Alight Motion.
- Mengikuti redirect pada domain `alight.link` dan `alightcreative.com`.
- Mencoba mengekstrak payload Base64 dan membaca XML biasa, GZIP, atau Base64 bertingkat.
- Batas respons halaman sumber 5 MB.
- Menyimpan XML ke folder Downloads pada Android 10+.
- Membagikan file melalui Android Sharesheet.
- UI Neo-Brutalism dan launcher icon multi-density, termasuk `mipmap-hdpi`.

## Build APK
1. Ekstrak ZIP.
2. Buka folder `AM_Preset_XML_NeoBrutalism` di Android Studio.
3. Tunggu Gradle Sync selesai.
4. Pilih **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. APK debug biasanya ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Catatan penting
- Perlu koneksi internet untuk mengambil link preset.
- Hanya link publik yang bisa diakses tanpa autentikasi.
- Scraper bergantung pada struktur halaman Alight Motion dan dapat perlu diperbarui jika format halaman berubah.
- Batas 5 MB adalah batas ukuran respons halaman yang diunduh, bukan batas ukuran XML hasil decode.
- Tidak ada jaminan semua link dapat diekstrak atau semua XML dapat diimpor; struktur XML harus cocok dengan format yang diterima versi Alight Motion yang digunakan.
- Untuk keamanan, aplikasi hanya menerima HTTPS dan membatasi redirect ke domain Alight Motion.
