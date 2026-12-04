# Phantom X — APK uji (sementara)

Ini APK percobaan: tampilan penuh, monitor ROG, Shizuku, ikon game, waktu main, Game Space.
BELUM aktif: pairing Wireless Debugging (file lengkapnya ada di folder adb_nanti/, belum ikut dikompilasi).

## Build tanpa Android Studio (GitHub, gratis)
1. Buat akun dan repositori baru di github.com (private boleh).
2. Unggah SEMUA isi folder ini (termasuk folder tersembunyi .github) ke cabang `main`.
   Lebih mudah lewat komputer: drag-drop folder ke halaman repositori.
3. Buka tab Actions > "Build APK" > Run workflow (atau otomatis berjalan setelah unggah).
4. Tunggu hijau (±5 menit), buka run-nya, unduh artefak "PhantomX-APK" (zip berisi app-debug.apk).
5. Pasang APK di HP (izinkan instal dari sumber ini).

## Build dengan Android Studio
Open folder ini > Build > Build APK(s). Hasil: app/build/outputs/apk/debug/app-debug.apk

## Jika build gagal
Salin pesan galat merah dari log Actions ke chat; biasanya perbaikannya satu atau dua baris.
