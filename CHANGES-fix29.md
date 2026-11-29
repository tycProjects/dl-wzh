# AetherIsland fix29 (dari fix28)

1. Cooldown restart: 10 menit -> 3 menit (RESTART_COOLDOWN_MS).
2. Restart saat ganti orientasi: tidak membuka aplikasi dan tidak menampilkan toast.
   - Jalur restart rotasi memanggil forceStopRestoreAccessibilityAndRelaunch dengan launcher = null.
     buildScript hanya menambahkan `am start` bila launcher tidak null, jadi aplikasi tidak dibuka lagi.
   - Toast "Memulai ulang aplikasi…" hanya ada di MainActivity.hardRestart (restart dari pengaturan),
     jalur rotasi tidak memanggilnya.
3. Bentuk kapsul di perangkat selain yang sebelumnya berhasil: profil AUTO sekarang selalu memakai ukuran pil iPhone
   170x32 dp. Sebelumnya ukuran mengikuti lubang kamera yang terdeteksi (110x34 atau 124x36), sehingga bentuknya
   tidak mirip iPhone. Pelebaran otomatis agar menutupi lubang kamera tetap berjalan (CutoutProfile.resolve).
4. Animasi lebih mengalir: pegas lebih lambat dan kurang memantul.
   - BASE_STIFFNESS 370 -> 230.
   - Damping: LOW 0,90 -> 0,94; MEDIUM 0,84 -> 0,90; HIGH 0,78 -> 0,86.
5. Metaball (efek gooey saat morph): MAX_BLUR_DP 6 -> 10, MAX_K 18 -> 9, supaya penggabungan bentuk lebih lembut dan utuh.

Belum dikompilasi dan belum diuji di perangkat. Nilai pegas dan metaball perlu dinilai secara visual.
