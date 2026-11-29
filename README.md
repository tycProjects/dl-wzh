# HB GAME SPACE  (com.hb.gamespace)

Android gaming space app. Java + XML, no external libraries, min Android 8.0 (API 26).
Built to open and compile in AIDE on an Android phone.

## Project structure
```
HBGameSpace/
  settings.gradle
  build.gradle
  app/build.gradle
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/hb/gamespace/
    SplashActivity.java            1. Splash
    HomeActivity.java              2. Home dashboard
    GamesActivity.java             3. My Games
    GameModeActivity.java          4. Gaming Mode
    MacroActivity.java             5. Macro Center
    PerformanceActivity.java       6. Performance Monitor
    SettingsActivity.java          7. Settings
    BaseActivity.java              bottom nav, back handling, animations
    GameStore.java / GameAdapter.java / Prefs.java
    GameModeController.java / SystemStats.java / LineGraphView.java
    Macro.java / MacroStore.java / MacroAccessibilityService.java
  app/src/main/res/  layout/ drawable/ values/ xml/ mipmap-*/ drawable-nodpi/hb_logo.png
```

## Build the APK on your phone with AndroidIDE
Project is set up for Android Gradle Plugin 7.4.2 + Gradle 7.5 (AndroidIDE needs AGP 7.2 or newer).
1. Install AndroidIDE from https://github.com/AndroidIDEOfficial/AndroidIDE/releases (pick the arm64-v8a APK
   for most phones) or from F-Droid. Open it once and finish the setup (it installs the SDK and build tools).
2. Extract `HBGameSpace_AndroidIDE.zip` to your phone storage.
3. In AndroidIDE: **Open saved project** and pick the `HBGameSpace` folder. Wait for "Gradle sync" to finish
   (first sync downloads Gradle and needs internet).
4. Tap **Run / Build** (hammer or play icon). Choose Debug build.
5. The APK is created in `app/build/outputs/apk/debug/app-debug.apk`. Open it with a file manager to install.

Troubleshooting:
- "Failed to find Build Tools / platform android-33": open the AndroidIDE terminal and run
  `sdkmanager "platforms;android-33" "build-tools;33.0.2"`, or change `compileSdk` in `app/build.gradle`
  to the platform you have installed (33 or 34).
- If AndroidIDE complains about a missing Gradle wrapper, create a new "No Activity"/"Empty Activity" project
  in AndroidIDE, then copy `app/src/main/java`, `res` and `AndroidManifest.xml` from this project into it and
  copy the `android { ... }` settings from `app/build.gradle`.

## Permissions (all optional, granted by the user in system settings)
| Feature | Permission |
|---|---|
| Do Not Disturb shortcut | Do Not Disturb access (`ACCESS_NOTIFICATION_POLICY`) |
| Brightness slider | Modify system settings (`WRITE_SETTINGS`) |
| Macro record / replay | Accessibility service "HB Game Space Macros" |

No Developer Options, USB/Wireless debugging, Shizuku, computer or Python needed.

## Behaviour notes
- No background services. Live monitoring runs only while Gaming Mode is ON (Gaming Mode screen)
  or while the Performance screen is open. Turning Gaming Mode OFF stops it and restores your DND setting.
- The app never force-stops or clears other apps.
- Macros: record by placing taps/swipes on a translucent overlay; replay only runs while the macro's
  chosen game is in the foreground, shows a floating STOP button, and stops if you leave the game.
  The accessibility service does not read screen content. Do not use macros where a game forbids automation.
- Game detection uses Android's game category flags; games that are not flagged can be added manually.
- CPU temperature needs root, so battery temperature is shown.
- Shizuku is only a saved preference for a future version; nothing uses it yet.

## UI / navigation upgrade (v1.1)
- Premium floating navigation bar (`NavBarView`): glass pill with neon border, sliding glow indicator that
  glides from the previous tab, lifted active icon, raised centre "Mode" button that pulses while Gaming Mode is ON.
  Icons are drawn in code (`Icons.java`), so no emoji fonts or image assets are needed.
- Settings is opened with the gear button on the Home header (it has no tab).
- Neon power button (`PowerButtonView`) for Gaming Mode on Home and on the Gaming Mode screen.
- Direction-aware slide transitions between tabs, staggered card entrance, press-bounce on buttons/cards,
  count-up statistics, animated progress bars, smooth gradient graphs, game tile carousel on Home.
- Animations only run while a screen is visible; nothing runs in the background.


## v1.2: floating bubble, in-game panel, Permissions management, Shizuku activation
Requires **Android 12 or newer** (minSdk 31).

- **Floating bubble**: small neon "HB" logo on the right edge (drag it anywhere, it snaps to the nearest edge,
  dims when idle). Tap it to open the curved tools panel. The panel closes with a tap outside it.
  Tools: Game timer (with reminder), Screen lock (touch lock, hold the lock to unlock), Do Not Disturb,
  Device monitor, Volume, Brightness, Resolution (needs Shizuku), Quick settings, Macros, Hide bubble.
  Header buttons: HB GAME SPACE home, Permissions management, Close overlay.
- **When it appears**: when you launch one of your games from HB GAME SPACE (Home tiles, My Games, Recent).
  Turn it on in Settings > Floating bubble. Optional "Auto-detect game launches" also shows it when you open
  a listed game from your home screen (needs Usage Access; it keeps a small foreground service running).
- **When it hides / stops**: with Usage Access granted the bubble hides when you leave the game and the
  session (and the foreground service) ends about 30 seconds after the game is closed. Without Usage Access the
  bubble stays until you press Close (X) in the panel, Stop in the notification, or Stop in Settings.
- **Permissions management** (Settings > Permissions management, or the gear in the panel): Overlay Window,
  Run in Background, Notifications, Usage Access, Do Not Disturb, Brightness, Power Saver check.
- **Shizuku activation** (Settings > Shizuku activation): 1 start Shizuku (needs Developer options + Wireless
  debugging once), 2 grant HB GAME SPACE access, 3 Activate (grants the permissions above in one tap, turns on the
  macro accessibility service, unlocks the Resolution tool). Shizuku must be restarted after each reboot.
- **Resolution tool**: sets 85 / 75 / 60 percent display size with `wm size` through Shizuku and always resets it when the
  session ends. "Reset display size" is also on the Shizuku screen if anything goes wrong.
- **Colours**: change `Skin.java` (ACCENT, ACCENT_SOFT, PANEL_LEFT, PANEL_MID) to restyle the panel, for example orange.

Compatibility notes: overlays can be blocked by some games, phone brands (battery managers) or system
restrictions, so the bubble may not appear in every game. If it does not show, check Permissions management,
set battery to Unrestricted, and lock the app in recents.
Not included on purpose: virtual crosshair, vision/gamma booster, key-mapping and CPS tools (they act as aim
assistance or input automation and can get accounts banned), and memory "boosters" that force-stop other apps.

Build note: the first Gradle sync downloads the Shizuku libraries (internet needed).

## v1.3 fixes and additions
- Bubble tap is now reliable (larger tap tolerance, a tap-outside scrim, and an on-screen error message if the panel cannot open).
- Bubble hides when you leave the game and the session ends about 30 seconds later. This needs Usage Access
  (or the macro accessibility service). Without either, the bubble cannot know the game was closed.
- Animated gauges (battery, RAM, temperature) on Home and Performance.
- Game profiles: long-press a game in My Games > Game profile. Do Not Disturb, brightness and media volume are applied when
  the session starts and restored when it ends.

## v1.4 first-run setup
- A guided setup wizard opens the first time the app starts (and any time from Home > "Setup" or
  Settings > Permissions management > Guided setup). It asks, one by one: Notifications (system pop-up),
  Display over other apps, Usage access, Run in background (system pop-up), Do Not Disturb access, Brightness control.
  Each step moves on by itself once the permission is granted and can be skipped.
- The floating bubble is now ON by default (switch it off in Settings > Floating bubble & activation).
- No storage permission is requested because the app never reads or writes your files.
- Overlay, usage access, Do Not Disturb, battery and brightness are "Special app access" in Android, so they do not appear in
  the normal "Permissions" list of App info (it can show "No permissions requested"). That is expected.
