# Testing

**Status: no automated tests exist and nothing has been run on a device.** The only static check done was a
`javac` syntax pass (no syntax errors) plus a script confirming project-internal references resolve. Android API usage
was not compiled against the Android SDK. Everything below is the validation plan to run on a real phone.

Tip: for fast iteration set the shared allowance to 1 minute (Settings -> Shared allowance).

| # | Test | Expected |
|---|---|---|
| 1 | Open app without usage access | Red banner on Home; Usage tab shows grant button; no crash |
| 2 | Grant usage access, use any app for 2 min, open Usage tab | That app shows about 2m with sensible opens |
| 3 | Compare Home total with Android Digital Wellbeing | Same order of magnitude (small differences expected) |
| 4 | Add 2 apps to Shared allowance, set limit 1 min, use both | Ring counts down across both; at 1 min block screen with 6 detox options |
| 5 | Pick 5 min | Block screen with countdown; reopening either app re-blocks; Leave goes home |
| 6 | Force-stop and reopen UNPLUG X during lock | Lock still active with correct remaining time |
| 7 | Reboot during lock | After boot (open app once if OEM blocks autostart) remaining time is still correct |
| 8 | During lock try removing app from allowance / raising limit / turning monitoring off | Refused with toast |
| 9 | Lock ends | Notification "Detox finished"; allowance back to full |
| 10 | Flag an app with the opening delay | Breathing screen, 10 s countdown, then Leave/Continue; Continue opens app; Leave logs DELAY_LEAVE |
| 11 | Start 5 min detox with a block list | Listed apps blocked; unlisted open; cannot cancel |
| 12 | Detox "everything except allowlist" | Everything blocked except allowlist, dialer, Settings |
| 13 | Schedule starting in 2 min (exact alarms on) | "Starting soon" notice, then detox starts automatically |
| 14 | Schedule window already active, reboot | Detox resumes for the rest of the window |
| 15 | Focus 1 min, background the app | Notification shows time; completes with alert |
| 16 | Focus pause/resume/finish early | Time freezes on pause; history shows "early" |
| 17 | Focus with blocking on | Detox-list apps blocked while running |
| 18 | Revoke usage access while service runs | Notification says access missing; no crash |
| 19 | Use a social app heavily for a few days | Analytics shows it with a score and reasons; correction buttons persist |
| 20 | Check Analytics numbers vs Usage tab | Consistent |

Useful adb:
```
adb shell dumpsys usagestats | head
adb shell dumpsys alarm | grep unplug
adb shell dumpsys activity services com.unplug.x.kervii
adb logcat -s AndroidRuntime
```
