package com.nexus.proxyvpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : Activity() {
    private val uiScope: CoroutineScope = MainScope()
    private var poll: Job? = null
    private var selected: AnalysisResult? = null
    private lateinit var resultText: TextView
    private lateinit var statusText: TextView
    private lateinit var metricsText: TextView
    private lateinit var runButton: Button
    private lateinit var stopButton: Button
    private lateinit var fileButton: Button

    private val filePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selected = null; runButton.isEnabled = false
            resultText.text = "Đang phân tích tệp chỉ đọc…"
            uiScope.launch {
                val outcome = withContext(Dispatchers.IO) { runCatching { FileAnalyzer.analyze(contentResolver, uri) } }
                outcome.onSuccess { analysis ->
                    selected = analysis; resultText.text = analysis.render()
                    runButton.isEnabled = analysis.runnable
                    fileButton.text = "CHỌN FILE"
                }.onFailure { e ->
                    resultText.text = "Không thể phân tích: ${e.message ?: "loidoctep"}\nKhông có dữ liệu nào được gửi lên máy chủ."
                    runButton.isEnabled = false
                }
            }
        }
    }
    private val vpnPermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) startSelectedVpn() else toast("Bạn chưa cấp quyền VPN của Android.")
    }
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) toast("Thông báo bị tắt; VPN vẫn có thể chạy nhưng trạng thái foreground có thể ít hiển thị hơn.")
        requestSystemVpnConsent()
    }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); buildUi(); refreshStatus() }
    override fun onStart() { super.onStart(); poll = uiScope.launch { while (true) { refreshStatus(); delay(1000) } } }
    override fun onStop() { poll?.cancel(); poll=null; super.onStop() }
    override fun onDestroy() { uiScope.cancel(); super.onDestroy() }

    private fun buildUi() {
        val bg=0xFF090A0C.toInt(); val panel=0xFF15171B.toInt(); val red=0xFFFF334F.toInt(); val white=0xFFF2F3F5.toInt(); val muted=0xFFB2B6BF.toInt()
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(dp(20),dp(18),dp(20),dp(20)) }
        val scroll=ScrollView(this).apply { isFillViewport=true }
        val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL }
        val brand=TextView(this).apply { text="NEXUS\nPROXY VPN"; textSize=28f; setTextColor(red); gravity=Gravity.CENTER; letterSpacing=.12f; setPadding(0,dp(8),0,dp(4)); typeface=android.graphics.Typeface.create("sans-serif-black",android.graphics.Typeface.BOLD) }
        body.addView(brand,lp(-1,-2))
        body.addView(label("SOCKS5 TUNNEL · FILE ANALYZER",muted,12f).apply { gravity=Gravity.CENTER; setPadding(0,0,0,dp(16)) },lp(-1,-2))
        statusText=label("VPN: OFF",white,17f).apply { setBackgroundColor(panel); setPadding(dp(16),dp(14),dp(16),dp(14)) }
        body.addView(statusText,lp(-1,-2))
        metricsText=label("Proxy: chưa kết nối\nPing: —\nDownload: —\nUpload: —\nServer: —\nProtocol: —\nFile đang hoạt động: —",muted,14f).apply { setPadding(dp(16),dp(14),dp(16),dp(14)); setBackgroundColor(0xFF101114.toInt()) }
        body.addView(metricsText,lp(-1,-2,top=dp(8)))
        fileButton=button("CHỌN FILE",red,white).apply { setOnClickListener { filePicker.launch(arrayOf("*/*")) } }
        runButton=button("CHẠY",0xFF24262B.toInt(),white).apply { isEnabled=false; alpha=.45f; setOnClickListener { requestVpnPermission() } }
        stopButton=button("NGẮT VPN",0xFF2A1519.toInt(),red).apply { setOnClickListener { stopVpn() } }
        body.addView(fileButton,lp(-1,dp(58),top=dp(18))); body.addView(runButton,lp(-1,dp(58),top=dp(10))); body.addView(stopButton,lp(-1,dp(58),top=dp(10)))
        body.addView(label("PHÂN TÍCH TỆP",red,13f).apply { setPadding(0,dp(24),0,dp(8)) },lp(-1,-2))
        resultText=label("Chọn tệp DAT, OBB, CRT, MOBILECONFIG, DEX hoặc SO để phân tích.\n\nChỉ cấu hình SOCKS5 được nhận diện và kiểm chứng mới bật được nút CHẠY. HTTP CONNECT/TLS proxy chưa được tunnel engine này hỗ trợ.",muted,14f).apply { setBackgroundColor(panel); setPadding(dp(16),dp(16),dp(16),dp(16)); setTextIsSelectable(true) }
        body.addView(resultText,lp(-1,-2))
        body.addView(label("Không thực thi DEX/SO. Không cài profile/chứng chỉ. Không tải tệp lên máy chủ. Tốc độ là số đo từ tunnel; RTT hiển thị là thời gian handshake SOCKS5, không phải ICMP ping.",muted,12f).apply { setPadding(dp(4),dp(14),dp(4),dp(10)) },lp(-1,-2))
        scroll.addView(body); root.addView(scroll,lp(-1,0,1f)); setContentView(root)
    }

    private fun requestVpnPermission() {
        val analysis=selected
        if (analysis?.runnable != true) { toast("Tệp chưa có cấu hình SOCKS5 tương thích."); return }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else requestSystemVpnConsent()
    }
    private fun requestSystemVpnConsent() {
        val intent=VpnService.prepare(this)
        if (intent != null) vpnPermission.launch(intent) else startSelectedVpn()
    }
    private fun startSelectedVpn() {
        val p=selected?.proxy ?: return
        val intent=Intent(this,ProxyVpnService::class.java).setAction(ProxyVpnService.ACTION_START)
            .putExtra(ProxyVpnService.EXTRA_HOST,p.host).putExtra(ProxyVpnService.EXTRA_PORT,p.port)
            .putExtra(ProxyVpnService.EXTRA_USER,p.username).putExtra(ProxyVpnService.EXTRA_PASS,p.password)
        try { ContextCompat.startForegroundService(this,intent) } catch (e:Exception) { toast("Không thể khởi động dịch vụ: ${e.message}") }
    }
    private fun stopVpn() {
        val intent=Intent(this,ProxyVpnService::class.java).setAction(ProxyVpnService.ACTION_STOP)
        try { startService(intent) } catch (_:Exception) { }
    }
    private fun refreshStatus() {
        if (!::statusText.isInitialized) return
        val p=getSharedPreferences(ProxyVpnService.PREFS,MODE_PRIVATE)
        val state=p.getString(ProxyVpnService.KEY_STATE,"VPN: OFF") ?: "VPN: OFF"
        statusText.text=state
        val host=p.getString(ProxyVpnService.KEY_HOST,"").orEmpty(); val port=p.getInt(ProxyVpnService.KEY_PORT,0)
        val rtt=p.getLong(ProxyVpnService.KEY_RTT,-1); val tx=p.getLong(ProxyVpnService.KEY_TX,0); val rx=p.getLong(ProxyVpnService.KEY_RX,0)
        val up=p.getLong(ProxyVpnService.KEY_UP,0); val down=p.getLong(ProxyVpnService.KEY_DOWN,0)
        val running=state.contains("BẬT") || state.contains("KẾT NỐI")
        runButton.isEnabled=selected?.runnable==true && !running; runButton.alpha=if(runButton.isEnabled)1f else .45f
        stopButton.isEnabled=running; stopButton.alpha=if(running)1f else .45f
        val ping=if(rtt>=0) "$rtt ms (handshake SOCKS5)" else "— (chưa đo)"
        metricsText.text="Proxy: ${if(state.contains("DAKETNOI"))"CONNECTED" else if(running)"HANDSHAKE / CHOPHANHOI" else "DISCONNECTED"}\nDNS: ${if(running)"qua map-DNS SOCKS5 (phuthuoc UDP; chưa probe riêng)" else "—"}\nPing: $ping\nDownload: ${if(running)rate(down) else "—"}\nUpload: ${if(running)rate(up) else "—"}\nTunnel bytes: ↓ ${size(rx)} / ↑ ${size(tx)}\nServer: ${if(host.isNotEmpty()) "$host:$port" else "—"}\nProtocol: ${if(host.isNotEmpty())"SOCKS5" else "—"}\nFile đang hoạt động: ${if(running)selected?.fileName ?: "—" else "—"}"
    }
    private fun rate(b:Long)=if(b<1024) "$b B/s" else String.format(Locale.US,"%.1f KiB/s",b/1024.0)
    private fun size(b:Long)=if(b<1024) "$b B" else String.format(Locale.US,"%.1f KiB",b/1024.0)
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    private fun label(s:String,color:Int,size:Float)=TextView(this).apply { text=s; setTextColor(color); textSize=size }
    private fun button(s:String,color:Int,textColor:Int)=Button(this).apply { text=s; textSize=16f; typeface=android.graphics.Typeface.DEFAULT_BOLD; setTextColor(textColor); backgroundTintList=android.content.res.ColorStateList.valueOf(color); isAllCaps=false }
    private fun lp(w:Int,h:Int,weight:Float=0f,top:Int=0)=LinearLayout.LayoutParams(w,h,weight).apply { if(top>0) topMargin=top }
}
