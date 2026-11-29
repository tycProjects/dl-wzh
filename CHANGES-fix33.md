# AetherIsland fix33 (dari fix32): rapikan pengaturan

Pengaturan bentuk kapsul (tab Kustomisasi · Capsule & posisi):
- Dua saklar, "Mode iPhone Notch" dan "Capsule atas tajam", digabung menjadi satu pilihan "Bentuk kapsul":
  Pil (default), Notch iPhone, Atas tajam.
- Setiap pilihan mengatur iphoneNotchEnabled dan sharpNotch sekaligus, sehingga tidak ada kombinasi yang membingungkan.
- Pil langsung tampil saat dipilih.

Pengaturan animasi (tab Animasi):
- Dihapus karena sudah tidak berpengaruh: profil animasi (preset), gaya animasi (Stabil/Mengalir/Jelly),
  cara membuka (Pegas/Halus/Instan), dan kelembutan jelly.
- Yang tersisa: kecepatan animasi, dengan keterangan bahwa semua animasi memakai satu gaya pegas.

Tidak diubah di fix33 (belum dikerjakan):
- Audit layer per animasi (glass, glow lirik, banner).
- Verifikasi gradasi dan equalizer di setiap panel expanded.
- Liquid expansion dan Motion Blur masih ada sebagai pengaturan terpisah.

Belum dikompilasi.
