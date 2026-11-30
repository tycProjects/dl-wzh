RYUXIE CORNER - proyek Android (Kotlin) by RYU DEV CORNER

CARA BUILD
1. Pasang Android Studio (Koala atau lebih baru).
2. File > Open > pilih folder TURBO ini. Tunggu Gradle sync (butuh internet).
3. Colok HP (USB debugging aktif) lalu Run, atau Build > Build APK(s).

CARA PAKAI
- Aplikasi memuat antarmuka dari app/src/main/assets/index.html (UI yang sama dengan versi web).
- Game-Labs > aktifkan Crosshair / Monitor Sesi: pertama kali akan membuka pengaturan
  "Tampilkan di atas aplikasi lain". Izinkan, lalu kembali dan aktifkan lagi.
- Crosshair dan HUD tampil di atas game apa pun. HUD bisa digeser.
- Home > APLIKASI > Tambah aplikasi: pilih dari daftar aplikasi terpasang di HP (izin QUERY_ALL_PACKAGES), lalu Buka dari sini.
  Catatan: izin ini dibatasi Google Play; untuk APK pribadi (sideload) tidak masalah.
- Monitor RAM, penyimpanan, jaringan, dan frekuensi CPU memakai data sistem asli.

CATATAN
- Kode belum dikompilasi di sini. Jika ada error build, kirim pesan error-nya.
- Android 10+ membatasi baca beban CPU sebenarnya, jadi CPU ditampilkan sebagai persen frekuensi.
- Ganti password OWNER di app/src/main/assets/index.html sebelum rilis.
- Login Google dan akun online butuh server (Firebase). Saat ini akun tersimpan di HP.
- Ikon launcher masih bawaan Android; buat ikon sendiri sebelum rilis.

JIKA DAFTAR APLIKASI KOSONG
- Xiaomi/Oppo/Vivo/Realme: buka Pengaturan > Aplikasi > TURBO/RYUXIE CORNER > Izin, lalu izinkan
  "Daftar aplikasi terpasang" (atau tombol "Buka pengaturan izin" di dalam menu Tambah aplikasi).
- Kalau tetap kosong, ketik nama aplikasi di kolom cari lalu tekan "Tambah manual".
