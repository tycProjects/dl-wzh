// Kotlin, Android - loopback TCP server publishing toggle state as one JSON line per change
package dev.tater.ffmenu

import android.util.Log
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.concurrent.thread

class StateServer(private val port: Int, private val snapshot: () -> String) {
    @Volatile private var running = false
    private var server: ServerSocket? = null
    private val clients = CopyOnWriteArrayList<Socket>()
    private val sender = Executors.newSingleThreadExecutor()

    fun start() {
        running = true
        thread(name = "ffmenu-accept", isDaemon = true) {
            try {
                val s = ServerSocket(port, 4, InetAddress.getByName("127.0.0.1"))
                server = s
                while (running) {
                    val c = s.accept()
                    clients.add(c)
                    val line = snapshot()
                    sender.execute { if (!send(c, line)) clients.remove(c) }
                }
            } catch (e: IOException) {
                if (running) Log.w(TAG, "server stopped: ${e.message}")
            }
        }
    }

    fun broadcast(line: String) {
        sender.execute {
            for (c in clients) {
                if (!send(c, line)) clients.remove(c)
            }
        }
    }

    fun stop() {
        running = false
        try { server?.close() } catch (_: IOException) {}
        for (c in clients) {
            try { c.close() } catch (_: IOException) {}
        }
        clients.clear()
        sender.shutdownNow()
    }

    private fun send(c: Socket, line: String): Boolean {
        return try {
            val out = c.getOutputStream()
            out.write((line + "\n").toByteArray(Charsets.UTF_8))
            out.flush()
            true
        } catch (e: IOException) {
            try { c.close() } catch (_: IOException) {}
            false
        }
    }

    companion object {
        private const val TAG = "FfMenu.StateServer"
    }
}
