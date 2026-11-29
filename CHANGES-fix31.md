# AetherIsland fix31 (dari fix30)

Animasi morph kapsul ke panel expanded di mode game:
- Sebelumnya skala awal (rx) selalu dihitung dari lebar kapsul potret (compactW), padahal mode game memakai
  lebar kapsul game (capsuleW). Morph mulai dari ukuran yang salah dan titik tutupnya tidak cocok dengan kapsul game.
- Sekarang rx memakai capsuleW saat gameActive, dan compactW di mode potret (tidak berubah).
- Tinggi (ry) sudah memakai compactH, yang di mode game juga kapsul game (dianimasikan).
- Shell tetap dibangun pada lebar panel expanded lalu di-scale, jadi perubahan ukuran terlihat sebagai scale.

Belum diuji secara visual. Belum dikompilasi.
