# Tone Maxxing

Package: `com.tone.maxxing.kerviii`

Tone Maxxing is an independent continuation and UI refresh of the original Tone Control project. It keeps the original five-band stereo tone-processing architecture and adds an expanded set of built-in presets, a refreshed dark interface, an About screen, and a GitHub release checker.

## Features
- Five-band tone adjustment from -16 dB to +16 dB
- Both, Left, and Right channel modes
- Built-in sound profiles including Flat, Bass, Deep Bass, Bass and Treble, Mids, Treble, Vocal, Pop, Rock, Classical, Jazz, Dance, Techno, Hip-Hop, Acoustic, Live, Soft, and Speaker
- Save and delete custom profiles
- Background audio-effect service
- About information and GitHub release check

## Credits
- Original developer: HoyoSlave
- Original project: https://github.com/HoyoSlave/Tone-Control
- Updated and maintained by: Kyorizz
- GitHub profile: https://github.com/KERVIII

Tone Maxxing is a modified independent build and is not the original developer's official release.

## Update checker configuration
The release checker is currently configured for `KERVIII/Tone-Maxxing` in `MainActivity.java`. Publish releases to that repository, or change `UPDATE_REPOSITORY` to the actual repository slug before distributing the app. The checker reports the latest release and opens its release page; it does not silently install APKs.

## Build
Open this project in Android Studio and build the `app` module. The project uses the Android Gradle plugin, Java 17, and the Android SDK.
