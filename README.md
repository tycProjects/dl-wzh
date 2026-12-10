# NEXORA VPN — V1.0 (Android Studio Project)

**Package:** `com.nexora.vpn`  
**Language:** Java 17  
**SDK Targets:** `compileSdk 35` / `targetSdk 35` / `minSdk 26`  
**Device & OS Compatibility:** Samsung Galaxy A07 and Android 15 / 16 / 17 (`foregroundServiceType="specialUse"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE="vpn"`).

---

## 1. Real Protocol Architecture & External Server Requirements

NEXORA VPN V1.0 contains **zero fake tunnels, zero simulated metrics, and zero hardcoded servers**. Every protocol requires a real external endpoint operated by you:

1. **WireGuard (`com.wireguard.android:tunnel`)**
   - Uses the official WireGuard `GoBackend` and `Config.parse()` engine.
   - **External Server Requirement:** A Linux/BSD WireGuard peer with UDP port (default `51820`) reachable, valid Curve25519 keys, and IP forwarding/NAT configured.
2. **OpenVPN (`com.github.schwabe:ics-openvpn`)**
   - Uses Arne Schwabe's maintained Android OpenVPN engine (`OpenVPNService` + `ConfigParser`).
   - **External Server Requirement:** An OpenVPN server (`UDP` or `TCP`, default `1194`) with valid CA/cert/key or `auth-user-pass` credentials inside a `.ovpn` profile.
3. **SOCKS5 Proxy (`RFC 1928` & `RFC 1929`)**
   - Handled by `NexoraProxyVpnService` + `TunProxyBridge`, which opens an Android TUN interface, protects upstream sockets with `VpnService.protect()`, and performs real RFC 1928 negotiation and optional RFC 1929 username/password authentication.
   - **External Server Requirement:** A reachable SOCKS5 server (e.g., `dante-server`, `gost`, `microsocks`, or SSH `-D` dynamic forward).
4. **HTTP CONNECT Proxy (`RFC 9110`)**
   - Handled by `NexoraProxyVpnService` + `TunProxyBridge`, issuing `CONNECT <host>:<port> HTTP/1.1` with optional `Proxy-Authorization: Basic` credentials.
   - **External Server Requirement:** An HTTP proxy server permitting `CONNECT` tunneling (e.g., Squid, Tinyproxy, or Gost).

---

## 2. Advanced Configuration Import System & Honest Protocol Boundaries

- **WireGuard (`.conf`)**: Validated via `com.wireguard.config.Config.parse()`.
- **OpenVPN (`.ovpn`)**: Validated for `remote` and `client`/`tls-client` directives before saving.
- **Manual SOCKS5 / HTTP CONNECT**: Validated host, port (`1–65535`), and optional credentials.
- **Shadowsocks (`ss://`)**: Parsed strictly per **SIP002** (`ss://BASE64(method:password)@host:port#tag`) and legacy Base64 formats. Because pure-Java AEAD (`aes-256-gcm` / `chacha20-ietf-poly1305`) TUN packet encryption requires native C/Rust JNI (`shadowsocks-rust` or `go-shadowsocks2`), NEXORA saves and displays the parsed node honestly and informs the user before attempting to connect.
- **Happ-Compatible URI / Code**: Standard wrapped URIs (`socks5://`, `http://`, `https://`, `ss://`) are parsed into their native protocols. Proprietary Happ/Xray schemes (`happ://`, `vless://`, `vmess://`, `trojan://`) are explicitly rejected with a clear notice requesting official protocol specifications or an Xray/sing-box core AAR rather than pretending to connect.

---

## 3. Security & Leak Prevention

- **Encrypted Storage:** All profiles, private keys, and proxy passwords are stored in `EncryptedSharedPreferences` backed by an `AES256_GCM` key in the **Android Keystore** (`SecureProfileRepository.java`). Cloud backup and device transfer of the encrypted preference file are disabled in `data_extraction_rules.xml`.
- **Log Redaction:** `NexoraLogger` strips `PrivateKey`, `PresharedKey`, `Password`, `Secret`, and `ss://` credential payloads prior to writing to the UI log buffer.
- **Kill Switch / Lockdown:** Android restricts third-party apps from toggling system-level Lockdown programmatically; NEXORA provides direct deep-link integration to `Settings.ACTION_VPN_SETTINGS` so users can enable **Always-on VPN** and **Block connections without VPN** on Samsung One UI and Android 16/17.

---

## 4. Build Instructions (Android Studio)

1. Extract `NEXORA_VPN_V1.0.zip`.
2. Open the `NEXORA_VPN_V1.0` directory in **Android Studio Ladybug (2024.2) or newer** with **JDK 17**.
3. Allow Gradle 8.9 to sync dependencies from Google Maven, Maven Central, and JitPack.
4. Connect a Samsung Galaxy A07 (or Android 16/17 device/emulator) with USB Debugging enabled, or build an APK via **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
