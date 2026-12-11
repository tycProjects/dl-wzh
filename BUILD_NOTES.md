# Build notes

- Android Gradle Plugin: 8.7.3
- Kotlin Android plugin: 2.0.21
- JDK: 17
- Android compile/target SDK: 35
- Minimum SDK: 26
- Engine artifact: `com.github.singbox-android:libbox:1.14.0`

The libbox library is native/JNI-backed. A successful Java/Kotlin compile is not proof that the engine is functional on a device. Runtime validation must verify the AAR/ABI, VPN permission grant, TUN descriptor ownership, server handshake, traffic flow, stop/revoke and network changes.
