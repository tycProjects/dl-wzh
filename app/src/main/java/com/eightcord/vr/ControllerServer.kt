// Android / Kotlin / Java-WebSocket + NanoHTTPD; target: 8cordVR LAN companion controller.
package com.eightcord.vr

import android.content.Context
import fi.iki.elonen.NanoHTTPD
import org.java_websocket.WebSocket
import org.java_websocket.handshake.ClientHandshake
import org.java_websocket.server.WebSocketServer
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress

class ControllerServer(context: Context, private val event: (String, Float, Float) -> Unit) {
    private val appContext = context.applicationContext
    private var web: NanoHTTPD? = null
    private var socket: WebSocketServer? = null

    fun start() {
        web = object : NanoHTTPD(48124) {
            override fun serve(session: NanoHTTPD.IHTTPSession): NanoHTTPD.Response {
                return try {
                    val html = appContext.assets.open("controller.html").bufferedReader().use { it.readText() }
                    NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.OK, "text/html; charset=utf-8", html)
                } catch (_: Exception) { NanoHTTPD.newFixedLengthResponse(NanoHTTPD.Response.Status.INTERNAL_ERROR, "text/plain", "controller indisponível") }
            }
        }.also { it.start(SOCKET_READ_TIMEOUT, false) }
        socket = object : WebSocketServer(InetSocketAddress(48123)) {
            override fun onOpen(conn: WebSocket, handshake: ClientHandshake) {}
            override fun onClose(conn: WebSocket, code: Int, reason: String, remote: Boolean) {}
            override fun onMessage(conn: WebSocket, message: String) {
                try {
                    val json = JSONObject(message)
                    event(json.optString("type"), json.optDouble("x", .5).toFloat().coerceIn(0f,1f), json.optDouble("y", .5).toFloat().coerceIn(0f,1f))
                } catch (_: Exception) { }
            }
            override fun onError(conn: WebSocket?, ex: Exception) { }
            override fun onStart() {}
        }.also { it.start() }
    }
    fun stop() { try { socket?.stop(500) } catch (_: Exception) {}; try { web?.stop() } catch (_: Exception) {}; socket = null; web = null }

    companion object {
        fun localIp(): String {
            return try {
                val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val addresses = interfaces.nextElement().inetAddresses
                    while (addresses.hasMoreElements()) {
                        val address = addresses.nextElement()
                        if (!address.isLoopbackAddress && address is InetAddress && address.hostAddress?.contains(':') == false) return address.hostAddress ?: "IP indisponível"
                    }
                }
                "IP indisponível"
            } catch (_: Exception) { "IP indisponível" }
        }
    }
}
