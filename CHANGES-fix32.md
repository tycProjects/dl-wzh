# AetherIsland fix32 (dari fix31)

## Perbaikan
1. Satu gaya gerak untuk semua animasi pulau: pegas dengan redaman tetap ISLAND_DAMPING = 0,94 dan kekakuan
   BASE_STIFFNESS 230 x kecepatan. Pilihan lama (SMOOTH/SPRING/INSTANT, elastisitas, preset gaya) tidak lagi
   memengaruhi gerak. Reduced motion dari sistem tetap memakai tween pendek.
2. Cabang jelly (animationOption OPTION_3) dimatikan di morph (IslandRoot), tuck, penentuan jendela
   (IslandAccessibilityService), dan spesifikasi close/expand (IslandMotion). Cabang itu tidak lagi dirender.

## Audit: klaim sebelumnya
Terverifikasi dari kode (belum dijalankan di perangkat):
- Restart saat rotasi memakai launcher = null, jadi aplikasi tidak dibuka lagi. Toast hanya di MainActivity.hardRestart.
- Cooldown restart 3 menit; batas lagu 10.
- Pil muncul saat notch iPhone dimatikan (sudut atas tajam ikut dimatikan).
- Profil AUTO memakai ukuran pil 170x32.
- Equalizer kapsul potret berhenti saat panel expanded terbuka.
- Metaball di ujung morph (buka dan tutup).
- Skala awal morph di mode game memakai lebar game capsule.

Koreksi:
- Ukuran sumber artwork adalah 160 px (112 px statis), bukan 320 px seperti yang pernah saya sebut.
- Klaim "gradasi dan equalizer mengikuti warna dominan di semua panel expanded" BELUM diverifikasi per panel.
  Accent dari artwork sudah dihitung (DominantColor), tetapi cakupan setiap panel belum diperiksa.
- Klaim "pastikan terjamin" pada pengelolaan memori (fix22 dan seterusnya) tidak dapat dibuktikan tanpa profil di perangkat.
- Semua paket belum dikompilasi.

Kode mati yang tersisa (tidak dirender): blurTrail di MotionBlurOverlay.kt tidak punya pemanggil.

## Belum sesuai dengan permintaan "1 layer per animasi"
- Morph shell sudah satu graphicsLayer (renderEffect metaball, clip, scale, ModulateAlpha).
- motionBlurGpu menambah satu efek ketika metaball mati. Keduanya tidak aktif bersamaan.
- Layer lain (glass, glow lirik, banner) belum diaudit satu per satu.
