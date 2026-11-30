# Tone Maxxing

A five-band Android tone equalizer with an HTML-based glass interface and a native Android audio-effect backend.

## Source structure

- `app/src/main/assets/index.html` — Tone Maxxing interface, adapted from the supplied Mockup Studio design system. Includes saved colour themes, background styles, accent selection, and an optional photo background.
- `app/src/main/assets/mockup-studio-original.html` — untouched copy of the supplied HTML reference.
- `app/src/main/java/com/tone/maxxing/kerviii/MainActivity.java` — WebView bridge, photo picker, channel handling, preset management, update checker, and app information.
- `app/src/main/java/com/tone/maxxing/kerviii/ToneControlService.java` — native Android equalizer / Dynamics Processing service.
- `app/src/main/res/layout/activity_main_native.xml` — hidden native controls retained as the existing control/backend adapter.

## Build

Open the project root in an Android Gradle build environment with JDK 17 and Android SDK 34. The project uses Android Gradle Plugin 8.2.2 and Gradle 8.5. Build the `app` module as usual.

The source package is intended to be imported into WZH 2 or another Android source builder that supports standard Android Gradle projects. Import the extracted project root, not the `app` subfolder.

## Audio behavior

The web interface calls the Java bridge for all audio actions. The bridge updates the retained native controls, which persist the five band values and apply them through `ToneControlService`. Both / Left / Right channel modes remain separate. Custom profiles are stored in app preferences and survive app restarts. Appearance settings and an optional resized photo background are stored locally in WebView storage.

The app's update checker reads the latest published release from `KERVIII/Tone-Maxxing`. It does not fabricate an update state: a missing release, network failure, or GitHub error is shown as an error.

## Credits

Original project: HoyoSlave — https://github.com/HoyoSlave/Tone-Control

Updated / maintained by Kyorizz — https://github.com/KERVIII

## Launcher icon

Existing launcher icon resources were preserved. This source revision does not generate or replace the launcher icon.


## Appearance

The Theme tab adapts the reference HTML background and colour controls to the equalizer. Users can select one of six dark colour palettes, switch between layered glow, gradient, and solid backgrounds, choose an accent colour, or use a photo from device storage. These settings do not change audio values or presets. The photo picker is handled by the Android WebView host. The About and update dialogs remain native Android dialogs.
