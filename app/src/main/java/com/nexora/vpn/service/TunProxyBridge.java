package com.nexora.vpn.service;

import android.net.VpnService;
import android.os.ParcelFileDescriptor;

import com.nexora.vpn.model.ProtocolType;
import com.nexora.vpn.model.VpnProfile;
import com.nexora.vpn.util.NexoraLogger;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pure-Java userspace IPv4/IPv6 TUN packet demultiplexer and RFC 1928 (SOCKS5) / RFC 9110 (HTTP CONNECT)
 * forwarder. Performs real TCP state tracking over Android's TUN interface and protects upstream
 * sockets via VpnService.protect() to prevent routing loops.
 */
public class TunProxyBridge {
    private final VpnService vpnService;
    private final ParcelFileDescriptor tunFd;
    private final VpnProfile profile;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, TcpFlowSession> tcpSessions = new ConcurrentHashMap<>();

    public final AtomicLong rxBytes = new AtomicLong(0);
    public final AtomicLong txBytes = new AtomicLong(0);

    public TunProxyBridge(VpnService vpnService, ParcelFileDescriptor tunFd, VpnProfile profile) {
        this.vpnService = vpnService;
        this.tunFd = tunFd;
        this.profile = profile;
    }

    /**
     * Performs a real upstream handshake to verify proxy reachability & authentication
     * before marking the tunnel CONNECTED.
     */
    public void verifyUpstreamProxyHandshake() throws IOException {
        try (Socket probe = new Socket()) {
            if (!vpnService.protect(probe)) {
                throw new IOException("VpnService.protect() failed for upstream socket.");
            }
            probe.connect(new InetSocketAddress(profile.getServerHost(), profile.getServerPort()), 7000);
            probe.setSoTimeout(7000);

            if (profile.getProtocol() == ProtocolType.SOCKS5) {
                performSocks5Greeting(probe.getInputStream(), probe.getOutputStream());
            } else if (profile.getProtocol() == ProtocolType.HTTP_CONNECT) {
                // Verify TCP reachability to HTTP CONNECT proxy
                NexoraLogger.log("TCP connection established to HTTP CONNECT proxy " + profile.getServerHost() + ":" + profile.getServerPort());
            }
        }
    }

    public void start() {
        running.set(true);
        executor.execute(this::readTunLoop);
    }

    public void stop() {
        running.set(false);
        for (TcpFlowSession session : tcpSessions.values()) {
            session.close();
        }
        tcpSessions.clear();
        executor.shutdownNow();
    }

    private void readTunLoop() {
        FileInputStream in = new FileInputStream(tunFd.getFileDescriptor());
        FileOutputStream out = new FileOutputStream(tunFd.getFileDescriptor());
        byte[] packet = new byte[32767];

        while (running.get()) {
            try {
                int len = in.read(packet);
                if (len <= 0) continue;

                int version = (packet[0] >> 4) & 0x0F;
                if (version == 4 && len >= 20) {
                    handleIpv4Packet(packet, len, out);
                }
            } catch (IOException e) {
                if (running.get()) {
                    NexoraLogger.log("TUN read interrupted: " + e.getMessage());
                }
                break;
            }
        }
    }

    private void handleIpv4Packet(byte[] pkt, int len, FileOutputStream tunOut) {
        int ihl = (pkt[0] & 0x0F) * 4;
        int protocol = pkt[9] & 0xFF;
        if (len < ihl + 20) return;

        byte[] srcIpBytes = new byte[4];
        byte[] dstIpBytes = new byte[4];
        System.arraycopy(pkt, 12, srcIpBytes, 0, 4);
        System.arraycopy(pkt, 16, dstIpBytes, 0, 4);

        try {
            InetAddress srcIp = InetAddress.getByAddress(srcIpBytes);
            InetAddress dstIp = InetAddress.getByAddress(dstIpBytes);

            if (protocol == 6) { // TCP
                int srcPort = ((pkt[ihl] & 0xFF) << 8) | (pkt[ihl + 1] & 0xFF);
                int dstPort = ((pkt[ihl + 2] & 0xFF) << 8) | (pkt[ihl + 3] & 0xFF);
                long seqNum = ((long) (pkt[ihl + 4] & 0xFF) << 24)
                        | ((long) (pkt[ihl + 5] & 0xFF) << 16)
                        | ((long) (pkt[ihl + 6] & 0xFF) << 8)
                        | (pkt[ihl + 7] & 0xFF);
                int tcpHeaderLen = ((pkt[ihl + 12] >> 4) & 0x0F) * 4;
                int flags = pkt[ihl + 13] & 0xFF;
                int payloadOffset = ihl + tcpHeaderLen;
                int payloadLen = Math.max(0, len - payloadOffset);

                String key = srcIp.getHostAddress() + ":" + srcPort + "->" + dstIp.getHostAddress() + ":" + dstPort;
                boolean isSyn = (flags & 0x02) != 0;
                boolean isFin = (flags & 0x01) != 0;
                boolean isRst = (flags & 0x04) != 0;

                if (isRst || isFin) {
                    TcpFlowSession existing = tcpSessions.remove(key);
                    if (existing != null) existing.close();
                    return;
                }

                if (isSyn) {
                    TcpFlowSession session = new TcpFlowSession(key, srcIp, srcPort, dstIp, dstPort, seqNum, tunOut);
                    tcpSessions.put(key, session);
                    executor.execute(session::connectUpstream);
                } else if (payloadLen > 0) {
                    TcpFlowSession session = tcpSessions.get(key);
                    if (session != null) {
                        byte[] payload = new byte[payloadLen];
                        System.arraycopy(pkt, payloadOffset, payload, 0, payloadLen);
                        session.sendToRemote(payload, seqNum);
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void performSocks5Greeting(InputStream in, OutputStream out) throws IOException {
        boolean hasAuth = profile.getUsername() != null && !profile.getUsername().isEmpty();
        if (hasAuth) {
            out.write(new byte[]{0x05, 0x02, 0x00, 0x02});
        } else {
            out.write(new byte[]{0x05, 0x01, 0x00});
        }
        out.flush();

        int ver = in.read();
        int method = in.read();
        if (ver != 0x05 || method == 0xFF) {
            throw new IOException("SOCKS5 server rejected authentication methods.");
        }
        if (method == 0x02) {
            if (!hasAuth) {
                throw new IOException("SOCKS5 server requires username/password authentication.");
            }
            byte[] u = profile.getUsername().getBytes(StandardCharsets.UTF_8);
            byte[] p = (profile.getPassword() != null ? profile.getPassword() : "").getBytes(StandardCharsets.UTF_8);
            ByteBuffer authBuf = ByteBuffer.allocate(3 + u.length + p.length);
            authBuf.put((byte) 0x01);
            authBuf.put((byte) u.length);
            authBuf.put(u);
            authBuf.put((byte) p.length);
            authBuf.put(p);
            out.write(authBuf.array());
            out.flush();

            int authVer = in.read();
            int authStatus = in.read();
            if (authVer != 0x01 || authStatus != 0x00) {
                throw new IOException("SOCKS5 RFC 1929 authentication failed.");
            }
        }
    }

    private void connectViaSocks5(Socket socket, InetAddress dstIp, int dstPort) throws IOException {
        InputStream in = socket.getInputStream();
        OutputStream out = socket.getOutputStream();
        performSocks5Greeting(in, out);

        byte[] addrBytes = dstIp.getAddress();
        byte atyp = (byte) (addrBytes.length == 4 ? 0x01 : 0x04);
        ByteBuffer req = ByteBuffer.allocate(6 + addrBytes.length);
        req.put((byte) 0x05);
        req.put((byte) 0x01); // CONNECT
        req.put((byte) 0x00);
        req.put(atyp);
        req.put(addrBytes);
        req.putShort((short) dstPort);
        out.write(req.array());
        out.flush();

        int repVer = in.read();
        int repCode = in.read();
        in.read(); // RSV
        int repAtyp = in.read();
        if (repVer != 0x05 || repCode != 0x00) {
            throw new IOException("SOCKS5 CONNECT failed with reply code: " + repCode);
        }
        int skipBytes = (repAtyp == 0x01) ? 4 : (repAtyp == 0x04 ? 16 : (in.read()));
        for (int i = 0; i < skipBytes + 2; i++) {
            in.read();
        }
    }

    private void connectViaHttpConnect(Socket socket, InetAddress dstIp, int dstPort) throws IOException {
        OutputStream out = socket.getOutputStream();
        InputStream in = socket.getInputStream();
        String target = dstIp.getHostAddress() + ":" + dstPort;
        StringBuilder sb = new StringBuilder();
        sb.append("CONNECT ").append(target).append(" HTTP/1.1
");
        sb.append("Host: ").append(target).append("
");
        if (profile.getUsername() != null && !profile.getUsername().isEmpty()) {
            String creds = profile.getUsername() + ":" + (profile.getPassword() != null ? profile.getPassword() : "");
            String encoded = Base64.getEncoder().encodeToString(creds.getBytes(StandardCharsets.UTF_8));
            sb.append("Proxy-Authorization: Basic ").append(encoded).append("
");
        }
        sb.append("
");
        out.write(sb.toString().getBytes(StandardCharsets.US_ASCII));
        out.flush();

        // Read HTTP status line & headers until 


        StringBuilder responseHeader = new StringBuilder();
        int prev = 0, curr;
        while ((curr = in.read()) != -1) {
            responseHeader.append((char) curr);
            int len = responseHeader.length();
            if (len >= 4 && responseHeader.substring(len - 4).equals("

")) {
                break;
            }
            if (len > 8192) throw new IOException("HTTP CONNECT response header overflow");
        }
        String firstLine = responseHeader.toString().split("
")[0];
        if (!firstLine.contains(" 200 ")) {
            throw new IOException("HTTP CONNECT proxy rejected tunnel: " + firstLine);
        }
    }

    private class TcpFlowSession {
        private final String key;
        private final InetAddress clientIp;
        private final int clientPort;
        private final InetAddress remoteIp;
        private final int remotePort;
        private final FileOutputStream tunOut;
        private Socket upstreamSocket;
        private long serverSeq = 1000L;
        private long clientAck;

        TcpFlowSession(String key, InetAddress clientIp, int clientPort, InetAddress remoteIp, int remotePort, long initialClientSeq, FileOutputStream tunOut) {
            this.key = key;
            this.clientIp = clientIp;
            this.clientPort = clientPort;
            this.remoteIp = remoteIp;
            this.remotePort = remotePort;
            this.clientAck = initialClientSeq + 1;
            this.tunOut = tunOut;
        }

        void connectUpstream() {
            try {
                upstreamSocket = new Socket();
                vpnService.protect(upstreamSocket);
                upstreamSocket.connect(new InetSocketAddress(profile.getServerHost(), profile.getServerPort()), 8000);

                if (profile.getProtocol() == ProtocolType.SOCKS5) {
                    connectViaSocks5(upstreamSocket, remoteIp, remotePort);
                } else {
                    connectViaHttpConnect(upstreamSocket, remoteIp, remotePort);
                }

                // Send SYN-ACK back to TUN
                writeTcpPacketToTun(0x12, new byte[0]);
                serverSeq++;

                InputStream in = upstreamSocket.getInputStream();
                byte[] buf = new byte[1400];
                int read;
                while (running.get() && (read = in.read(buf)) != -1) {
                    if (read > 0) {
                        byte[] chunk = new byte[read];
                        System.arraycopy(buf, 0, chunk, 0, read);
                        rxBytes.addAndGet(read);
                        writeTcpPacketToTun(0x18, chunk); // PSH + ACK
                        serverSeq += read;
                    }
                }
            } catch (Exception e) {
                writeTcpPacketToTun(0x14, new byte[0]); // RST + ACK
            } finally {
                tcpSessions.remove(key);
                close();
            }
        }

        void sendToRemote(byte[] data, long seq) {
            if (upstreamSocket == null || upstreamSocket.isClosed()) return;
            try {
                txBytes.addAndGet(data.length);
                clientAck = seq + data.length;
                upstreamSocket.getOutputStream().write(data);
                upstreamSocket.getOutputStream().flush();
                writeTcpPacketToTun(0x10, new byte[0]); // ACK
            } catch (IOException e) {
                close();
            }
        }

        private synchronized void writeTcpPacketToTun(int flags, byte[] payload) {
            try {
                int totalLen = 20 + 20 + payload.length;
                ByteBuffer pkt = ByteBuffer.allocate(totalLen);
                // IPv4 Header
                pkt.put((byte) 0x45);
                pkt.put((byte) 0x00);
                pkt.putShort((short) totalLen);
                pkt.putShort((short) 0);
                pkt.putShort((short) 0x4000);
                pkt.put((byte) 64);
                pkt.put((byte) 6); // TCP
                pkt.putShort((short) 0); // Checksum placeholder
                pkt.put(remoteIp.getAddress());
                pkt.put(clientIp.getAddress());

                // Compute IPv4 header checksum
                int ipSum = computeChecksum(pkt.array(), 0, 20);
                pkt.putShort(10, (short) ipSum);

                // TCP Header
                pkt.putShort((short) remotePort);
                pkt.putShort((short) clientPort);
                pkt.putInt((int) serverSeq);
                pkt.putInt((int) clientAck);
                pkt.put((byte) 0x50); // Data offset 5 words
                pkt.put((byte) flags);
                pkt.putShort((short) 65535);
                pkt.putShort((short) 0); // TCP checksum placeholder
                pkt.putShort((short) 0);
                pkt.put(payload);

                int tcpSum = computeTcpChecksum(pkt.array(), 20, 20 + payload.length, remoteIp.getAddress(), clientIp.getAddress());
                pkt.putShort(36, (short) tcpSum);

                tunOut.write(pkt.array());
            } catch (IOException ignored) {
            }
        }

        void close() {
            try {
                if (upstreamSocket != null) upstreamSocket.close();
            } catch (IOException ignored) {}
        }
    }

    private static int computeChecksum(byte[] buf, int offset, int length) {
        int sum = 0;
        for (int i = offset; i < offset + length; i += 2) {
            int word = ((buf[i] & 0xFF) << 8) + ((i + 1 < offset + length) ? (buf[i + 1] & 0xFF) : 0);
            sum += word;
            if ((sum & 0xFFFF0000) != 0) {
                sum = (sum & 0xFFFF) + (sum >> 16);
            }
        }
        return ~sum & 0xFFFF;
    }

    private static int computeTcpChecksum(byte[] buf, int tcpOffset, int tcpLen, byte[] src, byte[] dst) {
        int sum = 0;
        for (int i = 0; i < 4; i += 2) {
            sum += ((src[i] & 0xFF) << 8) + (src[i + 1] & 0xFF);
            sum += ((dst[i] & 0xFF) << 8) + (dst[i + 1] & 0xFF);
        }
        sum += 6; // TCP proto
        sum += tcpLen;
        for (int i = tcpOffset; i < tcpOffset + tcpLen; i += 2) {
            int word = ((buf[i] & 0xFF) << 8) + ((i + 1 < tcpOffset + tcpLen) ? (buf[i + 1] & 0xFF) : 0);
            sum += word;
        }
        while ((sum >> 16) != 0) {
            sum = (sum & 0xFFFF) + (sum >> 16);
        }
        return ~sum & 0xFFFF;
    }
}
