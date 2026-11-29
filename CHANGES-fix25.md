# AetherIsland fix25 (dari fix24)

1. Lirik / glow: sudah berjalan sejak sebelumnya. ReadingGlowLine (layer Offscreen) hanya dibuat bila glow aktif,
   musik sedang diputar, dan panel expanded terbuka. Tidak ada perubahan.
2. Artwork kompak: BELUM. Butuh field baru di Media dan penyesuaian pembanding di IslandBus.onlyPositionDrift.
   Nilai hematnya kecil sebelum artwork penuh dilepas, jadi ditunda.
3. Artwork saat jeda lama: setelah 3 menit dijeda (layar menyala), artwork dilepas. Saat dilanjutkan, didekode sekali lagi.
   Selama dijeda dan sudah dilepas, dekode tidak diulang (PAUSE_ART_RELEASED).
4. providerArt: dilepas setelah salinan terbitan dibuat (releaseStaleProviderArt(null)), tidak lagi menunggu ganti lagu.
5. Callback sesi media: dilepas saat layar mati (MediaWatch.pauseMediaWatch lewat ResourceGovernor), dipasang ulang
   saat layar menyala lewat resyncMedia.
6. Diagnostik: 19 panggilan IslandDiagnostics.record(...) dengan string terpisah diubah ke recordLazy (string tidak dibangun
   saat diagnostik mati). Sisa 4 panggilan multi-baris belum diubah.
7. Handler: removeCallbacksAndMessages dipanggil di onDestroy untuk service overlay (touch, shrink, lyric, display boost)
   dan listener (pause, trackRestart).

Belum dikompilasi di sesi ini.
