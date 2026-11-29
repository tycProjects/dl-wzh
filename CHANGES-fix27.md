# AetherIsland fix27 (dari fix26): kerja saat memutar lagu hanya secukupnya

Yang terus berjalan saat musik diputar (setelah fix27):
- PlaybackClock: satu wakeup per detik saat panel expanded; saat hanya kapsul yang tampil, wakeup hanya di batas baris lirik.
  Tidak diubah: sudah minimal dan sudah satu sumber untuk semua permukaan.
- EqualizerClock: satu sumber tick untuk semua equalizer. Normal 66 ms (~15 fps), mode hemat/low-end dan tekanan memori 100 ms (10 fps).
  Sebelumnya 50 ms (20 fps).
- Equalizer kapsul portrait (CompactIsland): BERHENTI saat panel expanded terbuka. Sebelumnya tetap berjalan karena kapsul
  yang memudar di bawah panel masih ter-compose. Ini penghematan terbesar yang terbukti dari kode.
- Equalizer kapsul game (GameCapsule): tidak diubah; di mode game kapsul memang tampil.
- Landscape: kapsul portrait tidak di-compose sama sekali (guard !landscapeNow sudah ada); tidak ada equalizer portrait di landscape.

Verifikasi: log EQ_TICKS (count per 10 detik) saat diagnostik aktif. Harapannya ~150 per 10 detik saat kapsul tampil dan musik diputar,
dan nol saat panel expanded terbuka.

Belum dikompilasi di sesi ini.
