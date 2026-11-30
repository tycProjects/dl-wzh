# EmonCamera

Kamera liquid glass dengan Live Photo (Motion Photo), zoom 0.6x / 1x / 2x / 5x, dan galeri sendiri.

## Build
**Android Studio:** Open folder ini → tunggu Gradle sync → Run / Build > Build APK.

Butuh internet saat Gradle sync pertama (mengunduh library, termasuk ML Kit untuk blur latar).

## Live Photo
- Format file: Motion Photo (JPEG + XMP + MP4 di ujung file), tersimpan di `Pictures/EmonCamera`.
- Galeri: Live otomatis berputar sekali saat dibuka, tahan layar untuk memutar ulang.
- Bagikan → pilih **Video MP4** untuk TikTok / Instagram / WhatsApp (mereka memutar sebagai video).
- Bagikan → **Live** mengirim file Motion Photo asli (bergerak di Google Foto).

## Zoom 0.6x
Tombol 0.6 selalu ada di kamera belakang. Jika HP punya zoom < 1x di lensa utama, itu yang dipakai;
jika tidak, app pindah ke lensa ultra-wide terpisah (bila HP mengizinkan akses). Kalau HP tidak
membuka lensa ultra-wide ke aplikasi pihak ketiga, muncul pesan "tidak terdeteksi".

## Stabilizer (v2.1)
Stabilizer memakai OIS (optik) dan EIS (elektronik) bawaan HP lewat Camera2. OIS aktif terus; EIS aktif saat
mode Video atau Live (sedikit memotong bidang pandang). Tombol **STABILIZER ON/OFF** muncul di atas tombol zoom,
dan bisa diatur juga di Pengaturan. Jenis yang didukung HP tampil di Pengaturan. Berlaku untuk klip Live Photo juga.

## Zoom halus (v2.1)
- Animasi tombol 0.6 / 1 / 2 / 5 memakai skala logaritmik + easing halus.
- Cubit layar melewati 1x ke dalam pindah ke ultra-wide 0.6x, dan keluar lagi kembali ke lensa utama.
- Saat pindah lensa, frame terakhir dibekukan lalu memudar (tidak ada kedip layar hitam).

## Penjernih (v2.2)
Memperjelas foto: mode tepi + peredam noise kualitas tinggi dari ISP kamera (tingkat Standar/Kuat, jika HP mendukung),
lalu penajaman lokal, kontras, dan warna diproses saat menyimpan. Tingkat: Mati / Lembut / Standar / Kuat.
Ganti cepat lewat tombol **JERNIH** di layar kamera, atau di Pengaturan. EXIF tetap dipertahankan.

## Pengaturan Live Photo (v2.2)
Durasi 2-5 dtk, momen foto (awal/tengah/akhir), rekam suara, putar otomatis di galeri, getar saat selesai,
dan simpan klip MP4 terpisah. Tombol **LIVE 3s** di layar kamera mengganti durasi dengan cepat.

## Perbaikan Live "jadi foto biasa" (v2.2)
- Galeri mengenali Live dari ISI file (XMP Motion Photo), bukan hanya dari nama LIVE_.
- Kalau jepretan foto gagal tapi klip jadi, foto diambil dari frame klip sehingga tetap Live.
- Hasil Live diperiksa ulang setelah disimpan; ekstraksi klip di galeri memakai file sementara agar tidak korup.

## Live Photo ala iPhone (v2.3)
- **Pra-rekam**: saat mode Live aktif, kamera merekam bergulir (segmen ~7 dtk, otomatis dibuang). Saat rana ditekan,
  klip berisi bagian SEBELUM jepret + SESUDAH jepret (dipotong tanpa re-encode lewat `ClipTrimmer`), foto diambil tepat di momen jepret.
  Seberapa banyak sebelum/sesudah diatur lewat "Momen foto" (awal 30% / tengah 50% / akhir 70% dari durasi).
- Kalau pra-rekam belum siap (baru dibuka / HP tidak mendukung), otomatis memakai mode lama (rekam setelah jepret).
  Bila gagal 3 kali berturut-turut, pra-rekam dimatikan sendiri untuk sesi itu.
- **Framing sama**: foto dan klip memakai bidang pandang 3:4 yang sama (CameraX ViewPort), jadi peralihan foto -> video tidak melompat.
  Bila HP tidak mendukung, otomatis kembali tanpa ViewPort.
- **Pemutar galeri**: crossfade halus foto <-> klip (TextureView), baru memudar masuk setelah frame pertama tampil
  (tanpa kedip hitam), getar saat ditahan, dan klip dengan rasio sedikit berbeda di-center-crop.
- Pra-rekam hanya jalan saat layar kamera terlihat & mode Foto + Live; mati saat Galeri/Pengaturan/Video terbuka (hemat baterai).
  Bisa dimatikan di Pengaturan > Live Photo > Pra-rekam.

## Mode baru (v2.4)
Pemilih mode bisa digeser: FOTO, VIDEO, PRO, SELANG WAKTU, PANORAMA, VIDEO GANDA.

- **Selang waktu**: ambil bingkai dari preview tiap 1/2/3/5/10/30 dtk (chip "TIAP n DTK"), disusun jadi video H.264 30 fps
  (`TimelapseEncoder`). Layar tetap menyala; berhenti otomatis & tersimpan kalau aplikasi ditinggalkan.
- **Panorama**: geser kamera pelan ke satu arah. Bingkai dicocokkan lewat gambar (`PanoramaStitcher`), exposure & WB dikunci,
  lalu disambung dengan transisi halus. Maks 18 bingkai kunci.
- **Video ganda**: kamera belakang + depan sekaligus (CameraX ConcurrentCamera, Android 11+ dan HP yang mendukung).
  Disimpan sebagai DUAL_BELAKANG_* dan DUAL_DEPAN_* di Movies/EmonCamera. Tap jendela kecil untuk menukar kamera utama.
- **Pro**: ISO, kecepatan rana (1/8000 s - 2 dtk), fokus manual, dan white balance (Siang/Mendung/Pijar/Neon).
  Butuh dukungan MANUAL_SENSOR dari HP; tombol RESET mengembalikan ke otomatis.

## Penyempurnaan (v2.5)
- Pemilih mode: warna beralih halus, item terpilih otomatis bergulir ke tengah, getar tick saat ganti mode.
- Chip (STAB / JERNIH / LIVE / TIAP n DTK), panel Pro, dan toast muncul-hilang dengan animasi; toast pindah ke atas agar tidak menutup bidikan.
- Spinner "Mempertajam foto / Menjahit panorama / Menyimpan selang waktu" selama proses latar belakang.
- Panorama: garis pemandu di tengah, panah bergerak searah geser, bar progres beranimasi. Di galeri, panorama tampil tinggi 70% layar dan bisa digeser ke samping (resolusi penuh).
- Video ganda: jendela kecil bisa diseret, tap untuk menukar kamera, muncul dengan animasi.
- Slider Pro tidak lagi membanjiri kamera (perubahan digabung ~45 ms, selalu memakai nilai terbaru).
- Thumbnail galeri memantul saat ada hasil baru; titik rekam berkedip; tombol rana beralih warna halus.
- Perbaikan: ketukan rana saat panorama/selang waktu sedang disimpan kini diabaikan (sebelumnya bisa memulai rekaman baru),
  timer frame beku tidak lagi menghapus frame yang lebih baru, file sementara selang waktu ikut dibersihkan.

## Blur latar belakang (v2.6)
- **Mode POTRET**: orang dipisahkan dari latar (ML Kit Selfie Segmentation, model ikut di aplikasi, jalan offline), latar diburamkan,
  orang tetap tajam. Kekuatan blur diatur lewat slider di layar kamera (0-100%) atau default di Pengaturan > Potret.
  Tersimpan sebagai `POTRET_*`; foto asli (`IMG_*`) ikut disimpan agar bisa diedit lagi (bisa dimatikan).
- **Editor di galeri**: buka foto biasa, tekan tombol blur (ikon di kanan atas), geser slider dengan pratinjau langsung,
  lalu **Simpan salinan** (`BLUR_*`). Foto asli tidak diubah.
- Tanpa orang di foto: blur memakai fokus elips di tengah. Bila blur gagal (memori/model), foto tetap tersimpan biasa.
- Kekuatan blur relatif terhadap ukuran foto, jadi pratinjau dan hasil resolusi penuh terlihat sama (foto > 16 MP diperkecil).
- Folder `.github` (workflow build otomatis GitHub) sudah dihapus dari proyek.

## v2.6.1 (perbaikan build)
- Memperbaiki error "unresolved references (setClarity, setLiveSeconds, setStabilizer, setTlInterval)": properti `var x ... private set`
  yang namanya sama dengan `fun setX(...)` bentrok di sebagian compiler. `AppSettings` sekarang memakai state privat + `val` pembaca + `fun setX`,
  dan fungsi `setMode`/`setPro*` di `CameraEngine` diganti nama jadi `selectMode`/`updatePro*`.
