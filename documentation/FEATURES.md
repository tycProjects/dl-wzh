# Feature checklist

Status key: **Built** = implemented in source. **Untested** = not yet run on a device (none have been).

| Feature | Status | Where |
|---|---|---|
| Usage Access request/verify, graceful handling | Built, untested | `Perms`, Home/Usage banners |
| Per-app usage, total screen time, openings | Built, untested | `UsageRepo`, `Snapshotter` |
| Daily / weekly / monthly stats, history in own DB | Built, untested | `Analytics`, Analytics tab |
| Shared 10-minute allowance (configurable) | Built, untested | `MonitorService.handle`, `Prefs` |
| Limit reached -> full-screen block + 5..30 min detox choice | Built, untested | `BlockActivity`, `Restrictions` |
| Lock persists across relaunch, process death, reboot | Built, untested | `TimeLock` |
| Strict mode (no bypass, no loosening during lock) | Built, untested | `Common.allowLoosen`, `Prefs.strictActive` |
| 10-second breathing delay, Continue / Leave | Built, untested | `DelayActivity`, `Grants` |
| Detox mode, block list, allowlist, everything-but-allowlist | Built, untested | `DetoxManager`, `DetoxScreen` |
| Scheduler: windows, days, multiple, reboot recovery, notifications | Built, untested | `Scheduler`, receivers |
| Focus timer: pause/resume/finish, notification, history, optional blocking | Built, untested | `FocusManager`, `FocusScreen` |
| Distraction detection with scores, reasons, manual correction | Built, untested | `Classifier`, `Analyzer` |
| Categories incl. manual override | Built, untested | `Classifier`, `AppRuleDialog` |
| Profiles (Study, Work, Sleep, Gym, Personal, Custom) + save current | Built, untested | `Profiles`, Settings |
| Smart scheduling suggestion (peak window, user confirms) | Built, untested | Analytics tab |
| Discipline score (focus, detox, budget, reduction, consistency) | Built, untested | `Discipline` |
| Time saved (labelled ESTIMATED) | Built, untested | `Analytics.estimatedSaved` |
| Premium architecture seam | Built | `Entitlements` |

Not built (and why): per-app individual time limits (the spec's rule is one shared allowance; individual limits are
only *recommended*), cloud sync (offline by design), payments (no fake billing by design).
