package com.nexora.vpn.vpn;

import android.net.VpnService;
import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.util.SafeLogger;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import android.util.Base64;

/**
 * Performs real RFC 1928 (SOCKS5) and RFC 7231 (HTTP CONNECT) handshakes over a protected socket
 * to verify server reachability, authentication, and measure real RTT latency before establishing the TUN interface.
 */
public final class ProxyHandshakeVerifier {

    private ProxyHandshakeVerifier() {}

    public static long verifyAndMeasureRtt(VpnService vpnService, VpnProfile profile) throws Exception {
        long startNs = System.nanoTime();
        Socket socket = new Socket();
        if (vpnService != null) {
            vpnService.protect(socket);
        }
        try {
            socket.connect(new InetSocketAddress(profile.getHost(), profile.getPort()), 8000);
            socket.setSoTimeout(8000);

            if (profile.getProtocol() == ProtocolType.SOCKS5) {
                performSocks5Handshake(socket, profile.getUsername(), profile.getPassword());
            } else if (profile.getProtocol() == ProtocolType.HTTP_CONNECT) {
                performHttpConnectHandshake(socket, profile.getUsername(), profile.getPassword());
            }
            long rttMs = (System.nanoTime() - startNs) / 1_000_000L;
            SafeLogger.info("ProxyVerifier", "Real handshake succeeded with " + profile.getHost() + ":" + profile.getPort() + " (" + rttMs + " ms)");
            return rttMs;
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) {}
        }
    }

    private static void performSocks5Handshake(Socket socket, String user, String pass) throws Exception {
        OutputStream out = socket.getOutputStream();
        InputStream in = socket.getInputStream();

        boolean hasAuth = user != null && !user.isEmpty();
        if (hasAuth) {
            out.write(new byte[]{0x05, 0x02, 0x00, 0x02});
        } else {
            out.write(new byte[]{0x05, 0x01, 0x00});
        }
        out.flush();

        int ver = in.read();
        int method = in.read();
        if (ver != 0x05) {
            throw new Exception("Invalid SOCKS version from server: " + ver);
        }
        if (method == 0xFF) {
            throw new Exception("SOCKS5 server rejected all authentication methods.");
        }
        if (method == 0x02) {
            if (!hasAuth) {
                throw new Exception("SOCKS5 server requires username/password authentication.");
            }
            byte[] uBytes = user.getBytes(StandardCharsets.UTF_8);
            byte[] pBytes = (pass != null ? pass : "").getBytes(StandardCharsets.UTF_8);
            byte[] authReq = new byte[3 + uBytes.length + pBytes.length];
            authReq[0] = 0x01;
            authReq[1] = (byte) uBytes.length;
            System.arraycopy(uBytes, 0, authReq, 2, uBytes.length);
            authReq[2 + uBytes.length] = (byte) pBytes.length;
            System.arraycopy(pBytes, 0, authReq, 3 + uBytes.length, pBytes.length);
            out.write(authReq);
            out.flush();

            int authVer = in.read();
            int authStatus = in.read();
            if (authVer != 0x01 || authStatus != 0x00) {
                throw new Exception("SOCKS5 username/password authentication failed.");
            }
        }
    }

    private static void performHttpConnectHandshake(Socket socket, String user, String pass) throws Exception {
        OutputStream out = socket.getOutputStream();
        BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

        // Probe CONNECT to Cloudflare DNS TCP 1.1.1.1:443 to verify proxy CONNECT support
        StringBuilder req = new StringBuilder();
        req.append("CONNECT 1.1.1.1:443 HTTP/1.1\r\n");
        req.append("Host: 1.1.1.1:443\r\n");
        if (user != null && !user.isEmpty()) {
            String creds = user + ":" + (pass != null ? pass : "");
            String b64 = Base64.encodeToString(creds.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            req.append("Proxy-Authorization: Basic ").append(b64).append("\r\n");
        }
        req.append("\r\n");

        out.write(req.toString().getBytes(StandardCharsets.UTF_8));
        out.flush();

        String statusLine = reader.readLine();
        if (statusLine == null || !statusLine.contains("200")) {
            throw new Exception("HTTP CONNECT rejected by proxy: " + (statusLine != null ? statusLine : "EOF"));
        }
    }
}
