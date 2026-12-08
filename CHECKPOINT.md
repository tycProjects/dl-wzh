> **Baca `ARCHITECTURE.md` (bagian 0) sebelum mengubah kode.** Dokumen ini adalah catatan sesi dan bisa usang; verifikasi ke kode.

# CHECKPOINT — AetherIsland (Android Island overlay)

Dokumen ini untuk melanjutkan pekerjaan di AI/sesi lain. Baca seluruhnya sebelum mengubah kode.
Bahasa komunikasi dengan pengguna: Bahasa Indonesia. Pengguna menulis kode komentar/UI dalam Indonesia dan Inggris.

---

## 1. Konteks proyek

- Aplikasi Android (Kotlin + Jetpack Compose) berupa overlay "island" di atas status bar, mirip Dynamic Island.
- Paket: `com.faris.island`. Sumber utama: `app/src/main/java/com/faris/island/`.
- Build: Gradle. **Tidak ada toolchain Android di sesi asisten sebelumnya**, jadi kode TIDAK pernah dikompilasi Gradle oleh asisten. Pengguna mem-build sendiri dan melaporkan error compiler.
- Build terakhir yang dilaporkan gagal: `IslandRoot.kt:1289 Argument already passed for this parameter` (sudah diperbaiki di fix126). Build fix127–fix129 belum dilaporkan.

Pengguna memakai gaya kerja: ponytail ultra + karpathy-guidelines (perubahan minimal, jujur tentang yang belum diverifikasi, jangan terpaku pada komentar/changelog, telusuri logika dari kode).

---

## 2. Riwayat versi (ringkas)

| Versi | Isi |
|---|---|
| fix107 / fix118 | Baseline dari pengguna |
| fix119 | Jelly saat buka, cover tutup (kapsul menutup shell), pembersihan memori per jalur |
| fix120 | Satu pegas untuk buka/tutup, jelly dari overshoot, landscape tanpa goyang sisi, banner `zIndex(-1f)` |
| fix121–125 | Fitur: tahan lalu seret banner → buka aplikasi pengirim di jendela melayang (freeform). Pembatalan: lepas di kartu asal, atau seretan < 24 dp. Gestur dibuat stateless. Refactor `settleCard`. |
| fix126 | Perbaikan build error: `modifier` ganda di `exitingBanner` |
| fix127 | Seret layar penuh (window gambar & sentuh dibuka penuh saat seret), lebar shell sinkron dengan tinggi, fade kapsul diperpanjang (0,45), jelly terpisah lebih lambat (timeline sendiri) |
| fix128 | Guard layout saat seret layar penuh (`applyLayout`/`updateTouchWindow` ditunda) |
| fix129 | **Versi terbaru.** Satu progress untuk morph+jelly (satu pulsa). Morph lebih santai (stiffness 120). Shell menutup lebih sempit (shrink 0,80, inset 6 dp). Jelly melar: bawah lebih dulu, sisi mengikuti dengan jeda. Jelly masuk ke geometri tutup. |

File ZIP ada di `/mnt/user-data/outputs/AetherIsland_fix129.zip` (folder `AetherIsland_fix129/`).

---

## 3. Peta file yang relevan

| File | Peran |
|---|---|
| `island/IslandMotion.kt` | Semua konstanta & fungsi murni gerak: pegas morph (`islandMorphSpring`, `MORPH_STIFFNESS`), geometri tutup (`CloseGeometry`, `closeShellScaleX`, `closeShellTopDp`, `closeShellBottomDp`, `closeShellInsideCapsule`, `closeCoverProgress`), jelly (`jellyBottomPulse`, `jellySidePulse`, `jellyBottomGain`, `JELLY_SIDE_RATIO`, `JELLY_SIDE_LAG`), fade kapsul (`capsuleFaceAlpha`, `CAPSULE_FADE_SPAN`, `CAPSULE_COVER_MAX`). Murni, bisa diuji di JVM. |
| `island/IslandRoot.kt` | Render utama. `LaunchedEffect(targetProgress)` menggerakkan `progress` (Animatable). Bagian `graphicsLayer` shell (~baris 1100–1170) menghitung scaleX/scaleY/translation. Kapsul (`capsuleFaceAlpha(p, closeCover)`) digambar di graphicsLayer kapsul. `closeGeo` dan `closeCover` dihitung di composition. |
| `island/WhatsAppBanner.kt` | Kartu banner (dipakai untuk semua notifikasi yang punya `IslandActivity.WhatsApp`, bukan hanya WhatsApp). Gestur: swipe-up (tuck), swipe horizontal (dismiss), `detectDragGesturesAfterLongPress` (seret ke jendela melayang, `settleCard`, batal). |
| `core/IslandBus.kt` | State global. `floatDragging` (StateFlow) memberi sinyal seretan layar penuh. |
| `service/IslandAccessibilityService.kt` | Dua window: window gambar (`overlayView`, `layoutParams`) dan window sentuh (`touchView`, `touchLayoutParams`). `setFloatDragFullscreen` membuka keduanya ke layar penuh selama seret. `applyLayout`, `updateTouchWindow` ditunda selama seret. |
| `core/FloatingWindow.kt` | Hitung batas jendela freeform (`boundsAround`, murni) dan `ActivityOptions` (`setLaunchWindowingMode` lewat HiddenApiBypass). |
| `core/Controls.kt` | `openChat` (tap biasa) dan `openChatFloating` (seret lepas). |
| `util/NativeTrim.kt` | Pembersihan memori: 4 jalur (SONG 3 dt, OPEN 10 dt, CLOSE 10 dt, SYSTEM 5 dt cooldown), sekali jalan, tanpa cek PSS. |
| `util/IslandDiagnostics.kt` | Log. `recordDiskOnly` untuk data yang tidak boleh menetap di RAM. |
| `app/src/test/.../island/CloseCoverTest.kt` | Tes geometri & jelly (8 tes, lulus saat diuji dengan kotlinc+stub). |
| `app/src/test/.../core/FloatingWindowBoundsTest.kt` | Tes batas jendela freeform. |
| `app/src/test/.../island/IslandMotionTest.kt` | Tes lama, sebagian bergantung pada file lain (`TextOutline.kt`), belum bisa dijalankan di luar Gradle. |

---

## 4. Keputusan desain yang sudah diambil

1. **Morph shell**: satu pegas (`islandMorphSpring`) untuk buka dan tutup, parameter identik (reversibel, tanpa snap saat tap dibalik). Stiffness dasar 120 (fix129), skala dengan kecepatan animasi.
2. **Jelly**: TIDAK lagi timeline terpisah. Dihitung dari `progress` yang sama memakai `bouncePulse` (satu pulsa 0→puncak→0). Bawah melar dulu (`jellyBottomPulse`), sisi mengikuti dengan jeda `JELLY_SIDE_LAG = 0.15`. Besar bawah = `bounceGain * 1.8`, sisi = bawah × `JELLY_SIDE_RATIO (0.6)`. Jelly ada di geometri (`closeShellBottomDp` dan `closeShellScaleX`), sehingga render dan cek cover memakai rumus yang sama.
3. **Tutup**: tepi atas linier ke pusat kapsul. Tepi bawah dan lebar memakai `closeBottomEase = m³` (memipih dan menyempit lebih dulu). Endpoint: `0,80 × ukuran kapsul − 6 dp` (fix129; sebelumnya 0,86 − 4).
4. **Kapsul vs shell**: `closeCoverProgress` = progress terbesar sampai shell SELALU di dalam kapsul (dari ujung tutup). Kapsul opaque sampai cover, lalu memudar selama `CAPSULE_FADE_SPAN = 0,45`.
5. **Landscape**: sisi (lebar) boleh melar pada fix129 sesuai permintaan. Konsekuensi: sudut atas di landscape ikut bergerak sedikit (permintaan sebelumnya: sudut atas tidak boleh bergerak; keputusan ini perlu dikonfirmasi pengguna).
6. **Seret banner ke jendela melayang**: tahan ±500 ms, seret, lepas. Lepas di dalam area kartu asal = batal. Seretan < 24 dp = batal. Selama seret, window gambar & sentuh dibuka layar penuh; dipulihkan setelah kartu kembali (`settleCard` → `onFloatDragState(false)`).
7. **Pembersihan memori**: tiap jalur punya cooldown sendiri, sekali jalan ekstrem (cache app, bitmap pensiun, cache teks, GPU COMPLETE). Tanpa cek PSS di jalur lagu. Log PSS hanya ke disk (`recordDiskOnly`).

---

## 5. Permintaan pengguna yang masih terbuka / perlu dicek

- [ ] **Build fix129 di perangkat**: belum dilaporkan. Minta log error jika gagal.
- [ ] **Shell menutup harus LEBIH SEMPIT dari kapsul** (portrait & landscape, semua bentuk: pil, notch, atas-tajam). Sekarang: pada m ≈ 0,45 lebar shell 126 dp > kapsul 120 dp (karena melar sisi). Pada m ≈ 0,1–0,3 bagian bawah masih menggantung di bawah kapsul (ini "ekor" yang diminta, tetapi perlu dicek).
- [ ] **Ekor** harus terlihat dan memudar pelan. Fade kapsul sudah 0,45; cover sekarang ≈ 0,065, jadi kapsul mulai transparan lebih awal dan shell terlihat lewat kapsul. Ini menyimpang dari syarat sebelumnya "shell benar-benar masuk ke belakang kapsul baru menghilang". Perlu keputusan pengguna.
- [ ] **Jelly "memantul"** (bolak-balik) belum ada: pulsa sekarang satu lengkungan 0→puncak→0. Jika ingin efek memantul (dua ayunan), perlu fungsi pulsa baru (mis. `exp(-k·t)·sin(2π·f·t)` dengan `t` = progress) dan konfirmasi pengguna.
- [ ] **Pemisahan lebih jelas**: sisi harus "diikuti" bawah. Sekarang lag fixed 0,15 pada progress.
- [ ] Ukuran nyata di perangkat (portrait & landscape, notch vs pil) belum diuji. Angka di atas hasil uji geometri, bukan dari layar.
- [ ] Notifikasi di tray TIDAK dibatalkan saat jendela freeform dibuka (hanya kartu di island yang dihapus).
- [ ] Setelah jendela freeform dibuka tidak ada cara membatalkan (kartu sudah dihapus).
- [ ] Posisi kartu bisa melompat sedikit saat seret layar penuh dimulai jika `horizontalShift` ≠ 0.
- [ ] `zIndex(-1f)` pada `AnimatedContent` banner hanya efektif jika banner dan kapsul adalah sibling di Box yang sama. Belum diverifikasi di perangkat.
- [ ] `IslandMotionTest.kt` belum bisa dijalankan di luar Gradle (bergantung pada `TextOutline.kt` dan API Compose).

---

## 6. Cara memverifikasi

Di Gradle (di mesin pengguna):
```
./gradlew :app:testDebugUnitTest --tests "com.faris.island.island.CloseCoverTest"
./gradlew :app:testDebugUnitTest --tests "com.faris.island.core.FloatingWindowBoundsTest"
./gradlew :app:compileReleaseKotlin
```

Di sesi tanpa Gradle (pengujian logika murni):
- `kotlinc` tersedia dengan mengunduh `kotlin-compiler-2.0.21.zip` dari GitHub.
- Kompilasi `IslandMotion.kt` bersama stub minimal untuk `androidx.compose.animation.core`, `androidx.compose.ui.unit`, `com.faris.island.core` (Elasticity, ExpandStyle), `com.faris.island.data` (IslandSettings), dan `DiMotion`, lalu jalankan tes dengan stub JUnit.
- Ukur trajektori tutup: `closeShellTopDp`, `closeShellBottomDp`, `closeShellScaleX`, `closeShellInsideCapsule`.

Pengukuran terakhir (kapsul pil 120×37 dp, kartu 360×180 dp, `bottomGain=0,18`, `sideGain=0,11`):
```
cover=0.065
m     width  height  top   bottom  inside
1.00  360.0  180.0   42.0  222.0   false
0.80  245.2  112.6   34.9  147.5   false
0.60  164.6   74.6   27.9  102.5   false
0.45  125.9   57.2   22.6   79.8   false   <- lebih lebar dari kapsul 120
0.30  114.3   44.4   17.3   61.7   false
0.20  110.2   37.1   13.8   50.9   false
0.10  108.0   30.3   10.2   40.5   false
0.00  108.0   23.6    6.7   30.3   true
```

---

## 7. Prompt untuk membuat animasi serupa (untuk AI lain)

Gunakan prompt ini jika ingin AI lain membuat atau memeriksa animasi island dari nol atau dari kode ini.

> Kamu sedang mengerjakan animasi "island" (mirip Dynamic Island) di Android dengan Jetpack Compose.
> Target: satu gerakan morph yang mengubah kapsul kecil menjadi kartu lebar (expand) dan sebaliknya (collapse), dengan jelly melar yang menyatu.
>
> **Spesifikasi gerak (satu progress `p` ∈ [0,1], dari `Animatable`, satu pegas untuk buka dan tutup):**
> 1. **Buka (p: 0→1) dan tutup (p: 1→0) memakai pegas yang sama** (parameter identik, dampingRatio sesuai elastisitas, stiffness ~120 dikali faktor kecepatan). Retarget di tengah jalan harus melanjutkan dari posisi dan kecepatan sekarang, tanpa snap.
> 2. **Tinggi shell**: tepi atas bergerak linier dari posisi kapsul ke posisi kartu. Tepi bawah memakai kurva `p³` (buka: turun cepat di akhir; tutup: naik cepat di awal) sehingga shell memipih dan memendek sebelum masuk kapsul.
> 3. **Lebar shell**: memakai kurva yang sama dengan tepi bawah (`p³`), jadi menyempit kiri-kanan bersamaan dengan memipih saat tutup, dan melebar bersamaan dengan memanjang saat buka.
> 4. **Ukuran akhir tutup** harus LEBIH KECIL dari kapsul: `0,80 × ukuran kapsul − 6 dp`, dan dipusatkan pada kapsul. Ini berlaku untuk pil, notch, dan atas-tajam, portrait dan landscape.
> 5. **Jelly melar, satu pulsa**: `pulse(p) = sin(π·p)` (0 di kedua ujung, puncak di tengah morph). Bawah melar ke bawah dengan besar `gainBawah · pulse(p)`. Sisi melar ke samping dengan `gainSisi · pulse(p')`, di mana `p' = (p − 0,15)/0,85` (dijepit 0..1), sehingga sisi mengikuti bawah dengan jeda. Setelah pulsa, kembali ke bentuk semula. Pulsa ini TIDAK boleh menjadi animasi kedua; pakai `p` yang sama.
> 6. **Jelly harus terlihat dan lebih lambat dari morph**: `gainBawah` sekitar 0,15–0,20 dari tinggi shell; `gainSisi` 0,6× gainBawah. Pulsa harus terasa, bukan goyang cepat.
> 7. **Tepi atas tetap diam** (origin transformasi di tepi atas). Pada landscape, sisi boleh ikut melar (catat: sudut atas ikut sedikit bergerak).
> 8. **Kapsul menutupi shell**: shell hanya boleh hilang setelah benar-benar berada di dalam kapsul. Hitung `cover` = progress terbesar sejak mana shell selalu di dalam kapsul, lalu kapsul opaque sampai `cover`, dan memudar selama rentang lebar (mis. 0,45) sesudahnya. Cek ini harus memakai rumus geometri yang SAMA dengan render (termasuk melar jelly).
> 9. **Performa**: tidak ada recomposition per frame. Semua perhitungan per frame dilakukan di `graphicsLayer`, dan geometri konstan dihitung di composition dengan `remember`. Tidak ada timer, polling, atau coroutine tambahan.
>
> **Batasan**: di Compose, lebar/tinggi window overlay membatasi area gambar. Jika shell melar keluar dari window, ia terpotong. Pastikan ukuran window mencakup bentuk terbesar selama animasi.
>
> **Kriteria penerimaan** (uji di perangkat, portrait dan landscape, semua bentuk kapsul):
> - Saat tutup, lebar shell pada setiap progress di sekitar kapsul ≤ lebar kapsul (dengan toleransi kecil untuk melar sisi).
> - Shell tidak terlihat tiba-tiba menghilang; ia memudar atau masuk ke kapsul.
> - Jelly terlihat sebagai satu pulsa melar yang lebih lambat dari morph, bawah lebih dulu, sisi mengikuti.
> - Pada endpoint, bentuk identik dengan kapsul (tutup) atau kartu (buka).
>
> Sertakan tes JVM untuk fungsi geometri murni (endpoint, cover, lebar ≤ kapsul di sekitar kapsul, pulsa nol di kedua ujung).

---

## 8. Catatan penting untuk penerus

- Jangan mengklaim sesuatu sudah diuji di perangkat. Sampai sekarang, uji yang dilakukan hanyalah logika murni (kotlinc) dan audit statis.
- Setiap perubahan di `IslandRoot.kt` harus dicek import dan argumen ganda (penyebab error build fix125).
- Pengguna sering menyebut "1 pulsa" untuk buka dan tutup: jangan memakai dua animasi (tween + pegas) untuk hal yang sama.
- Pengguna sensitif terhadap perubahan yang tidak diminta. Jika mengubah sesuatu di luar permintaan, sebutkan dengan jelas.


---

## 7. fix166 (dasar: fix163)

Dikerjakan di atas fix163 (bukan fix164). Perbaikan fix165 pada geometri tutup tidak diterapkan ulang di sini, karena fix163 memakai geometri tutup yang berbeda (`closeCoverProgress`, `shellLagProgress`, `capsuleFaceAlpha`). Jika ingin endpoint 0,70 x 0,80 kapsul, itu perlu keputusan terpisah.

**Kartu musik terpotong (expanded):** `ExpandedIsland.kt` (`MediaExpanded`). Isi kartu sekarang dilayout pada lebar desain (`cardDesignW`, `requiredWidth`), lalu diskalakan dari kiri ke lebar kartu yang terukur (`onSizeChanged` -> `cardMeasuredPx`, `fitScale` 0,3..1). Bila kartu tidak lebih sempit dari desain, skala = 1 dan tampilan tidak berubah. Penyebab pasti pemotongan di perangkat belum dipastikan (kemungkinan lebar kaca dibatasi window atau morph); skala ini menjamin isi tidak keluar dari kaca.

**Pembersihan RAM/cache grafis:** `NativeTrim.onUnlocked()` ditambahkan. Dipanggil dari `ACTION_USER_PRESENT` di `IslandApplication`, dijalankan sekali dengan jeda 1,2 dtk dan cooldown 4 dtk. Layar mati/terkunci tetap tanpa pembersihan. Cache yang diperiksa semuanya sudah dibatasi: `WhatsAppIcon` (2), `WhatsAppNotificationListener` (200 per map), `NoozraNews`, `AppSkills`, `AiSession` (LRU).

**Belum diverifikasi:** kompilasi, ukuran RAM nyata (perlu profil di perangkat), dan apakah kartu sudah pas di landscape.


---

## 8. fix167 (dasar: fix166)

**Jelly lama dihapus.** Outline kustom `JellyBodyShape` + `JellyOutline.java` (kontur dihitung ulang tiap frame, ekor, leher, flare) tidak dipakai lagi. Outline ini juga kemungkinan penyebab kartu musik terpotong di kanan, karena bentuk klipnya tidak simetris dengan isi kartu. Ini belum dibuktikan di perangkat.

**Jelly baru (dari fix7):** overshoot pegas dibawa ke skala. `excess = progress - clamp(progress, 0, 1)`, dibatasi `JELLY_EXCESS_MAX = 0.08`. Skala = skala dasar morph + excess x (1 - rasio kapsul). Satu layer per frame, tanpa alokasi path dan tanpa rumus kontur.

**Kapsul:** tidak lagi memakai `jellyPulse`. Hanya alpha dari `capsuleFaceAlpha` dan skala dari `capsuleReceiverScaleX/Y`.

**Tetap dari fix166:** geometri tutup (`closeShellScaleX/TopDp/BottomDp`), `shellLagProgress`, margin window `JELLY_MARGIN_DP`, dan pembersihan RAM (NativeTrim, unlock).

**Belum diverifikasi:** kompilasi dan rasa pantulan di perangkat. Batas 0,08 dipilih supaya pantulan kecil dan masih di dalam margin 24 dp; perlu dicek.


---

## 9. fix168 (dasar: fix167)

- **Pegas utama teredam kritis** (`islandMorphSpring(criticallyDamped = true)`), jadi tidak ada ayunan berulang. Jelly per pegas (`jellyDamping`) tidak dipakai lagi di jalur root.
- **Buka:** sisi bawah shell melar sekali di akhir (`openBottomLobe`, satu lobus di progress 0,80 sampai 1, `JELLY_BOTTOM_STRETCH` 0,07). Hanya saat `targetProgress == 1`.
- **Tutup:** kapsul berdenyut sekali saat shell masuk (`closeTuckPulse`, satu lobus di reveal 0 sampai 0,22). Tidak aktif bila elastisitas NONE.
- **Posisi tengah:** margin horizontal dihapus. Shell dan kartu sama lebarnya (`cardDesignW = widthDp` dibatasi lebar layar). Margin hanya vertikal untuk ruang melar bawah.

**Belum diverifikasi:** kompilasi dan rasa di perangkat.


---

## 10. fix169 (dasar: fix168): hapus kode mati

**Dihapus dari produksi** (tidak ada pemanggil selain tes atau tidak ada pemanggil sama sekali):
- `IslandJelly.kt`: `jellySpringPulse`, `jellyPulse`, `JellyPulse`, `softLimit`, `JELLY_LIMIT`, `JELLY_DISPLACEMENT_GAIN`, `JELLY_PEAK_EXPONENT`. Impor `abs`, `sqrt`, `tanh` ikut dihapus.
- `IslandMotion.kt`: `jellyNeckStrength`, `jellyPeakOvershoot`, `jellyBottomGain`, `jellyCapsuleStretchGain`, `jellyTailGain`, `jellyTailEnvelope`, `jellyTailOvershoot`, `jellyWobble`, `bounceGain`, `islandMorphCornerRadiusDp`.

**Dipertahankan** (masih dipakai): `jellyStretchGain` (dipakai `IslandAccessibilityService` untuk ruang window), `jellyBottomPulse`, `jellySidePulse`, `shellLagProgress`, `closeShellScaleX/TopDp/BottomDp`, `compactHandoffAlpha`, `morphShellAlpha`, `capsuleReceiverScaleX/Y`.

**Tes dibersihkan:** metode tes yang memanggil simbol di atas dihapus dari `CloseCoverTest`, `IslandJellyTest`, dan `IslandMotionTest`. `IslandJellyMorphTest.kt` dihapus karena seluruh isinya menguji `jellySpringPulse`.

**Catatan:** `appear` (pantulan muncul island) belum diubah di fix169. Itu masih memakai `islandSpring` yang memantul, sesuai audit sebelumnya.

**Belum diverifikasi:** kompilasi dan `./gradlew test`.


---

## 11. fix170 (dasar: fix169): gelombang bar progres

- **Gelombang bergerak:** fase berjalan lewat `LaunchedEffect` (~30 fps, `WAVE_FRAME_MS` 33). Fase hanya dibaca di fase draw, jadi tidak ada recomposition per frame. Berhenti saat tidak memutar, panel tertutup, atau layar mati.
- **Tiga lapisan dari tiga warna dominan:** `DominantColor.topFromBitmap(art, 3)` dihitung sekali per artwork di `Dispatchers.Default` (`produceState`). Palet dilepas bersama komposisi. Lapisan belakang lebih transparan.
- **Layout dan posisi:** tick posisi tetap 500 ms (2 kali per detik) di jalur normal, dan 1000 ms di low-end. Posisi dianimasikan linear 480 ms antar tick agar bar mulus, dan scrub langsung tanpa animasi.
- **Cleanup:** satu `Path` dipakai ulang dan di-`reset()` saat gelombang berhenti. `drawSineBand` dan `phaseRad` yang tidak dipakai dihapus.

**Belum diverifikasi:** kompilasi dan kemulusan di perangkat.


---

## 12. fix171 (dasar: fix170): batasi CPU gelombang

- Frekuensi gelombang: 20 fps normal (`WAVE_FRAME_MS` 50). 10 fps saat hemat daya (`lowPowerMode`) atau tekanan memori (`ResourceGovernor` PRESSURE).
- Loop gelombang berhenti total saat tidak memutar, panel tertutup, layar mati, atau mode low-end. Tidak ada loop saat tidak terlihat.
- Audit loop lain di jalur island: `EqualizerClock` memakai hitungan referensi dan hanya jalan saat dipakai. `PlaybackClock` tick 500 ms (1000 ms low-end). Sisanya one-shot.
