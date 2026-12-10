package com.nexora.vpn.service;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.storage.SecureProfileRepository;
import com.nexora.vpn.util.NexoraLogger;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.Executors;

public class NexoraProxyVpnService extends VpnService {
    public static final String ACTION_START = "com.nexora.vpn.PROXY_START";
    public static final String ACTION_STOP = "com.nexora.vpn.PROXY_STOP";

    private static volatile TunProxyBridge activeBridge;
    private ParcelFileDescriptor tunInterface;

    public static long getRxBytes() {
        return activeBridge != null ? activeBridge.rxBytes.get() : 0L;
    }

    public static long getTxBytes() {
        return activeBridge != null ? activeBridge.txBytes.get() : 0L;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopTunnel();
            return START_NOT_STICKY;
        }

        Executors.newSingleThreadExecutor().execute(this::startTunnel);
        return START_STICKY;
    }

    private void startTunnel() {
        try {
            SecureProfileRepository repo = new SecureProfileRepository(this);
            VpnProfile profile = repo.getActiveProfile();
            if (profile == null) {
                TunnelRuntimeManager.reportError("No active proxy profile found.");
                stopSelf();
                return;
            }

            Builder builder = new Builder();
            builder.setSession("NEXORA " + profile.getProtocol().getDisplayName());
            builder.setMtu(1400);
            builder.addAddress("10.200.0.2", 30);
            if (repo.isIpv6Enabled()) {
                builder.addAddress("fd00:nex0:ra::2", 126);
            }

            // Configure DNS leak protection
            String dns1 = repo.getPrimaryDns();
            String dns2 = repo.getSecondaryDns();
            if (!dns1.isEmpty()) builder.addDnsServer(dns1);
            if (!dns2.isEmpty()) builder.addDnsServer(dns2);

            // Selective IP routing vs Full Tunnel
            String selectiveCidrs = repo.getSelectiveCidrs();
            if (!selectiveCidrs.isEmpty()) {
                for (String cidr : selectiveCidrs.split(",")) {
                    String[] parts = cidr.trim().split("/");
                    if (parts.length == 2) {
                        builder.addRoute(parts[0].trim(), Integer.parseInt(parts[1].trim()));
                    }
                }
            } else {
                builder.addRoute("0.0.0.0", 0);
                if (repo.isIpv6Enabled()) {
                    builder.addRoute("::", 0);
                }
            }

            // Per-App Split Tunneling (always exclude self to prevent proxy recursion)
            try {
                builder.addDisallowedApplication(getPackageName());
            } catch (PackageManager.NameNotFoundException ignored) {}

            Set<String> bypassApps = repo.getBypassPackages();
            for (String pkg : bypassApps) {
                try {
                    builder.addDisallowedApplication(pkg);
                } catch (PackageManager.NameNotFoundException ignored) {}
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setMetered(false);
            }

            tunInterface = builder.establish();
            if (tunInterface == null) {
                TunnelRuntimeManager.reportError("Android VpnService.Builder.establish() returned null (VPN permission revoked).");
                stopSelf();
                return;
            }

            TunProxyBridge bridge = new TunProxyBridge(this, tunInterface, profile);
            NexoraLogger.log("Verifying upstream " + profile.getProtocol().getDisplayName() + " handshake at " + profile.getServerHost() + ":" + profile.getServerPort() + "…");
            bridge.verifyUpstreamProxyHandshake();

            activeBridge = bridge;
            bridge.start();
            TunnelRuntimeManager.reportConnected();
            NexoraLogger.log("TUN interface established & upstream proxy verified.");
        } catch (Exception e) {
            NexoraLogger.log("Proxy tunnel error: " + e.getMessage());
            TunnelRuntimeManager.reportError(e.getMessage());
            stopTunnel();
        }
    }

    private void stopTunnel() {
        if (activeBridge != null) {
            activeBridge.stop();
            activeBridge = null;
        }
        if (tunInterface != null) {
            try {
                tunInterface.close();
            } catch (IOException ignored) {}
            tunInterface = null;
        }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        stopTunnel();
        super.onDestroy();
    }
}
