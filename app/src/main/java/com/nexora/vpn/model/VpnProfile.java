package com.nexora.vpn.model;

import java.util.UUID;

public class VpnProfile {
    private String id;
    private String name;
    private ProtocolType protocol;
    private String serverHost;
    private int serverPort;
    private String username;
    private String password;
    private String rawConfig;
    private String cipherMethod;
    private String supportNotice;
    private long createdAt;

    public VpnProfile() {
        this.id = UUID.randomUUID().toString();
        this.createdAt = System.currentTimeMillis();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public ProtocolType getProtocol() { return protocol; }
    public void setProtocol(ProtocolType protocol) { this.protocol = protocol; }

    public String getServerHost() { return serverHost; }
    public void setServerHost(String serverHost) { this.serverHost = serverHost; }

    public int getServerPort() { return serverPort; }
    public void setServerPort(int serverPort) { this.serverPort = serverPort; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getRawConfig() { return rawConfig; }
    public void setRawConfig(String rawConfig) { this.rawConfig = rawConfig; }

    public String getCipherMethod() { return cipherMethod; }
    public void setCipherMethod(String cipherMethod) { this.cipherMethod = cipherMethod; }

    public String getSupportNotice() { return supportNotice; }
    public void setSupportNotice(String supportNotice) { this.supportNotice = supportNotice; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
