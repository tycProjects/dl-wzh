# Kozuo Shader v2.0
> Full-featured Android screen shader overlay — non-blocking, smooth, compatible with all phones.

---

## 🔧 THE MAIN BUG FIXED

**Problem:** When shader was ON, phone froze — couldn't scroll, tap, type.

**Root cause:** The original overlay used `WindowManager` without `FLAG_NOT_TOUCHABLE`.
The overlay view was eating ALL touch events before they reached the app below.

**Fix (in `OverlayService.java` + `FilterView.java`):**
```java
// FilterView WindowManager params:
WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE    // ← THE KEY FLAG
    | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

// FilterView.onTouchEvent():
@Override
public boolean onTouchEvent(MotionEvent event) {
    return false; // NEVER consume touches
}
```

The overlay is now split into **2 separate windows**:
1. `FilterView` — pure visual, `FLAG_NOT_TOUCHABLE`, passes ALL touches through
2. `FloatingButton` — tiny draggable circle, only this catches touches

---

## ✨ All Features — v2.0

| Feature | Details |
|---|---|
| **Dim** | Brightness overlay 0–100% |
| **Tint** | Full 360° hue control + strength |
| **Contrast** | 0.5× to 2.0× via ColorMatrix |
| **Saturation** | 0 (B&W) to 2.0 (vivid) |
| **Temperature** | Cool ↔ Warm channel shift |
| **Film Grain** | Real random noise, animated 12fps |
| **Vignette** | Radial gradient with breathing animation |
| **Haze** | Dreamy white fade |
| **Cinematic Bars** | Top+bottom black bars, adjustable size |
| **5 Built-in Presets** | Cinematic, Midnight, Golden Hour, Cold Film, Clean |
| **Custom Presets** | Save any combo, name it, delete it |
| **Export/Import** | JSON file in Downloads |
| **Quick Settings Tile** | Toggle from notification shade |
| **Auto Schedule** | Daily ON/OFF at set times |
| **Night Preset** | Auto-apply preset when schedule fires |
| **Per-App Profiles** | Different shader per app |
| **Boot Persistence** | Restarts after phone reboot |
| **R8/ProGuard** | Release build fully minified |
| **English Only** | All strings in English |

---

## 📁 Project Structure

```
KozuoShader/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/kozuo/shader/
│   │   ├── Constants.java          ← All keys, no magic strings
│   │   ├── FilterView.java         ← Shader rendering engine (TOUCH FIX HERE)
│   │   ├── OverlayService.java     ← WindowManager management (TOUCH FIX HERE)
│   │   ├── MainActivity.java       ← Full 5-tab UI
│   │   ├── PresetManager.java      ← Built-in + custom presets
│   │   ├── AppProfileManager.java  ← Per-app profiles
│   │   ├── ScheduleManager.java    ← AlarmManager scheduling
│   │   ├── ScheduleReceiver.java   ← Receives schedule alarms
│   │   ├── BootReceiver.java       ← Auto-restart on reboot
│   │   └── ShaderTileService.java  ← Quick Settings tile
│   └── res/
│       ├── values/strings.xml      ← English only
│       ├── values/styles.xml
│       └── drawable/
│           ├── ic_tile.xml
│           └── ic_shader_btn.xml
└── app/build.gradle                ← minSdk 26, R8 release build
```

---

## 🔨 Build Instructions

```bash
# Clone or drop in Android Studio
# Build > Generate Signed APK (or use Gradle)

./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

**Android Studio:** File > Open > select `KozuoShader/` folder → Build > Make Project → Run

---

## 📱 Compatibility

| Android Version | Support |
|---|---|
| Android 8.0 (API 26) | ✅ Minimum |
| Android 9–11 | ✅ Full |
| Android 12–13 | ✅ Full |
| Android 14+ | ✅ Full (foreground service type declared) |

**Works on:** Samsung, Xiaomi/MIUI, OPPO/ColorOS, Vivo/FuntouchOS, Realme, OnePlus, Pixel, Huawei/EMUI

> **Note for MIUI/ColorOS/FuntouchOS:** These custom ROMs block autostart and overlays by default.
> User must manually enable in phone's own settings → Autostart / Background apps.
> The app's Settings tab has a shortcut for this.

---

## ⚠️ Permissions Required

| Permission | Why |
|---|---|
| `SYSTEM_ALERT_WINDOW` | Draw the shader overlay |
| `FOREGROUND_SERVICE` | Keep service alive |
| `RECEIVE_BOOT_COMPLETED` | Auto-restart after reboot |
| `SCHEDULE_EXACT_ALARM` | Daily ON/OFF schedule |
| `PACKAGE_USAGE_STATS` | Per-app detection (optional) |

---

*Kozuo Shader v2.0 — built clean, runs lean.*
