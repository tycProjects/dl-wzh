# Kebijakan Privasi — Aether Island

*Draf. Pemilik harus mengisi kolom dalam kurung siku dan meninjau teks ini sebelum dipublikasikan.*

## Ringkasan
Aether Island berjalan di perangkat Anda. Tidak ada iklan, tidak ada SDK analitik, dan tidak ada akun
yang harus dibuat. Data hanya dikirim ke layanan yang Anda aktifkan sendiri, dan hanya saat fitur itu dipakai.

## Data yang dibaca di perangkat
- **Notifikasi WhatsApp** (WhatsApp dan WhatsApp Business) dibaca melalui Notification Listener untuk ditampilkan di island.
- **Layar** dibaca melalui Accessibility Service untuk menampilkan island dan menjalankan perintah asisten.
  Kolom kata sandi tidak dibaca.
- **Sesi media** (judul, artis, dan posisi lagu) dibaca dari pemutar musik untuk menampilkan lirik dan kontrol.
- **Gambar layar** dapat dibaca dengan OCR di perangkat (ML Kit). Teks hasilnya tidak dikirim ke server Google.

## Data yang disimpan di perangkat
- Kunci API penyedia AI disimpan terenkripsi dengan Android Keystore.
- Memori asisten AI disimpan terenkripsi di perangkat.
- Log diagnostik disimpan di perangkat dan tidak dikirim otomatis. Anda bisa menghapusnya dari pengaturan.
- Pengaturan tampilan disimpan di DataStore lokal.
- Riwayat chat dan ringkasan topik disimpan di database SQLite lokal aplikasi. Isinya tidak dienkripsi lapis kedua; yang dienkripsi hanya kunci API dan memori AI. Riwayat chat dilindungi sandbox Android dan tidak ikut dicadangkan oleh sistem.

## Data yang dikirim ke pihak lain
Hanya saat fitur terkait dipakai:
- **Penyedia AI yang Anda pilih** (Gemini, OpenAI, Groq, DeepSeek, OpenRouter, Mistral, xAI, Together, Fireworks,
  Cerebras, atau server lokal seperti Ollama). Yang dikirim adalah pertanyaan Anda dan, bila Anda meminta
  asisten membaca atau mengendalikan layar, teks layar yang relevan. Kebijakan privasi penyedia tersebut berlaku.
- **Pencarian web**: DuckDuckGo Lite, Brave Search (hanya bila Anda mengisi kunci Brave), dan sumber berita
  yang Anda minta (Google News, CNN Indonesia, Antara, CNA, Detik, Noozra).
- **Lirik**: judul dan nama artis dikirim ke LRCLIB, Kugou, NetEase, dan BetterLyrics.
- **Musik**: tautan YouTube Music dibuka di browser atau aplikasi Anda sendiri.

Tidak ada data yang dijual atau dibagikan kepada pihak pengiklan.

## Izin
| Izin | Dipakai untuk |
|---|---|
| Notification Listener | Membaca notifikasi WhatsApp dan sesi media |
| Accessibility Service | Menampilkan island di atas aplikasi lain dan menjalankan perintah asisten |
| Internet | Mengakses penyedia AI, pencarian web, dan lirik |
| Daftar aplikasi (QUERY_ALL_PACKAGES) | Asisten AI bisa membuka aplikasi yang terpasang |
| Status telepon dan log panggilan (READ_PHONE_STATE, READ_CALL_LOG) | Mendeteksi panggilan masuk untuk banner panggilan. Nomor penelepon dibaca di perangkat dan tidak dikirim ke server |
| Kontak (READ_CONTACTS) | Mencari nama penelepon di buku kontak untuk ditampilkan di banner panggilan. Tidak dikirim ke server |
| Jawab panggilan (ANSWER_PHONE_CALLS) | Menerima panggilan masuk dari tombol di island, hanya saat Anda menekannya |
| Shizuku (moe.shizuku.manager.permission.API_V23) | Menjalankan perintah shell dan memulai ulang aplikasi lewat Shizuku. Saat Shizuku tersambung, aplikasi juga memberi dirinya izin pengaturan terbatas (appops) agar layanan aksesibilitas bisa tersambung ulang |
| Getar dan notifikasi | Umpan balik dan notifikasi aplikasi |

Anda bisa mencabut setiap izin dari pengaturan Android kapan saja. Fitur yang bergantung padanya akan berhenti.

## Hak Anda
Anda bisa menghapus semua data lokal dengan menghapus aplikasi, atau dari pengaturan aplikasi.
Data di penyedia AI atau layanan lain dihapus menurut kebijakan masing-masing.

## Anak-anak
Aplikasi ini tidak ditujukan untuk anak di bawah [USIA MINIMUM].

## Kontak
[NAMA PEMILIK] — [EMAIL]

## Perubahan
Kebijakan ini bisa berubah. Perubahan penting akan diumumkan di [LOKASI].

*Terakhir diperbarui: [TANGGAL]*

## Genre lagu (iTunes Search API)
Saat pemutar tidak memberi genre, judul dan nama artis lagu dikirim ke layanan pencarian iTunes milik Apple (itunes.apple.com) untuk mengetahui genrenya. Hasil disimpan sementara di memori dan tidak ditulis ke disk.
