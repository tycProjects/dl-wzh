# BlueFlix Android

Starter project for an Android movie-catalog app with a dark/electric-blue Compose UI.

## Open
1. Install Android Studio.
2. Open this folder as a project.
3. Let Gradle sync.
4. Run on an Android device or emulator.

## Build APK
Android Studio: Build > Build Bundle(s) / APK(s) > Build APK(s).

## Plugin note
The repository manager fetches and validates `kino-plugin.json` manifests from GitHub. It does **not** execute Kino's `plugin.js`: Kino plugins depend on Kino's own sandbox and `kino` API. A BlueFlix provider adapter/runtime is required before a source can supply playable titles. Use only catalogs and streams you are authorized to access.
