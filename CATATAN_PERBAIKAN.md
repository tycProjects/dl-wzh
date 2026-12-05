# Catatan Perbaikan PhantomX Game Tools

Tidak ada perubahan desain, tema, warna, atau fitur. Semua perubahan dikerjakan langsung di source asli.

## Penyebab tombol Shizuku tidak bisa ditekan
`assets/index.html`: variabel `BR` (jembatan ke native) dideklarasikan di dalam IIFE X-Lab, tetapi dipanggil dari
scope global (tombol Shizuku, Game Space, game_launch, adb_open). Setiap klik melempar `ReferenceError: BR is not defined`.
Perbaikan: `var BR=window.BR={...}`. Error serupa pada `bat` (HUD Game Space) diperbaiki lewat `window.pxBat`.

## File yang diubah
| File | Perubahan |
|---|---|
| `app/src/main/assets/index.html` | `BR` global, `bat` lintas-scope, label `SHIZUKU AKTIF` (+terjemahan), anti-dobel-ketuk, `pxInsets()`, semua `env(safe-area-inset-*)` -> variabel `--sat/--sar/--sab/--sal`, blok CSS responsif `<style id="px-fit">` |
| `.../adb/ShizukuHelper.kt` | `onTap`: buka app Shizuku / Play Store (`moe.shizuku.privileged.api`) / browser; deteksi status = ping binder + izin; dedupe status |
| `.../MainActivity.kt` | Edge-to-edge, kirim inset ke web, polling status Shizuku 2 dtk, dukung rotasi |
| `.../perf/PhantomBridge.kt` | Toast bila tidak ada app yang bisa dibuka; orientasi kembali bebas setelah Game Space |
| `app/src/main/AndroidManifest.xml` | Orientasi tidak dikunci, resizeable, adjustResize, `<queries>` Play Store + browser |
| `app/src/main/res/values-v28/styles.xml` (baru) | Cutout `shortEdges` |
| `app/src/main/res/values-v30/styles.xml` (baru) | Cutout `always` |

## Catatan teknis
- Tombol berubah jadi "SHIZUKU AKTIF" hanya bila layanan hidup DAN izin sudah diberikan. Layanan hidup tanpa izin tetap "Aktifkan" (ketuk = minta izin).
- Kotlin belum dikompilasi di lingkungan pengerjaan (tanpa Android SDK). Jalankan build lalu periksa log.

## Animasi (native, tanpa pustaka luar)
GSAP, ScrollTrigger, Lenis, dan Motion sudah diganti. Tidak ada lagi file `assets/vendor/`, unduhan CDN, atau langkah unduh di build.
- **Smooth scroll** (pengganti Lenis): `requestAnimationFrame` untuk mouse wheel (posisi mengejar target, bebas-framerate), tween untuk anchor `#id` dan `pxScrollTo()`. Touch/keyboard tetap native. Di tepi atas/bawah wheel dilepas ke native. CSS `scroll-behavior:smooth` jadi cadangan bila JS mati. Scroll tidak dikunci.
- **Card** (pengganti Motion): fade-in + slide-up lewat CSS Animation, delay bertahap (70 md/card) dari IntersectionObserver. Konten yang dirender ulang tidak mengulang animasi.
- **Hover/tekan**: CSS Transition (naik 4px, scale 1.012, bayangan + glow). Sentuh: scale saat ditekan.
- **Judul per kata** (pengganti GSAP + ScrollTrigger): IntersectionObserver + CSS (fade-in + slide-up, stagger 70 md/kata). Hanya jalan saat judul terlihat, memakai transform sehingga layout tidak bergeser.
- `prefers-reduced-motion` mematikan semua animasi. Bila JS gagal, kelas penyembunyi dilepas otomatis agar tampilan tidak kosong.

## Update 2 (biru B, pantauan, geser layer)
- **Biru Laut** kini persis biru gambar B (`#0130f8`), warna polos tanpa gradasi. Teks/ikon memakai `#4a6dff` agar tetap terbaca di latar gelap.
- **Kotak pantauan** (CPU, RAM, Penyimpanan, Jaringan) diperbesar jauh: kartu lebih tinggi, cincin CPU 136px, angka 44-52px, bar lebih tebal.
- **Geser layer**: animasi 0,3 detik. Satu geseran = satu layer; geser sekeras apa pun dari layer 1 hanya ke layer 2, lalu layer 3 (dan sebaliknya), tidak lagi meloncat. Ketuk menu bawah juga 0,3 detik.
  Penyebabnya: scroll-snap bawaan browser bisa melewati layer saat di-fling; kini geseran dikendalikan JS (maksimal 1 layer dari layer awal).

## Update: logo, animasi premium, dan optimasi performa

**Logo BlazeCore**
- Ikon peluncur: huruf B (vektor hasil trace logo asli) di `res/drawable/ic_fg.xml`, plus lapisan monokrom untuk ikon bertema Android 13+.
- Splash pembuka: lockup "BLAZE CORE" (masker PNG di `<style id="px-logo">`) tampil ±0,85 dtk lalu memudar saat card mulai masuk. Dilewati bila Reduce Motion aktif.
- Slot logo kartu Game Corner (`#gcLogo`): huruf B mengikuti warna aksen tema.

**Animasi** (semua hanya `transform/opacity/scale`, jalan di compositor)
- Pembukaan: logo -> header/nav -> card satu per satu (fade + slide-up + scale-in, stagger 65 ms).
- Tombol: scale .96 saat ditekan + ripple dari titik sentuh, kembali halus. Dipasang di `pointerdown` agar instan.
- Card interaktif (`.gi`, `#svc`, `.mode`, `.opt`, `.lr`, `.lg`): scale .97 + elevasi + kembali dengan spring. Card non-interaktif tidak bereaksi.
- Memakai properti CSS `scale` (bukan `transform`) sehingga skew/posisi bawaan elemen tidak tertimpa.
- Reduce Motion: mengikuti `prefers-reduced-motion` dan pengaturan "Hapus animasi" Android (dibaca native, dikirim ke halaman saat dibuka/kembali).

**Performa**
- Loop `requestAnimationFrame` abadi (hanya untuk FPS HUD yang tak dipakai di APK) -> hanya jalan saat HUD FPS benar-benar tampil.
- `applyLang()` tiap detik (jalan-ulang seluruh DOM + bongkar/pasang judul) -> hanya bila bahasa bukan Indonesia, versi ringan, dan ditunda saat pengguna sedang scroll/sentuh.
- `seg()` tidak lagi membangun ulang `innerHTML` tiap detik; timer sesi berbasis jam dinding; semua interval berhenti saat halaman tersembunyi.
- Pindah ke tab Lobi: panggilan native berat (`gameInfo`/`UsageStats`) ditunda sampai slide selesai dan di-cache 15 dtk; daftar game hanya dirender bila berubah.
- Native: WebView di-pause saat Activity tidak terlihat (`onStop/onStart`), WebView dilepas di `onDestroy` (anti-leak), pemulihan bila proses renderer dimatikan sistem, `hardwareAccelerated` eksplisit.
- Hasil ukur di Chromium (CPU 4x lebih lambat, 10 dtk idle): waktu script 145 ms -> 23 ms (Indonesia), 144 -> 68 ms (Inggris).

Catatan: kode Kotlin belum dikompilasi di lingkungan pengerjaan; build via `gradle assembleDebug`.

## Update 3 (Game Space sesuai referensi + BLAZE CORE + immersive)
- **Logo**: teks "GAME CORNER" di kiri atas Game Space diganti logo BLAZE CORE (aset PNG logo yang sama dengan splash, dipakai lewat variabel CSS `--pxlogo`, warna putih-merah + glow). Posisi/ukuran mengikuti slot logo referensi.
- **Immersive fullscreen**: `MainActivity.setImmersive()` menyembunyikan status bar + navigation bar saat Game Space dibuka (geser dari tepi memunculkan sementara), dipulihkan saat ditutup/ditinggalkan, dan disembunyikan lagi bila fokus jendela kembali. Dipanggil dari `PhantomBridge` (`orient`).
- **Tombol berfungsi**: pengaturan game (kartu & tab 4) membuka detail game di atas Game Space; tombol grid berpindah ke game berikutnya; tab Performa/Baterai menampilkan data asli dari `PhantomX.stats()` (N/A bila tak terbaca); tombol LUNCURKAN tetap membuka game; Power keluar dan memulihkan bar.
- Efek tekan (scale) + glow merah pada LUNCURKAN dan tombol Game Space (transform/filter saja, ringan).
- Tidak ditambahkan angka karangan: pengisi "80 / 560" dan "⚡80" pada referensi tidak ada di data perangkat, jadi tidak dibuat.
- Kotlin belum dikompilasi di lingkungan pengerjaan; jalankan build dan periksa log.
