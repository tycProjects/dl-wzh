# AetherIsland fix24 (dari fix23)

Status per poin:

1. CPU saat kapsul diam: equalizer hanya berjalan saat musik diputar dan kapsul terlihat (gerbang yang sudah ada).
   Tick 20 fps normal, 15 fps saat PRESSURE (DeviceProfile.equalizerTickMs).
2. Jendela overlay dilepas saat idle: DITAMBAH masa tenggang 1,5 detik (overlayIdleDispose di
   IslandAccessibilityService). Notifikasi beruntun tidak lagi membangun ulang ComposeView + ViewRootImpl.
3. Objek native tidak dibuat berulang: shader equalizer (pool), tabel metaball, BitmapPool untuk buffer artwork.
   Cache sekunder dilepas lewat ResourceGovernor.
4. Tanpa System.gc(): dihapus dari scheduleTrackGc (WhatsAppNotificationListener). Bitmap dilepas eksplisit.
5. Offscreen: LyricGlow tetap Offscreen karena masking DstIn membutuhkannya; layer banner hanya transien (sudah benar).
6. Wakeup: BATTERY_CHANGED sudah difilter per persentase/status; mode hemat daya memakai tick 66 ms.
7. Alokasi panas: ikon aplikasi sudah LRU maks. 2 entri dan dilepas lewat ResourceGovernor.

Baru: util/ResourceGovernor.kt dengan tier ACTIVE / IDLE / SCREEN_OFF / PRESSURE. Subsistem mendaftar satu callback
dan hanya dipanggil saat tier berubah. Tidak ada polling.

Verifikasi: dumpsys meminfo com.faris.island (Native Heap, Graphics, ViewRootImpl), dumpsys cpuinfo saat idle,
logcat/diagnostik RESOURCE_TIER dan RENDERER_STOP reason=hidden_after_grace. Belum dikompilasi di sesi ini.
