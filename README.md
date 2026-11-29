# Nexora Studio (Android)

Local app, no server needed.

## What the app does
1. **First open: Connect your TikTok.** Tap Connect, the TikTok login page opens, tap **Use TikTok app**
   and approve in the TikTok app. The screen closes by itself once you are logged in.
2. **Profile** shows your TikTok name, photo, bio, followers, following, likes and videos
   (read from your own logged-in TikTok profile page; Refresh to update, Disconnect to sign out).
3. **Select video** - pick an MP4 or MOV.
4. **Patch** - runs `patcher.js` from the Nexora Pro extension (unchanged), saves the result to
   **Gallery** (Movies/Nexora).
5. **Upload** - opens **TikTok Studio in desktop mode** inside the app; pick the patched video from Gallery.

## Build the APK (easiest: GitHub Actions)
1. Create a new GitHub repo and upload everything in this folder (keep the `.github` folder).
2. Repo > Actions > "Build APK" > Run workflow (it also runs on every push).
3. Download the artifact `Nexora-debug-apk`, unzip it, install `app-debug.apk`.

## Build on your own machine
JDK 17, Android SDK (platform 34), Gradle 8.7+:
    gradle assembleDebug

## Files
- `assets/index.html` - Nexora UI, `assets/patcher.js` - patcher copied from the extension
- `MainActivity.java` - UI host + bridge (login state, profile reader, save to Gallery, open Studio)
- `StudioActivity.java` - TikTok login (mobile layout) and TikTok Studio (desktop mode)

## Notes
- The profile reader uses TikTok's website data. If TikTok changes the page, the profile may stop loading
  (login and upload still work). Send the error and it can be adjusted.
- The patcher loads the whole video into memory; very large files can fail on low-RAM phones.
- Only the patcher is used from the extension (no page-hook, soundsafe-hook or caption signature).
- With a server later: set `HOME_URL` in `MainActivity.java` to your https host (a host you control only,
  because the page can call `NexoraBridge`).
