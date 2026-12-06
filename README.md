# Nexora Studio (Android)

Local app, no server needed. Flow inside the app:

1. **Select video** (Nexora Upload screen) - pick an MP4 or MOV from your phone.
2. **Patch** - runs `patcher.js` from your Nexora Pro extension (Nexora Pro Method 1.4.1) on the video,
   then saves the patched file to your **Gallery** (Movies/Nexora).
3. **Upload** - opens **TikTok Studio in desktop mode** inside the app. Pick the patched video from Gallery.
   "Login to TikTok" opens the TikTok login page (login is kept between launches).

## Build the APK (easiest: GitHub Actions)
1. Create a new GitHub repo and upload everything in this folder (keep the `.github` folder).
2. Repo > Actions > "Build APK" > Run workflow (it also runs on every push).
3. Download the artifact `Nexora-debug-apk`, unzip it, install `app-debug.apk`.

## Build on your own machine
JDK 17, Android SDK (platform 34), Gradle 8.7+:
    gradle assembleDebug
APK: app/build/outputs/apk/debug/app-debug.apk

## Files
- `app/src/main/assets/index.html` - Nexora UI
- `app/src/main/assets/patcher.js` - the patcher, copied unchanged from the extension
- `MainActivity.java` - UI host + bridge (save to Gallery, open Studio)
- `StudioActivity.java` - TikTok Studio, desktop user agent, wide viewport, file picker, saved cookies

## Notes
- The patcher loads the whole video into memory. Very large files (a few hundred MB) can fail on low-RAM phones.
- Only the patcher is used. page-hook.js, soundsafe-hook.js and the caption signature from the extension are not included.
- Later with a server: set `HOME_URL` in `MainActivity.java` to your https host (only a host you control,
  because the page can call `NexoraBridge`).
- HQ Method export (fps, scale x2) and Downloader are still UI only.

## v1.1 update (purple UI + Encode)
- New purple AI-look UI, light glass (Settings can turn glass off), 5 accent colours, SVG icons, touch tilt animations.
- Home, Profile, Settings (open it with the gear on Profile). `+` menu has ENCODE, UPLOAD and METHODS.
- Settings > HQ on/off. ON = HQ method (patch as before). OFF = 720p method: the video is re-encoded to 720p first, then patched.
- Dynamic Island on Upload and Encode screens shows the active method and progress. Tap to expand, drag it anywhere.
- ENCODE re-encodes with Android's own hardware encoder (AndroidX Media3 Transformer, H.264 + AAC): 720p / 1080p / Original and Normal / High / Max quality. Saved to Gallery (Movies/Nexora).
- This is not FFmpeg. It is fast and builds from Google Maven, so the GitHub Actions build stays simple.
- Removed screens that were UI only: HQ Method sliders, Downloader, My Downloads.
