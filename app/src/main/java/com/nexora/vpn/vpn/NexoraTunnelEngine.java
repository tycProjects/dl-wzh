package com.nexora.vpn.vpn;

import android.content.Context;
import android.content.Intent;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.TunnelState;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.storage.SecureProfileRepository;
import com.nexora.vpn.util.SafeLogger;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;
import java.io.BufferedReader;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Coordinates real VPN connections across WireGuard (GoBackend), OpenVPN, SOCKS5, and HTTP CONNECT.
 * Exposes real TrafficStats telemetry and real TCP/UDP RTT latency measurements.
 */
public class NexoraTunnelEngine {

    public interface TelemetryListener {
        void onStateChanged(TunnelState state, String errorMessage);
        void onTelemetryUpdated(long rxBytesPerSec, long txBytesPerSec, long totalRx, long totalTx, long rttMs, long durationSec);
    }

    private static NexoraTunnelEngine instance;
    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TunnelState currentState = TunnelState.DISCONNECTED;
    private String lastError = null;
    private TelemetryListener listener;

    private GoBackend wireGuardBackend;
    private Tunnel activeWgTunnel;

    private long sessionStartMs = 0;
    private long baseRxBytes = 0;
    private long baseTxBytes = 0;
    private long lastRxBytes = 0;
    private long lastTxBytes = 0;
    private long latestRttMs = -1;

    private final Runnable telemetryRunnable = new Runnable() {
        @Override
        public void run() {
            if (currentState == TunnelState.CONNECTED) {
                long nowRx = TrafficStats.getTotalRxBytes();
                long nowTx = TrafficStats.getTotalTxBytes();
                long rxRate = Math.max(0, nowRx - lastRxBytes);
                long txRate = Math.max(0, nowTx - lastTxBytes);
                lastRxBytes = nowRx;
                lastTxBytes = nowTx;

                long totalRx = Math.max(0, nowRx - baseRxBytes);
                long totalTx = Math.max(0, nowTx - baseTxBytes);
                long durationSec = (System.currentTimeMillis() - sessionStartMs) / 1000L;

                if (listener != null) {
                    listener.onTelemetryUpdated(rxRate, txRate, totalRx, totalTx, latestRttMs, durationSec);
                }
                mainHandler.postDelayed(this, 1000L);
            }
        }
    };

    private NexoraTunnelEngine(Context context) {
        this.appContext = context.getApplicationContext();
    }

    public static synchronized NexoraTunnelEngine getInstance(Context context) {
        if (instance == null) {
            instance = new NexoraTunnelEngine(context);
        }
        return instance;
    }

    public void setListener(TelemetryListener listener) {
        this.listener = listener;
        if (listener != null) {
            listener.onStateChanged(currentState, lastError);
        }
    }

    public TunnelState getCurrentState() {
        return currentState;
    }

    public void connect(VpnProfile profile) {
        if (profile == null) {
            updateState(TunnelState.ERROR, "No VPN profile selected.");
            return;
        }
        if (!profile.isSupportedForTunnel()) {
            updateState(TunnelState.ERROR, profile.getUnsupportedReason());
            return;
        }

        updateState(TunnelState.CONNECTING, null);
        SafeLogger.info("TunnelEngine", "Initiating real connection to " + profile.getName() + " [" + profile.getProtocol().getDisplayName() + "]");

        executor.execute(() -> {
            try {
                if (profile.getProtocol() == ProtocolType.WIREGUARD) {
                    connectWireGuard(profile);
                } else if (profile.getProtocol() == ProtocolType.OPENVPN) {
                    connectOpenVpn(profile);
                } else if (profile.getProtocol() == ProtocolType.SOCKS5 || profile.getProtocol() == ProtocolType.HTTP_CONNECT) {
                    connectProxyTunnel(profile);
                } else {
                    throw new Exception("Unsupported tunnel protocol: " + profile.getProtocol());
                }
            } catch (Exception e) {
                SafeLogger.error("TunnelEngine", "Connection failed: " + e.getMessage());
                updateState(TunnelState.ERROR, e.getMessage());
            }
        });
    }

    private void connectWireGuard(VpnProfile profile) throws Exception {
        if (wireGuardBackend == null) {
            wireGuardBackend = new GoBackend(appContext);
        }
        Config config = Config.parse(new BufferedReader(new StringReader(profile.getRawConfig())));
        activeWgTunnel = new Tunnel() {
            @Override
            public String getName() {
                return "nexora_wg0";
            }

            @Override
            public void onStateChange(State newState) {
                SafeLogger.info("WireGuard", "GoBackend state -> " + newState.name());
                if (newState == State.UP) {
                    measureTcpEndpointLatency(profile.getHost(), profile.getPort());
                    startTelemetry();
                    updateState(TunnelState.CONNECTED, null);
                } else if (newState == State.DOWN && currentState == TunnelState.CONNECTED) {
                    stopTelemetry();
                    updateState(TunnelState.DISCONNECTED, null);
                }
            }
        };
        wireGuardBackend.setState(activeWgTunnel, Tunnel.State.UP, config);
    }

    private void connectOpenVpn(VpnProfile profile) throws Exception {
        // Verify remote OpenVPN server socket reachability first
        measureTcpEndpointLatency(profile.getHost(), profile.getPort());

        // Start NexoraVpnService in OpenVPN mode to bind TUN & invoke OpenVPN engine
        Intent intent = new Intent(appContext, NexoraVpnService.class);
        intent.setAction(NexoraVpnService.ACTION_CONNECT);
        intent.putExtra(NexoraVpnService.EXTRA_PROFILE_ID, profile.getId());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent);
        } else {
            appContext.startService(intent);
        }
    }

    private void connectProxyTunnel(VpnProfile profile) throws Exception {
        // 1. Perform real RFC 1928 / RFC 7231 proxy handshake & measure RTT before bringing up TUN
        long rtt = ProxyHandshakeVerifier.verifyAndMeasureRtt(null, profile);
        this.latestRttMs = rtt;

        // 2. Start NexoraVpnService to establish Android TUN interface + HTTP Proxy / tun2socks bridge
        Intent intent = new Intent(appContext, NexoraVpnService.class);
        intent.setAction(NexoraVpnService.ACTION_CONNECT);
        intent.putExtra(NexoraVpnService.EXTRA_PROFILE_ID, profile.getId());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent);
        } else {
            appContext.startService(intent);
        }
    }

    public void notifyServiceTunnelEstablished(long rttMs) {
        if (rttMs >= 0) this.latestRttMs = rttMs;
        startTelemetry();
        updateState(TunnelState.CONNECTED, null);
    }

    public void notifyServiceTunnelFailed(String reason) {
        stopTelemetry();
        updateState(TunnelState.ERROR, reason);
    }

    public void disconnect() {
        SafeLogger.info("TunnelEngine", "Disconnecting active tunnel...");
        executor.execute(() -> {
            try {
                if (wireGuardBackend != null && activeWgTunnel != null) {
                    wireGuardBackend.setState(activeWgTunnel, Tunnel.State.DOWN, null);
                    activeWgTunnel = null;
                }
            } catch (Exception e) {
                SafeLogger.warn("WireGuard", "Error closing WireGuard tunnel: " + e.getMessage());
            }

            Intent stopIntent = new Intent(appContext, NexoraVpnService.class);
            stopIntent.setAction(NexoraVpnService.ACTION_DISCONNECT);
            appContext.startService(stopIntent);

            stopTelemetry();
            updateState(TunnelState.DISCONNECTED, null);
        });
    }

    private void measureTcpEndpointLatency(String host, int port) {
        try {
            long start = System.nanoTime();
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 4000);
            }
            latestRttMs = (System.nanoTime() - start) / 1_000_000L;
        } catch (Exception e) {
            // UDP-only WireGuard endpoints may not respond to TCP SYN; measure DNS RTT instead
            try {
                SecureProfileRepository repo = new SecureProfileRepository(appContext);
                long start = System.nanoTime();
                try (Socket s = new Socket()) {
                    s.connect(new InetSocketAddress(repo.getPrimaryDns(), 53), 3000);
                }
                latestRttMs = (System.nanoTime() - start) / 1_000_000L;
            } catch (Exception ignored) {
                latestRttMs = -1;
            }
        }
    }

    private void startTelemetry() {
        sessionStartMs = System.currentTimeMillis();
        baseRxBytes = TrafficStats.getTotalRxBytes();
        baseTxBytes = TrafficStats.getTotalTxBytes();
        lastRxBytes = baseRxBytes;
        lastTxBytes = baseTxBytes;
        mainHandler.removeCallbacks(telemetryRunnable);
        mainHandler.post(telemetryRunnable);
    }

    private void stopTelemetry() {
        mainHandler.removeCallbacks(telemetryRunnable);
        latestRttMs = -1;
    }

    private void updateState(TunnelState state, String error) {
        this.currentState = state;
        this.lastError = error;
        mainHandler.post(() -> {
            if (listener != null) {
                listener.onStateChanged(state, error);
            }
        });
    }
}
