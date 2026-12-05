# Known limitations

1. **Not unbreakable.** An ordinary app cannot stop force-stop, uninstall, permission revocation, clearing data,
   or Safe Mode. Strict mode only removes the easy exits inside UNPLUG X.
2. **Blocking is reactive.** The service polls once per second, so a restricted app may be visible for up to about
   a second before the block screen covers it.
3. **Background activity start.** Without "Display over other apps", Android may refuse to open the block screen from
   the background; the app falls back to a full-screen-intent notification, which is weaker.
4. **OEM battery killers** (some Xiaomi, Oppo, Vivo, Huawei, Samsung builds) can kill the service. Set battery to
   Unrestricted and lock the app in recents. A killed service means no blocking until it restarts.
5. **History depth.** Android keeps only a few days of raw usage events. 30-day analytics are real only from the
   day UNPLUG X first ran. The first run backfills what Android still has.
6. **Opens are approximate.** An opening is an app coming to the foreground. Returning to an app within 1.5 s is
   treated as the same opening; unlocking the phone onto an app may count as an opening.
7. **Clock changes.** Within one boot, timers use the monotonic clock and ignore clock changes. After a reboot they use
   wall-clock time, so changing the clock while rebooting could shorten a countdown.
8. **Exact alarms.** Without the exact-alarm permission, scheduled detox may start late. The monitor still reconciles
   the schedule each time the service or app starts.
9. **Detox completion rate** is always 100%, because a detox cannot be cancelled. Focus completion is the meaningful rate.
10. **Never blocked:** launcher, system UI, Settings, permission controller, dialer/in-call UI, and UNPLUG X itself,
    so the phone can always make calls and the user can always reach Settings.
11. **Classification is heuristic** (package keywords and Android's declared category). Correct mistakes in the app.
12. **Not verified on device.** See TESTING.md. Treat 1.0.0 as an unverified first build.
