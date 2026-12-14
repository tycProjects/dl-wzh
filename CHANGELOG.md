# Changelog Aether Island

## v131 (versionCode 251, versionName 1.24.42)
- Now Bar Samsung disembunyikan saat mode hanya musik dan "Bersihkan ikon status bar" aktif. Caranya dengan mengatur `now_bar_enabled` di namespace `system` lewat Shizuku.
- Saat layar kunci tampil, nilai asli dikembalikan supaya Now Bar tetap muncul di lock screen. Saat buka kunci, disembunyikan lagi.
- Nilai asli disimpan di SharedPreferences dan dipulihkan saat fitur dimatikan.
- Belum diketahui: apakah `now_bar_aod_enabled` juga perlu diatur. Setting ini belum diubah.
- Dynamic Island bawaan belum ditangani. Belum ada setting yang terbukti mengontrolnya.
- Belum diverifikasi: build, test, dan perilaku di HP.

## v130 (versionCode 250, versionName 1.24.41)
- Mode hanya musik: notifikasi masuk tidak lagi menyembunyikan kapsul, dan pesan tidak lagi memunculkan indikator. Banner dan panggilan tetap disembunyikan.
- Dihapus: mekanisme sembunyi-kapsul sementara saat notifikasi (`notificationHidden`, `hideCapsuleForNotification`, `isPopupForHide`, `isMediaNotificationFor`, `replayingMissed`).
- Belum diubah: setting "Bersihkan ikon status bar" (Shizuku) hanya menyembunyikan ikon notifikasi biasa. Now Bar Samsung dan Dynamic Island bawaan belum disembunyikan.
- `PopupGate` dan `PopupGateTest` tidak dipakai lagi di kode produksi, belum dihapus.
- Belum diverifikasi: build dan test di Codemagic.

## v129 (versionCode 249, versionName 1.24.40)
- Perbaikan sintaks: komentar dokumentasi `isSingleStepSearch` di `AgentIntentClassifier.kt` yang terpotong saat pembersihan kode mati. Isi kode tidak berubah.
- Versi naik satu kali dari v128.

## v128 (versionCode 248, versionName 1.24.39)
- Kecepatan 1.0 di pengaturan sekarang dijalankan setara 1.4x untuk semua animasi island: banner telepon dan WhatsApp, kapsul, kapsul game, panel AI, efek kecil, dan animasi expand. Angka di pengaturan tidak berubah. Helper baru di `island/IslandMotionSpeed.kt` (`speedSpring`, `islandTween`, `islandMicroSpringBoosted`).
- Morph utama dan pantulan landscape tidak diubah lagi: sudah memakai kecepatan sendiri.
- Kecepatan animasi landscape sekarang berpengaruh pada buka dan tutup landscape (`morphSpeedSettings`).
- Mode simple: helper panel dan shell yang tidak dipakai dihapus. `capsuleAlpha` tetap karena dipakai.
- Kode mati dihapus: `shouldTryNextRoute`, `inferTask`, `sectorForUrl`, `isDeviceCommand`, beserta test-nya.
- Belum diverifikasi: build dan test di Codemagic.

## v126 (versionCode 247, versionName 1.24.38)

### Kapsul dan expand tetap saat ganti lagu (penyebab yang terbukti dari kode)
- Penyebab: saat ganti lagu, sesi media bisa sementara berada di keadaan yang tidak dikenali pemilihan sesi (SKIPPING_TO_NEXT, SKIPPING_TO_PREVIOUS, SKIPPING_TO_QUEUE_ITEM, FAST_FORWARDING, REWINDING, NONE). `isLiveMedia` menganggap keadaan itu tidak hidup, sehingga `activeController` menjadi null.
- Akibatnya `updateMedia(null)` memanggil `IslandBus.clearMedia()`, yang mengubah `islandState` menjadi HIDDEN dan mengosongkan `current`. Expand ikut tertutup. Di mode hanya musik, `shouldShowOverlay` lalu mengembalikan false dan window overlay dilepas. Kapsul baru muncul lagi saat event PLAYING berikutnya, dalam bentuk compact.
- Perbaikan: aturan pemilihan dipindah ke `service/MediaSelectionPolicy.kt` (fungsi murni).
  - Keadaan transisi dianggap hidup dan diberi peringkat yang sama dengan BUFFERING.
  - Jika tidak ada sesi hidup, sesi aktif sebelumnya dipertahankan bila masih ada, tidak di-dismiss, dan sedang NONE.
  - Sesi yang benar-benar STOPPED, ERROR, atau hilang tetap mengosongkan kapsul.
- Tes: `MediaSelectionPolicyTest`.

## Belum diverifikasi
- Keadaan sesi apa yang sebenarnya dilaporkan pemutar di perangkat saat ganti lagu. Jalurnya terbukti dari kode, tetapi pemutar mana yang memicunya belum dikonfirmasi. Cek log `MEDIA_SESSION_SELECTED` (state=...) saat ganti lagu.
- Pop-up notifikasi yang menyembunyikan kapsul sebentar di perangkat.

## v125 (versionCode 246, versionName 1.24.37)

### Mode hanya musik: kapsul tetap saat ganti lagu
- Notifikasi pemutar musik (kategori transport, membawa media session, atau dari aplikasi pemutar aktif) tidak lagi menyembunyikan kapsul lewat jalur notifikasi. Ini perbaikan untuk notifikasi senyap, bukan penyebab hilangnya kapsul saat ganti lagu (lihat v126).
- Notifikasi senyap tidak menyembunyikan apa pun. Hanya pop-up (importance HIGH) yang menyembunyikan kapsul sebentar, sekitar 2,5 detik, lalu muncul lagi.
- Pop-up yang diblokir Jangan Ganggu tidak menyembunyikan kapsul. Ini berlaku di jalur dengan ranking dan di jalur fallback tanpa ranking (fallback mengharuskan DND mati).
- Logika ada di `service/PopupGate.kt` dan dipakai oleh `WhatsAppNotificationListener`. Tes di `PopupGateTest`.

### Koreksi audit v124
- Audit impor v124 hanya memeriksa file Kotlin. File Java (`engine/lyrics`, `system/IIslandShellService`) tidak ikut terbaca karena regex impor tidak menerima `;`. Sekarang sudah dicakup dan tidak ada impor yang hilang atau tidak terpakai.
- Manifest diperiksa: semua komponen internal punya kelas sumber. Entri yang tidak ditemukan adalah package untuk `<queries>`, nama permission, dan `ShizukuProvider` dari library.
- Semua referensi `R.*` ada di folder res, dan `R.style`/`R.drawable` yang dipakai benar-benar ada.

## Belum diterapkan
- Pengali 1.4x untuk banner, kapsul, kapsul game, panel AI, dan efek kecil (lihat v124).
- Kontrol kecepatan landscape belum berpengaruh.

## Belum diverifikasi (v125)
- Notifikasi pop-up yang menyembunyikan kapsul sebentar di perangkat, dan notifikasi senyap yang tidak menyembunyikan apa pun.

## v124 (versionCode 245, versionName 1.24.36)

### Kecepatan animasi
- Pengaturan kecepatan animasi 1.0 sekarang dijalankan setara 1.4x. Nilai yang tampil dan tersimpan tetap 1.0.
- Pengali terpusat di `core/MotionSpeed.kt`. Dipakai oleh gerak morph dan pegas utama (`IslandMotion`, `IslandRoot`) dan delay di `ExpandedIsland`. Koreksi: belum semua animasi memakainya. Banner (`WhatsAppBanner`, `CallBanner`), kapsul (`CompactIsland`, `MicroMotion`), kapsul game (`GameIsland`), panel AI (`AiPanel`), dan efek kecil (`TouchLight`, `Companions`) masih berjalan di 1.0x.
- Batas atas kecepatan efektif naik menjadi 2.8 agar pengaturan 2.0 tetap berjalan penuh.
- Pengaturan kecepatan landscape tidak dibaca oleh animasi mana pun, sehingga tidak ikut berubah. Akibatnya kontrol "Kecepatan animasi landscape" di pengaturan tidak berpengaruh apa pun. Perlu keputusan: dihubungkan ke animasi landscape atau disembunyikan.

### Audit kode (tanpa perubahan perilaku app)
- Tambah `MotionSpeedTest` untuk pengali 1.4x, batas bawah dan atas, serta konstanta `ANIMATION_SPEED_BOOST`.
- `tools/verify_package.py`: path paket lama `com/android/island` diganti ke `com/faris/island`, dan check jelly tutup diganti dengan invarian yang berlaku sekarang (istilah jelly tidak lagi ada di `IslandRoot`). Skrip tidak lagi crash.
- `tools/check_project.py`: pemanggilan parser tree-sitter disesuaikan ke API versi 2.x (`get_language`). Pemeriksaan sintaks Kotlin dan Java sekarang benar-benar berjalan: 0 error.
- `ARCHITECTURE.md` diperbarui dari kode (`architecture_map.py --update`).
- Audit impor (Kotlin saja pada v124, lihat koreksi di v125): tidak ditemukan impor internal yang hilang atau tidak terpakai.

## Belum diverifikasi
- Kecepatan animasi di perangkat: morph dan pegas utama terasa setara 1.4x dari sebelumnya. Banner dan panel AI belum.

## v123 (versionCode 244, versionName 1.24.35)

### Ganti lagu tanpa kedip
- Artwork lagu lama tetap tampil sampai decode lagu baru selesai, lalu memudar ke artwork baru. Sebelumnya artwork dikosongkan dulu sehingga kapsul dan kartu sempat kosong.
- Bila lagu baru tidak punya artwork, atau decode gagal, artwork lama dilepas dan tidak tertinggal.
- Tinggi lirik tidak di-reset ke dua baris setiap lagu baru, sehingga kartu tidak menyusut lalu membesar lagi.
- Cache lebar lirik di kapsul game tidak dikosongkan saat ganti lagu. Kuncinya sudah memuat teks, font, dan gaya, dan jumlahnya dibatasi 64 entri.

## Belum diverifikasi
- Build dan tampilan ganti lagu di perangkat, baik potret maupun landscape.
- Lebar kapsul lirik untuk baris yang baru pertama kali diukur di lagu baru, yang masih bisa berubah sekali.

## v122 (versionCode 243, versionName 1.24.34)

### Lirik
- Tinggi kartu lirik dihitung dari lirik penuh dengan `TextMeasurer` pada lebar slot sebenarnya, tidak lagi dari teks yang sedang diketik atau dianimasikan. Lirik panjang meninggi sampai tiga baris.

### Performa
- Gelombang musik: brush aura dibuat sekali per warna dan ukuran, dan tiga `Path` dipakai ulang. Tidak lagi dibuat setiap frame.
- Putaran sampul berjalan 30 Hz, dan berhenti saat layar mati, terkunci, atau overlay dilepas.
- Sensor tilt kaca optik hanya aktif saat layar terlihat. Uniform shader hanya dikirim saat kemiringan berubah.

### Memori dan cache
- Genre lagu (`ItunesGenre`): 96 menjadi 16 entri.
- Miss skill aplikasi (`AppSkills`): 32 menjadi 8.
- Digest notifikasi: 30 menjadi 20 entri.
- Riwayat notifikasi WhatsApp: 200 menjadi 64 entri.
- Gambar AI di `cacheDir/ai-images` ikut dihapus saat riwayat chat dihapus. Gambar yang dibuat kurang dari 60 detik lalu dibiarkan.

### Pembersihan kode
- Enam impor yang tidak terpakai dihapus.
- Fungsi dan nilai yang tidak pernah dipakai dihapus: `awaitCapsuleLongPress`, `ChipSlot`, `insertMessage`, `updateTopic`, `deleteTopic`, dan `artExpected`.

### Perbaikan build
- Impor `drawscope.translate` ditambahkan di `WaveClock.kt`.
- Anotasi `@Composable` ganda di `AiPanel.kt` dihapus.

## Belum diverifikasi
- Build Gradle dan tes JUnit di perangkat.
- Kartu lirik tiga baris di perangkat, termasuk bar progres yang tidak tertindih.
- Pemakaian RAM dan CPU saat musik diputar dan saat landscape.

## v112 (versionCode 240, versionName 1.24.31)

### Audit perubahan panggilan (v110 dan v111)
- Lebar kapsul berasal dari ukuran notch, bukan dari isi. Menghilangkan teks tidak mengubah lebar kapsul.
- Gelombang musik hanya dikendalikan oleh `nowPlaying`. Mematikannya saat panggilan tidak memengaruhi bagian lain.
- Penanda `isConnected` dan label "Sedang tersambung" di banner sudah diperiksa. Banner untuk panggilan yang sudah tersambung memang tidak tampil (lihat `pushCall`), jadi label itu praktisnya hanya muncul untuk panggilan WhatsApp yang sedang berlangsung.
- Komentar di `pushCall` yang menyebut kapsul menampilkan timer sudah diperbaiki.

### Temuan yang belum diubah
- Pengaturan "Hanya musik" default-nya aktif sejak v97. Dengan pengaturan ini aktif, `pushActivity` memblokir semua panggilan (`blockedByMusicOnly`), jadi kapsul panggilan tidak tampil sama sekali. Perubahan panggilan di v110 dan v111 baru terlihat kalau "Hanya musik" dimatikan.
- Panggilan WhatsApp yang sedang berdering keluar juga dianggap tersambung, karena penanda tersambungnya memakai notifikasi yang sedang berjalan.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Tampilan panggilan di perangkat dengan "Hanya musik" dimatikan.

## v111 (versionCode 239, versionName 1.24.30)

### Kapsul saat panggilan: hitam, hanya avatar
- Saat panggilan tersambung, kapsul compact hanya menampilkan avatar di tempat biasa, tanpa tulisan apa pun. Timer, label "Tersambung", dan titik status dihilangkan.
- Gelombang musik tidak ikut digambar saat ada panggilan, sehingga kapsul tetap hitam polos walaupun musik sedang berputar di latar.
- Jika kontak tidak punya foto, ikon telepon hijau tetap ditampilkan (ikon, bukan tulisan).
- Latar kapsul sudah hitam sebelumnya, tidak diubah.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Tampilan kapsul saat panggilan di perangkat.
- Banner panggilan (CallBanner) yang muncul sebagai kartu terpisah masih menampilkan teks "Sedang tersambung". Itu tidak termasuk perubahan ini.

## v110 (versionCode 238, versionName 1.24.29)

### Nama kontak disembunyikan saat panggilan tersambung
- Saat panggilan tersambung, kapsul tidak lagi menampilkan nama kontak. Di kapsul compact muncul "Tersambung", dan di banner muncul "Sedang tersambung". Timer panggilan (untuk panggilan biasa) tetap tampil seperti sebelumnya.
- Panggilan WhatsApp yang sedang berlangsung juga disembunyikan namanya. Jalur ini sebelumnya tidak punya penanda tersambung, jadi nama selalu tampil.
- Penanda baru `Call.isConnected` di `core/Models.kt`.
- Yang belum disembunyikan: panel expand panggilan (CallIsland) dan foto kontak (avatar). Keduanya masih menampilkan nama dan foto saat tersambung.

### Audit v109
- Default kecepatan animasi 1.0 sudah ada di semua tempat yang diperiksa (`DEFAULT_ANIMATION_SPEED`, data class, fallback DataStore).
- Import `detectTapGestures` yang tidak terpakai di `CompactIsland.kt` dihapus.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Tampilan saat panggilan tersambung di perangkat, termasuk panggilan WhatsApp.

## v109 (versionCode 237, versionName 1.24.28)

### Kecepatan animasi default 1.0
- `DEFAULT_ANIMATION_SPEED`, default `animationSpeed` dan `landscapeAnimationSpeed` (data class dan fallback DataStore) sekarang 1.0, dulu 1.5.
- Pengguna baru dan pengguna yang reset ikut default ini. Pengguna yang sudah menyimpan kecepatan sendiri tidak berubah.
- Tes `defaultSpeedIsOne` menggantikan `defaultSpeedIsOneAndAHalfTimes`. Morph default sekarang menetap sekitar 0,44 dtk (sebelumnya 0,29 dtk di 1.5).
- Komentar kecepatan default diperbarui.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Perasaan animasi di perangkat pada kecepatan 1.0.

## v108 (versionCode 236, versionName 1.24.27)

### Pantulan bawah landscape mulai lebih awal
- Pantulan bawah (jelly) saat buka landscape sekarang mulai di 20 % waktu buka, dulu 50 %. Di kecepatan 1.0 itu sekitar 127 ms, dan pantulan selesai (naik pelan) sekitar 570 ms, sebelum morph menetap di sekitar 633 ms.
- Sebelumnya di kecepatan 1.0 pantulan baru terasa setelah buka hampir selesai.
- Hanya landscape yang berubah. Potret memakai jalur pantulan sendiri dan tidak ikut.
- Tes `landscapeBounceStartsEarlyAndEndsBeforeOpenSettles` mengunci timing ini di kecepatan 1.0.

### Catatan
- Kode saat ini masih mendefinisikan kecepatan animasi default 1.5 (`DEFAULT_ANIMATION_SPEED`). Timing di atas disetel untuk 1.0. Kalau default aplikasi mau diubah ke 1.0, itu perubahan terpisah.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Rasa pantulan di perangkat pada kecepatan 1.0. Nilai 20 % adalah perkiraan dari perhitungan waktu, belum dari pengamatan.

## v107 (versionCode 235, versionName 1.24.26)

### Audit v106
- Ditemukan `settingFocus` terpasang dua kali di `SettingsRow`. Akibatnya sorotan dan bringIntoView dijalankan dua kali. Sudah diperbaiki menjadi satu.
- Peta `SettingsSectionMembers` sudah dicek: 12 section dan 34 judul, semuanya ada di indeks pencarian. Tidak ada kunci section yang tidak punya pemilik di layar.
- Tidak ada judul ganda di indeks pencarian.
- Hanya empat file yang berubah dibanding v105: changelog, versi, `UiKit.kt`, dan `HomeScreen.kt`.
- Import `CircleShape` yang tidak terpakai di `HomeScreen.kt` dihapus (sudah ada sejak sebelum v106).

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Perilaku di perangkat: apakah section yang baru terbuka sudah selesai animasinya saat scroll dijalankan. Kalau belum, posisi scroll bisa sedikit meleset.
## v106 (versionCode 234, versionName 1.24.25)

### Pencarian pengaturan membuka section dulu
- Hasil pencarian kini membuka section yang tertutup lebih dulu, lalu men-scroll ke baris dan menyorotnya sekali. Berlaku untuk baris di dalam `SliderGroup` (misalnya "Ukuran font lirik" di "Ukuran & ketebalan lirik") dan di dalam header "Gerak lentur".
- Baris tombol dan switch (`SettingsRow`, termasuk `SwitchRow`) sekarang juga ikut di-scroll dan disorot. Sebelumnya hanya slider.
- Peta section dan judulnya ada di `SettingsSectionMembers` (UiKit.kt), hanya untuk judul yang ada di indeks pencarian.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Perilaku di perangkat: apakah section terbuka dengan benar, dan apakah sorotan terlihat jelas.
- Judul yang tidak ada di indeks pencarian, misalnya "Getaran halus", tidak otomatis membuka section.

## v105 (versionCode 233, versionName 1.24.24)

### Rapi-rapi repo
- `README.md` di folder utama dihapus. Dokumentasi arsitektur ada di `ARCHITECTURE.md`, dan catatan perubahan di `CHANGELOG.md`.
- `tools/engine-tests/README.md` tidak diubah, karena dirujuk dari `ARCHITECTURE.md`.

### Tampilan UI
- Tidak ada perubahan visual di versi ini. Bagian UI yang ingin dirapikan perlu ditentukan dulu.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
## v104 (versionCode 232, versionName 1.24.23)

### Lirik panjang di kartu expand potret
- Sebelumnya lirik dibatasi tiga baris, dan kartu hanya bertambah satu baris. Lirik yang lebih panjang tetap terpotong dengan elipsis, dan kartu tidak memanjang sesuai kebutuhan.
- Sekarang kartu bertambah sesuai jumlah baris lirik, sampai maksimum empat baris (dua bawaan + dua tambahan). Lirik yang lebih panjang dari empat baris tetap dipotong, supaya kartu masuk jendela gambar.
- Batas ini dinyatakan dalam satu konstanta `LYRIC_MAX_EXTRA_LINES` di `LyricSlot.kt`. Area sentuh ikut membesar karena membaca nilai yang sama.
- Tes `LyricExtraLinesTest` diperbarui sesuai batas baru.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Tinggi kartu saat lirik empat baris di perangkat, terutama apakah masih pas di layar dengan ukuran font besar.
- Apakah lirik yang lebih dari empat baris sudah cukup untuk kebanyakan lagu, atau perlu batas lebih tinggi.

## v103 (versionCode 231, versionName 1.24.22)

### Hasil audit v102
- Klaim "notifikasi tidak bergetar saja" di v102 salah. Kode menyembunyikan kapsul untuk semua notifikasi masuk dari aplikasi lain yang tidak berjalan terus (ongoing). Teks ini sudah diperbaiki.
- Ditemukan konflik: setiap update state memaksa kapsul kembali `VISIBLE`, sehingga penyembunyian notifikasi (dan juga panel AI) bisa dibatalkan dalam beberapa detik. Sudah diperbaiki.
- Ditemukan replay saat listener tersambung ulang memicu penyembunyian kapsul. Sudah dikecualikan.

### Perbaikan
- Visibilitas overlay sekarang mengikuti status penyembunyian (`overlayHidden`), tidak lagi dipaksa `VISIBLE` saat ada update state. Ini juga memperbaiki panel AI yang bisa muncul kembali saat ada update state.
- Replay notifikasi yang terlewat saat listener tersambung ulang tidak menyembunyikan kapsul.

## v102 (versionCode 230, versionName 1.24.21)

### Mode hanya musik: notifikasi menyembunyikan kapsul sebentar
- Saat "Hanya musik" aktif, setiap notifikasi masuk dari aplikasi mana pun menyembunyikan kapsul selama 2,5 detik, lalu kapsul muncul lagi. Notifikasi baru di tengah jeda memperpanjangnya.
- Notifikasi yang bisa disembunyikan: yang tidak bergetar, dari aplikasi lain, dan yang tidak berjalan terus (ongoing).
- Dikecualikan: notifikasi yang sedang berjalan (misalnya kontrol musik) dan notifikasi milik Aether sendiri. Tanpa pengecualian ini, kapsul akan berkedip terus setiap kali musik diputar.
- Perubahan hanya aktif saat "Hanya musik" menyala. Saat mati, perilaku sama seperti sebelumnya.

### Changelog
- Mulai versi ini, hanya ada satu file `CHANGELOG.md`. File `CHANGELOG-vNN.md` lama dihapus dari repo. Riwayatnya tetap ada di git.

## Belum diverifikasi
- Build Gradle dan tes JUnit.
- Perilaku di perangkat: jeda 2,5 detik, dan apakah kapsul berkedip terlalu sering saat banyak notifikasi masuk.
- Perilaku saat notifikasi masuk bersamaan dengan panel AI atau panel notifikasi terbuka.
