# Buoy source audit and patch report

Audit date: 2026-12-12
Input archive: `Buoy-build-72b8e38_1659159980.zip`
Input project identity: `com.draco.buoy`, version `1.0.4` (source snapshot, 2022)
Patched project version: `1.0.5` (`versionCode` 6)

## Scope and source identity

The uploaded archive is the original Buoy project, not SaverTuner. This patch therefore applies to the exact Buoy source archive supplied in this conversation. It is not a SaverTuner patch or a port to SaverTuner.

SaverTuner is a separate Buoy-based project. Its public project description says that it adds Android 12+ support, saving/restoring profiles, and improved Quick Settings tiles. Those files are not present in the uploaded Buoy archive and have not been reconstructed here.

## Project behavior understood

Buoy is a front end for Android's built-in Battery Saver policy. It writes global settings through `Settings.Global`, provides preset profiles and editable constants, and exposes Quick Settings tiles plus an external profile broadcast receiver. It does not implement a separate battery optimizer or directly control CPU governors, display refresh rates, or hardware power states.

The settings paths found in the supplied source write these global keys:

- `battery_saver_constants`
- `low_power_sticky`
- `low_power_sticky_auto_disable_enabled`
- `low_power` (through the manager's explicit low-power setter)

The archive's README already warned that uninstalling the application does not restore the Battery Saver settings.

## Confirmed source findings and changes

### 1. No snapshot of original system settings

**Root cause:** `BatterySaverManager` wrote settings directly and its Reset path wrote assumed defaults. There was no record of the values that existed before Buoy's first write.

**Change:** Added `BatterySaverSettingsSnapshotStore`. Before a managed setting is changed, the exact previous string value—or the fact that the setting was absent—is saved in dedicated private app storage. Writes are checked and read back. Restoration writes the saved values and verifies each one. Snapshot operations share a process-wide lock across manager instances, including Quick Settings tile instances.

### 2. Partial profile application could leave mixed settings

**Root cause:** Profile writes occurred sequentially without preserving a transaction baseline or attempting rollback if a later write failed.

**Change:** Profile application snapshots all settings it is about to change before its first write. If a write fails, the manager attempts to restore the snapshot and keeps it available for a later retry if rollback is incomplete.

### 3. Ordinary Default action could remove the later uninstall baseline

**Root cause:** A successful reset cleared the snapshot, so a later uninstall could no longer restore the same exact values and might fall back to Android defaults.

**Change:** The Default action now restores the saved values but retains the snapshot. The dedicated Restore & uninstall flow restores and clears the snapshot only after verification.

### 4. Malformed Battery Saver constants could throw during parsing

**Root cause:** The previous parser assumed every comma-delimited item contained a valid `key=value` pair and converted values directly to numbers.

**Change:** Replaced the parser with defensive parsing. Malformed pairs, invalid booleans, invalid numeric values, non-finite brightness values, and out-of-range values are ignored rather than throwing. Both `gps_mode` and `location_mode` are accepted when importing settings. The output key is selected by Android API level; OEM behavior still requires device validation.

### 5. UI refresh could feed values back into system writes

**Root cause:** Refreshing preferences from system state could trigger the shared-preference listener and apply a new write while the UI was only being updated.

**Change:** Added a callback-suppression guard around preference refresh and guarded configuration actions with error handling.

### 6. Restore-before-uninstall workflow missing

**Change:** Added a Maintenance preference named **Restore & uninstall**. It asks for confirmation, restores and verifies the saved Battery Saver values, clears Buoy's local tuner preferences, then opens Android's uninstall confirmation. Android still requires the user to confirm removal. The manifest now declares `REQUEST_DELETE_PACKAGES` and disables normal app backup.

When there is no snapshot, the app shows a separate disclosure before offering the legacy fallback that writes Buoy-managed settings to Android defaults. It does not claim that this can recover overwritten custom values.

## Issue tracker assessment

The linked Buoy issue tracker was inspected. The uploaded archive can address some source-level failure modes, but not every reported device symptom can be marked fixed without reproduction on the affected OEM and Android versions.

| Issue | Assessment after this patch |
|---|---|
| #16 screen/layout issue | Not fixed. Requires reproduction with the affected display size and UI configuration. |
| #14 battery usage/charge report | Not established as caused by Buoy. No device evidence or battery-health diagnosis was provided; not marked fixed. |
| #13 Android 13 / OPPO behavior | Not verified. OEM Battery Saver policy differences require device testing. |
| #12 Android 12 policy-key behavior | Import accepts both key names; serialization is version-aware. This is not proof that the feature works across Android 12 vendor builds. |
| #11 startup crash | The malformed-configuration parser failure path is hardened. The original device crash was not reproduced. |
| #10 recovery after invalid setting | The parser is hardened, but the issue report did not provide enough detail to prove this was the only root cause. |
| #9 refresh-rate / persistent configuration | Snapshot/restore improves cleanup of Buoy-managed settings. Buoy does not directly set display refresh rate, so the OEM refresh-rate behavior is not claimed fixed. |
| #4 Samsung background behavior | Not device-tested. OEM services may independently rewrite Battery Saver settings or manage background apps. |

## Additional risks found but not changed

- `ExternalProfileReceiver` is exported and does not require a sender permission. It accepts an explicit broadcast containing a profile name or raw constants and applies those values using Buoy's own privileged permission. This is a security boundary that needs a deliberate compatibility decision: adding a signature permission or disabling export may break legitimate automation integrations. The uploaded project does not document the external API contract, so this patch does not silently remove it.
- The restore operation restores the exact values captured by Buoy. If an OEM service or another application changes the same global settings after the snapshot was taken, restoring the snapshot can overwrite that later change. Conflict detection is not implemented.
- A prior Buoy release could already have overwritten the user's original values before this snapshot feature exists. Those lost values cannot be reconstructed. On an upgrade, the first snapshot may represent the then-current (possibly previously modified) state. The app now discloses this limitation; this code cannot reverse history.
- Uninstalling through Android Settings, an app store, or another package manager still cannot run Buoy cleanup. Android documents that the package being removed does not receive `ACTION_PACKAGE_REMOVED`. The in-app flow must be used before uninstalling.

## Verification performed

Passed:

- Compiled and ran a standalone Kotlin model check for valid values, malformed input, numeric bounds, and both location-key aliases.
- Compiled and ran a mocked Android-settings/SharedPreferences state harness against the actual snapshot store and manager source. It checked preservation of non-default values, absent/null values, repeated edits, Default followed by another profile, successful restore, a simulated partial-write failure, retry after failure, and the no-snapshot state.
- Parsed all 38 XML files successfully.
- Checked references to 119 string resources and 2 arrays; no missing references were found.
- Checked that all `BatterySaverManager` call sites use the updated constructor.
- Confirmed the Restore & uninstall preference is connected to its string resources and UI entry.

Not verified:

- The Gradle/JUnit task and Android APK build could not run. The wrapper requires Gradle 6.8.2, but the environment could not resolve `services.gradle.org` (`UnknownHostException`). No Android SDK or cached Android Gradle Plugin was available. Therefore this is not a successful clean build, and no installable APK is included.
- No physical Android device test was possible. No claim is made that Android 12/13 or OEM-specific issues are fixed on real devices.

## Files changed

- `app/src/main/java/com/draco/buoy/utils/BatterySaverSettingsSnapshotStore.kt` (new)
- `app/src/main/java/com/draco/buoy/utils/BatterySaverManager.kt`
- `app/src/main/java/com/draco/buoy/models/BatterySaverConstantsConfig.kt`
- `app/src/main/java/com/draco/buoy/repositories/constants/BatterySaverConstants.kt`
- `app/src/main/java/com/draco/buoy/fragments/MainPreferenceFragment.kt`
- Quick Settings tile services and external profile receiver (manager constructor updates)
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/xml/main.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/test/java/com/draco/buoy/BatterySaverConstantsConfigTest.kt` (new)
- `app/build.gradle`
- `README.md`

## Result

The source now contains a verified-by-harness snapshot/restore implementation and an in-app restore-before-uninstall flow. It is a source patch only. A clean Android build and device validation remain outstanding. The patch is against the uploaded Buoy archive, not the separate SaverTuner codebase.
