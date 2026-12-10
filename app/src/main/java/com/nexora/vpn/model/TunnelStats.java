package com.nexora.vpn.model;

public class TunnelStats {
    public final long rxBytes;
    public final long txBytes;
    public final long rxBytesPerSec;
    public final long txBytesPerSec;
    public final long latencyMs;
    public final long connectedDurationSec;

    public TunnelStats(long rxBytes, long txBytes, long rxBytesPerSec, long txBytesPerSec, long latencyMs, long connectedDurationSec) {
        this.rxBytes = rxBytes;
        this.txBytes = txBytes;
        this.rxBytesPerSec = rxBytesPerSec;
        this.txBytesPerSec = txBytesPerSec;
        this.latencyMs = latencyMs;
        this.connectedDurationSec = connectedDurationSec;
    }

    public static TunnelStats empty() {
        return new TunnelStats(0, 0, 0, 0, -1, 0);
    }
}
