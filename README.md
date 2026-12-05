# UNPLUG X

Digital discipline for Android. Offline, no account, all data stays on the device.

Package `com.unplug.x.kervii` · version 1.0.0 (code 1) · minSdk 26 · target/compile SDK 34

## What it does
- Measures real app usage (UsageStatsManager): per-app time, openings, daily/weekly/monthly history.
- **10-minute rule**: chosen apps share one combined allowance (default 10 min). When it runs out a full-screen
  block appears and you pick a 5/10/15/20/25/30 min detox. Restricted apps stay locked until it ends.
- **10-second opening delay**: a breathing screen before flagged apps open, then Continue or Leave.
- **Detox mode** (5-30 min, cannot be cancelled) with block list, or "block everything except allowlist".
- **Scheduler**: recurring detox windows (days, multiple schedules, midnight-crossing), restored after reboot.
- **Focus timer**: pause/resume/finish, persistent notification, history, optional distraction blocking.
- **Local distraction detection** with scores, reasons and manual correction. No cloud.
- **Analytics**, **routine profiles** (Study, Work, Sleep, Gym, Personal, Custom) and a behaviour-based **Discipline Score**.

## Design choices
- Pure framework Java. **Zero third-party dependencies** (no AndroidX, no Room, no Compose) so it should build
  in any Gradle-based Android builder without dependency resolution.
- Programmatic UI (no XML layouts), AMOLED black, custom-drawn charts.
- Read `documentation/KNOWN_LIMITATIONS.md` before trusting it: Android can always force-stop or uninstall an app.

## Status
Source complete. **Not compiled or run on a device by the author of this archive** (the generation sandbox had no
Android SDK). Expect to fix a few build errors on first import; see `documentation/BUILD_GUIDE.md` and
`documentation/TESTING.md`.

See `documentation/` for architecture, permissions, feature checklist, testing and build guide.
