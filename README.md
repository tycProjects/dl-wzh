# WANZIFY (`com.modwanz.wanzify`)

Modern Android Music Streaming & Offline Player built with **Kotlin**, **Material Design 3**, **MVVM**, **Media3 ExoPlayer**, **Room Database**, **WorkManager**, and **Official YouTube Data API v3**.

---

## 1. Key Features

### Online Music Streaming (Official API)
- **YouTube Data API v3** integration for live music search (title, artist, album, keyword) and regional trending music charts.
- **Official YouTube IFrame Player** (`OnlinePlayerFragment`) for ToS-compliant playback without unauthorized stream extraction.
- **Creative Commons / Permitted Audio Streaming** via Media3 ExoPlayer with full background playback, notification controls, queue, shuffle, and repeat.

### Offline Music Player
- **MediaStore Audio Scanner** supporting **MP3, M4A, AAC, WAV, and FLAC**.
- Automatic grouping by **Songs**, **Artists**, **Albums**, and **Folders**.
- Embedded album artwork loading, offline playlists, and favorites stored in **Room Database**.
- Background playback via `MediaSessionService` with lockscreen & notification panel controls.

### Permitted Download Manager
- Built with **WorkManager** + OkHttp HTTP `Range` resumable downloads.
- Real-time progress bar, file size tracking, **Pause / Resume / Cancel / Delete**.
- Configurable storage location (**App External Music Folder** or **Private Internal Storage**).
- Strictly limited to Creative Commons / royalty-free catalog tracks and direct permitted audio URLs (no YouTube downloading).

### UI/UX & Device Optimization
- Premium **Dark Mode** palette (`#0B0B14`) with Purple (`#8B5CF6`) & Electric Blue (`#3B82F6`) accents.
- **13 Complete Screens**: Splash, Onboarding, Home/Discover, Search, Categories, Artist & Album Details, Playlists, Online Player, Offline Library, Download Manager, Now Playing, Favorites, and Settings.
- Persistent **Mini Music Player** + **Bottom Navigation Bar** + **Shimmer Skeleton Loading** + **Offline Connectivity Banner**.
- Lightweight ViewBinding architecture targeting **Android 8.0 (API 26) to Android 14 (API 34)**.

---

## 2. Project Structure

```text
Wanzify/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── local.properties.example
└── app/
    ├── build.gradle.kts
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/modwanz/music/
        │   ├── WanzifyApp.kt
        │   ├── data/
        │   │   ├── local/       (AppDatabase, Entities, Daos, LocalMusicScanner, PrefsManager)
        │   │   ├── model/       (Track, MusicCategory, LibraryGroup)
        │   │   ├── remote/      (YoutubeApiService, YoutubeModels, PermittedAudioCatalog)
        │   │   └── repository/  (MusicRepository)
        │   ├── download/        (AudioDownloadWorker, DownloadController)
        │   ├── player/          (MusicPlaybackService, MusicPlayerController, PlayerState)
        │   ├── util/            (FormatUtils, NetworkMonitor, PermissionHelper)
        │   └── ui/
        │       ├── splash/      (SplashActivity)
        │       ├── onboarding/  (OnboardingActivity)
        │       ├── main/        (MainActivity, MainViewModel)
        │       ├── common/      (TrackAdapter, TrackActionHelper)
        │       ├── home/        (HomeFragment)
        │       ├── search/      (SearchFragment)
        │       ├── categories/  (CategoriesFragment)
        │       ├── detail/      (ArtistAlbumDetailFragment)
        │       ├── playlist/    (PlaylistFragment)
        │       ├── onlineplayer/(OnlinePlayerFragment)
        │       ├── library/     (OfflineLibraryFragment)
        │       ├── downloads/   (DownloadManagerFragment)
        │       ├── nowplaying/  (NowPlayingFragment)
        │       ├── favorites/   (FavoritesFragment)
        │       └── settings/    (SettingsFragment)
        └── res/
            ├── color/
            ├── drawable/
            ├── layout/
            ├── menu/
            ├── mipmap-anydpi-v26/
            ├── navigation/
            └── values/
```

---

## 3. Encrypted YouTube Data API v3 Integration

- The YouTube Data API v3 credential is encrypted using **AES-256-GCM** with split XOR key reconstruction inside `SecureKeyProvider.kt` and decrypted only in memory at runtime.
- No plaintext API key is stored in `BuildConfig`, `SharedPreferences`, or the Settings screen.
- **Recommended Security Step:** In Google Cloud Console -> Credentials -> Edit API Key, apply **Android apps** restriction using package name `com.modwanz.wanzify` and your release/debug SHA-1 certificate fingerprint.

---

## 4. Runtime Permissions Handled

- **Android 13+ (API 33+)**: `READ_MEDIA_AUDIO` (local audio scan) & `POST_NOTIFICATIONS` (media playback & download notifications).
- **Android 8.0–12 (API 26–32)**: `READ_EXTERNAL_STORAGE`.
- **Foreground Services**: `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (Media3) & `FOREGROUND_SERVICE_DATA_SYNC` (WorkManager).

---

## 5. Installation & Build APK Guide

### Option A: Android Studio (Recommended)
1. Extract `modwanz-music-android.zip`.
2. Open **Android Studio (Jellyfish / Ladybug or newer)** -> **File -> Open** -> select the extracted folder.
3. Wait for Gradle Sync to finish (JDK 17 is configured automatically).
4. Connect an Android 8.0+ device or start an emulator, then click **Run**.
5. To build an installable APK:
   - **Debug APK**: **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**
   - **Release APK**: **Build -> Generate Signed Bundle / APK -> APK**

### Option B: Command Line (Gradle)
```bash
# Debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Release APK (requires signingConfig in app/build.gradle.kts)
./gradlew assembleRelease
```
