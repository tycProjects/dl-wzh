# Cara build Aether Island

Build APK dilakukan di Codemagic (cloud), lalu APK ditandatangani di Termux.
Build Android langsung di Termux tidak praktis (Android SDK, aapt2, dan Gradle terlalu berat untuk HP).

## 1. Build di Codemagic
1. Upload proyek ini ke repo GitHub (repo privat tidak masalah).
2. Di codemagic.io, tambahkan aplikasi dari repo tersebut.
3. Tekan Check for configuration files, lalu Start new build dengan workflow android-release.
4. Setelah Success, unduh app-release-unsigned.apk dari Artifacts.

## 2. Tanda tangan di Termux
Siapkan keystore (aether-release.jks) di folder Download. JANGAN upload keystore ke GitHub.

    pkg install -y apksigner
    cd ~/storage/downloads
    apksigner sign --ks aether-release.jks --ks-key-alias aetherkey --out AetherIsland-vXX-signed.apk app-release-unsigned.apk
    apksigner verify --verbose AetherIsland-vXX-signed.apk

Password keystore dan password kunci sama (keystore PKCS12). Hasil verify harus memuat "Verifies".

## 3. Pasang
Pasang AetherIsland-vXX-signed.apk, bukan app-release-unsigned.apk (file unsigned tidak bisa dipasang).

## Update versi
- Naikkan versionCode di app/build.gradle.kts setiap rilis (harus lebih besar dari versi terpasang).
- Tandatangani selalu dengan keystore yang sama, kalau tidak update akan ditolak.

## Jika build gagal
Salin bagian error merah dari log Codemagic.
