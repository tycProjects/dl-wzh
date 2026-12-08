package com.nexus.proxyvpn

internal object NativeTunnel {
    init { System.loadLibrary("hev-socks5-tunnel") }
    external fun start(config: String, tunFd: Int): Boolean
    external fun stop(): Boolean
    external fun isRunning(): Boolean
    external fun isReady(): Boolean
    /** [txPackets, txBytes, rxPackets, rxBytes] from the tunnel engine. */
    external fun stats(): LongArray
}

internal object EngineConfig {
    fun render(proxy: ProxyConfig): String {
        require(proxy.validate() == null)
        fun q(s: String) = "'" + s.replace("'", "''") + "'"
        return buildString {
            appendLine("tunnel:")
            appendLine("  mtu: 1500")
            appendLine("  ipv4: 198.18.0.1")
            appendLine("  ipv6: 'fc00::1'")
            appendLine("  icmp: 'off'")
            appendLine("socks5:")
            appendLine("  address: ${q(proxy.host)}")
            appendLine("  port: ${proxy.port}")
            appendLine("  udp: 'udp'")
            if (proxy.username != null) {
                appendLine("  username: ${q(proxy.username)}")
                appendLine("  password: ${q(proxy.password!!)}")
            }
            appendLine("mapdns:")
            appendLine("  address: 198.18.0.2")
            appendLine("  port: 53")
            appendLine("  network: 100.64.0.0")
            appendLine("  netmask: 255.192.0.0")
            appendLine("  cache-size: 4096")
            appendLine("misc:")
            appendLine("  connect-timeout: 8000")
            appendLine("  tcp-read-write-timeout: 120000")
            appendLine("  udp-new-timeout: 8000")
            appendLine("  udp-read-write-timeout: 30000")
            appendLine("  max-session-count: 1024")
            appendLine("  tcp-buffer-size: 32768")
            appendLine("  log-level: 'error'")
        }
    }
}
