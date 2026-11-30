# HB GAME SPACE (com.hb.gamespace)

Android 12+ gaming space app. Java + XML, no third-party libraries. Build with AndroidIDE (AGP 7.4.2, Gradle 7.5).

## Build (AndroidIDE)
1. Extract the zip, in AndroidIDE choose "Open saved project", pick `HBGameSpace`, wait for Gradle sync.
2. Run a Debug build. APK: `app/build/outputs/apk/debug/app-debug.apk`.
3. If it says a platform/build-tools is missing, run in the AndroidIDE terminal:
   `sdkmanager "platforms;android-33" "build-tools;33.0.2"`.

## Screens
- Bottom bar (3 tabs): **Game** (dashboard, Gaming Mode power button, game tiles, recent games),
  **Account** (name, User ID, stats, admin messages), **Settings**.
- Opened from Game: My Games, Gaming Mode, Performance. Opened from Settings: Macro Center, Permissions management.

## In-game bubble + left-side panel
Floating HB bubble (drag it, tap it). The panel opens from the LEFT with: Edit Keymap, Keymap Settings, Macro, Vision Booster,
Sound Effect, Game Timer, Screen Hang Off, Do Not Disturb, Virtual Crosshair, Device Info Monitor, Resolution Management,
CPS Statistics. Keymap Settings, Virtual crosshair, Macro and the keymap Configuration screens open as a right-half sheet.

- **Keymap**: Trigger Areas. An area runs a group of touches when you touch it, or when you press a volume button.
  Touch types: Press, Tap, Crazy Tap, Twice Tap, Release Tap. Needs the accessibility service.
  Limits: Android cannot let your touch pass through to the game and also trigger, so a touched area blocks the original touch.
  A screen trigger cannot know when you let go (Android cancels the finger when it injects a touch), so Press holds ~0.5 s and
  Crazy Tap sends a short burst; with a volume button they follow the button.
- **Macro**: record taps, run them, or place a floating play button (trigger). Runs only in the chosen game.
- Vision Booster = light overlay; Sound Effect = global equalizer (many phones ignore it); CPS = tap tester;
  Resolution Management opens Display settings (changing resolution needs system access normal apps do not get).
- Virtual Crosshair is optional; some online games ban aiming overlays.

## Ads and messages from the admin (HB_Admin.html)
Needs a free Firebase project (steps are inside HB_Admin.html > Setup help).
1. Put your Database URL in `CloudConfig.java` (`DB_URL`) and rebuild.
2. Open `HB_Admin.html` in a browser, sign in with your admin email, add ads or send messages.
- **Ads**: image, video (.mp4 link), web page (any https ad page) or text. Every ad has "Skip after N seconds" (users see
  "Skip in Ns", then "Skip ›"), where it shows (app open / before a game / both), minutes between ads, order, on/off.
  Ads only appear inside HB GAME SPACE screens, never on top of a game and never on the first run.
- **Messages**: to all users or to one User ID (shown in the Account tab). Users get them when they open the app or press
  Refresh in the Account tab (there is no push notification). A red dot shows on the Account tab for unread messages.
- The app only talks to the internet for ads and messages, over HTTPS, and only when `DB_URL` is set.

## Permissions
Notifications and "Run in background" use Android's own pop-up. Overlay, Usage Access, Do Not Disturb, Modify system settings
and Accessibility cannot use that pop-up on Android, so the setup wizard shows an Allow / Don't allow card first and then opens
the exact Settings page. No Developer options, USB debugging or Shizuku are needed.

## Colours
`Skin.java` (panel and tiles) and the drawables in `res/drawable` (`bg_macro_panel`, `bg_toolbar`).
