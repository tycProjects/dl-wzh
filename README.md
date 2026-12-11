# QT-AS VPN 5.0 — Android source project

This is a source project for an Android VPN client using the sing-box Android `libbox` library. It is not a prebuilt APK.

## Implemented in this source

- Android `VpnService` foreground lifecycle and Android VPN permission prompt.
- sing-box `CommandServer` startup, configuration loading/reload and shutdown.
- Android TUN creation via `VpnService.Builder`, IPv4/IPv6 addressing, DNS, routes and per-app include/exclude lists supplied by sing-box.
- Local profile storage and import for VLESS, VMess and Trojan share links.
- JSON config generation for common TCP, WebSocket, gRPC, HTTP/2 and HTTPUpgrade transports; TLS/REALITY settings are mapped where the share link provides them.
- Honest failure reporting: the UI does not mark the connection as connected before the engine accepts the config and starts.

## Important limitations

- `happ://crypt4/...` is provider-specific encrypted data. This project preserves such a link as an imported item but cannot decode or connect it without the provider's documented export format or SDK/API. It does not guess the encryption.
- Not every sing-box protocol option or share-link dialect is covered by the URI converter. Advanced transports/options may need raw sing-box JSON support in a later revision.
- The libbox artifact is fetched by Gradle from JitPack; the first build requires internet access. This workspace did not have Android SDK/Gradle or network access, so the project has **not** been compiled, installed or runtime-tested here. Treat it as an integration source build, not a verified release APK.
- A real connection still requires a valid, reachable server profile and permission from the server/provider owner.

## Build

Open the `qtv50` folder in Android Studio (or import it as a Gradle project), allow Gradle to resolve dependencies, then build the `debug` variant. Use JDK 17 and Android SDK 35. If Gradle reports a libbox/JitPack resolution error, check the dependency repository and the published `1.14.0` tag before changing versions.

## Test sequence

1. Build and install the debug APK.
2. Import a known-good VLESS, VMess or Trojan link that you are authorized to use.
3. Tap Connect and approve Android's VPN permission dialog.
4. Confirm the service notification reports Connected, then test ordinary browsing.
5. Stop the tunnel from the app and confirm Android's VPN key/status indicator disappears.
6. Test invalid credentials and unreachable servers; these must produce an error, not a false Connected state.

## Third-party licensing

The singbox-android/libbox Android library is distributed under GPL-3.0. Review its license and comply with its source-distribution and attribution requirements before distributing a binary or modified app. This project does not bundle the AAR; Gradle resolves it as a dependency.
