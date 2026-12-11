# NEXORA VPN — V1.0 (Android Studio Project)

**Package:** `com.nexora.vpn`  
**Target SDK:** 35 (Android 15/16/17 compatible, including Samsung One UI / Galaxy A07)  
**Minimum SDK:** 26 (Android 8.0+)  
**Language:** Java 17  

---

## 1. Architecture & Real Protocol Integrations

NEXORA VPN V1.0 avoids all simulated connections or placeholder status indicators. Every connection executes real network handshakes and OS-level `VpnService` routing:

1. **WireGuard (`com.wireguard.android:tunnel:1.0.20230706`)**
   - Uses the official WireGuard `GoBackend` and `Config.parse()` validator.
   - Binds `GoBackend$VpnService` in `AndroidManifest.xml` with `FOREGROUND_SERVICE_SPECIAL_USE` compliance for Android 14–17.
2. **OpenVPN (`com.github.schwabe:ics-openvpn:0.7.53`)**
   - Parses and validates `.ovpn` directives (`remote`, `proto`, `client`/`tls-client`).
   - Establishes the `VpnService` TUN descriptor and integrates with the `ics-openvpn` library.
3. **SOCKS5 Proxy (`RFC 1928`)**
   - `ProxyHandshakeVerifier` opens a `VpnService.protect()` socket to execute a real SOCKS5 greeting and optional RFC 1929 username/password sub-negotiation, measuring real TCP RTT latency before bringing up the TUN interface.
   - *Technical Note on L3-to-SOCKS5 Forwarding:* Android's `VpnService` exposes a Layer-3 IP packet file descriptor (`TUN`), whereas SOCKS5 operates at Layer-5 (TCP/UDP streams). Full system-wide IP-to-SOCKS5 packet translation requires compiling and bundling native `tun2socks` (`libtun2socks.so` via NDK/hev-socks5-tunnel) and passing `tunInterface.getFd()` to JNI.
4. **HTTP / HTTPS CONNECT (`RFC 7231` + Android 10+ `ProxyInfo`)**
   - Verifies proxy availability and `Proxy-Authorization: Basic` credentials with an authentic `HTTP/1.1 CONNECT` probe, then attaches `ProxyInfo.buildDirectProxy(host, port)` directly onto `VpnService.Builder.setHttpProxy(...)`.
5. **Advanced Configuration Import System**
   - **Shadowsocks (`ss://`)**: Full parser for both SIP002 (`ss://base64(method:pass)@host:port#tag`) and Legacy Base64 formats. Profiles are validated and stored encrypted; because V1.0 does not bundle a native `ss-local` AEAD cipher binary, the UI honestly informs the user rather than faking a tunnel.
   - **Happ-Compatible URI/Code Import**: Parses `socks5://` and `ss://` links wrapped inside Happ imports. Proprietary `happ://` subscription payloads or Xray/VLESS/VMess/Trojan links are explicitly detected and flagged with a request for the protocol specification/core integration.

---

## 2. External Server Requirements

NEXORA VPN is a client application and does not include hardcoded or bundled servers. To connect, you must supply your own external server endpoints:
- **WireGuard**: A Linux/router host running `wireguard-tools` (UDP port e.g. `51820`) with matching peer public/private keys.
- **OpenVPN**: An OpenVPN 2.5+ server with valid CA/client certificates or `auth-user-pass`.
- **SOCKS5 / HTTP CONNECT**: An external proxy server (e.g., Dante, 3proxy, Squid, or SSH `-D` tunnel) reachable from your mobile network.

---

## 3. Build Instructions (Android Studio)

1. Extract `NEXORA_VPN_V1.0.zip`.
2. Open **Android Studio** (Ladybug 2024.2.1 or newer) -> **File > Open** -> select the `NEXORA_VPN_V1.0` root directory.
3. Ensure **JDK 17** is selected under **Settings > Build, Execution, Deployment > Build Tools > Gradle**.
4. Click **Sync Project with Gradle Files** to download `com.wireguard.android:tunnel`, `ics-openvpn`, and `androidx.security:security-crypto`.
5. Connect your Samsung Galaxy A07 (with USB Debugging enabled) or start an API 35 emulator and click **Run ('app')**.

---

## 4. Security & Privacy Controls

- **Encrypted Vault**: All profiles, private keys, and proxy passwords are stored in `EncryptedSharedPreferences` backed by Android Keystore `AES256_GCM`.
- **Zero Credential Logging**: `SafeLogger` scrubs `PrivateKey`, passwords, and `ss://` URIs before writing to logcat or the in-app Logs screen.
- **DNS Leak Prevention & Kill Switch**: `NexoraVpnService` binds custom DNS servers (`1.1.1.1` / `9.9.9.9`) inside the TUN interface, and the Settings screen provides one-tap access to Android's native **Always-on VPN + Block connections without VPN** lockdown.
