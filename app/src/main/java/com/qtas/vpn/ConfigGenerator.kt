package com.qtas.vpn

import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Converts supported share links into a sing-box 1.14 JSON configuration. */
object ConfigGenerator {
    fun create(profile: Profile): String {
        val outbound = when (profile.type.uppercase()) {
            "VLESS" -> parseVless(profile.uri)
            "VMESS" -> parseVmess(profile.uri)
            "TROJAN" -> parseTrojan(profile.uri)
            else -> throw IllegalArgumentException("${profile.type} cannot be converted yet. Happ crypt4 links need the provider's documented export/API format.")
        }
        outbound.put("tag", "proxy")

        val tun = JSONObject()
            .put("type", "tun")
            .put("tag", "tun-in")
            .put("address", JSONArray().put("172.19.0.1/30").put("fdfe:dcba:9876::1/126"))
            .put("mtu", 1400)
            .put("auto_route", true)
            .put("strict_route", false)
            .put("stack", "system")

        val dns = JSONObject()
            .put("servers", JSONArray()
                .put(JSONObject().put("tag", "dns-remote").put("address", "tls://1.1.1.1").put("detour", "proxy"))
                .put(JSONObject().put("tag", "dns-local").put("address", "local")))
            .put("final", "dns-remote")
            .put("strategy", "prefer_ipv4")

        val route = JSONObject()
            .put("auto_detect_interface", true)
            .put("final", "proxy")
            .put("rules", JSONArray().put(JSONObject().put("protocol", "dns").put("action", "hijack-dns")))

        val root = JSONObject()
            .put("log", JSONObject().put("level", "info").put("timestamp", true))
            .put("dns", dns)
            .put("inbounds", JSONArray().put(tun))
            .put("outbounds", JSONArray().put(outbound).put(JSONObject().put("type", "direct").put("tag", "direct")).put(JSONObject().put("type", "block").put("tag", "block")))
            .put("route", route)
        return root.toString(2)
    }

    private fun parseVless(raw: String): JSONObject {
        val u = Uri.parse(raw)
        val id = decode(u.encodedUserInfo ?: u.userInfo ?: "")
        require(id.isNotBlank() && u.host != null && u.port > 0) { "Invalid VLESS link: UUID, host or port is missing." }
        val q = u
        val out = JSONObject().put("type", "vless").put("server", u.host).put("server_port", u.port).put("uuid", id)
        val flow = q.getQueryParameter("flow")
        if (!flow.isNullOrBlank()) out.put("flow", flow)
        val security = q.getQueryParameter("security") ?: "none"
        if (security != "none") out.put("tls", tls(q, security))
        addTransport(out, q.getQueryParameter("type") ?: "tcp", q)
        return out
    }

    private fun parseTrojan(raw: String): JSONObject {
        val u = Uri.parse(raw)
        val password = decode(u.encodedUserInfo ?: u.userInfo ?: "")
        require(password.isNotBlank() && u.host != null && u.port > 0) { "Invalid Trojan link: password, host or port is missing." }
        val out = JSONObject().put("type", "trojan").put("server", u.host).put("server_port", u.port).put("password", password)
        out.put("tls", tls(u, "tls"))
        addTransport(out, u.getQueryParameter("type") ?: "tcp", u)
        return out
    }

    private fun parseVmess(raw: String): JSONObject {
        val encoded = raw.removePrefix("vmess://").trim()
        val bytes = try { Base64.decode(pad(encoded), Base64.DEFAULT) } catch (_: Exception) { Base64.decode(pad(encoded), Base64.URL_SAFE) }
        val j = JSONObject(String(bytes, StandardCharsets.UTF_8))
        val host = j.optString("add", "")
        val port = j.optInt("port", 0)
        val uuid = j.optString("id", "")
        require(host.isNotBlank() && port in 1..65535 && uuid.isNotBlank()) { "Invalid VMess link: address, port or UUID is missing." }
        val out = JSONObject().put("type", "vmess").put("server", host).put("server_port", port).put("uuid", uuid)
            .put("security", j.optString("scy", "auto")).put("alter_id", j.optInt("aid", 0))
        val tlsMode = j.optString("tls", "")
        if (tlsMode.isNotBlank() && tlsMode != "none") {
            val tls = JSONObject().put("enabled", true)
            val sni = j.optString("sni", j.optString("host", host))
            if (sni.isNotBlank()) tls.put("server_name", sni)
            tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", "chrome"))
            out.put("tls", tls)
        }
        val net = j.optString("net", "tcp")
        if (net == "ws") {
            val headers = JSONObject()
            val wsHost = j.optString("host", "")
            if (wsHost.isNotBlank()) headers.put("Host", wsHost)
            out.put("transport", JSONObject().put("type", "ws").put("path", j.optString("path", "/")).put("headers", headers))
        } else if (net == "grpc") {
            out.put("transport", JSONObject().put("type", "grpc").put("service_name", j.optString("path", "")))
        }
        return out
    }

    private fun tls(u: Uri, security: String): JSONObject {
        val tls = JSONObject().put("enabled", true)
        val serverName = u.getQueryParameter("sni") ?: u.getQueryParameter("serverName") ?: u.host
        if (!serverName.isNullOrBlank()) tls.put("server_name", serverName)
        val insecure = u.getQueryParameter("allowInsecure") ?: u.getQueryParameter("insecure")
        if (insecure == "1" || insecure.equals("true", true)) tls.put("insecure", true)
        val fp = u.getQueryParameter("fp")
        if (!fp.isNullOrBlank()) tls.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp))
        if (security == "reality") {
            val pbk = u.getQueryParameter("pbk") ?: u.getQueryParameter("publicKey")
            val sid = u.getQueryParameter("sid") ?: u.getQueryParameter("shortId")
            require(!pbk.isNullOrBlank()) { "VLESS REALITY profile is missing pbk/publicKey." }
            tls.put("reality", JSONObject().put("enabled", true).put("public_key", pbk).put("short_id", sid ?: ""))
        }
        return tls
    }

    private fun addTransport(out: JSONObject, kind: String, u: Uri) {
        when (kind.lowercase()) {
            "tcp", "" -> Unit
            "ws" -> {
                val headers = JSONObject()
                val host = u.getQueryParameter("host")
                if (!host.isNullOrBlank()) headers.put("Host", host)
                out.put("transport", JSONObject().put("type", "ws").put("path", u.getQueryParameter("path") ?: "/").put("headers", headers))
            }
            "grpc" -> out.put("transport", JSONObject().put("type", "grpc").put("service_name", u.getQueryParameter("serviceName") ?: u.getQueryParameter("service_name") ?: ""))
            "http", "h2" -> out.put("transport", JSONObject().put("type", "http").put("host", JSONArray().put(u.getQueryParameter("host") ?: "")).put("path", u.getQueryParameter("path") ?: "/"))
            "httpupgrade" -> out.put("transport", JSONObject().put("type", "httpupgrade").put("host", u.getQueryParameter("host") ?: "").put("path", u.getQueryParameter("path") ?: "/"))
            else -> throw IllegalArgumentException("Unsupported transport: $kind")
        }
    }

    private fun decode(value: String): String = try { URLDecoder.decode(value, "UTF-8") } catch (_: Exception) { value }
    private fun pad(value: String): String = value + "=".repeat((4 - value.length % 4) % 4)
}
