# Server aktivasi Android Island (gratis: Cloudflare Workers + D1)

Fungsi: satu kode akses (v2) hanya boleh diaktifkan di SATU HP. Island menghubungi server sekali, saat kode
pertama kali dimasukkan. Sesudah itu aplikasi bekerja offline. Kalau server mati atau kuota harian habis,
pengguna yang sudah aktif tidak terpengaruh; hanya aktivasi baru yang tertunda.

Batas gratis (dicek di dokumentasi Cloudflare, 22 Nov 2026): Workers 100.000 permintaan/hari, D1 5 juta baris
dibaca dan 100.000 baris ditulis per hari, penyimpanan 5 GB; reset tiap 00:00 UTC. Paket Free tidak meminta kartu
kredit. Satu aktivasi hanya ~2 baris tulis, jadi ribuan pembeli per hari masih jauh di bawah batas. Bila batas
terlampaui, permintaan gagal (tidak ditagih otomatis di paket Free). Batas bisa berubah; cek dokumentasi Cloudflare.

## Pasang (cukup dari browser HP, tanpa laptop)
Nama menu di dashboard bisa sedikit berbeda dari tulisan di sini.
1. Daftar akun gratis di dash.cloudflare.com (mode desktop di browser HP memudahkan).
2. **Storage & Databases > D1 > Create database**, nama `island-activations`. Buka tab **Console**, tempel isi
   `schema.sql`, jalankan.
3. **Workers & Pages > Create > Worker** (mulai dari "Hello World"), beri nama `island-activation`, Deploy,
   lalu **Edit code**, hapus isinya, tempel seluruh `worker.js`, Deploy.
4. Worker itu > **Settings > Bindings > Add > D1 database**: nama variabel `DB`, pilih `island-activations`.
5. Worker itu > **Settings > Variables and Secrets**: tambah
   - `PUBLIC_KEY_B64` (teks): kunci publik admin, nilai yang sama dengan `LicensePublicKey.kt`.
   - `ADMIN_TOKEN` (secret): kata acak panjang buatan Anda (min. 32 karakter). Simpan baik-baik.
6. Salin alamat Worker (`https://island-activation.NAMA.workers.dev`), tambahkan `/activate`, isi ke
   `ACTIVATION_URL` di `security/LicensePublicKey.kt`, lalu build APK Island.

## Perintah admin (curl/Termux atau tool HTTP apa pun)
Ganti URL dan TOKEN.
- Daftar aktivasi:  `curl -H "Authorization: Bearer TOKEN" https://URL/admin/list`
- Reset (pembeli ganti HP): `curl -X POST -H "Authorization: Bearer TOKEN" -d '{"serial":"A1B2C3D4"}' https://URL/admin/reset`
- Cabut kode: `curl -X POST -H "Authorization: Bearer TOKEN" -d '{"serial":"A1B2C3D4"}' https://URL/admin/revoke`
Nomor seri ada di Riwayat aplikasi IslandAdmin atau keluaran `admin_license.py issue`.

## Perilaku yang perlu diketahui
- HP yang sama memasukkan kode lagi (pasang ulang) diizinkan; HP lain ditolak (409).
- ID perangkat yang dikirim ke server = hash dari ANDROID_ID + package. ANDROID_ID ikut berubah bila APK
  ditandatangani dengan kunci lain, jadi pakai SATU keystore tetap untuk Island. Kalau tetap berubah, pembeli
  perlu reset dari admin.
- "Cabut" hanya mencegah aktivasi BARU. HP yang sudah aktif tetap jalan offline, karena aplikasi tidak
  menghubungi server lagi sesudah aktivasi. Pembatasan ini disengaja agar server mati tidak mengunci pembeli.
- Pembatasan ini tetap bisa dilewati dengan memodifikasi APK; server hanya menghentikan penyebaran kode biasa.

## Uji lokal (tanpa Cloudflare)
`node server/test_worker.mjs PUBLIC_KEY_B64 KODE_V2 [KODE_PALSU] [KODE_KEDALUWARSA]` memakai D1 tiruan.
