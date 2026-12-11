package com.qtas.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.VpnService
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.LinkProperties
import android.system.OsConstants
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import io.nekohasekai.libbox.*
import java.net.Inet6Address
import java.net.NetworkInterface as JavaNetworkInterface

/** Android TUN owner + sing-box libbox host. */
class QtVpnService : VpnService(), PlatformInterface, CommandServerHandler {
    companion object {
        const val ACTION_CONNECT = "com.qtas.vpn.CONNECT"
        const val ACTION_DISCONNECT = "com.qtas.vpn.DISCONNECT"
        const val EXTRA_CONFIG = "config_json"
        private const val CHANNEL = "qtas_vpn_status"
        private const val NOTIFICATION_ID = 500
        @Volatile var currentState: String = "DISCONNECTED"
    }

    private var commandServer: CommandServer? = null
    private var tun: ParcelFileDescriptor? = null
    private var defaultNetworkCallback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var activeConfig: String? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISCONNECT) {
            stopTunnel()
            return START_NOT_STICKY
        }
        val config = intent?.getStringExtra(EXTRA_CONFIG)
        if (config.isNullOrBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        activeConfig = config
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification("Starting secure tunnel…"))
        Thread({
            try {
                currentState = "CONNECTING"
                val server = commandServer ?: CommandServer(this, this).also {
                    it.start()
                    commandServer = it
                }
                server.startOrReloadService(config, OverrideOptions())
                currentState = "CONNECTED"
                updateNotification("Connected")
            } catch (e: Exception) {
                Log.e("QT-AS-VPN", "sing-box start failed", e)
                currentState = "ERROR"
                updateNotification("Connection failed: ${e.message ?: "engine error"}")
                stopTunnel(false)
                currentState = "ERROR"
                stopSelf()
            }
        }, "qtas-libbox-start").start()
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        stopTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    private fun stopTunnel(stopSelfNow: Boolean = true) {
        currentState = "DISCONNECTED"
        try { commandServer?.closeService() } catch (_: Exception) {}
        try { tun?.close() } catch (_: Exception) {}
        tun = null
        try { commandServer?.close() } catch (_: Exception) {}
        commandServer = null
        defaultNetworkCallback?.let { try { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) } catch (_: Exception) {} }
        defaultNetworkCallback = null
        activeConfig = null
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else @Suppress("DEPRECATION") stopForeground(true)
        if (stopSelfNow) stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "VPN connection", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notification(message: String): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this)
        return builder.setContentTitle("QT-AS VPN 5.0")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(message: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, notification(message))
    }

    // ---- sing-box PlatformInterface ----
    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true
    override fun autoDetectInterfaceControl(fd: Int) { if (!protect(fd)) throw IllegalStateException("Could not protect upstream socket") }

    override fun openTun(options: TunOptions): Int {
        if (VpnService.prepare(this) != null) throw IllegalStateException("VPN permission has not been granted")
        val builder = Builder().setSession("QT-AS VPN").setMtu(options.mtu)
        val v4 = options.inet4Address
        while (v4.hasNext()) { val p = v4.next(); builder.addAddress(p.address(), p.prefix()) }
        val v6 = options.inet6Address
        while (v6.hasNext()) { val p = v6.next(); builder.addAddress(p.address(), p.prefix()) }
        if (options.autoRoute) {
            val dns = options.dnsServerAddress
            while (dns.hasNext()) builder.addDnsServer(dns.next())
            val r4 = options.inet4RouteAddress
            if (r4.hasNext()) while (r4.hasNext()) { val p = r4.next(); builder.addRoute(p.address(), p.prefix()) }
            else if (options.inet4Address.hasNext()) builder.addRoute("0.0.0.0", 0)
            val r6 = options.inet6RouteAddress
            if (r6.hasNext()) while (r6.hasNext()) { val p = r6.next(); builder.addRoute(p.address(), p.prefix()) }
            else if (options.inet6Address.hasNext()) builder.addRoute("::", 0)
            if (Build.VERSION.SDK_INT >= 33) {
                val ex4 = options.inet4RouteExcludeAddress
                while (ex4.hasNext()) { val p = ex4.next(); builder.excludeRoute(android.net.IpPrefix(p.address(), p.prefix())) }
                val ex6 = options.inet6RouteExcludeAddress
                while (ex6.hasNext()) { val p = ex6.next(); builder.excludeRoute(android.net.IpPrefix(p.address(), p.prefix())) }
            }
        }
        val include = options.includePackage
        while (include.hasNext()) {
            val name = include.next()
            try { builder.addAllowedApplication(name) } catch (e: Exception) { Log.w("QT-AS-VPN", "Skip missing app $name", e) }
        }
        val exclude = options.excludePackage
        while (exclude.hasNext()) {
            val name = exclude.next()
            try { builder.addDisallowedApplication(name) } catch (e: Exception) { Log.w("QT-AS-VPN", "Skip missing app $name", e) }
        }
        val descriptor = builder.establish() ?: throw IllegalStateException("Android refused to establish the VPN interface")
        tun?.close()
        tun = descriptor
        return descriptor.fd
    }

    override fun findConnectionOwner(ipProtocol: Int, sourceAddress: String, sourcePort: Int, destinationAddress: String, destinationPort: Int): ConnectionOwner {
        return ConnectionOwner()
    }
    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        val cm = getSystemService(ConnectivityManager::class.java)
        if (defaultNetworkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { notifyDefaultInterface(listener, cm) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { notifyDefaultInterface(listener, cm) }
        }
        defaultNetworkCallback = callback
        try { cm.registerDefaultNetworkCallback(callback) } catch (e: Exception) { Log.w("QT-AS-VPN", "Default network monitor unavailable", e) }
        notifyDefaultInterface(listener, cm)
    }
    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        val callback = defaultNetworkCallback ?: return
        try { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(callback) } catch (_: Exception) {}
        defaultNetworkCallback = null
    }
    private fun notifyDefaultInterface(listener: InterfaceUpdateListener, cm: ConnectivityManager) {
        try {
            val network = cm.activeNetwork ?: return
            val lp = cm.getLinkProperties(network) ?: return
            val ni = JavaNetworkInterface.getByName(lp.interfaceName) ?: return
            listener.updateDefaultInterface(ni.name, ni.index, false, false)
        } catch (e: Exception) { Log.w("QT-AS-VPN", "Cannot resolve default interface", e) }
    }
    override fun getInterfaces(): NetworkInterfaceIterator {
        val cm = getSystemService(ConnectivityManager::class.java)
        val jInterfaces = JavaNetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
        val found = mutableListOf<io.nekohasekai.libbox.NetworkInterface>()
        for (network in cm.allNetworks) {
            val lp: LinkProperties = cm.getLinkProperties(network) ?: continue
            val caps = cm.getNetworkCapabilities(network) ?: continue
            val javaInterface = jInterfaces.firstOrNull { it.name == lp.interfaceName } ?: continue
            val item = io.nekohasekai.libbox.NetworkInterface()
            item.name = javaInterface.name
            item.index = javaInterface.index
            item.mtu = javaInterface.mtu
            item.dnsServer = StringArray(lp.dnsServers.mapNotNull { it.hostAddress }.iterator())
            item.dnsSearchDomain = StringArray(lp.domains?.split(Regex("[,\\s]+")).orEmpty().filter { it.isNotBlank() }.iterator())
            item.gateway = StringArray(lp.routes.filter { it.destination.prefixLength == 0 }.mapNotNull { it.gateway?.hostAddress }.iterator())
            item.addresses = StringArray(javaInterface.interfaceAddresses.map { address ->
                val host = if (address.address is Inet6Address) address.address.hostAddress.substringBefore("%") else address.address.hostAddress
                "$host/${address.networkPrefixLength}"
            }.iterator())
            item.type = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Libbox.InterfaceTypeWIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Libbox.InterfaceTypeCellular
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Libbox.InterfaceTypeEthernet
                else -> Libbox.InterfaceTypeOther
            }
            item.flags = if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) OsConstants.IFF_UP or OsConstants.IFF_RUNNING else 0
            item.metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            found.add(item)
        }
        return object : NetworkInterfaceIterator {
            private val iterator = found.iterator()
            override fun hasNext(): Boolean = iterator.hasNext()
            override fun next(): io.nekohasekai.libbox.NetworkInterface = iterator.next()
        }
    }
    override fun underNetworkExtension(): Boolean = false
    override fun underAppStore(): Boolean = false
    override fun includeAllNetworks(): Boolean = false
    override fun readWIFIState(): WIFIState? = null
    override fun clearDNSCache() {}
    override fun sendNotification(notification: io.nekohasekai.libbox.Notification) {}
    override fun cancelNotification(identifier: String, typeID: Int) {}
    override fun startNeighborMonitor(listener: NeighborUpdateListener?) {}
    override fun closeNeighborMonitor(listener: NeighborUpdateListener?) {}
    override fun registerMyInterface(name: String?) {}
    override fun usePlatformShell(): Boolean = false
    override fun checkPlatformShell() { throw UnsupportedOperationException("Shell access is not supported") }
    override fun openShellSession(user: PlatformUser?, command: String?, environ: StringIterator?, term: String?, rows: Int, cols: Int): ShellSession {
        throw UnsupportedOperationException("Shell access is not supported")
    }
    override fun readSystemSSHHostKey(): String { throw UnsupportedOperationException("SSH host key access is not supported") }
    override fun lookupSFTPServer(): String { throw UnsupportedOperationException("SFTP is not supported") }
    override fun tailscaleHostname(): String = "QT-AS-Android"
    override fun usePlatformBridge(): Boolean = false
    override fun createBridge(options: BridgeOptions?): BridgeSession { throw UnsupportedOperationException("Platform bridge is not supported") }
    override fun usePlatformAutoRedirect(): Boolean = false
    override fun createAutoRedirect(options: ByteArray?, handler: AutoRedirectHandler?): AutoRedirectSession {
        throw UnsupportedOperationException("Platform auto-redirect is not supported")
    }
    override fun lookupUser(username: String?): PlatformUser { throw UnsupportedOperationException("Platform user lookup is not supported") }
    override fun fileDescriptor(): Int = -1
    override fun name(): String = "qtas-vpn"
    override fun inet6Active(): Boolean = true
    override fun setEgress(interfaceName: String) {}
    override fun close() {}
    override fun localDNSTransport(): LocalDNSTransport? = null

    // ---- sing-box CommandServerHandler ----
    override fun serviceStop() { stopTunnel() }
    override fun serviceReload() {
        val config = activeConfig ?: return
        Thread { try { commandServer?.startOrReloadService(config, OverrideOptions()) } catch (e: Exception) { Log.e("QT-AS-VPN", "reload failed", e) } }.start()
    }
    override fun getSystemProxyStatus(): SystemProxyStatus = SystemProxyStatus().apply { available = false; enabled = false }
    override fun setSystemProxyEnabled(enabled: Boolean) {}
    override fun triggerNativeCrash() { Log.w("QT-AS-VPN", "Native crash trigger is disabled in release builds") }
    override fun writeDebugMessage(message: String?) { Log.d("QT-AS-VPN", message ?: "") }
    override fun connectSSHAgent(): Int = -1
}



private class StringArray(private val iterator: Iterator<String>) : StringIterator {
    override fun len(): Int = 0
    override fun hasNext(): Boolean = iterator.hasNext()
    override fun next(): String = iterator.next()
}
