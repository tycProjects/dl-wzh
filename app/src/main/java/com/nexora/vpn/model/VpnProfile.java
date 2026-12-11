package com.nexora.vpn.model;

import java.util.UUID;

public class VpnProfile {
    private String id;
    private String name;
    private ProtocolType protocol;
    private String host;
    private int port;
    private String username;
    private String password;
    private String rawConfig; // Full .ovpn, WireGuard .conf, or parsed URI payload
    private String extraMetadata; // e.g. encryption cipher or warning flags
    private boolean supportedForTunnel;
    private String unsupportedReason;

    public VpnProfile() {
        this.id = UUID.randomUUID().toString();
        this.supportedForTunnel = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public ProtocolType getProtocol() { return protocol; }
    public void setProtocol(ProtocolType protocol) { this.protocol = protocol; }

    public String getHost() { return host; }
    public void setHost(String host) { this.host = host; }

    public int getPort() { return port; }
    public void setPort(int port) { this.port = port; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getRawConfig() { return rawConfig; }
    public void setRawConfig(String rawConfig) { this.rawConfig = rawConfig; }

    public String getExtraMetadata() { return extraMetadata; }
    public void setExtraMetadata(String extraMetadata) { this.extraMetadata = extraMetadata; }

    public boolean isSupportedForTunnel() { return supportedForTunnel; }
    public void setSupportedForTunnel(boolean supportedForTunnel) { this.supportedForTunnel = supportedForTunnel; }

    public String getUnsupportedReason() { return unsupportedReason; }
    public void setUnsupportedReason(String unsupportedReason) { this.unsupportedReason = unsupportedReason; }
}
