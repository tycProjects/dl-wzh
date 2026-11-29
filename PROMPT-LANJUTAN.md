# Serah terima: lanjutkan Aether Island (com.faris.island), status fix17

Baca `ARCHITECTURE.md` dulu. Dokumen ini hanya status dan langkah berikutnya, dan kode adalah sumber kebenaran.

## Aturan kerja
- Render dan animasi di GPU (Compose `graphicsLayer`, `RenderEffect`, AGSL). Java memegang kebijakan dan data, tidak menggambar.
- Rust bukan jalur utama dan tidak boleh dijadikan syarat build. Jangan menambah dependensi toolchain Rust. Pengganti fungsi yang dulu direncanakan di Rust adalah Java (engine) dan Kotlin (render).
- Keputusan user yang tetap berlaku: lirik per baris saja (tanpa karaoke); accent warna dari artwork dimatikan; mesin lirik LRCLIB lalu NetEase dengan anggaran waktu tetap; restart Shizuku hanya lewat `ShizukuRestart.kt`; `security/` (lisensi) jangan dihapus.
- Setiap perubahan yang belum dibuild atau diuji di HP ditandai "belum diverifikasi".
- Jangan mengklaim angka RAM, CPU, atau baterai tanpa pengukuran.

## Yang sudah selesai (fix17)
- Paket `com.faris.island` di kode, folder, AIDL, simbol JNI, dan applicationId. Label "Aether Island".
- Cache artwork CPU dihapus (`FluidGlass.kt`). Artwork digambar langsung dari bitmap sumber.
- `ArtAnalyzer` dan JNI artwork Rust dihapus. Karaoke dihapus.
- Duplikat Kotlin di `rust-island-core/kotlin/` dihapus. Benchmark dihapus. `artwork.rs` dan `examples/` di crate Rust dihapus.
- Coroutine prewarm kosong dan penjadwal idle di `ScreenState` dihapus.
- Avatar: salinan RGB_565 dan pemindaian piksel kedua dihapus. Satu bitmap ARGB 96 px.
- Otak artwork di Java: `engine/art/ArtworkPolicy.java` (tes lulus). `media/ArtworkBrain.kt` menjalankan keputusannya.
- Dokumen (`ARCHITECTURE.md`, `ARSITEKTUR-SEKTOR.md`, README Rust) disesuaikan dengan kode.

## Belum dikerjakan, urut prioritas
1. Build di Android Studio. Kirim semua error. Ini sumber kebenaran tipe, karena Kotlin di sandbox hanya bisa diperiksa sintaksnya dan referensinya.
2. Uji di HP: artwork setelah layar hidup lagi (muncul kembali? ada kedipan?).
3. Avatar sebagai `android.graphics.drawable.Icon` (bukan Bitmap). Menyentuh sekitar 15 berkas: `WhatsAppNotificationListener`, `IslandBus`, `Models`, `WhatsAppBanner`, `CallBanner`, `CompactIsland`, `CallIsland`, `IslandRoot`, `WhatsAppIcon`, `FluidGlass`, `LiquidLens`, dan lainnya. Backdrop avatar memerlukan Bitmap; untuk itu perlu jalur blur lewat `RenderEffect` pada drawable.
4. Pemaksaan refresh 60 Hz (`setDisplayBoost` di `IslandAccessibilityService`): dipicu tiap perubahan `islandState` dan tiap sentuhan. Ukur apakah mode switch lebih mahal daripada yang dihemat.
5. Panel AI full-screen (`AiComposerActivity`): sumber RAM window terbesar saat terbuka. Tentukan ukuran.
6. Peninjauan `ai/` (12.374 baris) untuk kerja CPU terus-menerus.
7. Rust: `rust-island-core/` tetap sebagai wacana di luar aplikasi. Loader Rust di aplikasi sudah dihapus. Keputusan menghapus folder itu ada di user.

## Cara ukur (dari HP, aplikasi lain ditutup)
- RAM: `dumpsys meminfo com.faris.island`, catat TOTAL PSS, Native Heap, GL mtrack. Ukur saat baru dibuka, setelah 10 menit musik, dan dengan panel AI terbuka.
- Frame: `dumpsys gfxinfo com.faris.island reset`, lalu `framestats` setelah skenario. Saat idle dengan layar mati, selisih frame harus mendekati nol.
- CPU: `dumpsys cpuinfo | grep faris`, ambil beberapa sampel.
- Baterai: `dumpsys batterystats --reset`, biarkan 1 jam layar mati dengan island aktif, lalu `dumpsys batterystats com.faris.island`.
- Mode display: `dumpsys display | grep -i mode` sebelum dan sesudah beberapa ketukan.

## Cara verifikasi di sandbox (tanpa SDK)
- Kotlin: `kotlinc -Xjava-source-roots=app/src/main/java @daftar.txt -d out`. Saring error sintaks (0 harus). Error API Android bukan bug. Bandingkan dengan baseline.
- Java engine: `java -m jdk.compiler/com.sun.tools.javac.Main` dengan stub `org.json` untuk uji lokal. Tes: `tools/engine-tests/`.
