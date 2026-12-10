package com.nexora.vpn.parser;

import android.net.Uri;
import android.util.Base64;

import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.VpnProfile;
import com.wireguard.config.Config;

import java.io.BufferedReader;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

public class ConfigurationParser {

    public static class ParseException extends Exception {
        public ParseException(String message) {
            super(message);
        }
    }

    /**
     * Parses and validates an official WireGuard .conf file using com.wireguard.config.Config.parse().
     */
    public static VpnProfile parseWireGuard(String name, String rawConf) throws ParseException {
        if (rawConf == null || rawConf.trim().isEmpty()) {
            throw new ParseException("WireGuard configuration is empty.");
        }
        try {
            Config wgConfig = Config.parse(new BufferedReader(new StringReader(rawConf)));
            if (wgConfig.getPeers().isEmpty()) {
                throw new ParseException("WireGuard config must include at least one [Peer] section.");
            }
            String host = "0.0.0.0";
            int port = 51820;
            if (wgConfig.getPeers().get(0).getEndpoint().isPresent()) {
                host = wgConfig.getPeers().get(0).getEndpoint().get().getHost();
                port = wgConfig.getPeers().get(0).getEndpoint().get().getPort();
            }
            VpnProfile profile = new VpnProfile();
            profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : "WireGuard-" + host);
            profile.setProtocol(ProtocolType.WIREGUARD);
            profile.setServerHost(host);
            profile.setServerPort(port);
            profile.setRawConfig(rawConf);
            return profile;
        } catch (Exception e) {
            throw new ParseException("Invalid WireGuard configuration: " + e.getMessage());
        }
    }

    /**
     * Parses and validates an OpenVPN (.ovpn) configuration according to OpenVPN directive syntax.
     */
    public static VpnProfile parseOpenVpn(String name, String rawOvpn, String username, String password) throws ParseException {
        if (rawOvpn == null || rawOvpn.trim().isEmpty()) {
            throw new ParseException("OpenVPN (.ovpn) content is empty.");
        }
        String host = null;
        int port = 1194;
        boolean hasClientOrTls = false;

        for (String line : rawOvpn.split("\r?\n")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith(";")) continue;
            if (trimmed.equals("client") || trimmed.startsWith("tls-client") || trimmed.startsWith("secret")) {
                hasClientOrTls = true;
            }
            if (trimmed.startsWith("remote ")) {
                String[] parts = trimmed.split("\s+");
                if (parts.length >= 2) {
                    host = parts[1];
                }
                if (parts.length >= 3) {
                    try {
                        port = Integer.parseInt(parts[2]);
                    } catch (NumberFormatException ignored) {}
                }
            } else if (trimmed.startsWith("port ")) {
                String[] parts = trimmed.split("\s+");
                if (parts.length >= 2) {
                    try {
                        port = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        if (host == null || host.isEmpty()) {
            throw new ParseException("OpenVPN profile missing required 'remote <host> [port]' directive.");
        }
        if (!hasClientOrTls) {
            throw new ParseException("OpenVPN profile missing 'client' or 'tls-client' directive.");
        }

        VpnProfile profile = new VpnProfile();
        profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : "OpenVPN-" + host);
        profile.setProtocol(ProtocolType.OPENVPN);
        profile.setServerHost(host);
        profile.setServerPort(port);
        profile.setUsername(username);
        profile.setPassword(password);
        profile.setRawConfig(rawOvpn);
        return profile;
    }

    /**
     * Validates a manual SOCKS5 (RFC 1928) or HTTP CONNECT (RFC 9110) proxy endpoint.
     */
    public static VpnProfile createManualProxy(
            String name,
            ProtocolType protocol,
            String host,
            int port,
            String username,
            String password
    ) throws ParseException {
        if (protocol != ProtocolType.SOCKS5 && protocol != ProtocolType.HTTP_CONNECT) {
            throw new ParseException("Unsupported manual proxy protocol.");
        }
        if (host == null || host.trim().isEmpty()) {
            throw new ParseException("Proxy host cannot be empty.");
        }
        if (port < 1 || port > 65535) {
            throw new ParseException("Port must be between 1 and 65535.");
        }
        VpnProfile profile = new VpnProfile();
        profile.setName(name != null && !name.trim().isEmpty() ? name.trim() : protocol.getDisplayName() + "-" + host.trim());
        profile.setProtocol(protocol);
        profile.setServerHost(host.trim());
        profile.setServerPort(port);
        profile.setUsername(username != null ? username.trim() : "");
        profile.setPassword(password != null ? password : "");
        return profile;
    }

    /**
     * Parses SIP002 / Legacy Shadowsocks URI (ss://method:password@host:port#tag).
     * Stores validated metadata and explicitly documents runtime engine requirements.
     */
    public static VpnProfile parseShadowsocksUri(String ssUri) throws ParseException {
        if (ssUri == null || !ssUri.trim().startsWith("ss://")) {
            throw new ParseException("Shadowsocks URI must start with 'ss://'.");
        }
        try {
            String trimmed = ssUri.trim();
            String tag = null;
            int hashIdx = trimmed.indexOf('#');
            if (hashIdx != -1) {
                tag = URLDecoder.decode(trimmed.substring(hashIdx + 1), StandardCharsets.UTF_8.name());
                trimmed = trimmed.substring(0, hashIdx);
            }

            String withoutScheme = trimmed.substring(5);
            String userInfo;
            String hostPort;

            if (withoutScheme.contains("@")) {
                // SIP002 format: ss://BASE64(method:password)@host:port
                int atIdx = withoutScheme.lastIndexOf('@');
                String encodedUserInfo = withoutScheme.substring(0, atIdx);
                hostPort = withoutScheme.substring(atIdx + 1);
                byte[] decoded = Base64.decode(encodedUserInfo, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
                userInfo = new String(decoded, StandardCharsets.UTF_8);
            } else {
                // Legacy format: ss://BASE64(method:password@host:port)
                byte[] decoded = Base64.decode(withoutScheme, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
                String full = new String(decoded, StandardCharsets.UTF_8);
                int atIdx = full.lastIndexOf('@');
                if (atIdx == -1) throw new ParseException("Missing '@' separator in decoded Shadowsocks URI.");
                userInfo = full.substring(0, atIdx);
                hostPort = full.substring(atIdx + 1);
            }

            int colonMethod = userInfo.indexOf(':');
            if (colonMethod <= 0) throw new ParseException("Invalid method:password in Shadowsocks URI.");
            String method = userInfo.substring(0, colonMethod);
            String password = userInfo.substring(colonMethod + 1);

            Uri parsedAuthority = Uri.parse("http://" + hostPort);
            String host = parsedAuthority.getHost();
            int port = parsedAuthority.getPort();
            if (host == null || port <= 0) {
                throw new ParseException("Invalid host or port in Shadowsocks URI.");
            }

            VpnProfile profile = new VpnProfile();
            profile.setName(tag != null && !tag.isEmpty() ? tag : "SS-" + host);
            profile.setProtocol(ProtocolType.SHADOWSOCKS_URI);
            profile.setServerHost(host);
            profile.setServerPort(port);
            profile.setCipherMethod(method);
            profile.setPassword(password);
            profile.setRawConfig(ssUri.trim());
            profile.setSupportNotice("Parsed per SIP002 (" + method + "). Native AEAD crypto runtime (shadowsocks-rust / go-shadowsocks2 JNI) is required before tunneling.");
            return profile;
        } catch (ParseException pe) {
            throw pe;
        } catch (Exception e) {
            throw new ParseException("Malformed Shadowsocks (ss://) URI: " + e.getMessage());
        }
    }

    /**
     * Parses Happ-compatible URIs.
     * Supports standard wrapped schemes (socks5://, http://, https://, ss://) and explicitly flags
     * proprietary Happ schemes (happ://, vless://, vmess://, trojan://) without pretending they work.
     */
    public static VpnProfile parseHappUri(String rawInput) throws ParseException {
        if (rawInput == null || rawInput.trim().isEmpty()) {
            throw new ParseException("Happ URI/code cannot be empty.");
        }
        String trimmed = rawInput.trim();
        if (trimmed.startsWith("ss://")) {
            return parseShadowsocksUri(trimmed);
        }
        if (trimmed.startsWith("socks5://") || trimmed.startsWith("socks://")) {
            Uri uri = Uri.parse(trimmed);
            if (uri.getHost() == null || uri.getPort() <= 0) {
                throw new ParseException("Invalid SOCKS5 URI host/port.");
            }
            String user = "";
            String pass = "";
            if (uri.getUserInfo() != null && uri.getUserInfo().contains(":")) {
                String[] parts = uri.getUserInfo().split(":", 2);
                user = parts[0];
                pass = parts[1];
            }
            String name = uri.getFragment() != null ? uri.getFragment() : "Happ-SOCKS5-" + uri.getHost();
            return createManualProxy(name, ProtocolType.SOCKS5, uri.getHost(), uri.getPort(), user, pass);
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            Uri uri = Uri.parse(trimmed);
            if (uri.getHost() == null || uri.getPort() <= 0) {
                throw new ParseException("Invalid HTTP CONNECT URI host/port.");
            }
            String user = "";
            String pass = "";
            if (uri.getUserInfo() != null && uri.getUserInfo().contains(":")) {
                String[] parts = uri.getUserInfo().split(":", 2);
                user = parts[0];
                pass = parts[1];
            }
            String name = uri.getFragment() != null ? uri.getFragment() : "Happ-HTTP-" + uri.getHost();
            return createManualProxy(name, ProtocolType.HTTP_CONNECT, uri.getHost(), uri.getPort(), user, pass);
        }

        if (trimmed.startsWith("happ://") || trimmed.startsWith("vless://") || trimmed.startsWith("vmess://") || trimmed.startsWith("trojan://")) {
            String scheme = trimmed.substring(0, trimmed.indexOf("://"));
            throw new ParseException(
                    "Unsupported proprietary/Xray scheme '" + scheme + "://'. " +
                    "NEXORA VPN V1.0 does not emulate unverified protocols. " +
                    "Provide official protocol specification documentation or integrate libXray/sing-box core AAR."
            );
        }

        throw new ParseException("Unrecognized Happ URI format. Expected socks5://, http://, or ss://.");
    }

    public static String exportProfile(VpnProfile profile) {
        switch (profile.getProtocol()) {
            case WIREGUARD:
            case OPENVPN:
            case SHADOWSOCKS_URI:
                return profile.getRawConfig() != null ? profile.getRawConfig() : "";
            case SOCKS5:
                return "socks5://" + profile.getServerHost() + ":" + profile.getServerPort() + "#" + Uri.encode(profile.getName());
            case HTTP_CONNECT:
                return "http://" + profile.getServerHost() + ":" + profile.getServerPort() + "#" + Uri.encode(profile.getName());
            default:
                return "";
        }
    }
}
