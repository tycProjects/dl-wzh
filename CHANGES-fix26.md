# AetherIsland fix26 (dari fix25)

Perubahan kode: hanya ArtStore. put() dan clear() mencatat ART_STORE_PUT / ART_STORE_CLEAR (bytes, px, bytes yang diganti)
lewat recordLazy, sehingga pemakaian artwork bisa diukur di log diagnostik.

Keputusan terhadap usulan:
- Artwork kompak (96 px) dan artwork penuh berdampingan: DITOLAK. Selisih hanya sekitar 32 KB per lagu (50 KB vs 18 KB, RGB_565).
  Tidak sebanding dengan risiko perubahan model Media dan pembanding IslandBus.
- Menurunkan sourceArtMaxPx: TIDAK DILAKUKAN. Nilainya sudah 160 px (112 px statis). Koreksi: sebelumnya saya sebut 320 px, itu keliru.
- Tutup sesi media tidak aktif: DITOLAK. watchAll memasang callback ke semua kandidat karena sesi yang diam tidak memicu
  event saat pemutar mulai. Mengubah ini bisa membuat kapsul tidak muncul (lihat komentar di listener).
- Debounce refresh: SUDAH ADA. refreshBurst memakai removeCallbacks sebelum post, sehingga event beruntun digabung.
- Satu Handler untuk semua pekerjaan overlay: DITOLAK. Dampak kecil, perubahan besar pada urutan event.

Belum dikompilasi di sesi ini.
