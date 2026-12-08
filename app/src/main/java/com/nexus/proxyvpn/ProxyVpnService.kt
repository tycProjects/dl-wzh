package com.nexus.proxyvpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

class ProxyVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitor: Job? = null
    private var tun: ParcelFileDescriptor? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var connectedConfirmed = false
    private var handshakeMs = -1L
    private var lastRx = 0L
    private var lastTx = 0L

    private val cm by lazy { getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    private val nm by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { scope.launch { stopTunnel("Đã ngắt theo yêu cầu.", stopService = true) }; return START_NOT_STICKY }
            ACTION_START -> {
                if (monitor?.isActive != true) {
                    val host = intent.getStringExtra(EXTRA_HOST).orEmpty()
                    val port = intent.getIntExtra(EXTRA_PORT, -1)
                    val user = intent.getStringExtra(EXTRA_USER)
                    val pass = intent.getStringExtra(EXTRA_PASS)
                    val config = ProxyConfig(host, port, user, pass)
                    if (config.validate() != null) { publish("Lỗi cấu hình: ${config.validate()}"); stopSelf(); return START_NOT_STICKY }
                    enterForeground("Đang kiểm tra proxy…")
                    publish("ĐANG KẾT NỐI · kiểm tra SOCKS5")
                    monitor = scope.launch { startTunnel(config) }
                }
            }
            else -> { stopSelf(); return START_NOT_STICKY }
        }
        return START_NOT_STICKY
    }

    private suspend fun startTunnel(proxy: ProxyConfig) {
        try {
            val network = cm.activeNetwork ?: throw IllegalStateException("Không có mạng khả dụng.")
            val caps = cm.getNetworkCapabilities(network)
            if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) != true)
                throw IllegalStateException("Mạng hiện tại chưa báo khả năng Internet.")
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))
                throw IllegalStateException("Đang có VPN khác làm mạng nền; hãy ngắt VPN đó trước.")
            if (Build.VERSION.SDK_INT >= 22) setUnderlyingNetworks(arrayOf(network))
            handshakeMs = withContext(Dispatchers.IO) { socksHandshake(network, proxy) }
            observeNetwork(network)

            val builder = Builder().setSession("NEXUS PROXY VPN · SOCKS5").setMtu(1500).setBlocking(false)
            builder.addAddress("198.18.0.1", 15)
            builder.addAddress("fc00::1", 126)
            builder.addRoute("0.0.0.0", 0)
            builder.addRoute("::", 0)
            builder.addDnsServer("198.18.0.2")
            builder.addDisallowedApplication(packageName)
            tun = builder.establish() ?: throw IllegalStateException("Android không cấp giao diện VPN. Hãy cấp quyền VPN rồi thử lại.")
            val fd = tun!!.fd
            val nativeConfig = EngineConfig.render(proxy)
            if (!NativeTunnel.start(nativeConfig, fd)) throw IllegalStateException("Không khởi động được tunnel engine.")
            val ready = withTimeoutOrNull(10_000) {
                while (NativeTunnel.isRunning() && !NativeTunnel.isReady()) delay(50)
                NativeTunnel.isReady()
            } ?: false
            if (!ready) throw IllegalStateException("Tunnel engine chưa khởi tạo trong thời hạn chờ.")
            val initial = NativeTunnel.stats()
            lastTx = initial.getOrElse(1) { 0L }; lastRx = initial.getOrElse(3) { 0L }
            connectedConfirmed = lastRx > 0L
            publish("VPN ĐANG BẬT · SOCKS5 đã trả lời · chờ lưu lượng")
            updateNotification("VPN bật · chờ lưu lượng")

            var previousTx = lastTx; var previousRx = lastRx
            var previousTime = SystemClock.elapsedRealtime()
            while (currentCoroutineContext().isActive) {
                delay(1000)
                if (!NativeTunnel.isRunning()) throw IllegalStateException("Tunnel engine đã dừng; VPN được ngắt an toàn.")
                val s = NativeTunnel.stats(); val tx = s.getOrElse(1) { 0L }; val rx = s.getOrElse(3) { 0L }
                val now = SystemClock.elapsedRealtime(); val seconds = ((now - previousTime).coerceAtLeast(1L)) / 1000.0
                val down = ((rx - previousRx).coerceAtLeast(0L) / seconds).toLong()
                val up = ((tx - previousTx).coerceAtLeast(0L) / seconds).toLong()
                if (!connectedConfirmed && rx > lastRx) connectedConfirmed = true
                val state = if (connectedConfirmed) "ĐÃ KẾT NỐI · có gói phản hồi qua TUN" else "VPN ĐANG BẬT · SOCKS5 OK · chưa xác nhận gói phản hồi"
                publish(state, proxy.host, proxy.port, handshakeMs, tx, rx, up, down)
                updateNotification(if (connectedConfirmed) "VPN đã kết nối · ${formatRate(down)} ↓" else "VPN bật · SOCKS5 kiểm tra OK")
                previousTx = tx; previousRx = rx; previousTime = now
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            stopTunnel("LỖI / ĐÃ NGẮT · ${e.message ?: e.javaClass.simpleName}", stopService = true)
        } catch (e: LinkageError) {
            stopTunnel("Không nạp được native tunnel engine · ${e.message ?: "lỗi ABI/thuvien"}", stopService = true)
        }
    }

    /** Real TCP connect + SOCKS5 method/auth negotiation on the underlying network. No CONNECT request is sent. */
    private fun socksHandshake(network: Network, cfg: ProxyConfig): Long {
        val addresses = network.getAllByName(cfg.host)
        if (addresses.isEmpty()) throw IllegalStateException("Không phân giải được máy chủ proxy.")
        var last: Exception? = null
        for (address in addresses) {
            try {
                Socket().use { socket ->
                    if (!protect(socket)) throw IllegalStateException("Không thể bảo vệ socket proxy khỏi vòng lặp VPN.")
                    network.bindSocket(socket)
                    socket.tcpNoDelay = true
                    socket.soTimeout = 5000
                    socket.connect(InetSocketAddress(address, cfg.port), 5000)
                    val start = SystemClock.elapsedRealtime()
                    val out = socket.getOutputStream(); val input = DataInputStream(socket.getInputStream())
                    val methods = if (cfg.username != null) byteArrayOf(0x05,0x02,0x00,0x02) else byteArrayOf(0x05,0x01,0x00)
                    out.write(methods); out.flush()
                    val version = input.readUnsignedByte(); val method = input.readUnsignedByte()
                    if (version != 5 || method == 0xff) throw IllegalStateException("Máy chủ không chấp nhận phương thức SOCKS5.")
                    if (method == 2) {
                        val user = cfg.username?.toByteArray(Charsets.UTF_8) ?: throw IllegalStateException("Proxy yêu cầu xác thực nhưng không có thông tin xác thực.")
                        val pass = cfg.password!!.toByteArray(Charsets.UTF_8)
                        out.write(byteArrayOf(1, user.size.toByte())); out.write(user); out.write(pass.size); out.write(pass); out.flush()
                        if (input.readUnsignedByte() != 1 || input.readUnsignedByte() != 0) throw IllegalStateException("Xác thực SOCKS5 thất bại.")
                    } else if (method != 0) throw IllegalStateException("Proxy yêu cầu phương thức xác thực không hỗ trợ: $method")
                    return (SystemClock.elapsedRealtime() - start).coerceAtLeast(0)
                }
            } catch (e: Exception) { last = e; if (e is IllegalStateException) throw e }
        }
        throw IllegalStateException("Không kết nối được proxy: ${last?.message ?: "timeout"}")
    }

    private fun observeNetwork(expected: Network) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val caps = cm.getNetworkCapabilities(network)
                if (network != expected && caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) != true)
                    scope.launch { stopTunnel("Mạng mặc định đã đổi; tunnel đã dừng. Android có thể đưa lưu lượng về mạng thường.", true) }
            }
            override fun onLost(network: Network) {
                if (network == expected) scope.launch { stopTunnel("Mất mạng nền; tunnel đã dừng. Android có thể đưa lưu lượng về mạng thường.", true) }
            }
        }
        networkCallback = callback
        try { cm.registerDefaultNetworkCallback(callback) } catch (_: Exception) { }
    }

    private suspend fun stopTunnel(message: String, stopService: Boolean) {
        withContext(Dispatchers.IO) {
            try { if (NativeTunnel.isRunning()) NativeTunnel.stop() } catch (_: Throwable) { }
            try { tun?.close() } catch (_: Exception) { }
            tun = null
        }
        networkCallback?.let { try { cm.unregisterNetworkCallback(it) } catch (_: Exception) { } }; networkCallback = null
        setUnderlyingNetworks(null); connectedConfirmed = false
        publish("$message\nLưu ý: nếu Android lockdown chưa bật, lưu lượng có thể về mạng thường.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (stopService) stopSelf()
    }

    private fun enterForeground(text: String) {
        val channel = "nexus_vpn"; if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(channel,"NEXUS VPN",NotificationManager.IMPORTANCE_LOW))
        val notification = makeNotification(text)
        if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(NOTIFICATION_ID, notification)
    }
    private fun makeNotification(text:String): Notification {
        val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,1,Intent(this,ProxyVpnService::class.java).setAction(ACTION_STOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this,"nexus_vpn").setSmallIcon(android.R.drawable.stat_sys_warning).setContentTitle("NEXUS PROXY VPN").setContentText(text).setOngoing(true).setContentIntent(open).addAction(0,"NGẮT VPN",stop).build()
    }
    private fun updateNotification(text:String) { nm.notify(NOTIFICATION_ID,makeNotification(text)) }
    private fun publish(state:String, host:String="", port:Int=0, rtt:Long=-1, tx:Long=0, rx:Long=0, up:Long=0, down:Long=0) {
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(KEY_STATE,state).putString(KEY_HOST,host).putInt(KEY_PORT,port).putLong(KEY_RTT,rtt).putLong(KEY_TX,tx).putLong(KEY_RX,rx).putLong(KEY_UP,up).putLong(KEY_DOWN,down).apply()
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName))
    }
    private fun formatRate(bytesPerSecond:Long)=if(bytesPerSecond<1024) "$bytesPerSecond B/s" else String.format(Locale.US,"%.1f KiB/s",bytesPerSecond/1024.0)

    override fun onRevoke() { scope.launch { stopTunnel("Quyền VPN bị thu hồi; đã ngắt.",true) }; super.onRevoke() }
    override fun onDestroy() {
        monitor?.cancel()
        try { networkCallback?.let { cm.unregisterNetworkCallback(it) } } catch (_: Exception) { }
        try { if (NativeTunnel.isRunning()) NativeTunnel.stop() } catch (_: Throwable) { }
        try { tun?.close() } catch (_: Exception) { }
        scope.cancel(); super.onDestroy()
    }

    companion object {
        const val ACTION_START="com.nexus.proxyvpn.START"; const val ACTION_STOP="com.nexus.proxyvpn.STOP"; const val ACTION_STATUS="com.nexus.proxyvpn.STATUS"
        const val EXTRA_HOST="host"; const val EXTRA_PORT="port"; const val EXTRA_USER="user"; const val EXTRA_PASS="pass"
        const val PREFS="vpn_status"; const val KEY_STATE="state"; const val KEY_HOST="host_display"; const val KEY_PORT="port_display"; const val KEY_RTT="rtt"; const val KEY_TX="tx"; const val KEY_RX="rx"; const val KEY_UP="up"; const val KEY_DOWN="down"
        private const val NOTIFICATION_ID=41
    }
}
