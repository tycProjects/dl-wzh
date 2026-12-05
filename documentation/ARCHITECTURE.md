# Architecture

All code is under `app/src/main/java/com/unplug/x/kervii/`.

| Package | Role |
|---|---|
| `core` | `App`, `Prefs` (settings + shared allowance state), `TimeLock` (persistent countdowns), `Db` (SQLite), `Util` |
| `usage` | `UsageRepo` (events -> foreground segments), `Snapshotter` (persist to DB), `Apps` (launchable apps, icons) |
| `blocking` | `Restrictions` (what is blocked now and why), `Grants` (opening-delay pass), `Launcher` (shows block/delay screens) |
| `detox` / `focus` | `DetoxManager`, `FocusManager` (state machines on top of `TimeLock`) |
| `scheduler` | `Scheduler` (AlarmManager windows, reconcile after boot) |
| `receivers` | `BootReceiver`, `ScheduleReceiver` |
| `services` | `MonitorService` (the engine) |
| `intelligence` | `Classifier` (categories), `Analyzer` (distraction scores) |
| `analytics` | `Analytics` (queries), `Discipline` (score) |
| `profiles` | `Profiles` (apply/save routine profiles) |
| `premium` | `Entitlements` (billing seam, nothing gated yet) |
| `ui` | `MainActivity`, 6 `Screen`s, `BlockActivity`, `DelayActivity`, dialogs, custom views |

## Data flow
`MonitorService` ticks every second on its own thread:
1. Reads the newest `ACTIVITY_RESUMED` event (`UsageRepo.latestResumed`) to learn the foreground app.
2. Finishes expired timers (lock, detox, focus).
3. For the foreground app (skipping launcher, system UI, settings, dialer, itself): asks `Restrictions.reason()`.
   If blocked -> `Launcher.showBlock()`. Otherwise flagged apps trigger `DelayActivity` on a fresh opening, and
   restricted apps add elapsed time to the shared allowance. Hitting the limit sets `pending` and blocks.
4. Every 60 s `Snapshotter` writes measured per-app/per-hour usage to SQLite.
5. Updates the foreground notification when its text changes.

## Persistence
- `Prefs` (SharedPreferences): settings, allowance, pending flag, timer state.
- `TimeLock`: stores end time on the monotonic clock plus wall clock plus boot count. Same boot -> monotonic
  (immune to clock changes). After reboot -> wall clock. So locks/detox/focus survive process death and reboot.
- SQLite tables: `rules`, `usage_daily`, `usage_hour`, `sessions`, `events`, `schedules`, `profiles`.

## Blocking model
There is no accessibility service. A foreground service polls usage events and starts a full-screen activity over
the restricted app. That is the strongest approach an ordinary, non-root app can use without accessibility
permission. Reliability depends on the overlay permission (background activity starts) and on the service staying alive.

## Strict mode
While a lock, pending limit, or detox is active, `Prefs.strictActive()` is true and the UI refuses to loosen rules
(remove restricted apps, raise limits, switch monitoring off, apply profiles, disable the active schedule, reset data).
Tightening is still allowed.

## Premium seam
`Entitlements.has(Feature)` is called where premium features would be gated. The default gateway unlocks everything.
Plug a real `BillingGateway` in with `Entitlements.setGateway(...)`.
