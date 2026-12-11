package com.nexora.vpn.parser;

import android.net.Uri;
import android.util.Base64;
import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.VpnProfile;
import com.wireguard.config.Config;
import java.io.BufferedReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Strict protocol-compliant parser and validator for:
 * 1. WireGuard (.conf) via official com.wireguard.config.Config
 * 2. OpenVPN (.ovpn)
 * 3. Shadowsocks (ss:// SIP002 & Legacy Base64)
 * 4. Happ-compatible configuration URIs (honest validation of wrapped schemes)
 * 5. Manual SOCKS5 & HTTP/HTTPS CONNECT
 */
public final class ConfigurationParser {

    private ConfigurationParser() {}

    public static VpnProfile parseWireGuard(String name, String rawConf) throws Exception {
        if (rawConf == null || rawConf.trim().isEmpty()) {
            throw new IllegalArgumentException("WireGuard configuration is empty.");
        }
        // Validate using official WireGuard Config parser
        Config wgConfig = Config.parse(new BufferedReader(new StringReader(rawConf)));
        if (wgConfig.getPeers().isEmpty()) {
            throw new IllegalArgumentException("WireGuard config must contain at least one [Peer].");
        }
        String endpoint = wgConfig.getPeers().get(0).getEndpoint()
                .map(Object::toString)
                .orElseThrow(() -> new IllegalArgumentException("WireGuard [Peer] missing Endpoint."));

        String host = endpoint;
        int port = 51820;
        int lastColon = endpoint.lastIndexOf(':');
        if (lastColon > 0) {
            host = endpoint.substring(0, lastColon).replace("[", "").replace("]", "");
            port = Integer.parseInt(endpoint.substring(lastColon + 1));
        }

        VpnProfile profile = new VpnProfile();
        profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : "WireGuard (" + host + ")");
        profile.setProtocol(ProtocolType.WIREGUARD);
        profile.setHost(host);
        profile.setPort(port);
        profile.setRawConfig(rawConf);
        profile.setSupportedForTunnel(true);
        return profile;
    }

    public static VpnProfile parseOpenVpn(String name, String ovpnContent) throws Exception {
        if (ovpnContent == null || ovpnContent.trim().isEmpty()) {
            throw new IllegalArgumentException("OpenVPN (.ovpn) file is empty.");
        }
        boolean hasClient = false;
        String remoteHost = null;
        int remotePort = 1194;
        String proto = "udp";

        String[] lines = ovpnContent.split("\r?\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) continue;

            if (trimmed.equals("client") || trimmed.startsWith("tls-client")) {
                hasClient = true;
            } else if (trimmed.startsWith("proto ")) {
                String[] parts = trimmed.split("\s+");
                if (parts.length >= 2) proto = parts[1].toLowerCase(Locale.US);
            } else if (trimmed.startsWith("remote ") && remoteHost == null) {
                String[] parts = trimmed.split("\s+");
                if (parts.length >= 2) {
                    remoteHost = parts[1];
                }
                if (parts.length >= 3) {
                    remotePort = Integer.parseInt(parts[2]);
                }
                if (parts.length >= 4) {
                    proto = parts[3].toLowerCase(Locale.US);
                }
            }
        }

        if (remoteHost == null || remoteHost.isEmpty()) {
            throw new IllegalArgumentException("Invalid .ovpn file: missing 'remote <host> <port>' directive.");
        }
        if (!hasClient) {
            throw new IllegalArgumentException("Invalid .ovpn file: missing 'client' or 'tls-client' directive.");
        }

        VpnProfile profile = new VpnProfile();
        profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : "OpenVPN (" + remoteHost + ")");
        profile.setProtocol(ProtocolType.OPENVPN);
        profile.setHost(remoteHost);
        profile.setPort(remotePort);
        profile.setExtraMetadata("proto=" + proto);
        profile.setRawConfig(ovpnContent);
        profile.setSupportedForTunnel(true);
        return profile;
    }

    /**
     * Parses SIP002 (ss://base64(method:password)@host:port#tag) or Legacy Base64 ss:// URIs.
     * Note: NEXORA V1.0 parses and stores ss:// profiles accurately, and explicitly notifies
     * the user that Shadowsocks AEAD cipher engine is not bundled in V1.0 unless paired with a local SOCKS5 plugin.
     */
    public static VpnProfile parseShadowsocksUri(String rawUri) throws Exception {
        if (rawUri == null || !rawUri.trim().startsWith("ss://")) {
            throw new IllegalArgumentException("Shadowsocks URI must start with 'ss://'.");
        }
        String working = rawUri.trim().substring(5);
        String tag = null;
        int hashIdx = working.indexOf('#');
        if (hashIdx >= 0) {
            tag = Uri.decode(working.substring(hashIdx + 1));
            working = working.substring(0, hashIdx);
        }

        // Strip query plugin params if present
        int qIdx = working.indexOf('?');
        String pluginParams = null;
        if (qIdx >= 0) {
            pluginParams = working.substring(qIdx + 1);
            working = working.substring(0, qIdx);
        }

        String method;
        String password;
        String host;
        int port;

        int atIdx = working.lastIndexOf('@');
        if (atIdx > 0) {
            // SIP002 format: base64(method:password)@host:port
            String userInfoB64 = working.substring(0, atIdx);
            String hostPort = working.substring(atIdx + 1);
            String decodedUserInfo = decodeBase64Flexible(userInfoB64);
            int colonUser = decodedUserInfo.indexOf(':');
            if (colonUser <= 0) {
                throw new IllegalArgumentException("Malformed SIP002 userinfo in ss:// URI.");
            }
            method = decodedUserInfo.substring(0, colonUser);
            password = decodedUserInfo.substring(colonUser + 1);

            int colonHost = hostPort.lastIndexOf(':');
            if (colonHost <= 0) {
                throw new IllegalArgumentException("Missing port in ss:// host:port.");
            }
            host = hostPort.substring(0, colonHost).replace("[", "").replace("]", "");
            port = Integer.parseInt(hostPort.substring(colonHost + 1));
        } else {
            // Legacy Base64 format: base64(method:password@host:port)
            String decodedAll = decodeBase64Flexible(working);
            Pattern p = Pattern.compile("^([^:]+):(.+)@((\\[[^\\]]+\\])|[^:]+):(\\d+)$");
            Matcher m = p.matcher(decodedAll);
            if (!m.matches()) {
                throw new IllegalArgumentException("Malformed Legacy Base64 ss:// URI.");
            }
            method = m.group(1);
            password = m.group(2);
            host = m.group(3).replace("[", "").replace("]", "");
            port = Integer.parseInt(m.group(4));
        }

        validateHostPort(host, port);

        VpnProfile profile = new VpnProfile();
        profile.setName(tag != null && !tag.isEmpty() ? tag : "SS (" + host + ")");
        profile.setProtocol(ProtocolType.SHADOWSOCKS);
        profile.setHost(host);
        profile.setPort(port);
        profile.setUsername(method);
        profile.setPassword(password);
        profile.setRawConfig(rawUri.trim());
        profile.setExtraMetadata("cipher=" + method + (pluginParams != null ? ";plugin=" + pluginParams : ""));
        // Honest capability disclosure: V1.0 includes native SOCKS5, HTTP CONNECT, WireGuard, and OpenVPN.
        profile.setSupportedForTunnel(false);
        profile.setUnsupportedReason("Shadowsocks URI parsed & saved. Native AEAD Shadowsocks cipher core is not bundled in V1.0 (requires external ss-local SOCKS5 bridge).");
        return profile;
    }

    /**
     * Parses Happ-compatible URI/code imports.
     * Happ clients typically import standard URIs (ss://, socks5://, wg://, happ://).
     * Unsupported proprietary protocols (e.g. VLESS/VMess/Trojan/Hysteria2 inside happ://) are explicitly flagged
     * without guessing or faking connections.
     */
    public static VpnProfile parseHappUri(String rawInput) throws Exception {
        if (rawInput == null || rawInput.trim().isEmpty()) {
            throw new IllegalArgumentException("Happ configuration URI/code is empty.");
        }
        String trimmed = rawInput.trim();

        if (trimmed.startsWith("ss://")) {
            VpnProfile ss = parseShadowsocksUri(trimmed);
            ss.setName("[Happ] " + ss.getName());
            return ss;
        }

        if (trimmed.startsWith("socks5://") || trimmed.startsWith("socks://")) {
            Uri uri = Uri.parse(trimmed);
            String host = uri.getHost();
            int port = uri.getPort();
            validateHostPort(host, port);
            String userInfo = uri.getUserInfo();
            String user = null;
            String pass = null;
            if (userInfo != null && userInfo.contains(":")) {
                int idx = userInfo.indexOf(':');
                user = Uri.decode(userInfo.substring(0, idx));
                pass = Uri.decode(userInfo.substring(idx + 1));
            }
            String tag = uri.getFragment() != null ? Uri.decode(uri.getFragment()) : "Happ SOCKS5 (" + host + ")";
            return createManualSocks5(tag, host, port, user, pass);
        }

        if (trimmed.startsWith("happ://")) {
            // Inspect happ:// payload honestly
            String payload = trimmed.substring(7);
            String decoded = payload;
            try {
                decoded = decodeBase64Flexible(payload);
            } catch (Exception ignored) {}

            if (decoded.startsWith("socks5://") || decoded.startsWith("ss://")) {
                return parseHappUri(decoded);
            }

            // Proprietary Happ subscription or Xray/VLESS/VMess/Trojan scheme detected
            VpnProfile unsupported = new VpnProfile();
            unsupported.setName("Happ Proprietary Link");
            unsupported.setProtocol(ProtocolType.HAPP_URI);
            unsupported.setHost("happ-link");
            unsupported.setPort(0);
            unsupported.setRawConfig(trimmed);
            unsupported.setSupportedForTunnel(false);
            unsupported.setUnsupportedReason(
                    "Unsupported Happ-specific proprietary format detected (e.g., happ:// subscription or VLESS/VMess/Trojan payload). " +
                    "Please provide the official protocol specification or an Xray/sing-box core integration to enable tunneling."
            );
            return unsupported;
        }

        throw new IllegalArgumentException(
                "Unrecognized Happ URI format. Supported prefixes: happ://, socks5://, ss://. " +
                "For proprietary Happ subscription formats, please supply the protocol specification."
        );
    }

    public static VpnProfile createManualSocks5(String name, String host, int port, String user, String pass) {
        validateHostPort(host, port);
        VpnProfile profile = new VpnProfile();
        profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : "SOCKS5 (" + host + ")");
        profile.setProtocol(ProtocolType.SOCKS5);
        profile.setHost(host.trim());
        profile.setPort(port);
        profile.setUsername(user != null ? user.trim() : "");
        profile.setPassword(pass != null ? pass : "");
        profile.setSupportedForTunnel(true);
        return profile;
    }

    public static VpnProfile createManualHttpProxy(String name, String host, int port, String user, String pass) {
        validateHostPort(host, port);
        VpnProfile profile = new VpnProfile();
        profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : "HTTP Proxy (" + host + ")");
        profile.setProtocol(ProtocolType.HTTP_CONNECT);
        profile.setHost(host.trim());
        profile.setPort(port);
        profile.setUsername(user != null ? user.trim() : "");
        profile.setPassword(pass != null ? pass : "");
        profile.setSupportedForTunnel(true);
        return profile;
    }

    private static void validateHostPort(String host, int port) {
        if (host == null || host.trim().isEmpty()) {
            throw new IllegalArgumentException("Server host/IP cannot be empty.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 1 and 65535.");
        }
    }

    private static String decodeBase64Flexible(String input) {
        String padded = input.replace('-', '+').replace('_', '/');
        int mod = padded.length() % 4;
        if (mod > 0) {
            padded += "====".substring(mod);
        }
        byte[] decoded = Base64.decode(padded, Base64.DEFAULT);
        return new String(decoded, StandardCharsets.UTF_8);
    }
}
