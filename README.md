# BlastBot

Native Android source project for a floating Block Blast assistant. The app title remains **BlastBot** and the interface is Indonesian.

## Features

- Compact, translucent, draggable Game Booster-style **BB** bubble and overlay menu.
- Android MediaProjection screen capture with a foreground notification.
- AccessibilityService drag dispatch; the service does not read window contents.
- Calibration-free detection for the common centered portrait 8×8 Block Blast board and three tray slots.
- Legal placement solver with simultaneous full-row and full-column clearing; pieces are not rotated.
- **Otomatis Seret** and **Rekomendasi** modes. Automatic mode sends one move, waits for the board to change, then scans again. Recommendation mode outlines one candidate and waits for confirmation.
- Start, Stop, per-move confirmation, and adjustable speed from **300–2500 ms**. Default is **1000 ms**.
- Persistent, non-touchable process-status pill below the play area. It reports capture, scanning, legal-move calculation, dragging, waiting for board updates, and failures even while the floating menu is closed.
- Resolution setup in the main app (not in the floating overlay). Default manual analysis size is **473×1058**; users can enter another resolution or choose device auto-resolution.
- Two matching screen scans are required before a placement can be highlighted or dispatched.
- Duplicate-drag protection, gesture callback timeout, and stale-session checks.

## Build an installable APK

1. Install Android Studio, Android SDK Platform 35, JDK 17 or newer, and Gradle 8.9 or newer (AGP 8.7.3).
2. Open this `BlastBot` folder in Android Studio and allow Gradle Sync to finish. The project uses Android Gradle Plugin **8.7.3** and Java **17**.
3. Build with **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Android Studio writes the debug APK to `app/build/outputs/apk/debug/app-debug.apk`.
5. Install the APK on an Android phone. Grant the permissions listed below on first use.

This source bundle does **not** include a prebuilt APK. The environment used for this audit has no Android SDK, Android build tools, or Gradle installation, so an APK could not be generated or device-tested here.

## First-run setup

1. Open **BlastBot** and tap **Izinkan overlay mengambang**. Grant Android's Display over other apps permission.
2. Tap **Aktifkan Aksesibilitas BlastBot** and enable the BlastBot service in Android Accessibility settings.
3. Return to BlastBot. Keep **Gunakan resolusi layar perangkat otomatis** selected for most devices, or enter a custom resolution with a similar aspect ratio to the phone. The requested default is 473×1058.
4. Choose **Otomatis Seret** (default) or **Rekomendasi**.
5. Tap **Simpan pengaturan & mulai screen capture** and accept Android's screen-capture prompt. Android asks for consent again for every new capture session.
6. Switch to Block Blast. Keep the full board and tray visible, and drag the **BB** bubble away from the board and tray.
7. Open the bubble menu and press **Mulai**. In **Rekomendasi**, open the menu after a recommendation appears and press **Konfirmasi langkah**. In **Otomatis Seret**, BlastBot sends one move at a time and re-scans.
8. Press **Stop** in the overlay or **Hentikan BlastBot** in the main app to stop automation.

## Detection limits and safe behavior

- `BoardScanner` is a heuristic detector, not a trained vision model. It samples board-cell color and tray-pixel color, then checks a centered 8×8 grid.
- The detector is tuned conservatively for the tested dark-maroon board background and bright saturated preview blocks. Darker-than-threshold themes or unusual piece art may be reported as **belum terdeteksi** instead of being guessed.
- The board search is limited to the common portrait play area (board bottom at or above about 66% of captured image height). This avoids treating a lower, shifted grid or the bottom ad area as the board. Unusual game layouts may fail closed and require a future scanner update.
- Tray sampling is limited to the area shortly below the board, excluding most bottom banner-ad regions.
- The screenshot scanner requires two matching captures before acting. If it cannot read a frame or find a legal placement, it does not send a move. If the screen does not change after a drag, it stops rather than repeating the same gesture.
- The full-screen recommendation window and status chip are non-touchable. Their combined configured window opacity is 0.75, below Android 12+'s default 0.8 maximum obscuring opacity for touch pass-through.
- Use **Rekomendasi** mode first and visually verify the outline on the actual device before relying on automatic dragging.
- No software can honestly be certified bug-free until it is built and exercised on the target Android version, phone, and exact game version.

## Project map

- `MainActivity.java` — setup screen, permissions, and resolution selection.
- `OverlayService.java` — floating bubble, controls, and process-status pill.
- `ScreenCaptureService.java` — MediaProjection, frame conversion, stability checks, and action loop.
- `BoardScanner.java` — board and tray-piece recognition.
- `VisionThresholds.java` — conservative board/tray color classification.
- `BlastSolver.java` — pure-Java legal placement search.
- `GameAccessibilityService.java` — drag gesture dispatch.
- `OverlayHighlightView.java` — recommendation highlight.
- `BotController.java` / `SettingsStore.java` — shared state and preferences.
- `app/src/test/...` — solver and vision-threshold regression tests.


## Catatan perbaikan gesture (audit 2026-12-04)

- Gesture otomatis sekarang memakai tahap tekan 240 ms lalu drag berkelanjutan 900 ms. Ini bukan dua sentuhan terpisah; pointer dipertahankan melalui `StrokeDescription.continueStroke`.
- Koordinat sumber wajib berada di tray di bawah papan. Koordinat yang tidak valid ditolak, bukan di-clamp ke tepi layar.
- Status proses menampilkan tahap menahan kepingan lalu menggeser kepingan.
- Gunakan mode Rekomendasi terlebih dahulu untuk memastikan posisi highlight benar di perangkat.
