# Integrasi build Rust: WACANA

Tidak ada integrasi build Rust yang aktif.

- `assembleDebug` dan `assembleRelease` berjalan dengan Kotlin saja.
- Tidak perlu rustup, Cargo, cargo-ndk, atau Android NDK untuk build aplikasi.
- Tidak ada `app/src/main/jniLibs/` dan tidak ada `libisland_core.so` yang dibutuhkan.
- Loader Rust di aplikasi sudah dihapus. Tidak ada kode yang memuat library native.

Jika crate ini suatu saat dihidupkan kembali, langkahnya harus didiskusikan dulu. Crate ini belum pernah dikompilasi, dan belum ada keputusan apakah dipertahankan.
