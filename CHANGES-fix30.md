# AetherIsland fix30 (dari fix29)

1. Pil langsung muncul saat notch iPhone dimatikan: mematikan "Notch gaya iPhone" juga mematikan "Sudut atas tajam"
   (sharpNotch), sehingga bentuk default tanpa notch, yaitu pil, yang dipakai. Sebelumnya sudut atas tajam (aktif secara
   default) membuat kapsul tampil sebagai flat-top, bukan pil.
2. Metaball dipindah ke akhir gerakan: saat membuka muncul di ujung (p ~ 0,72..1), saat menutup muncul di ujung kedua
   (cermin). Saat diam nilainya nol.

Belum dikerjakan (perlu sesi terpisah dan uji visual di perangkat):
- Merapikan pengaturan bentuk kapsul di Settings menjadi satu pilihan (pil, notch iPhone, flat, waterdrop).
- Animasi scale dari kapsul ke lebar expanded landscape yang menyamai kapsul game.
- Verifikasi gradasi dan warna equalizer di setiap panel expanded.

Belum dikompilasi.
