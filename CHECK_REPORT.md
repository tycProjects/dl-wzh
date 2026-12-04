# BlastBot — Audit Lanjutan Berdasarkan Video

Tanggal: 2026-12-04  
Judul: **BlastBot** (tidak diubah)

## Bukti dari video pengguna

Video berdurasi sekitar 7,47 detik. Pada frame yang diperiksa, tray dan susunan papan tampak tetap sama setelah beberapa detik; tidak terlihat satu kepingan berhasil ditempatkan. Ini konsisten dengan gesture yang tidak dikenali sebagai drag oleh game, tetapi video kamera tidak cukup untuk memastikan koordinat sumber/tujuan yang tepat.

## Temuan dan perbaikan pada versi ini

1. **Gesture sebelumnya terlalu singkat dan langsung bergerak.** Versi sebelumnya mengirim satu garis selama 420 ms. Itu lebih menyerupai swipe cepat dan tidak memberi waktu tekan awal yang cukup bagi game untuk menangkap kepingan. Sekarang gesture dibagi menjadi dua tahap Accessibility gesture yang saling melanjutkan: tekan/angkat jari tetap di kepingan selama 240 ms, lalu drag selama 900 ms tanpa melepas pointer di antara tahap.
2. **Tidak ada pemeriksaan tray sebelum gesture.** Sebelumnya koordinat sumber bisa tetap di-clamp ke tepi layar bila hasil scan salah. Sekarang sumber wajib berada di bawah papan, dalam rentang tray yang diharapkan, dan di dalam layar. Titik yang tidak valid menghentikan Auto Play, bukan digeser ke koordinat lain.
3. **Clamp dapat menyamarkan koordinat salah.** Penggunaan clamp pada titik gesture dihapus. Koordinat di luar batas sekarang ditolak agar tidak berubah menjadi drag ke tepi layar yang tidak disengaja.
4. **Indikator proses.** Status kini membedakan tahap menahan kepingan dan menggeser kepingan; status pill yang selalu terlihat tetap dipertahankan.
5. **Stop saat tahap tekan.** Jika sesi dihentikan atau berganti generasi setelah tahap tekan selesai, tahap lanjutan mengangkat pointer di titik asal, bukan melanjutkan drag ke papan.

## Pemeriksaan yang dilakukan

- Membaca video pengguna dan memeriksa frame pada beberapa titik waktu. Tidak terlihat kepingan berpindah ke papan pada frame sampel.
- Meninjau `GameAccessibilityService.java`, khususnya gesture start/continue, callback, generation check, dan status.
- Meninjau `ScreenCaptureService.java`, khususnya koordinat sumber/tujuan, pemetaan skala, validasi tray, serta alur Stop/Start.
- `BlastSolver.java` dikompilasi ulang dengan `javac -Xlint:all` tanpa error.
- Pemeriksaan sintaks Java untuk perubahan layanan tidak dapat menjadi pengganti kompilasi Android; Android SDK (`android.jar`) dan Gradle tidak tersedia di lingkungan ini.
- Pemeriksaan XML dan solver terdahulu tetap berlaku karena file solver/XML tidak diubah pada patch ini. Tes tersebut bukan tes gesture Android.

## Belum dapat dinyatakan lulus

- APK build, install, dan runtime Android.
- Gesture drag di HP pengguna. Accessibility dapat melaporkan gesture selesai walau game tidak menerima drop; hanya uji perangkat nyata yang dapat memastikannya.
- Akurasi deteksi koordinat tray/papan pada semua tema, skala layar, iklan, dan versi Block Blast.
- Stabilitas sesi panjang, konsumsi baterai, dan variasi vendor Android.

## Status akhir

**Bug ditemukan dan diperbaiki pada jalur gesture serta validasi koordinat. Zero bug tidak dapat dijamin.** Perubahan ini memperlambat drag dan menolak koordinat yang tidak masuk akal. Jalankan dahulu dalam mode **Rekomendasi** dan pastikan highlight berada pada sel yang benar sebelum mencoba **Otomatis Seret**. Build APK dan tes langsung masih wajib dilakukan.
