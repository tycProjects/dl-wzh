# FfMenu - Free Fire mod menu project

Two parts:

1. `app/` - Android overlay app (Kotlin, no external dependencies). Floating "FF" bubble opens a tabbed toggle panel.
   Toggle state is published as JSON lines on `127.0.0.1:37100`.
2. `agent/` - Frida agent (TypeScript, frida-il2cpp-bridge) that runs inside the game, connects to that port and applies toggles.
   `recon.ts` dumps class/method/field names by keyword so you can fill `build_config.ts`.

## Build the APK
Needs JDK 17 and Android SDK 34. Open the folder in Android Studio (it creates the Gradle wrapper), or:
    gradle wrapper --gradle-version 8.7
    ./gradlew assembleDebug
Output: app/build/outputs/apk/debug/app-debug.apk

## Build and run the agent
    cd agent
    npm install
    npm run build_recon && frida -U -f <package> -l _recon.js
    npm run build       && frida -U -f <package> -l _agent.js
`frida-server` must run on the device. Dependency versions in agent/package.json are unpinned.

## What is bound and what is not
Nothing game-side is bound. `agent/build_config.ts` has every build value as `null` (unset) and `HANDLERS` is empty.
The agent blocks all handlers until `libil2cpp.so` size matches `BUILD.libil2cpp_size`.
Workflow: run recon -> record package, libil2cpp size and metadata version -> write handlers per feature id -> set `"bound": true` in `features.json`.

## Unverified
- Neither the APK nor the agent was compiled or run by the author.
- Loopback connection from the game process to the menu app may be blocked by SELinux or the game itself on your device.
- If the metadata is encrypted or libil2cpp is packed on your build, recon returns nothing and needs a dump-from-memory step first.
