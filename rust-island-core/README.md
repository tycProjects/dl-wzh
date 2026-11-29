# island-core (Rust): WACANA, belum dipakai

Crate ini berisi parser lirik (LRC, QRC, TTML) yang direncanakan dipanggil dari Kotlin lewat JNI. Sampai saat ini belum pernah dikompilasi dan tidak dimuat di aplikasi.

- Bukan jalur utama. Tidak boleh dijadikan syarat build atau mesin utama.
- Loader Rust sudah dihapus dari aplikasi. Tidak ada kode yang memuat `libisland_core`.
- Build Gradle default Kotlin-only. Blok Rust di `app/build.gradle.kts` nonaktif kecuali diaktifkan eksplisit.
- Simbol JNI `lyrics_jni.rs` mengacu ke kelas `LyricsParser` yang sudah dihapus.
- Membutuhkan toolchain Rust dan cargo-ndk. Tidak tersedia di sandbox. Belum ada keputusan apakah crate ini dipertahankan.
