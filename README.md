# JASTMIN CAM ULTRA

Kamera Android native berbasis Kotlin + CameraX.

## Fitur yang sudah diimplementasikan
- Preview kamera belakang/depan
- Foto JPEG kualitas capture maksimum yang tersedia, JPEG quality 100
- Rekam video HD dengan audio jika izin mikrofon diberikan
- Zoom digital sesuai rentang yang dilaporkan kamera
- Tap-to-focus / metering
- Torch / flash kontinu
- Simpan foto ke `Pictures/JastminCam`
- Simpan video ke `Movies/JastminCam`
- UI dark + champagne gold
- Mode foto dan video

## Kebutuhan build
- Android Studio terbaru yang mendukung Android Gradle Plugin 8.7.3
- JDK 17
- Android SDK Platform 35
- Koneksi internet saat Gradle pertama kali mengunduh dependencies

## Build APK debug
Buka folder ini di Android Studio, tunggu Gradle Sync, lalu:
`Build > Build Bundle(s) / APK(s) > Build APK(s)`

Atau dari terminal:
`gradle :app:assembleDebug`

APK:
`app/build/outputs/apk/debug/app-debug.apk`

## Build APK release
Buat keystore sendiri, lalu jalankan:
`gradle :app:assembleRelease`

Untuk APK release yang bisa dipasang dan didistribusikan, konfigurasi signing di `app/build.gradle` dengan keystore milik sendiri. Jangan membagikan file keystore atau password.

## Catatan kemampuan perangkat
Aplikasi meminta kualitas maksimum yang tersedia dari CameraX, tetapi hasil foto tetap dibatasi sensor, lensa, pemrosesan vendor, dan kemampuan perangkat. Video pada starter ini menggunakan kualitas HD dengan fallback bila perangkat tidak mendukung. 4K, RAW, HDR10, macro, OIS, dan shutter manual belum dijanjikan karena harus diperiksa per perangkat melalui Camera2 characteristics dan dukungan hardware.
