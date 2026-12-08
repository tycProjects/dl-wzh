# KiWii

A customizable Android browser in Kotlin, built with Jetpack Compose and Material 3 Expressive.
Almost every visual decision (colours, shapes, fonts, bar layout, icons, buttons, menu) is a setting.

## Features

- **Material 3 Expressive UI** with `MaterialExpressiveTheme`, expressive motion, and a generated palette from one seed colour (or Material You dynamic colour on Android 12+).
- **Look & feel customization**: light/dark/AMOLED, palette style, per-role colour overrides, 8 corner/shape controls, border, elevation, spacing, typography (family, size, weight, letter spacing), chrome layout (top/bottom address bar and action bar, floating/docked/flat, tab strip, web page corners and margins), icon style/size and per-button icon overrides, button and menu contents, 8 look presets.
- **Tabs**: normal and private tabs, tab strip and tab grid, tab restore on launch, close-all.
- **Address bar**: smart input (URL or search), keyword shortcuts (`yt cats`, `w black hole`), live suggestions, voice search, engine chips.
- **Search engines**: 50+ built in (general, privacy, AI, media, reference, developer, shopping, social, regional), enable/disable, default engine, custom engines with `{q}`.
- **Browsing**: find in page, desktop mode, reader mode, zoom, print/PDF, share, translate, downloads, bookmarks, history, long-press link menu, JS dialogs, file uploads, camera/mic/location prompts per site, popup blocking, HTTPS-only mode, user-agent control, force dark, keep screen on.
- **Privacy**: ad and tracker blocking (network level plus cosmetic), custom block list, Do Not Track / GPC headers, third-party cookie control, history toggle, clear data.
- **Extensions**: built-in extensions (ad hider, cookie banner hider, dark mode, night shift, force zoom, free select & copy, YouTube ad skipper, reader mode, auto scroll, reading time). Install KiWii JSON extensions or Greasemonkey/Tampermonkey-style `.user.js` userscripts from a URL or pasted code. Each runs in its own script wrapper, so one bad script can't break another.
- **Accounts**: one-tap **Continue with Google** through Android Credential Manager. Google accounts re-select automatically on launch. Each account has its own look, settings, extensions, bookmarks, history and (optionally) isolated cookies. Local profiles are also supported. KiWii never sees or stores your Google password.

## Project layout

```
app/src/main/java/com/kiwii/browser/
  MainActivity.kt            activity, back handling, intents, permissions, file picker
  KiWiiApp.kt                application, owns the Repo
  data/
    Models.kt                Customization, BrowserPrefs, SearchEngine, Extension, Account, ProfileData
    Catalog.kt               search engines, built-in extensions, presets, ad/tracker host lists
    Repo.kt                  JSON persistence, per-account profile files
  browser/
    BrowserViewModel.kt      tabs, navigation, history, downloads, permissions, accounts, extensions
    WebFactory.kt            WebView configuration, clients, profiles, blocking, extension injection
    TabState.kt              per-tab state
    ExtensionEngine.kt       extension wrapper generation, userscript parsing
    UrlUtils.kt              URL resolution, keyword search, suggestions
  auth/GoogleAuth.kt         Credential Manager "Sign in with Google"
  ui/
    Theme.kt                 palette generator, shapes, typography, KiWiiTheme
    Icons.kt, Actions.kt     icon pool (3 styles) and browser action registry
    RootScreen.kt            root layout, overlays, menu sheet, dialogs
    BrowserScreen.kt         chrome (address bar, action bar, tab strip) and web host
    NewTabPage.kt, OmniboxScreen.kt, TabSwitcher.kt, ListScreens.kt
    Settings.kt, Settings2.kt  every settings page
app/src/main/assets/ext_wrapper.js   template that wraps each extension
```

## Build

Requirements: Android Studio Ladybug (2024.2) or newer, JDK 17, Android SDK 36.

1. Open the `KiWii` folder in Android Studio and let it sync.
2. Run it on a device or emulator (Android 10 / API 29 or newer).

Or from the command line:

```
./gradlew assembleDebug        # build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # install on a connected device
```

The project has not been compiled in the environment where it was written (no Android SDK was available there). The brackets and XML were checked structurally, but expect a first sync to surface a small number of compiler errors. Those are usually one-line import or API-version fixes.

## Google sign-in setup

1. In Google Cloud Console, create or pick a project and enable the **Google Identity / Credential Manager** APIs (under "APIs & Services").
2. Configure the **OAuth consent screen** (External, add yourself as a test user).
3. Create an **OAuth client ID of type "Web application"**. Copy its client ID.
4. Create an **OAuth client ID of type "Android"** with your package name `com.kiwii.browser` and the SHA-1 of your signing key (`./gradlew signingReport` shows the debug SHA-1).
5. Create `local.properties` in the project root (or add the line to the existing one):

   ```
   kiwii.googleWebClientId=YOUR_WEB_CLIENT_ID.apps.googleusercontent.com
   ```

6. Rebuild. Settings → Accounts → **Continue with Google**.

Without step 5, the app still runs. The Google button shows a clear message instead.

## Extending KiWii

**KiWii extension (JSON)**

```json
{
  "name": "Hide sidebars",
  "description": "Removes sidebars on news sites",
  "matches": ["*://*.news.example/*"],
  "runAt": "document-end",
  "css": ".sidebar { display: none !important; }",
  "js": "console.log('hello from KiWii');",
  "actionLabel": "Say hi",
  "actionJs": "kiwii.toast('Hi!')"
}
```

Inside `js` you get a `kiwii` object: `kiwii.get(key)`, `kiwii.set(key, value)` (per-extension storage) and `kiwii.toast(message)`. Greasemonkey helpers `GM_addStyle`, `GM_getValue` and `GM_setValue` are also available.

**Userscripts** are imported as-is. `@name`, `@match`, `@include`, `@exclude`, `@run-at` and `@version` headers are read.

## Notes and limits

- Extension changes apply on the next page load.
- Tabs and the WebView use Android's WebView engine. Chrome-only features that need Chromium's extension API are not supported.
- The ad and tracker lists are small starter lists. Add your own under Settings → Privacy & blocking.
- The release build is signed with the debug key so it installs out of the box. Replace the `signingConfig` in `app/build.gradle.kts` with your own keystore before publishing.
- Search suggestions are fetched from each engine's public suggest endpoint.
