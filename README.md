# MiniKraft (Android, Kotlin + OpenGL ES 2.0)

Game voxel ala Minecraft dengan dunia TAK TERBATAS (di-generate prosedural per chunk 16x80x16).

## Cara build APK
1. Buka folder ini di Android Studio (Koala / terbaru), tunggu Gradle sync (Gradle wrapper di-generate otomatis).
2. Build > Build APK(s)  -> app/build/outputs/apk/debug/app-debug.apk
   atau jalankan langsung di HP/emulator dengan tombol Run.
   Via terminal: `gradle wrapper && ./gradlew assembleDebug`

## Kontrol
- Sisi kiri layar: geser = joystick jalan
- Sisi kanan layar: geser = lihat sekitar
- Tap (kanan) = hancurkan blok, tahan 0,4 dtk = pasang blok
- Tombol LOMPAT, TERBANG (mode fly, arah ikut pandangan), BLOK (ganti jenis blok)
- Dunia & perubahan blok tersimpan otomatis saat game di-pause.

## Struktur
- World.kt   : noise terrain, biome sederhana (laut, pantai, hutan, gunung bersalju), chunk streaming, mesh, save/load
- Player.kt  : fisika, tabrakan AABB, renang, terbang
- Renderer.kt: OpenGL ES 2.0, fog, frustum culling kasar
- GameView.kt: kontrol sentuh
- Blocks.kt  : daftar blok & warna
Atur jarak pandang di `RENDER_DIST` (World.kt) dan bentuk medan di fungsi `height()`.
