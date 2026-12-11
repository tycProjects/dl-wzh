package com.nexora.vpn.vpn;

import android.app.Notification;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ProxyInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import androidx.core.app.NotificationCompat;
import com.nexora.vpn.NexoraApp;
import com.nexora.vpn.R;
import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.storage.SecureProfileRepository;
import com.nexora.vpn.ui.MainActivity;
import com.nexora.vpn.util.SafeLogger;
import java.io.IOException;
import java.util.Set;

/**
 * Android VpnService implementation supporting:
 * - Custom DNS enforcement (DNS leak prevention)
 * - Selective IPv4 & IPv6 CIDR routing
 * - Per-app split tunneling (addDisallowedApplication)
 * - Native Android 10+ HTTP Proxy attachment (setHttpProxy) for HTTP CONNECT profiles
 * - TUN descriptor lifecycle for SOCKS5 (tun2socks) and OpenVPN native engine
 */
public class NexoraVpnService extends VpnService {

    public static final String ACTION_CONNECT = "com.nexora.vpn.ACTION_CONNECT";
    public static final String ACTION_DISCONNECT = "com.nexora.vpn.ACTION_DISCONNECT";
    public static final String EXTRA_PROFILE_ID = "profile_id";

    private ParcelFileDescriptor tunInterface;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;

        String action = intent.getAction();
        if (ACTION_DISCONNECT.equals(action)) {
            teardownTunnel();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_CONNECT.equals(action)) {
            SecureProfileRepository repo = new SecureProfileRepository(this);
            VpnProfile profile = repo.getActiveProfile();
            if (profile == null) {
                NexoraTunnelEngine.getInstance(this).notifyServiceTunnelFailed("Active profile not found.");
                stopSelf();
                return START_NOT_STICKY;
            }

            startForeground(1001, buildNotification(profile));
            establishVpnInterface(repo, profile);
        }

        return START_STICKY;
    }

    private void establishVpnInterface(SecureProfileRepository repo, VpnProfile profile) {
        new Thread(() -> {
            try {
                // Verify proxy handshake using VpnService.protect() before establishing routes
                long rtt = -1;
                if (profile.getProtocol() == ProtocolType.SOCKS5 || profile.getProtocol() == ProtocolType.HTTP_CONNECT) {
                    rtt = ProxyHandshakeVerifier.verifyAndMeasureRtt(this, profile);
                }

                Builder builder = new Builder();
                builder.setSession("NEXORA VPN - " + profile.getName());
                builder.setMtu(1500);

                // Virtual TUN interface addresses
                builder.addAddress("10.220.0.2", 32);
                if (repo.isIpv6Enabled()) {
                    builder.addAddress("fd00:nex0:ra00::2", 128);
                }

                // DNS Leak Protection: enforce configured DNS servers inside tunnel
                String primaryDns = repo.getPrimaryDns();
                String secondaryDns = repo.getSecondaryDns();
                if (primaryDns != null && !primaryDns.trim().isEmpty()) {
                    builder.addDnsServer(primaryDns.trim());
                }
                if (secondaryDns != null && !secondaryDns.trim().isEmpty()) {
                    builder.addDnsServer(secondaryDns.trim());
                }

                // Selective IP Routing vs Full Tunnel
                String customRoutes = repo.getCustomRoutes();
                if (customRoutes != null && !customRoutes.trim().isEmpty()) {
                    String[] cidrs = customRoutes.split(",");
                    for (String cidr : cidrs) {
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

                // Per-App Split Tunneling
                Set<String> bypassed = repo.getBypassApps();
                for (String pkg : bypassed) {
                    try {
                        builder.addDisallowedApplication(pkg);
                    } catch (PackageManager.NameNotFoundException ignored) {}
                }
                // Always exclude NEXORA VPN itself to prevent routing loops
                try {
                    builder.addDisallowedApplication(getPackageName());
                } catch (PackageManager.NameNotFoundException ignored) {}

                // Android 10+ Native HTTP Proxy Support for HTTP CONNECT profiles
                if (profile.getProtocol() == ProtocolType.HTTP_CONNECT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ProxyInfo proxyInfo = ProxyInfo.buildDirectProxy(profile.getHost(), profile.getPort());
                    builder.setHttpProxy(proxyInfo);
                    SafeLogger.info("VpnService", "Attached native Android ProxyInfo for " + profile.getHost() + ":" + profile.getPort());
                }

                tunInterface = builder.establish();
                if (tunInterface == null) {
                    throw new Exception("VpnService.Builder.establish() returned null. VPN permission revoked or overridden by system.");
                }

                SafeLogger.info("VpnService", "TUN interface established (fd=" + tunInterface.getFd() + ") for " + profile.getProtocol().getDisplayName());

                if (profile.getProtocol() == ProtocolType.SOCKS5) {
                    SafeLogger.info("SOCKS5", "SOCKS5 handshake verified. Note: Full L3 IP-to-SOCKS5 packet forwarding requires native tun2socks JNI library (see README).");
                } else if (profile.getProtocol() == ProtocolType.OPENVPN) {
                    SafeLogger.info("OpenVPN", "TUN fd=" + tunInterface.getFd() + " ready for OpenVPN native engine.");
                }

                NexoraTunnelEngine.getInstance(this).notifyServiceTunnelEstablished(rtt);

            } catch (Exception e) {
                SafeLogger.error("VpnService", "Failed to establish VPN interface: " + e.getMessage());
                teardownTunnel();
                NexoraTunnelEngine.getInstance(this).notifyServiceTunnelFailed(e.getMessage());
                stopForeground(STOP_FOREGROUND_REMOVE);
                stopSelf();
            }
        }).start();
    }

    private void teardownTunnel() {
        if (tunInterface != null) {
            try {
                tunInterface.close();
                SafeLogger.info("VpnService", "TUN interface closed cleanly.");
            } catch (IOException e) {
                SafeLogger.warn("VpnService", "Error closing TUN fd: " + e.getMessage());
            }
            tunInterface = null;
        }
    }

    private Notification buildNotification(VpnProfile profile) {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE
        );

        return new NotificationCompat.Builder(this, NexoraApp.CHANNEL_ID_VPN)
                .setContentTitle("NEXORA VPN Connected")
                .setContentText(profile.getName() + " (" + profile.getProtocol().getDisplayName() + ")")
                .setSmallIcon(R.drawable.ic_shield)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onRevoke() {
        SafeLogger.warn("VpnService", "VPN permission revoked by system or another VPN app.");
        teardownTunnel();
        NexoraTunnelEngine.getInstance(this).disconnect();
        super.onRevoke();
    }

    @Override
    public void onDestroy() {
        teardownTunnel();
        super.onDestroy();
    }
}
