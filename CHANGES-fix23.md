# AetherIsland fix23 (dari fix22)

1. util/BitmapPool.kt (baru): pool bitmap ARGB_8888 ukuran tetap (maks. 2 per ukuran), disinkron.
2. util/BitmapScale.kt: drawScaled mengambil buffer dari BitmapPool dan menghapusnya (eraseColor) sebelum menggambar.
3. util/BitmapRelease.kt: bitmap yang kepemilikannya sudah bebas (tanpa lease/owner) masuk ke pool, bukan langsung recycle.
   Pool tetap menghormati lease karena bitmap hanya dilepas setelah lolos pemeriksaan yang sama.
4. util/NativeTrim.kt: BitmapPool.clear() dipanggil saat layar mati (gerbang trim yang sama).
5. core/DeviceProfile.kt: tick equalizer 50 ms (20 fps) di mode normal; mode hemat daya tetap 66 ms.

Verifikasi: dumpsys meminfo com.faris.island (Native Heap, Graphics, minor faults via cpuinfo) sebelum dan sesudah
ganti lagu beberapa kali, buka-tutup kartu, dan rotasi. Belum dikompilasi di sesi ini (tidak ada Android SDK).
