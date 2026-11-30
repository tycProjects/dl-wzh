# GARPITX BOOSTER 3.0 — Gothic Liquid Glass

## New: Floating Session Monitor
The draggable overlay now includes an expandable live session monitor. Tap the monitor card or the Session Monitor action to expand/collapse it. It refreshes every 2 seconds and displays:
- Session elapsed time (since the overlay service started)
- Approximate device-wide CPU load from `/proc/stat` when Android permits access
- System RAM usage and total memory
- Battery percentage and battery temperature from Android battery status
- Android thermal status when supported (API 29+)
- Display refresh rate (not game FPS)
- Approximate total network traffic delta (RX+TX) over the last sample interval

## Existing features retained
Gothic app icon/branding, intro video, draggable floating panel, crosshair overlay, panel customization, app launcher, system settings shortcuts, and gaming presets.

## Build
Open the `GARPITX_BOOSTER` folder in Android Studio and build with **Build > Build APK(s)**.

## Android limitations
- Allow **Display over other apps** for the floating monitor and crosshair.
- CPU load and network counters may be unavailable or restricted on some devices.
- Thermal status and battery temperature depend on device/API support.
- Display refresh rate is not the game's actual FPS. Android does not provide a universal API for reading another game's FPS.
- The session timer measures time since the overlay service starts, not verified foreground gameplay time.
- No root, overclocking, forced RAM killing, or guaranteed FPS boost is used.
- APK compilation and physical-device testing have not been performed in this environment.
