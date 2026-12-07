# MusicApp

Pemutar musik Android (Kotlin, Media3 1.4.1, Room 2.6.1).

## Fitur
- Pindai musik perangkat lewat MediaStore (IS_MUSIC).
- Pilih file manual lewat SAF (OpenMultipleDocuments, audio/*).
- Pemutaran di PlaybackService (MediaSessionService): audio focus, berhenti saat headphone dicabut, WakeMode lokal.
- Mini player dan layar penuh, shuffle, repeat, seek, tombol suka.
- My Playlist (Lagu Favorit) tersimpan di Room, dengan jumlah putar dan urutan dari 6 mode.
- Terakhir diputar tersimpan di SharedPreferences (8 terakhir).
- Tab Beranda, Cari, Pustaka, Kamu.

## Build
1. Buka folder ini di Android Studio (Ladybug atau lebih baru), atau jalankan `./gradlew assembleDebug`.
2. minSdk 26, targetSdk 35. Kotlin 1.9.24, AGP 8.5.2, Gradle 8.7.
3. APK debug ada di `app/build/outputs/apk/debug/`.

## Alur uji
1. Buka aplikasi, izinkan akses musik. Daftar lagu muncul di Pustaka.
2. Ketuk lagu, mini player muncul, pemutaran berjalan.
3. Tekan Home lalu buka notifikasi: kontrol putar tampil dan berfungsi.
4. Putar musik lalu tekan Back: musik tetap berjalan.
5. Cabut headphone: musik berhenti otomatis.
6. Tekan hati di mini player atau di daftar: lagu masuk My Playlist. Buka My Playlist, lakukan Putar semua, Acak, dan ganti urutan.
7. Tutup aplikasi dari recent apps: musik tetap berjalan (onTaskRemoved dikosongkan).
8. Tolak izin musik: aplikasi tetap berjalan, pakai Pilih File Manual.

## Batasan
- Belum diverifikasi dikompilasi atau diuji di perangkat pada sesi ini (tidak ada Android SDK di sandbox).
- File dari SAF disimpan sebagai URI persisten. Jika file dihapus atau dipindah, lagu tidak bisa diputar dan akan dilewati.
- Artwork diambil dari tag embedded. File tanpa cover memakai ikon nada.
- Lagu manual memakai ID negatif agar tidak bertabrakan dengan MediaStore.
