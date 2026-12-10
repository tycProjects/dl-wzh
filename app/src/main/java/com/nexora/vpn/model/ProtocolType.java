package com.nexora.vpn.model;

public enum ProtocolType {
    WIREGUARD("WireGuard", true),
    OPENVPN("OpenVPN", true),
    SOCKS5("SOCKS5 Proxy", true),
    HTTP_CONNECT("HTTP CONNECT", true),
    SHADOWSOCKS_URI("Shadowsocks (ss://)", false),
    HAPP_URI("Happ URI", false);

    private final String displayName;
    private final boolean tunnelExecutionSupported;

    ProtocolType(String displayName, boolean tunnelExecutionSupported) {
        this.displayName = displayName;
        this.tunnelExecutionSupported = tunnelExecutionSupported;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isTunnelExecutionSupported() {
        return tunnelExecutionSupported;
    }
}
