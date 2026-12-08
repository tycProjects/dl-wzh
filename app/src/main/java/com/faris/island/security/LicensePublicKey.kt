package com.faris.island.security

/**
 * Admin PUBLIC key (X.509 SubjectPublicKeyInfo, Base64). Safe to ship: it can only VERIFY codes.
 * Fill it with the value printed by `python3 tools/admin_license.py genkey`.
 * While empty, the app stays locked on purpose ("fail closed").
 * NEVER put the private key (admin_private_key.pem) in this project.
 */
internal const val LICENSE_PUBLIC_KEY_B64: String = ""

/**
 * Alamat server aktivasi (lihat folder server/ dan PANDUAN-SERVER.md), contoh:
 * "https://island-activation.NAMAANDA.workers.dev/activate". Wajib https.
 * Kosong = tanpa server: kode v2 bisa dipakai di banyak HP (tidak ada pembatasan 1 kode 1 HP).
 */
internal const val ACTIVATION_URL: String = ""
