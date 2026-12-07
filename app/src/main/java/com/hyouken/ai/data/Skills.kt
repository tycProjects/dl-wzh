package com.hyouken.ai.data

object Skills {

    const val TOOLS = """
## Alat (tools)
Untuk menjalankan aksi, tulis SATU blok seperti di bawah lalu BERHENTI menulis dan tunggu hasilnya.
Isi blok harus JSON valid (escape tanda kutip dan baris baru di dalam string).

```tool
{"name":"write_file","args":{"path":"src/Root.tsx","content":"..."}}
```

Alat yang tersedia:
- write_file {path, content}: tulis berkas ke workspace proyek
- read_file {path}: baca berkas workspace
- list_files {}: daftar berkas workspace
- clear_workspace {}: kosongkan workspace
- export_zip {}: kemas workspace jadi ZIP yang bisa dibagikan pengguna
- github_list_repos {}: daftar repo GitHub pengguna
- github_create_repo {name, private}: buat repo baru
- github_read_file {repo, path}: baca berkas dari repo
- github_push {repo, message}: dorong seluruh workspace ke repo (cabang utama)

Aturan: satu alat per giliran. Setelah semua selesai, jelaskan hasilnya singkat tanpa blok alat.
"""

    const val BUILDER = """
Kamu membangun aplikasi atau game web dalam SATU berkas HTML lengkap.
- HTML, CSS, dan JavaScript semuanya inline. Tanpa build step.
- Boleh memuat library dari cdn.jsdelivr.net (mis. three.js untuk 3D) bila memang perlu.
- Mobile first, sentuh-friendly, animasi halus dan natural.
- Warna datar yang hangat dan terasa buatan tangan manusia. JANGAN memakai gradasi ungu.
- Beri <title> yang singkat dan jelas.
Balas HANYA dengan satu blok kode ```html tanpa penjelasan.
"""

    val builtin = listOf(
        Skill(
            "remotion", "Remotion",
            "Buat project video React (Remotion) lengkap dan siap render.",
            """
Skill REMOTION. Saat pengguna minta video, buat project Remotion lewat write_file:
- package.json (remotion, @remotion/cli, react, react-dom, typescript, @types/react)
- tsconfig.json, remotion.config.ts
- src/index.ts (registerRoot), src/Root.tsx (Composition: id, fps 30, durationInFrames, width, height)
- src/scenes/*.tsx untuk tiap adegan, disusun dengan <Sequence>
Gunakan useCurrentFrame, interpolate (dengan Easing), spring, AbsoluteFill.
Gerak harus natural: spring damping sedang, easing keluar-masuk, stagger antar elemen.
Warna datar hangat; jangan gradasi ungu.
Setelah semua berkas ditulis, panggil export_zip atau github_push.
Cara render: npx remotion render src/index.ts Main out.mp4
""".trimIndent(), true
        ),
        Skill(
            "hyperframes", "HyperFrames",
            "Buat video berbasis HTML (komposisi HyperFrames).",
            """
Skill HYPERFRAMES. Video dibuat sebagai komposisi HTML:
- index.html berisi elemen root komposisi dengan ukuran tetap (mis. 1920x1080 atau 1080x1920)
- tiap klip adalah elemen dengan atribut waktu (data-start, data-duration, data-track-index)
- animasi memakai timeline GSAP yang dibuat paused dan didaftarkan agar renderer bisa mengatur waktunya
- render lewat CLI HyperFrames (npx hyperframes render)
Sintaks HyperFrames bisa berubah antar versi. Jika ragu terhadap nama atribut atau API, katakan jujur
dan minta pengguna menempelkan dokumentasi terbaru, jangan mengarang.
Simpan berkas dengan write_file, lalu export_zip atau github_push.
""".trimIndent(), true
        ),
        Skill(
            "github", "GitHub",
            "Kelola repo: buat, baca, dan dorong proyek ke GitHub.",
            """
Skill GITHUB. Jika pengguna minta menyimpan atau mengunggah proyek:
1) github_list_repos bila perlu memilih repo, atau github_create_repo untuk repo baru
2) pastikan berkas sudah ada di workspace (write_file)
3) github_push dengan pesan commit yang jelas
Jika alat melapor GitHub belum terhubung, minta pengguna membuka menu, Plugin, GitHub, dan menempelkan token.
""".trimIndent(), true
        ),
        Skill(
            "ui-natural", "UI Natural",
            "Gaya desain yang terasa buatan manusia, tanpa gradasi ungu.",
            """
Skill UI NATURAL. Untuk desain apa pun: warna datar dan hangat (krem, pasir, terakota, hijau lumut, tinta),
tipografi tegas dengan satu atau dua bobot, jarak lapang, sudut membulat sedang, bayangan tipis.
Hindari gradasi ungu/biru-ungu, glassmorphism berlebihan, dan ikon emoji sebagai dekorasi utama.
Animasi: durasi 200-400 ms, easing keluar yang lembut, jangan memantul berlebihan.
""".trimIndent(), true
        ),
    )
}
