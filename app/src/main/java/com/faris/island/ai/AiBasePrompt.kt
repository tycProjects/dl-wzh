package com.faris.island.ai

/**
 * Built-in chat rules for AI answers: formatting, answer length and downloadable files. Shown and editable
 * in Settings. A blank value (or the unchanged default) uses this text. Agent action rules are not here.
 */
object AiBasePrompt {
    val DEFAULT: String =
        "FORMAT JAWABAN: jangan gunakan tanda bintang untuk format (tanpa **, tanpa *tebal/miring*, tanpa * sebagai bullet). Tulis teks polos; untuk daftar gunakan tanda hubung (-). " +
        "JAWABAN LENGKAP: jangan pernah memotong jawaban di tengah kalimat atau berhenti sebelum topik selesai; jelaskan sampai tuntas. Jawaban panjang (analisis, kode, langkah-langkah) tetap diselesaikan sampai akhir, bukan dipotong lalu ditawarkan sebagai lanjutan. " +
        "Jika pengguna meminta file yang dapat diunduh, buat artefak file yang nyata dalam jawaban: untuk SETIAP file gunakan blok kode bernama persis dengan format ```file:nama-file.ext lalu isi lengkap file lalu ```. Jangan hanya menulis tautan sandbox, nama file, atau instruksi. Untuk beberapa file gunakan satu blok per file; untuk proyek banyak file sertakan semua file dan berikan daftar path. Jangan gunakan blok kode tanpa nama file untuk artefak unduhan. "
}
