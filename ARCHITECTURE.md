# Aether Island (com.faris.island): peta arsitektur

Status: fix17. Dikompilasi sintaksnya dan dicek referensinya dengan kotlinc 2.0.21 tanpa Android SDK (0 error sintaks, tidak ada error baru). Build Gradle di Android Studio dan uji di HP belum dilakukan. Angka RAM, CPU, dan baterai belum diukur ulang sejak migrasi.

## 1. Aturan sektor
| Sektor | Bahasa | Boleh | Tidak boleh |
|---|---|---|---|
| UI dan render | Kotlin (Compose) | tampilan, animasi, `graphicsLayer`, `RenderEffect`, AGSL (`RuntimeShader`, API 33+), glue Android | pekerjaan data berat per frame |
| Mesin | Java | jaringan, parsing, cache, identitas, aturan waktu, kebijakan | tampilan, bitmap, alokasi per frame |
| Native | Rust | **wacana, belum dipakai** | tidak ada di aplikasi (loader sudah dihapus) |

GPU hanya dipakai lewat Compose dan API grafis Android. Java tidak bisa menjalankan kode di GPU.

## 2. Peta folder (`app/src/main/java/com/faris/island`)
- `IslandApplication.kt`: init, receiver layar (memanggil `ScreenState` dan `ArtworkBrain`), trim memori.
- `ui/` (6 berkas): pengaturan dan tema.
- `island/` (28 berkas): kapsul, expand, banner, panel AI, render kaca (`FluidGlass`, `LiquidGlass`, `LiquidLens`, `LiquidWave`), equalizer, `PlaybackClock` (jam posisi bersama), `EqualizerClock` (tick bersama).
- `core/` (15 berkas): `IslandBus` (state tunggal), `Models`, `DeviceProfile` (Normal/Low-End), `ScreenState`, `DisplayRate`, `GameMode`, `LyricTiming`.
- `service/` (3 berkas): `WhatsAppNotificationListener` (notifikasi, MediaSession, lirik, artwork), `IslandAccessibilityService` (overlay dua window, agen AI), `RebindPolicy`.
- `media/` (3 berkas): `ArtStore` (satu salinan artwork lagu aktif), `ArtworkBrain` (menjalankan keputusan pelepasan), `LyricsProvider` (adaptor ke mesin Java).
- `engine/` (Java, 7 berkas): `lyrics/` (identitas, parser LRC, pemilih kandidat, cache, LRCLIB dan NetEase), `art/ArtworkPolicy` (kapan artwork boleh dilepas).
- `util/`: `BitmapRelease` (pelepasan bitmap dengan lease), `NativeTrim`, `IslandDiagnostics`, `HttpGate`.
- `system/`: Shizuku, shell, restart paksa (`ShizukuRestart`, satu-satunya jalur restart).
- `ai/` (76 berkas, 12.374 baris): klien AI, sesi, perencana agen, pembacaan layar. Belum ditinjau untuk CPU.
- `security/`, `data/`: lisensi dan setelan (DataStore). Aplikasi tidak memuat library Rust sama sekali.

## 3. Alur penting

### Artwork lagu
- Kepemilikan: `ArtStore` memegang satu salinan artwork lagu aktif, maks 160 px (Normal) atau 112 px (Low-End), RGB_565 bila sampul opaque. `IslandBus` memegang referensi di state (`current`, `pendingMedia`, `mediaSnapshot`). `WhatsAppNotificationListener` memegang `lastPushed` dan `providerArt`.
- Pelepasan: `ArtworkBrain` menjadwalkan satu cek saat layar mati. Jedanya diberikan `ArtworkPolicy` (10 detik Low-End, 20 detik saat dijeda, 45 detik saat berjalan). Keputusan RELEASE dieksekusi lewat `IslandBus.dropMediaArtwork`, `ArtStore.clear`, lalu `dropInstanceArtwork` di listener. Urutan ini penting: bus harus dikosongkan lebih dulu, karena selama bus masih memegang bitmap, bitmap tidak akan dibebaskan.
- Pemulihan: saat layar hidup lagi dan artwork sempat dilepas, `restoreIdleArtwork` mendekode ulang lagu aktif dari `controller.metadata`.
- Belum diverifikasi di HP: kedipan singkat saat bangun dan biaya dekode ulang.

### Avatar pengirim WhatsApp
- Jalurnya: `notification.getLargeIcon().loadDrawable()` lalu `drawableToBitmap` ke ARGB 96 px sekali per pesan. Salinan RGB_565 dan pemindaian piksel kedua sudah dihapus pada fix17.
- Masih CPU: satu rasterisasi per pesan. Mengganti tipe avatar menjadi `android.graphics.drawable.Icon` menyentuh sekitar 15 berkas (backdrop, cache ulang, kepemilikan bitmap) dan belum dilakukan. Lihat bagian 5.

### Lirik
- Mesin di Java (`engine/lyrics`): LRCLIB lalu NetEase, anggaran waktu tetap per penyedia (LRCLIB 2,5 detik, NetEase 3 detik), cache disk maks 400 file, miss berlaku 10 menit. Hasil kosong berarti pasti tidak ada lirik. `IOException` berarti belum pasti dan boleh dicoba lagi.
- Lirik per baris saja. Karaoke per kata sudah dihapus (LyricWordCue, realWordWindow).
- Jam posisi (`PlaybackClock`) satu sumber untuk semua permukaan. Berhenti saat layar mati, musik dijeda, atau tidak ada konsumen.

### Animasi dan render
- Morph dan lebar kapsul dibaca di fase draw (`progress.value` di `graphicsLayer` atau `drawWithContent`), tidak di composition.
- Equalizer: AGSL di Android 13 ke atas, fallback Canvas. Tick 33 ms normal, 66 ms Low-End, berhenti saat layar mati.
- Blur gerak: `RenderEffect` (BlurEffect vertikal) pada layer.
- Artwork: digambar langsung dari bitmap sumber lewat `ArtLayer` dengan `ColorFilter`. Tidak ada salinan backdrop di CPU.
- Ukuran window overlay: lebar lane dan tinggi tetap, mengecil saat kapsul, membesar saat expand. Pemaksaan refresh 60 Hz (`setDisplayBoost`) aktif 800 ms setelah perubahan state atau sentuhan. Lihat bagian 5.

## 4. Rust: wacana, bukan jalur utama
- Crate `rust-island-core/` hanya berisi parser lirik (`lyrics/`, `lyrics_jni.rs`). Belum pernah dikompilasi di sandbox karena `cargo` tidak tersedia.
- Build Gradle default Kotlin-only. Blok Rust di `app/build.gradle.kts` nonaktif kecuali diaktifkan secara eksplisit.
- Loader Rust sudah dihapus dari aplikasi. Tidak ada kode yang memuat `libisland_core`.
- Simbol JNI `lyrics_jni.rs` mengacu ke kelas `LyricsParser` yang sudah dihapus, sehingga tidak bisa dipanggil.
- Keputusan: Rust tidak dipakai sebagai mesin utama dan tidak boleh dijadikan syarat build. Menghapusnya adalah pilihan terbuka.

## 5. Yang belum
- Build sungguhan dan uji di HP (Android Studio).
- Pengukuran RAM, CPU, dan baterai dengan `dumpsys` (lihat PROMPT-LANJUTAN.md).
- Avatar sebagai `Icon` (lihat bagian 3, avatar).
- Pemaksaan refresh 60 Hz: perlu diukur, apakah mode switch lebih mahal daripada yang dihemat.
- Panel AI full-screen: sumber RAM window terbesar saat terbuka. Perlu keputusan ukuran.
- Peninjauan `ai/` dan `server/`.
- Membersihkan `docs/` (dua berkas: branding dan superpowers) jika tidak dipakai.

## 6. Verifikasi
- Sintaks dan referensi Kotlin, tanpa SDK: `find app/src/main/java -name "*.kt" > daftar.txt`, lalu `kotlinc -Xjava-source-roots=app/src/main/java @daftar.txt -d out`. Error "unresolved reference" untuk API Android (Handler, Bitmap, Compose) di sandbox bukan bug. Bandingkan dengan baseline, dan pastikan tidak ada error baru yang menyebut simbol yang diubah.
- Java engine: `java -m jdk.compiler/com.sun.tools.javac.Main -d out $(find app/src/main/java/com/faris/island/engine -name "*.java") <stub org.json>`. Stub `org.json` hanya untuk kompilasi lokal.
- Tes logika Java: lihat `tools/engine-tests/README.md`.
- Build dan tes Android: Android Studio (sumber kebenaran tipe).
