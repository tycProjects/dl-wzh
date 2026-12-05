# Build guide (WZH 2 APK Builder and plain Gradle)

The author of this archive could not inspect WZH 2 APK Builder, so this is written for a standard Gradle Android
project and lists the likely adjustments.

## Project facts
- Standard layout: `settings.gradle`, root `build.gradle`, `app/build.gradle`, `app/src/main/...`
- Android Gradle Plugin 8.2.2 (needs JDK 17 and Gradle 8.2+). compileSdk/targetSdk 34, minSdk 26.
- Language: Java 8 source level. No Kotlin, no AndroidX, no dependencies. `namespace` is set in `app/build.gradle`.
- App name Unplug X, id `com.unplug.x.kervii`, versionCode 1, versionName 1.0.0.
- No Gradle wrapper is included. Use the builder's Gradle or run `gradle wrapper --gradle-version 8.2` yourself.

## Build
```
gradle :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`. Install: `adb install -r app-debug.apk`.

## If WZH 2 uses an older Android Gradle Plugin (< 7.3)
1. In `app/build.gradle` delete the `namespace '...'` line.
2. In `AndroidManifest.xml` add `package="com.unplug.x.kervii"` to the `<manifest>` tag.
3. Change the classpath in the root `build.gradle` to a plugin version WZH 2 supports.

## If WZH 2 caps compileSdk/targetSdk below 34
- Lower `compileSdk`/`targetSdk`. Then `ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE` and the
  `FOREGROUND_SERVICE_SPECIAL_USE` permission do not exist: in `MonitorService.onCreate` use the plain
  `startForeground(id, notification)` branch only, and remove the `foregroundServiceType`/`<property>` from the manifest
  and the `FOREGROUND_SERVICE_SPECIAL_USE` permission.
- `AppOpsManager.unsafeCheckOpNoThrow` needs API 29; the code already guards it.

## If it only accepts pre-resolved resources
`res/` contains only `values/strings.xml`, `values/themes.xml` and two vector drawables. The theme parent is
`@android:style/Theme.Material.NoActionBar` (framework theme, nothing to download).

## First-run setup on device
1. Open the app -> Home -> Grant usage access.
2. Settings -> allow Display over other apps, notifications, exact alarms, and set battery to Unrestricted.
3. Usage tab -> tap apps -> enable "Shared allowance" / "Opening delay" / "Block during detox and focus".
