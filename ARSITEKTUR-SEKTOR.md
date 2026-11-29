# Pembagian sektor: Kotlin untuk UI, Java untuk mesin, GPU untuk render

Paket: `com.faris.island`. Nama aplikasi "Aether Island". Angka dan daftar lengkap ada di `ARCHITECTURE.md`.

## Batas yang tidak boleh dilanggar
- GPU hanya bisa dipakai lewat Compose dan API grafis Android: `graphicsLayer`, `RenderEffect`, AGSL (`RuntimeShader`). Java tidak bisa menjalankan kode di GPU.
- Java memegang pekerjaan data dan keputusan: jaringan, parsing, cache, identitas, aturan waktu, dan kebijakan (misalnya `engine/art/ArtworkPolicy`). Tidak ada tampilan, tidak ada bitmap, tidak ada alokasi per frame.
- Kotlin hanya merender dan menjalankan keputusan Java. Kotlin tidak boleh memuat aturan waktu baru.
- Rust bukan bagian dari sektor yang aktif. Lihat bagian Rust di bawah.

## Kotlin: UI dan render
- Compose: kapsul, expand, banner, panel, setelan, dan panel AI.
- Animasi dan efek: `graphicsLayer`, `RenderEffect`, AGSL untuk equalizer.
- Glue ke Android: layanan notifikasi, overlay, siklus hidup, dan receiver layar.

## Java: mesin
- `engine.lyrics`: identitas lagu, parser LRC, pemilih kandidat, cache disk dengan TTL, pengambilan dari LRCLIB dan NetEase.
- `engine.art`: kebijakan pelepasan artwork (`ArtworkPolicy`, KEEP, RELEASE, atau RECHECK dengan jeda).
- Tes logika tanpa Android: `tools/engine-tests/`.

## Rust: wacana
- `rust-island-core/` berisi parser lirik yang belum pernah dikompilasi dan tidak dimuat di aplikasi.
- Tidak boleh dijadikan mesin utama atau syarat build. Tidak ada pemanggilan di jalur normal.

## Catatan dokumen
- Catatan lama dan riwayat stage tidak lagi dipakai sebagai sumber kebenaran. Kode adalah sumber kebenaran.
