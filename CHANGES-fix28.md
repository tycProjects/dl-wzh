# AetherIsland fix28 (dari fix27)

1. Batas lagu sebelum restart: 3 -> 10 (TRACK_RESTART_AFTER_CHANGES). Aturan lain untuk restart lagu tidak berubah
   (20 detik diputar, cooldown 10 menit, Shizuku READY, aksesibilitas aktif, AI idle).
2. Rotasi layar (portrait <-> landscape) memicu jalur restart yang sama dengan restart lagu.
   - Hanya saat musik sedang diputar dan layar menyala.
   - Melewati syarat jumlah lagu (byOrientation), TIDAK melewati syarat lain.
   - Terpicu dari IslandAccessibilityService.onConfigurationChanged hanya saat orientasi benar-benar berubah,
     bukan pembacaan pertama.

Konsekuensi yang perlu diketahui:
- Cooldown 10 menit tetap berlaku. Artinya rotasi kedua dalam 10 menit tidak memicu restart. Restart rotasi paling banyak
  satu kali per 10 menit.
- Restart berarti force-stop dan peluncuran ulang proses. Island hilang sebentar setiap kali restart terjadi.
- Restart yang berhasil juga mereset hitungan lagu, termasuk yang sudah terkumpul untuk aturan 10 lagu.

Belum dikompilasi di sesi ini.
