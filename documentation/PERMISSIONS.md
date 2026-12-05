# Permissions

| Permission | Why | Required |
|---|---|---|
| `PACKAGE_USAGE_STATS` (Usage access, granted in Settings) | Measure usage and detect the foreground app | Yes |
| `SYSTEM_ALERT_WINDOW` (Display over other apps) | Lets the service start the block screen from the background (Android 10+ background-activity rule) | Strongly recommended |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the monitor running (Android 14 requires the type) | Yes |
| `POST_NOTIFICATIONS` | Status notification and session alerts (Android 13+) | Recommended |
| `RECEIVE_BOOT_COMPLETED` | Restore monitoring, alarms and sessions after reboot | Yes |
| `SCHEDULE_EXACT_ALARM` | Start scheduled detox on time. Without it alarms are inexact (may be minutes late in Doze) | Recommended |
| `USE_FULL_SCREEN_INTENT` | Fallback block screen via notification when overlay permission is missing | Optional |

No internet permission. No accessibility service. `QUERY_ALL_PACKAGES` is not used: app visibility comes from
`<queries>` entries for launcher, home and dialer intents.

Possible extras on Android 13+ for sideloaded builds: if Usage access or Display-over-apps toggles are greyed out,
open App info -> menu -> "Allow restricted settings".
