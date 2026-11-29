# EmonCamera

Kamera liquid glass dengan Live Photo (Motion Photo), zoom 0.6x / 1x / 2x / 5x, dan galeri sendiri.

## Build
**Android Studio:** Open folder ini → tunggu Gradle sync → Run / Build > Build APK.

**Tanpa komputer (GitHub):** upload folder ini ke repo GitHub → tab *Actions* →
*Build EmonCamera APK* → download `EmonCamera-debug-apk` dari Artifacts.

## Live Photo
- Format file: Motion Photo (JPEG + XMP + MP4 di ujung file), tersimpan di `Pictures/EmonCamera`.
- Galeri: Live otomatis berputar sekali saat dibuka, tahan layar untuk memutar ulang.
- Bagikan → pilih **Video MP4** untuk TikTok / Instagram / WhatsApp (mereka memutar sebagai video).
- Bagikan → **Live** mengirim file Motion Photo asli (bergerak di Google Foto).

## Zoom 0.6x
Tombol 0.6 selalu ada di kamera belakang. Jika HP punya zoom < 1x di lensa utama, itu yang dipakai;
jika tidak, app pindah ke lensa ultra-wide terpisah (bila HP mengizinkan akses). Kalau HP tidak
membuka lensa ultra-wide ke aplikasi pihak ketiga, muncul pesan "tidak terdeteksi".
