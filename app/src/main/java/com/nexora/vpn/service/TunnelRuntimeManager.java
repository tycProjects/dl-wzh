package com.nexora.vpn.service;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.TrafficStats;
import android.os.Process;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.TunnelState;
import com.nexora.vpn.model.TunnelStats;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.storage.SecureProfileRepository;
import com.nexora.vpn.util.NexoraLogger;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Statistics;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;

import java.io.BufferedReader;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import de.blinkt.openvpn.core.OpenVPNService;
import de.blinkt.openvpn.core.ProfileManager;
import de.blinkt.openvpn.core.VPNLaunchHelper;
import de.blinkt.openvpn.VpnProfile as BlinktVpnProfile;
import de.blinkt.openvpn.core.ConfigParser;

public class TunnelRuntimeManager {
    private static final MutableLiveData<TunnelState> stateLiveData = new MutableLiveData<>(TunnelState.DISCONNECTED);
    private static final MutableLiveData<TunnelStats> statsLiveData = new MutableLiveData<>(TunnelStats.empty());
    private static final MutableLiveData<String> lastErrorLiveData = new MutableLiveData<>(null);

    private static GoBackend wireGuardBackend;
    private static NexoraWgTunnel activeWgTunnel;
    private static ScheduledExecutorService telemetryScheduler;
    private static long connectedAtEpochMs = 0L;
    private static long prevRx = 0L;
    private static long prevTx = 0L;
    private static boolean userInitiatedDisconnect = false;
    private static ConnectivityManager.NetworkCallback networkCallback;

    public static LiveData<TunnelState> getState() { return stateLiveData; }
    public static LiveData<TunnelStats> getStats() { return statsLiveData; }
    public static LiveData<String> getLastError() { return lastErrorLiveData; }

    public static synchronized void connect(Context appContext, VpnProfile profile) {
        if (profile == null) {
            reportError("Select or import a configuration profile first.");
            return;
        }
        if (!profile.getProtocol().isTunnelExecutionSupported()) {
            reportError(profile.getSupportNotice() != null
                    ? profile.getSupportNotice()
                    : "Protocol '" + profile.getProtocol().getDisplayName() + "' requires an external core module.");
            return;
        }

        userInitiatedDisconnect = false;
        lastErrorLiveData.postValue(null);
        stateLiveData.postValue(TunnelState.CONNECTING);
        NexoraLogger.log("Initiating " + profile.getProtocol().getDisplayName() + " connection to " + profile.getServerHost() + ":" + profile.getServerPort());

        registerAutoReconnectWatcher(appContext);

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                switch (profile.getProtocol()) {
                    case WIREGUARD:
                        startWireGuard(appContext, profile);
                        break;
                    case OPENVPN:
                        startOpenVpn(appContext, profile);
                        break;
                    case SOCKS5:
                    case HTTP_CONNECT:
                        Intent proxyIntent = new Intent(appContext, NexoraProxyVpnService.class);
                        proxyIntent.setAction(NexoraProxyVpnService.ACTION_START);
                        appContext.startService(proxyIntent);
                        break;
                    default:
                        reportError("Unsupported runtime protocol.");
                }
            } catch (Exception e) {
                reportError("Failed to start " + profile.getProtocol().getDisplayName() + ": " + e.getMessage());
            }
        });
    }

    private static void startWireGuard(Context context, VpnProfile profile) throws Exception {
        if (wireGuardBackend == null) {
            wireGuardBackend = new GoBackend(context.getApplicationContext());
        }
        Config wgConfig = Config.parse(new BufferedReader(new StringReader(profile.getRawConfig())));
        activeWgTunnel = new NexoraWgTunnel("nexora_wg0");
        Tunnel.State result = wireGuardBackend.setState(activeWgTunnel, Tunnel.State.UP, wgConfig);
        if (result == Tunnel.State.UP) {
            reportConnected();
            NexoraLogger.log("WireGuard GoBackend tunnel UP.");
        } else {
            reportError("WireGuard backend returned DOWN state.");
        }
    }

    private static void startOpenVpn(Context context, VpnProfile profile) throws Exception {
        ConfigParser cp = new ConfigParser();
        cp.parseConfig(new StringReader(profile.getRawConfig()));
        BlinktVpnProfile blinktProfile = cp.convertProfile();
        blinktProfile.mName = profile.getName();
        if (profile.getUsername() != null && !profile.getUsername().isEmpty()) {
            blinktProfile.mUsername = profile.getUsername();
            blinktProfile.mPassword = profile.getPassword();
        }
        ProfileManager.setTemporaryProfile(context, blinktProfile);
        VPNLaunchHelper.startOpenVpn(blinktProfile, context);
        reportConnected();
        NexoraLogger.log("OpenVPN engine launched for profile: " + profile.getName());
    }

    public static synchronized void disconnect(Context appContext) {
        userInitiatedDisconnect = true;
        unregisterAutoReconnectWatcher(appContext);
        stopTelemetry();

        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                if (wireGuardBackend != null && activeWgTunnel != null) {
                    wireGuardBackend.setState(activeWgTunnel, Tunnel.State.DOWN, null);
                    activeWgTunnel = null;
                }
            } catch (Exception e) {
                NexoraLogger.log("WireGuard stop warning: " + e.getMessage());
            }

            try {
                Intent stopProxy = new Intent(appContext, NexoraProxyVpnService.class);
                stopProxy.setAction(NexoraProxyVpnService.ACTION_STOP);
                appContext.startService(stopProxy);
            } catch (Exception ignored) {}

            try {
                Intent stopOvpn = new Intent(appContext, OpenVPNService.class);
                stopOvpn.setAction(OpenVPNService.DISCONNECT_VPN);
                appContext.startService(stopOvpn);
            } catch (Exception ignored) {}

            connectedAtEpochMs = 0L;
            statsLiveData.postValue(TunnelStats.empty());
            stateLiveData.postValue(TunnelState.DISCONNECTED);
            NexoraLogger.log("Tunnel disconnected cleanly.");
        });
    }

    public static void reportConnected() {
        connectedAtEpochMs = System.currentTimeMillis();
        prevRx = 0L;
        prevTx = 0L;
        stateLiveData.postValue(TunnelState.CONNECTED);
        startTelemetry();
    }

    public static void reportError(String message) {
        stopTelemetry();
        connectedAtEpochMs = 0L;
        lastErrorLiveData.postValue(message);
        stateLiveData.postValue(TunnelState.ERROR);
        NexoraLogger.log("ERROR: " + message);
    }

    private static void startTelemetry() {
        stopTelemetry();
        telemetryScheduler = Executors.newSingleThreadScheduledExecutor();
        telemetryScheduler.scheduleAtFixedRate(() -> {
            try {
                long rx = 0L;
                long tx = 0L;

                if (wireGuardBackend != null && activeWgTunnel != null) {
                    Statistics wgStats = wireGuardBackend.getStatistics(activeWgTunnel);
                    rx = wgStats.totalRx();
                    tx = wgStats.totalTx();
                } else {
                    long proxyRx = NexoraProxyVpnService.getRxBytes();
                    long proxyTx = NexoraProxyVpnService.getTxBytes();
                    if (proxyRx > 0 || proxyTx > 0) {
                        rx = proxyRx;
                        tx = proxyTx;
                    } else {
                        int uid = Process.myUid();
                        long uidRx = TrafficStats.getUidRxBytes(uid);
                        long uidTx = TrafficStats.getUidTxBytes(uid);
                        if (uidRx > 0) rx = uidRx;
                        if (uidTx > 0) tx = uidTx;
                    }
                }

                long rxRate = Math.max(0L, rx - prevRx);
                long txRate = Math.max(0L, tx - prevTx);
                prevRx = rx;
                prevTx = tx;

                long rtt = measureTcpLatencyMs("1.1.1.1", 443);
                long durationSec = connectedAtEpochMs > 0 ? (System.currentTimeMillis() - connectedAtEpochMs) / 1000L : 0L;

                statsLiveData.postValue(new TunnelStats(rx, tx, rxRate, txRate, rtt, durationSec));
            } catch (Exception ignored) {}
        }, 1, 1, TimeUnit.SECONDS);
    }

    private static void stopTelemetry() {
        if (telemetryScheduler != null) {
            telemetryScheduler.shutdownNow();
            telemetryScheduler = null;
        }
    }

    private static long measureTcpLatencyMs(String host, int port) {
        long start = System.nanoTime();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 2000);
            return (System.nanoTime() - start) / 1_000_000L;
        } catch (Exception e) {
            return -1L;
        }
    }

    private static void registerAutoReconnectWatcher(Context context) {
        SecureProfileRepository repo = new SecureProfileRepository(context);
        if (!repo.isAutoReconnectEnabled()) return;

        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null || networkCallback != null) return;

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                if (!userInitiatedDisconnect && stateLiveData.getValue() == TunnelState.ERROR) {
                    VpnProfile active = repo.getActiveProfile();
                    if (active != null) {
                        stateLiveData.postValue(TunnelState.RECONNECTING);
                        NexoraLogger.log("Network restored — auto-reconnecting active profile…");
                        connect(context, active);
                    }
                }
            }
        };
        cm.registerNetworkCallback(
                new NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(),
                networkCallback
        );
    }

    private static void unregisterAutoReconnectWatcher(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null && networkCallback != null) {
            try {
                cm.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {}
            networkCallback = null;
        }
    }

    private static class NexoraWgTunnel implements Tunnel {
        private final String name;
        NexoraWgTunnel(String name) { this.name = name; }

        @NonNull
        @Override
        public String getName() { return name; }

        @Override
        public void onStateChange(@NonNull State newState) {
            NexoraLogger.log("WireGuard interface state changed: " + newState.name());
            if (newState == State.DOWN && !userInitiatedDisconnect) {
                stateLiveData.postValue(TunnelState.DISCONNECTED);
            }
        }
    }
}
