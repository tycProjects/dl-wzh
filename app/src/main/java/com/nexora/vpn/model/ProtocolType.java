package com.nexora.vpn.model;

public enum ProtocolType {
    WIREGUARD("WireGuard"),
    OPENVPN("OpenVPN"),
    SOCKS5("SOCKS5 Proxy"),
    HTTP_CONNECT("HTTP/HTTPS CONNECT"),
    SHADOWSOCKS("Shadowsocks (ss://)"),
    HAPP_URI("Happ URI");

    private final String displayName;

    ProtocolType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
