# Nexora Studio (Android) v1.2

## Screens
- **Home:** Start upload, HQ / 720p method switch, quick tiles, recent activity, Telegram card.
- **+ button:** **UPLOAD** (TikTok Studio in desktop mode) and **HQ PATCH** (select video, patch, save to Gallery).
- **HQ Patch:** Select Video, then `patcher.js` (Nexora Pro extension, unchanged) patches it and saves to Gallery (Movies/Nexora).
- **Downloader:** paste a TikTok link, the video is saved to Gallery (Movies/Nexora).
- **Profile:** TikTok photo, name, bio, followers, following, likes, videos (after TikTok login).
- **Settings:** HQ Upload on/off, language (English, Arabic, Bangla, Indonesian, Hindi), open Studio after patch,
  reduce glow, Telegram channel.
- Bottom bar: Home, Profile, Settings, +, Downloader, Telegram (t.me/zero_tahsin).

## Upload methods
- **HQ Upload ON:** patch the video in HQ Patch, then Upload opens TikTok Studio; pick the patched video from Gallery.
- **HQ Upload OFF (720p):** Upload opens TikTok Studio with `core.js` (the 720p method from the extension)
  injected on the upload page; pick the video directly in TikTok Studio.

## Build the APK (easiest: GitHub Actions)
1. Create a new GitHub repo and upload everything in this folder (keep the `.github` folder).
2. Repo > Actions > "Build APK" > Run workflow (it also runs on every push).
3. Download the artifact `Nexora-debug-apk`, unzip it, install `app-debug.apk`.

## Build on your own machine
JDK 17, Android SDK (platform 34), Gradle 8.7+:
    gradle assembleDebug

## Notes
- The profile reader and the downloader read TikTok's website data. If TikTok changes the page they can stop
  working (login and upload still work).
- Only download videos you own or have permission to use.
- The patcher loads the whole video into memory; very large files can fail on low-RAM phones.
- No real 120 fps engine is included; frame generation would need an ffmpeg-style engine.
- Not included from the extension: page-hook.js, soundsafe-hook.js, caption signature, upload-card.js.
- TikTok Studio has a **Web view: ON/OFF** switch in its top bar. ON = desktop page (wide web view), OFF = normal mobile page.
  The choice is remembered. Everything else in the app always keeps the normal app layout.
- Desktop page size in TikTok Studio (Web view ON): `DESKTOP_WIDTH` in `StudioActivity.java`.
- With a server later: set `HOME_URL` in `MainActivity.java` to your https host (a host you control only,
  because the page can call `NexoraBridge`).

- **Feed tab** (bottom bar): opens TikTok's For You feed (`tiktok.com/foryou`) inside the app so you can swipe shorts. Uses the same TikTok login as Studio. Profile is opened from the avatar (top right of Home).
