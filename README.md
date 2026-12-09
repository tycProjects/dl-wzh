# KiWii Browser (Android • Kotlin • Material 3 Expressive)

KiWii is a highly customizable Android browser built in Kotlin and Jetpack Compose using Material 3 Expressive UI (`MaterialExpressiveTheme`, expressive shapes, and spring motion).

## Highlights
- **Pixel-Level Customization Studio**: Customize seed colors, Material You dynamic color, AMOLED pure black, corner radius (`0-32dp`), UI density scale, border stroke width, typography, toolbar position (`TOP`, `BOTTOM`, `FLOATING_PILL`), omnibox shape (`PILL`, `SQUIRCLE`, `SHARP`, `GLASS_OUTLINE`), icon pack style (`ROUNDED`, `OUTLINED`, `SHARP`, `FILLED`), visible toolbar buttons, and New Tab Page widgets—plus JSON theme export/import.
- **12+ Built-in Search Engines + Custom Engines**: Google, DuckDuckGo, Brave, Startpage, Kagi, Ecosia, Qwant, Perplexity, Bing, Wikipedia, YouTube, GitHub, bang shortcuts (`!g`, `!ddg`, `!gh`), and custom `{query}` engine templates.
- **Extensions & UserScripts**: Built-in KiWii Ad & Tracker Shield, Universal Dark Reader, Cookie Banner Auto-Dismiss, Focus Reader, Video Speed Booster, plus a custom CSS/JS UserScript installer with URL pattern matching.
- **Google Account & Quick Login**: Integrated with Android **Credential Manager** (`androidx.credentials`) and **Google Identity Services** (`googleid`) for one-tap Google Sign-In and optional quick-fill on login pages.

## Setup Google Sign-In
1. Open the [Google Cloud Console](https://console.cloud.google.com/), create or select a project, and configure the OAuth consent screen.
2. Create an **Android** OAuth 2.0 Client ID for package `com.kiwii.browser` with your debug/release SHA-1 fingerprint.
3. Create a **Web application** OAuth 2.0 Client ID and paste its Client ID into `app/src/main/res/values/strings.xml` (`google_web_client_id`).
4. Open the project in Android Studio (Ladybug or newer) and run on Android 8.0+ (API 26+).
