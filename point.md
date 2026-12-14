# POINT — AetherIsland fix141: unified jelly open/close motion

## Tujuan perubahan
Memperbaiki animasi buka/tutup Dynamic Island agar morph dan pantulan jelly terasa sebagai satu gerakan fisik yang menyatu, mempunyai ekor yang terlihat, tidak terlambat, dan tidak menjalankan dua animasi pantulan secara tumpang tindih.

## Temuan pada source fix141
- `IslandRoot.kt` menggerakkan `progress` dengan `islandMorphSpring`, lalu setelah morph selesai menaikkan `jellyKick`.
- `LaunchedEffect(jellyKick)` menjalankan `jellyImpulse` sebagai spring kedua. Akibatnya pantulan baru dimulai setelah morph selesai.
- `progress.snapTo(target)` memotong overshoot spring morph sebelum overshoot itu bisa dipakai sebagai deformasi jelly.
- Shell dan kapsul membaca `jellyImpulse.value`, bukan gerak/kecepatan spring morph yang sedang berlangsung. Ini menyebabkan pantulan terasa seperti animasi terpisah dan telat.

## Perubahan yang diterapkan
### 1. Satu sumber animasi
- `IslandRoot.kt`: hanya `progress: Animatable<Float>` yang menggerakkan morph.
- `jellyImpulse`, `jellyKick`, dan `LaunchedEffect(jellyKick)` dihapus.
- `progress.animateTo(...)` menggunakan `islandMorphSpring(...)` dan dibiarkan menyelesaikan overshoot serta recoil secara alami.
- `progress.snapTo(target)` hanya dilakukan setelah spring selesai, untuk menghapus residu numerik yang sangat kecil.
- `jellyBusy` sekarang mengikuti masa hidup spring morph saja, agar panel tidak dilepas sebelum pantulan selesai.

### 2. Deformasi jelly dari posisi dan velocity spring yang sama
- `IslandJelly.kt`: fungsi `jellyMorphPulse(progress, velocity, target, elasticity)` mengubah displacement dan velocity spring menjadi pulse bertanda.
- Saat buka, overshoot ke bawah menghasilkan pulse positif: tepi bawah memanjang dan sisi kiri/kanan menyempit.
- Saat spring berbalik, pulse menjadi negatif: bagian bawah recoil ke atas dan sisi melebar.
- Saat tutup, arah perhitungan dibalik sehingga deformasi mengikuti arah masuk ke kapsul.
- Pulse dibatasi agar tidak menghasilkan skala ekstrem.
- Tidak ada coroutine, timer, atau animation clock baru.

### 3. Ekor morph tetap terlihat
- `IslandMotion.kt`: `jellyTailGain(NONE)` sekarang tetap non-zero. Ekor adalah bagian dari morph dan tidak bergantung pada apakah pengguna mengaktifkan pantulan.
- Envelope ekor tetap mengikuti progress morph; overshoot/recoil spring yang sama ikut memperlihatkan deformasi di dekat tujuan.
- Path ekor tetap menggunakan `IslandMorphJellyShape` yang ringan dan dipakai di shell bersama untuk portrait, landscape, dan game mode.

### 4. Tes regresi
- `IslandJellyMorphTest.kt` diganti menjadi tes untuk pulse dari spring tunggal:
  - pantulan buka: stretch positif lalu recoil negatif;
  - pantulan tutup: arah travel terbalik tetapi urutan stretch/recoil tetap benar;
  - elasticity NONE tidak menghasilkan bounce;
  - geometri neck/outline tetap diuji.
- `IslandMotionTest.kt`: ekspektasi ekor diperbarui agar tetap ada saat bounce NONE.

## File yang diubah
- `app/src/main/java/com/faris/island/island/IslandRoot.kt`
- `app/src/main/java/com/faris/island/island/IslandJelly.kt`
- `app/src/main/java/com/faris/island/island/IslandMotion.kt`
- `app/src/test/java/com/faris/island/island/IslandJellyMorphTest.kt`
- `app/src/test/java/com/faris/island/island/IslandMotionTest.kt`

## Audit dan batas verifikasi
- Pemeriksaan referensi: tidak ada lagi `jellyImpulse`, `jellyKick`, `jellyImpulseSpring`, atau `jellyKickVelocity` di source/test yang diperiksa.
- Pemeriksaan import: tidak ditemukan import duplikat di lima file yang diubah.
- Tes Gradle belum dapat dijalankan di lingkungan ini: Gradle wrapper mencoba mengunduh Gradle 8.9, tetapi koneksi jaringan tidak tersedia (`UnknownHostException: services.gradle.org`). Karena itu perubahan belum diklaim berhasil dikompilasi atau lulus tes runtime.
- Build dan uji visual di perangkat tetap perlu dilakukan untuk memeriksa feel animasi aktual pada portrait, landscape, dan game mode.

## Catatan lanjutan
Jika pantulan di perangkat terasa terlalu kuat/lemah, tuning utama ada pada:
- `MORPH_STIFFNESS` dan `jellyDamping(...)` di `IslandMotion.kt`;
- `velocityLead` dan batas pulse `-0.30f..0.30f` di `jellyMorphPulse(...)`;
- `jellyTailGain(...)` untuk kekuatan siluet ekor.
Jangan menambahkan animator jelly kedua; semua deformasi harus tetap mengambil progress dan velocity dari spring morph yang sama.

## fix143 — single terminal jelly rebound (2026-12-01)

### Analysis of fix142
- The root morph progress used an under-damped spring, which could itself overshoot and rebound.
- `jellyMorphPulse()` then read the same overshoot and velocity to add another deformation. This layered two bounce sources onto one transition.
- Geometry spring defaults could also be under-damped, allowing size/position to add another bounce.

### Implemented correction
- Root morph and geometry springs are critically damped by default; the root explicitly uses critical damping and starts a retarget with zero initial velocity. This keeps the main travel monotonic, including a direction reversal.
- Removed `jellyMorphPulse()` and its velocity/overshoot-based deformation.
- Added `jellyTerminalPulse()`, a single bounded signed cycle in the final 22% of travel: one lower-edge stretch, one recoil with side widening, then exactly zero at the endpoint. Closing uses the same cycle in reverse travel coordinates.
- Both shell and capsule receiver use the same pulse. There is no second spring, delayed kick, or post-morph bounce.
- The visible mid-travel origin/destination tail remains separate from the terminal bounce.

### Regression checks added
- Opening and closing pulse direction.
- No-bounce elasticity preset.
- Bounded pulse amplitude and exactly one positive-to-negative lobe transition.
- Zero deformation at and beyond the endpoint.
- Default morph and geometry springs are critically damped.

### Validation
- Static scan passed across 149 main Kotlin files and 97 test Kotlin files; changed Kotlin files passed delimiter-balance checks; ZIP integrity passed.
- Gradle unit tests/build could not be executed because Gradle 8.9 is not cached and the wrapper cannot reach `services.gradle.org`. Build success is therefore not claimed.


## fix144 — Natural spring rebounds (2026-12-01)

### User requirement
- The open/close morph should use low damping and naturally rebound about 3–4 times, then settle.
- Stretch and recoil must be part of the same spring response, not a delayed or second animation.
- Lower edge stretches while side edges narrow; on velocity reversal the lower edge recoils and sides widen.
- Keep the upper edge anchored and use the same behavior in open and close directions.

### Implementation
- Removed the old `jellyTerminalPulse()` sine-based terminal cycle entirely.
- The root `progress` Animatable now runs `islandMorphSpring(..., criticallyDamped = false)` for the actual island open/close morph.
- Damping presets are underdamped: LOW 0.35, MEDIUM 0.31, HIGH 0.27; NONE remains critical (1.0). At HIGH, the theoretical spring envelope reaches roughly 0.2% by the fourth peak.
- Spring visibility threshold is 0.001 so the last low-amplitude rebound can naturally settle instead of being cut off too early.
- Both shell and compact capsule sample the same `progress.value` and `progress.velocity` through `jellySpringPulse()`. Velocity sign controls stretch vs recoil; there is no separate animation clock or scheduled pulse.
- Deformation is bounded to ±0.24 to prevent large raw spring overshoot from distorting the shell geometry. The visual travel envelope begins after 24% of travel and is fully active by 72%, remaining active during rebounds. The accessibility overlay height reserve now uses the actual bounded jelly gain instead of the larger theoretical unbounded spring overshoot.
- Removed explicit `initialVelocity = 0f` from `progress.animateTo()`, allowing Compose Animatable to carry velocity across mid-flight direction reversals.
- Layout Dp springs remain critically damped so they do not create another independent rebound on top of the shared root spring.
- Updated regression tests for direction, velocity sign, bounded deformation, damping hierarchy, and expected decay envelope.

### Validation
- Source scan confirms no `jellyTerminalPulse()` references remain.
- Import scan found no duplicate imports.
- Gradle unit tests/build could not be run: wrapper attempted to fetch Gradle 8.9 and network DNS was unavailable (`UnknownHostException: services.gradle.org`). Do not treat this archive as a verified successful Android build until Gradle tests/build run in a connected environment.


## Audit fix145 — 2026-12-01

- Audit of fix144 found a Kotlin compile blocker: `jellyBottomPulse(Float)` and `jellySidePulse(Float)` were each declared twice in the same package (`IslandMotion.kt` and `IslandJelly.kt`).
- Removed the duplicate declarations from `IslandMotion.kt`; the canonical helpers remain beside `jellySpringPulse` in `IslandJelly.kt`. Existing call sites resolve to those package-level helpers.
- Added `IslandJellyTest.kt` regression checks: the configured damping presets produce 3–4 visible underdamped peaks at a 0.001 normalized threshold; forward velocity stretches and reversed velocity recoils; NONE disables deformation.
- Existing open/close architecture remains: one `progress` Animatable, one spring target, velocity-derived deformation, critically damped independent layout measurements, and no delayed jelly animator.
- Duplicate-import scan across Kotlin source/tests: no duplicate import lines found.
- Full Gradle compile/test could not be run in this environment: Gradle 8.9 distribution is not cached and `services.gradle.org` is unreachable. Therefore this archive is source-audited, not build-verified.


## fix172 — perbaikan build dan kecepatan animasi
- `IslandMotion.kt`: menghapus baris sisa fungsi tanpa header (penyebab `Expecting a top level declaration`, baris 199) dan komentar yatim.
- Kecepatan default 0,3 -> 1,0 (`IslandMotion.kt`, `SettingsRepository.kt`). Sebelumnya morph 3x lebih lambat dari konten.
- `islandSpring` (konten) memakai kekakuan morph yang sama dan redaman kritis, sehingga konten dan shell selesai bersamaan.
- `IslandMotionTest.kt`: `defaultSpeedIsDeliberatelySlow` diganti `defaultSpeedIsResponsiveAndCriticallySettled`.
- Catatan: `jellyMorphPulse`, `jellyTailGain`, dan `IslandMorphJellyShape` yang disebut di catatan fix141 tidak ada di source. Jangan dianggap sudah ada.
- Belum dikompilasi atau diuji di perangkat. Pengguna yang sudah menyimpan kecepatan 0,3 perlu mengatur ulang slider.

## fix173 — tempo animasi terlihat
- Default kecepatan 0,5x (dari 1,0x di fix172). Morph selesai sekitar 0,9 dtk, cukup lambat untuk melihat ekor shell.
- Ekor: tepi bawah shell tetap memakai kurva kubik (`closeBottomEase`) sehingga tertinggal dari tepi atas. Tidak diubah.
- Belum diuji di perangkat. Tuning utama: `DEFAULT_ANIMATION_SPEED` dan `JELLY_BOTTOM_STRETCH`.

## fix174 — gelombang, ekor, capsule, dan beban CPU
- Gelombang expanded memakai satu warna dominan artwork (`DominantColor.fromBitmap`), bukan tiga warna dari `topFromBitmap`. Accent pemutar dipakai dulu bila ada. Warna lapisan dibedakan lewat alpha saja.
- Tinggi gelombang: amplitudo 2,4 dp -> 7 dp. Jarak titik path 8 dp -> 10 dp (path lebih ringan).
- Ekor buka: `JELLY_BOTTOM_STRETCH` 0,07 -> 0,12; lobus `openBottomLobe` aktif dari progress 0,70 (sebelumnya 0,80).
- Capsule: `capsuleReceiverScaleX/Y` memakai waktu dipadatkan (x2,5), jadi ketukan selesai di awal buka.
- Beban CPU: penghapusan palet per lagu mengurangi kerja Default dispatcher setiap ganti artwork. Gelombang expanded masih ~20 fps selama memutar dan panel terbuka. Ini sengaja tidak diturunkan.
- Belum diuji di perangkat, dan CPU belum diukur.

## fix175 — audit fix174
- Komentar `capsuleReceiverScale` dipindah ke tempat yang benar. Klaim "penuh pada 40 % awal buka" salah: ketukan selesai pada sekitar 7 % awal buka (0,18 / 2,5 = 0,072).
- Puncak `openBottomLobe` dikoreksi ke sekitar 0,85 (sin puncak di tengah 0,70..1).
- Header gelombang di ExpandedIsland.kt tidak lagi menyebut tiga warna.
- Import: `produceState` tercakup `androidx.compose.runtime.*`. Tidak ada import yang hilang. `DominantColor.fromBitmap` bersifat `internal object` dan dipakai dalam modul yang sama.
- Tidak ada referensi tersisa ke `waveColors`, `palette`, `BASE_STIFFNESS`, atau `colors.getOrElse`.
- Belum dikompilasi dengan Gradle dan belum diuji di perangkat.

## fix176 — tap saat shell masuk belakang capsule tidak ditunda
- Penyebab: tap yang diarahkan ke `expandMediaFromBanner()` (saat ada media menunggu) memakai `deferWhileClosing`, jadi buka menunggu animasi tutup selesai.
- Perbaikan: penundaan dihapus. Tap membalik morph dari posisi sekarang lewat pegas `progress` yang sama, seperti `expand()`.
- Dihapus karena tidak terpakai: `pendingExpand`, `deferWhileClosing`, `cancelPendingExpand`, dan blok `init` di IslandBus; pemanggil di IslandRoot (double tap banner).
- `IslandMotionController.expandAllowed()` dan `onCloseSettled` dibiarkan agar tes lama tetap valid.
- Konsekuensi: double tap saat masih menutup akan membuka panel dan juga menjalankan aksinya (mis. pause). Sebelumnya expand dibatalkan oleh double tap.
- Jeda tidak kentara setelah shell masuk capsule berasal dari ekor pegas teredam kritis di progress rendah. Itu belum diubah.
- Belum dikompilasi atau diuji di perangkat.

## fix177 — jendela double tap 200 ms hanya untuk tap kedua
- Sebelumnya: jendela 200 ms membungkus down dan up tap kedua, jadi tap kedua yang ditahan lebih lama dari sisa jendela dianggap tap tunggal.
- Sekarang: jendela 200 ms dihitung dari lepasnya tap pertama sampai munculnya down tap kedua. Tap kedua di dalam jendela = double tap (aksi double tap). Tanpa tap kedua dalam 200 ms = tap tunggal, expand jalan.
- Hanya di `CompactIsland.kt`, cabang `hasDoubleTap`. Jalur tanpa double tap tidak berubah.
- Belum diuji di perangkat.

## fix178 — melar bawah dengan pegas, ombak mengalir, render hanya saat terlihat
- Melar bawah: lobus sinus diganti pegas `bottomStretch` (Animatable). Setelah buka selesai, amplitudo `bottomStretchAmplitude(elasticity)` dilepas ke 0 dengan `bottomStretchSpring` (redaman = elastisitas). Bawah melar lalu kembali dan bisa melewati sedikit posisi awal. Saat tutup, nilainya di-reset ke 0.
- Elastisitas NONE: amplitudo 0, tanpa pantulan. Mode INSTANT: tidak ada melar.
- Penyebab "ombak mengulang": fase dipotong `% TWO_PI` sebelum dikali kecepatan lapisan (-1,35 dan 0,72), sehingga lompat setiap ~2 dtk. Sekarang pemotongan dilakukan per lapisan setelah dikali.
- Ujung gelombang di-taper (18 dp) dari kedua sisi: tinggi nol dekat awal bar dan dekat bulatan progres.
- Gelombang tidak memajukan fase saat `LocalView.isShown` false.
- Belum diuji di perangkat.

## fix179 — audit fix178
- Koreksi: amplitudo melar tidak lagi dipasang dengan `snapTo` (lompatan ~12 % dalam satu frame). Sekarang naik 140 ms dengan FastOutSlowIn, lalu pegas menariknya ke 0.
- Diketahui, belum diubah: saat tutup dimulai di tengah melar, nilainya di-`snapTo(0)`. Bisa terlihat sebagai lompatan kecil hanya jika tutup terjadi dalam ~0,7 dtk setelah buka.
- Diketahui: loop gelombang tetap bangun tiap 50 ms saat view tidak tampil; yang di-skip hanya majunya fase dan menggambar ulang. Menghentikan loop sepenuhnya butuh event visibilitas, belum dikerjakan.
- Belum diuji di perangkat.

## fix180 — loop gelombang tidur saat tidak tampil; melar meluruh saat tutup
- Loop gelombang (ExpandedIsland) memakai state `waveShown`, diperbarui lewat `OnGlobalLayoutListener` dan `OnAttachStateChangeListener`. Saat tidak tampil, loop menunggu `waveShown.first { it }` dan tidak bangun tiap 50 ms. Begitu tampil lagi, fase dilanjutkan dari waktu sekarang (tanpa lompatan).
- Melar bawah saat tutup dimulai dalam 0,7 dtk setelah buka: tidak lagi di-`snapTo(0)`, tapi meluruh ke 0 dalam 120 ms, paralel dengan morph tutup.
- Belum diuji di perangkat. Perlu dicek: apakah `OnGlobalLayoutListener` benar-benar terpanggil saat window disembunyikan. Kalau tidak, loop akan tetap jalan sampai event lain.

## fix181 — banner landscape tidak terpotong
- Penyebab (dari kode, belum direproduksi di perangkat): `availableBannerWidth` dan `exitW` memakai lebar layar penuh, padahal jendela overlay (lane) di `drawLane` dihitung dari lebar banner dikali 1,12 dan tepi. Di landscape lane jauh lebih sempit dari layar, jadi banner lebih lebar dari jendelanya dan terpotong.
- Perbaikan: `bannerLaneW` dihitung dengan rumus lane yang sama (`WindowTuning.laneWidthDp`) dan dipakai untuk banner aktif dan banner yang sedang keluar.
- Akibat: geser horizontal banner di landscape hampir tidak bergerak karena batas `BannerSwipe.capPx` sudah dekat nol. Geseran tetap ditangani lewat pudar dan menyusut (desain yang sudah ada).
- Belum diuji di perangkat.

## fix182 — seret banner ke jendela melayang tidak terpotong
- Penyebab (dari kode): saat seret dimulai, `setFloatDragFullscreen` membuka jendela ke layar penuh, tetapi ukurannya diambil dari `resources.displayMetrics`. Sumber lain di layanan memakai `displayWidthPx/displayHeightPx` dari `currentWindowMetrics`. Di landscape kedua sumber bisa berbeda, jadi jendela seret lebih kecil dari layar dan kartu terpotong di tepinya.
- Perbaikan: ukuran fullscreen memakai `displayWidthPx` dan `displayHeightPx` (dengan fallback ke displayMetrics).
- Belum diuji di perangkat. Kalau masih terpotong, kemungkinan lain: `displayWidthPx` belum diperbarui saat rotasi (cek log DISPLAY_PROFILE).

## fix183 — perbaikan error kompilasi
- `IslandRoot.kt`: `launch` tidak diimpor. Penyebab: blok `bottomStretch` di `LaunchedEffect(targetProgress)` memanggil `launch` (ditambahkan di fix180). Ditambahkan `import kotlinx.coroutines.launch`. Error `Suspension functions can only be called within coroutine body` di baris yang sama adalah turunan dari error itu.
- Pemeriksaan sintaks (tree-sitter) tidak menangkap error nama yang tidak ter-resolve. Pemeriksaan identifier tambahan dilakukan untuk `launch`, `first`, `delay`, `withFrameNanos`, `SystemClock`, `withTimeoutOrNull`. Sisanya cocok dengan import atau kode asli.
- Belum diuji dengan build penuh di sisi saya. Build ulang diperlukan untuk memastikan.

## fix184 — pantulan bawah menyatu dengan buka; tutup lebih lambat
- Pantulan bawah dimulai `bottomBounceDelayMs` = durasi buka sampai mengendap dikurangi 670 ms, dan berjalan bersama morph buka dalam satu LaunchedEffect (bukan lagi setelah buka selesai).
- Pantulan lebih santai: `BOTTOM_STRETCH_STIFFNESS` 160 -> 110.
- Tutup memakai `islandCloseMorphSpring`: kekakuan 0,7x dari buka (`CLOSE_SLOWDOWN`), redaman kritis. Rasio tetap saat slider kecepatan berubah.
- Catatan: "670 ms lebih cepat" ditafsirkan sebagai pantulan dimulai 670 ms sebelum akhir buka. Dengan default 0,5x itu sekitar 200 ms setelah buka mulai, bukan saat hampir selesai. Kalau ingin dipicu dari progres, bisa diubah.
- Belum diuji di perangkat dan belum dikompilasi penuh.

## fix185 — pantulan bawah lebih cepat
- Waktu mulai tetap (`bottomBounceDelayMs`, dimulai sebelum buka selesai).
- Kecepatan pantulan: `BOTTOM_STRETCH_STIFFNESS` 110 -> 220, periode sekitar 0,6 dtk (dari 0,85 dtk). Redaman tidak berubah.
- Penafsiran "670 ms lebih cepat" belum dipastikan. Kalau yang dimaksud adalah durasi tertentu, perlu konfirmasi angkanya.

## fix186 — pantulan bawah saat 85 % buka, lebih terlihat
- Pemicu: `bottomBounceDelayMs` = 85 % dari `openSettleMs`, jadi pantulan mulai 15 % sebelum buka selesai (menggantikan pengurangan 670 ms).
- Amplitudo melar: `bottomStretchAmplitude` 0,6x -> 0,9x jadi sekitar 0,17 tinggi shell di elastisitas sedang.
- Belum diuji di perangkat.

## fix187 — kecepatan per animasi diselaraskan
- `speedScale` kini kuadrat (`speed*speed`). Waktu berbanding terbalik dengan kecepatan: 2,0x sekitar dua kali lebih cepat dari 1,0x.
- `MORPH_STIFFNESS` 42 -> 84 agar 1,0x memberi buka sekitar 0,44 dtk. Tutup (0,7x kekakuan) sekitar 0,52 dtk.
- Pantulan bawah: `BOTTOM_STRETCH_STIFFNESS` 220 -> 150, periode sekitar 0,5 dtk di 1,0x. Waktu mulai tetap 85% dari buka, jadi ikut berubah saat kecepatan berubah.
- Mikro (ikon, tekan): `540 * speedScale` (sebelumnya linear).
- Default kecepatan 0,5x -> 1,0x (SettingsRepository dan IslandMotion). Pengguna yang sudah menyimpan nilai lama tetap di nilai tersimpannya.
- Tes default kecepatan diperbarui dan ditambah cek 2,0x lebih cepat.
- Tidak tergantung kecepatan: gelombang bar (fase dari WAVE_SPEED). Fade konten mengikuti `durationPercentFromSpeed`.
- Belum diuji di perangkat.

## fix188 — gelombang melengkung, semua animasi diselaraskan
- Gelombang bar: sampel tiap 10 dp dihubungkan dengan kurva kuadratik lewat titik tengah (sebelumnya garis lurus, terlihat bersudut).
- Laju gelombang mengikuti kecepatan slider (`animationSpeed` diteruskan ke ExpandedIsland, linear: 2,0x = dua kali lebih cepat).
- Fade konten: `islandFadeSpring` (12x kekakuan morph, kuadrat seperti animasi lain). Menggantikan `DiMotion.fadeSpring(durationPercentFromSpeed)`, yang di kecepatan tinggi jadi instan.
- Belum diuji di perangkat.

## fix189 — semua animasi serempak; default 0,5x dikembalikan
- Default kecepatan kembali 0,5x (buka sudah pas di nilai ini).
- Pantulan bawah: kekakuan = `MORPH_STIFFNESS` (sama dengan morph buka). Frekuensi ayunan sama dengan buka, jadi tidak lagi lebih cepat. Sebelumnya 150 (dan 220 sebelumnya) membuat pantulan jauh lebih cepat dari buka.
- Ikon/tekan (mikro): `MORPH_STIFFNESS * 6,4 * speedScale`, mengikuti skala yang sama.
- Semua pegas memakai `speedScale` yang sama (kuadrat). Frekuensi (laju) berbanding lurus dengan kecepatan slider; gelombang bar juga linear dengan kecepatan slider.
- Pengecualian yang disengaja: tutup 0,7x kekakuan buka, sesuai permintaan agar ekor shell terlihat.
- Belum diuji di perangkat.

## fix191 — audit kode (berdasarkan kode, bukan catatan)
- Sintaks: semua 246 file lolos, kecuali dua false positive tree-sitter (AiMemoryStore, HomeScreen) yang sudah terbukti aman oleh build.
- Deklarasi ganda: tidak ada.
- Import: tiga kandidat yang dicurigai ternyata aman (wildcard `androidx.compose.runtime.*`, `IslandSettings` satu paket, `first` pada list).
- Kode mati dihapus: `durationPercentFromSpeed`, `DiMotion.kt` (tidak ada pemanggil lagi), dan `bannerEnterSpring`.
- Entrance banner sekarang memakai `islandMorphSpring`, sehingga ikut kecepatan slider. Sebelumnya memakai pegas tetap.
- Bug: melar bawah bisa tertahan setengah jalan jika tutup dibatalkan oleh buka ulang saat progres sudah hampir 1. Sekarang diluruhkan ke 0.
- Belum diuji dengan build penuh di sisi saya.

## fix192 — bar progres putih, gelombang di atas memakai warna dominan
- Track, isi, dan bulatan bar progres dipaksa putih (`Color.White`), tidak lagi mengikuti tema `ink`.
- Gelombang digambar di atas tepi bar (dasar = tepi atas bar), warna dari `waveColor` (accent atau warna dominan album).
- Mode low-end: isi bar putih tanpa gelombang.
- Belum diuji di perangkat.

## fix193 — perbaikan error kompilasi
- `ProgressSection` tidak menerima `animationSpeed`, padahal `latestWaveSpeed` (di dalamnya) memakainya. Parameter ditambahkan dengan default 1f, dan pemanggil di `ExpandedIsland` meneruskan `animationSpeed`.

## fix194 — perbaikan error kompilasi (lanjutan fix193)
- `animationSpeed` diteruskan ke jalur yang benar: `ExpandedIsland` -> `MediaExpanded` (parameter baru) -> `ProgressSection`. Sebelumnya `ProgressSection` dipanggil dari `MediaExpanded`, yang tidak punya `animationSpeed`.

## fix195 — alur pantulan dan tutup
- Tutup = 1,2x durasi buka (kekakuan = 1 / 1,2²). Dibaca dari permintaan "tutup 1,2". Jika yang dimaksud kecepatan slider, bilang saja.
- Pantulan bawah mulai di 80 % buka (20 % sebelum selesai) dan naik pelan dengan EaseInOutSine selama sisa buka.
- Amplitudo: 0,9x -> 1,25x jellyStretchGain.
- Redaman pantulan dibuat sekitar 0,45 sampai 0,5 (satu lewatan), bukan redaman elastisitas yang berosilasi berulang.
- Belum diuji di perangkat.

## fix196 — pemicu melar 25 %, tutup 1,1x
- Tutup = 1,1x durasi buka (kekakuan = 1 / 1,1²). "0,1 buka" secara harfiah berarti tutup 10x lebih cepat; diasumsikan 0,1 lebih lambat. Bisa diubah di `CLOSE_DURATION_RATIO`.
- Melar mulai di 75 % buka (25 % sebelum selesai). Ramp naik memakai seluruh sisa 25 % itu (`bottomRampMs`), dengan EaseInOutSine: kecepatan nol di awal dan akhir, jadi tidak tiba-tiba.
- Belum diuji di perangkat.

## fix197 — tutup 2,2x buka
- `CLOSE_DURATION_RATIO` = 2,2: tutup memakai waktu 2,2 kali buka (kekakuan = 1 / 2,2²).
- Belum diuji di perangkat.

## fix208 — equalizer dan gelombang bergerak; audit klaim; tanpa sentuh panel
- Equalizer kapsul (`MiniWaveform`, CompactIsland.kt): sebelumnya bentuk statis (amp hanya berubah saat play/pause). Kini fase maju lewat `EqualizerClock` (satu clock bersama, hitungan referensi), hanya saat memutar dan terlihat. Tiap bar berayun dengan laju sendiri.
- Gelombang bar progres (ExpandedIsland.kt): sebelumnya satu animasi 620 ms lalu diam. Kini fase maju lewat `EqualizerClock` selama `waveLive`, dibaca di fase draw. Laju mengikuti slider kecepatan (linear), sesuai klaim fix188.
- Frekuensi: tick 100 ms normal (150 ms hemat daya / Low-End), jadi sekitar 7 sampai 10 fps. Untuk 60 fps perlu `withFrameNanos` dan biaya CPU lebih besar. Belum diuji di perangkat.
- Sentuh panel: efek touch-follow dan press-scale di ExpandedIsland dihapus (state touchFollowX/Y, touchPressed, dan pointerInput sampler). Swipe dismiss dan scale drag tetap.
- Audit klaim: kecepatan default tertulis 0,5x (fix189, memori pengguna), tetapi kode 1,5x di `DEFAULT_ANIMATION_SPEED`, `SettingsRepository`, dan `IslandSettings`. Dikembalikan ke 0,5x; tes `defaultSpeedIsHalfTimes` diperbarui (selesai ~0,87 dtk).
- Klaim fix170 "tiga lapisan dari tiga warna dominan" tidak sesuai kode: semua lapisan memakai satu warna (`DominantColor.fromBitmap`). Tidak diubah; `topFromBitmap` masih tersedia bila ingin dicoba.
- Belum diperbaiki: seek ke BitChord (lihat catatan di jawaban), pantulan yang tersendat di tengah buka (belum bisa direproduksi dari kode), dan desain ulang visual gelombang (hanya gerak yang diubah).
- Belum dikompilasi dan belum diuji di perangkat. Tidak ada Android SDK/Gradle di lingkungan ini.

## fix209 — seek BitChord lewat Shizuku, pantulan buka tidak tersendat, kecepatan 1,5x dikembalikan
- Kecepatan default dikembalikan ke 1,5x (keputusan pengguna). `SettingsRepository`, `IslandMotion`, dan `IslandMotionTest` diambil ulang dari upload asli. Catatan fix208 tentang 0,5x tidak berlaku lagi.
- Seek BitChord: BitChord menolak controller pihak ketiga di `onConnect` (`isControllerAllowed` di PlaybackService.kt, daftar `TRUSTED_CONTROLLER_PACKAGES` tidak memuat Aether). Akibatnya `seekTo` langsung tidak pernah sampai. Jalur yang tersisa: tekanan media fast-forward/rewind (KEYCODE 90/89) lewat Shizuku. BitChord menanganinya sebagai seekForward/seekBack, jadi tidak ada perubahan di BitChord.
- Ukuran langkah seek BitChord tidak diketahui dari luar. Langkah pertama dipakai untuk mengukurnya, lalu tekanan hanya dilakukan bila selisih minimal setengah langkah. Akibatnya seek tepat hanya sampai sekitar setengah langkah.
- Pantulan buka: gelombang progres (dibuat di fix208) berjalan terus sejak panel terbuka, sehingga digambar ulang tiap tick tepat di fase pegas buka yang paling cepat. Gelombang sekarang baru hidup setelah 3x `openSettleMs`.
- Komentar dan changelog lama tidak dijadikan dasar. Semua kesimpulan di atas diambil dari kode.
- Belum dikompilasi dan belum diuji di perangkat. Penyebab tersendat belum diukur; ini dugaan yang kuat dari kode.

## fix259 — lebar kapsul game landscape mengikuti lirik, tekan-lama sembunyi/tampil
- Penyebab lebar (dari kode): lebar kapsul dihitung dari `media.position` (snapshot) dan hanya dihitung ulang saat objek media berubah, jadi tidak mengikuti baris lirik yang sedang tampil. Estimasi lebar juga tidak menghitung artwork, equalizer, dan padding, serta memakai ukuran font tetap. Akibatnya baris panjang bisa terpotong.
- Perbaikan lebar: `GameCapsuleSizing.widthFor` menerima posisi putar live (`PlaybackClock`) dan memakai baris aktif + berikutnya. Estimasi lebar memasukkan ruang artwork, equalizer, padding, dan ukuran font sebenarnya. Lane (jendela gambar) dihitung dengan ukuran yang sama. Hasil dibaca lewat `derivedStateOf`, sehingga UI hanya berubah saat baris lirik berganti.
- Status sembunyi kapsul pindah ke `GameMode.capsuleHidden` agar UI dan penangan sentuhan memakai satu sumber.
- Indikator WhatsApp ikut disembunyikan saat kapsul game disembunyikan.
- Sentuhan saat kapsul tersembunyi ditangani di `IslandAccessibilityService` (zona sentuh, bukan Compose): tap biasa diputar ulang ke sistem lewat `dispatchGesture` (atau geser bila jari bergerak), tekan-lama 280 ms menampilkan kapsul lagi.
- Penjaga putaran ulang: sentuhan yang diputar ulang tidak dihitung lagi sebagai sentuhan baru.
- Tes baru: `GameCapsuleLyricWidthTest` (lebar melebar sebelum baris panjang, posisi live, lane mencakup lebar).
- Belum dikompilasi dan belum diuji di HP; perlu dijalankan `./gradlew testReleaseUnitTest` dan uji manual di landscape.

### Audit fix259 (hasil pemeriksaan ulang)
- Bug diperbaiki: `widthFor` dipanggil UI (posisi live) dan service (snapshot `media.position`) dengan cache dan memo yang sama, sehingga hasilnya saling menimpa. Sekarang keduanya memakai `GameCapsuleSizing.livePositionMs()`.
- Bug diperbaiki: lebar lane dihitung ulang tiap tick (dan membuat string kunci). Sekarang hanya dihitung saat indeks baris, lagu, atau pengaturan berubah.
- Perbaikan: jari kedua (POINTER_DOWN/UP) saat sentuhan kapsul tersembunyi tetap ditangani service dan tidak bocor ke Compose.
- Import diperiksa: semua simbol baru sudah diimpor atau memakai nama lengkap. Import `awaitEachGesture` yang tidak terpakai dihapus dari IslandRoot.
- Kurung dan kurawal seimbang di semua file yang diubah.
- Catatan: lebar lirik yang lebih panjang dari layar tetap dikecilkan fontnya sampai 12 sp, lalu bisa terpotong. Batas ini wajar secara fisik.
- Belum dikompilasi (lingkungan tanpa Android SDK/Gradle). Wajib: `./gradlew testReleaseUnitTest`, lalu uji manual di landscape.

## Audit 2026-12-09 (lihat AUDIT-2026-12-09.md)
- Perbaikan: bypass ShellPolicy lewat tanda kutip/backslash (+ regresi), PRIVACY.md dilengkapi izin telepon/kontak/Shizuku dan riwayat chat, README klaim allowlist dan namespace dikoreksi.
- Belum diubah: AccessGate nonaktif (keputusan Anda), rate limit /activate, enkripsi riwayat chat.
- Belum dikompilasi/diuji di HP.
