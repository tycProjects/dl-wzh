# Hyouken AI (Android)

Aplikasi agen AI untuk Android: Kotlin + Jetpack Compose, tema gelap dengan warna datar (tanpa gradasi ungu),
animasi motion graphics di splash, tab, pesan, dan banner. Mesin AI: https://runcomputer.id (format OpenAI-compatible).

## Fitur
- **Ask**: chat streaming, lampiran foto, pilih model (Auto = model gratis `deepseek-v4.1-flash-1017`), tombol Bicara (suara ke teks).
- **Imagine**: buat gambar dari teks (memakai model gambar yang ditemukan di akunmu), gaya cepat dan template.
- **Build**: ceritakan aplikasi atau game, AI merakit satu berkas HTML. Bisa dimainkan di aplikasi, dibagikan,
  dan dipublikasikan ke GitHub Pages.
- **Skill**: Remotion, HyperFrames, GitHub, UI Natural, plus skill buatan sendiri (menu kiri atas).
- **Plugin GitHub**: tempel Personal Access Token (izin `repo`). Agen bisa membuat repo, membaca berkas, dan mendorong proyek.
- **Workspace proyek**: skill Remotion/HyperFrames menulis berkas ke workspace, lalu diekspor ZIP atau didorong ke GitHub.
- **App melayang**: gelembung di atas aplikasi lain (izin "Tampil di atas aplikasi lain"), satu sesi dengan layar utama.
- **API key tertanam**: tidak ada layar untuk mengubahnya. Berubah hanya lewat build ulang.

## Cara membangun APK/AAB tanpa komputer (lewat HP)
1. Buat repo GitHub **privat** baru, unggah seluruh isi folder ini (termasuk folder `.github`).
2. (Disarankan) Settings, Secrets and variables, Actions, buat secret `RC_API_KEY` berisi key.
   Setelah itu hapus `keys.properties` dari repo supaya key tidak tersimpan sebagai teks di repo.
3. Tab Actions, jalankan workflow **Build APK dan AAB** (atau cukup push ke `main`).
4. Unduh artifact `hyouken-ai-apk` (dan `hyouken-ai-aab`), pasang APK-nya.

Build lokal: `gradle assembleRelease` (butuh JDK 17 dan Android SDK 34). Key dibaca dari `-PRC_API_KEY`,
env `RC_API_KEY`, lalu `keys.properties`.

## Catatan penting
- APK release ditandatangani dengan debug key supaya langsung bisa dipasang. Untuk Play Store, pakai keystore sendiri.
- Key yang tertanam di APK **bisa diekstrak** oleh siapa pun yang punya APK-nya. Jangan bagikan APK ke orang lain
  selama key ini punya saldo. Alternatif yang lebih aman: server proxy kecil yang menyimpan key.
- Gelembung melayang memakai overlay standar Android. Aplikasi lain (mis. perbankan) bisa mendeteksi overlay,
  dan tidak ada fitur untuk menyembunyikannya dari mereka.
- Prompt skill HyperFrames bersifat umum; cek sintaks terbaru di dokumentasi HyperFrames.
- Kode ini belum dikompilasi di lingkungan pembuatnya (tidak ada Android SDK). Jika build gagal,
  kirim log error dari tab Actions dan saya perbaiki.
