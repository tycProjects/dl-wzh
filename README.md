# WormBot V2 Ultra

Android Studio project scaffold for an on-device WhatsApp companion bot.

## Included
- Native Android dashboard (dark UI), start/stop controls, status, log viewer.
- Node.js/Baileys bot source with pairing-code flow, reconnect guard, command router.
- Safe defaults: command prefix `.`, basic commands `.menu`, `.ping`, `.alive`, `.ai`.
- AI endpoint/key/model configuration stored in app-private storage.
- Plugin examples: AI and sticker (sticker requires a quoted image).
- Rate limiting for command responses and a group anti-flood guard.

## Important build requirements
This project is a source project, not a prebuilt APK. The Node runtime is a native dependency:
1. Obtain a compatible nodejs-mobile Android release for your device ABI from its official release page.
2. Place `libnode.so` in `app/src/main/jniLibs/<abi>/libnode.so`.
3. Place the matching Node headers in `app/src/main/cpp/include/node/`.
4. Install the npm dependencies in `app/src/main/assets/bot/` using a compatible npm environment:
   `npm install --omit=dev`
5. Build with Android Studio / Gradle (JDK 17, Android Gradle Plugin 8.5.x, SDK 34, NDK + CMake).

The bundled native bridge targets `arm64-v8a`. Add matching runtime binaries and ABI filters if you need other architectures.

## Pairing
Enter your WhatsApp number in international format (Indonesia: 62xxxxxxxxxx), tap Start, then enter the displayed pairing code in WhatsApp > Linked devices > Link with phone number.

## Notes
- Baileys is an unofficial WhatsApp Web client library. Use it only in ways that comply with WhatsApp's terms and applicable law.
- Do not use this project for unsolicited bulk messaging, harassment, or evading platform limits.
- The app keeps authentication credentials in private app storage. Uninstalling the app or clearing its data can remove the linked session.
- Android may stop background work under battery restrictions. This scaffold does not promise 24/7 operation.
- AI features require an OpenAI-compatible endpoint and an API key configured in the app's `config.json`.
