# MASRIFY
Aplikasi musik Android (Kotlin + Jetpack Compose). minSdk 26 (Android 8) – targetSdk 35 (jalan di Android 17).

## Cara build
1. Buka folder ini di Android Studio (Ladybug / 2024.2 atau lebih baru), tunggu Gradle sync.
2. Run di HP, atau Build > Generate Signed App Bundle/APK (pilih release agar kecil & ringan).

## Struktur
- data/YtMusic.kt   : port Kotlin dari ts-npm-ytmusic-api 6.0.0 (config ytcfg, search, saran, lirik bertanda waktu, up next, beranda)
- StreamResolver.kt : ambil URL audio (ytmusicapi tidak menyediakan stream) via NewPipeExtractor
- App.kt            : ExoPlayer tunggal + buffer kecil
- ui/Glass.kt       : efek liquid glass & ikon
- ui/Screens.kt     : Beranda, Cari, Pustaka, Profil, Rewrap
- ui/PlayerUi.kt    : mini player, bar navigasi kaca, pemutar penuh

## Lisensi
YtMusic.kt adalah turunan dari ts-npm-ytmusic-api (GPL-3.0). Jika aplikasi dibagikan, rilis source code-nya di bawah GPL-3.0 juga.
