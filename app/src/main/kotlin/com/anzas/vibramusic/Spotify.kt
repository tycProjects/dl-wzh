package com.anzas.vibramusic

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class Track(val id:String,val uri:String,val title:String,val artist:String,val art:String="",val duration:Int=0,val spotify:Boolean=true)
internal data class Playback(val track:Track?=null,val playing:Boolean=false,val position:Int=0,val duration:Int=0)
internal data class Playlist(val id:String,val title:String,val art:String)
internal data class Podcast(val id:String,val title:String,val publisher:String,val art:String)
internal data class Device(val id:String,val name:String,val active:Boolean)
internal fun JSONArray?.objects():List<JSONObject> = if(this==null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
internal fun JSONObject.track():Track = Track(optString("id"),optString("uri"),optString("name","Unknown track"),optJSONArray("artists").objects().joinToString(", "){it.optString("name")},optJSONObject("album")?.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty(),optInt("duration_ms"))

internal fun JSONObject.episode():Track = Track(optString("id"),optString("uri"),optString("name","Episode"),optJSONObject("show")?.optString("name")?:"Podcast",optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty(),optInt("duration_ms"))
internal class Spotify(private val context:Context) {
    private val prefs=context.getSharedPreferences("native_config",Context.MODE_PRIVATE)
    private val mutex=Mutex()
    private val random=SecureRandom()
    private var access=""; private var refresh=""; private var expires=0L
    var clientId:String
        get()=prefs.getString("spotify_client","").orEmpty()
        set(value){ if(value.trim()!=clientId){ logout(); prefs.edit().putString("spotify_client",value.trim()).apply() } }
    val connected get()=refresh.isNotEmpty() || access.isNotEmpty()
    init { runCatching { val j=JSONObject(decrypt(prefs.getString("spotify_session","").orEmpty())); access=j.optString("access"); refresh=j.optString("refresh"); expires=j.optLong("expires") } }
    fun logout(){ access=""; refresh=""; expires=0; prefs.edit().remove("spotify_session").apply() }
    private fun key():SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (ks.getKey("vibra_native_token",null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply { init(KeyGenParameterSpec.Builder("vibra_native_token",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()) }.generateKey()
    }
    private fun encrypt(s:String):String { val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE,key()); return Base64.encodeToString(c.iv+c.doFinal(s.toByteArray()),Base64.NO_WRAP) }
    private fun decrypt(s:String):String { val b=Base64.decode(s,Base64.NO_WRAP); require(b.size>12); val c=Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,b.copyOfRange(0,12))); return String(c.doFinal(b.copyOfRange(12,b.size))) }
    private fun save(j:JSONObject){ access=j.getString("access_token"); refresh=j.optString("refresh_token",refresh); expires=System.currentTimeMillis()+j.optLong("expires_in",3600)*1000; prefs.edit().putString("spotify_session",encrypt(JSONObject().put("access",access).put("refresh",refresh).put("expires",expires).toString())).apply() }
    private fun enc(s:String)=URLEncoder.encode(s,"UTF-8")
    private fun form(p:Map<String,String>)=p.entries.joinToString("&"){enc(it.key)+"="+enc(it.value)}
    private fun nonce(n:Int)=Base64.encodeToString(ByteArray(n).also{random.nextBytes(it)},Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    private fun request(url:String,method:String="GET",body:String?=null,token:String?=null,contentType:String="application/json"):JSONObject {
        val c=URL(url).openConnection() as HttpURLConnection
        try { c.requestMethod=method; c.connectTimeout=12000; c.readTimeout=15000; c.instanceFollowRedirects=false; token?.let{c.setRequestProperty("Authorization","Bearer $it")}; if(body!=null){c.doOutput=true;c.setRequestProperty("Content-Type",contentType); c.outputStream.use{it.write(body.toByteArray())}}; val code=c.responseCode; val raw=(if(code in 200..299)c.inputStream else c.errorStream)?.bufferedReader()?.use{it.readText()}.orEmpty(); if(code !in 200..299) throw IllegalStateException(when(code){401->"Spotify session expired (401). Reconnect Spotify.";403->"Spotify refused access (403). Check Premium, scopes and developer allowlist.";404->"No active Spotify device or unavailable endpoint (404). Open Spotify and play a track.";429->"Spotify rate limit (429). Retry after ${c.getHeaderField("Retry-After") ?: "a moment"} seconds.";else->"Spotify HTTP $code: ${runCatching{JSONObject(raw).optString("error_description")}.getOrDefault("")}"}); return if(raw.isBlank())JSONObject() else JSONObject(raw) } finally {c.disconnect()}
    }
    private fun token(p:Map<String,String>)=request("https://accounts.spotify.com/api/token","POST",form(p),contentType="application/x-www-form-urlencoded")
    suspend fun login(activity:Context)=mutex.withLock {
        require(clientId.isNotBlank()){ "Enter your Spotify Client ID in Settings." }
        val id=clientId
        val verifier=nonce(64); val state=nonce(24); val challenge=Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()),Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        val redirect="http://127.0.0.1:8080/callback"
        val scope="user-read-private user-library-read playlist-read-private playlist-read-collaborative playlist-modify-private user-read-playback-position user-read-playback-state user-modify-playback-state user-read-currently-playing"
        val url="https://accounts.spotify.com/authorize?"+form(mapOf("client_id" to id,"response_type" to "code","redirect_uri" to redirect,"scope" to scope,"code_challenge_method" to "S256","code_challenge" to challenge,"state" to state))
        val server=withContext(Dispatchers.IO){ ServerSocket(8080,8,InetAddress.getByName("127.0.0.1")).apply{soTimeout=1000} }
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))
            val code=withContext(Dispatchers.IO){
                val deadline=System.currentTimeMillis()+300000; var result:String?=null
                while(result==null && System.currentTimeMillis()<deadline){
                    try { server.accept().use { s -> s.soTimeout=2000; val reader=s.getInputStream().bufferedReader(); val line=reader.readLine().orEmpty(); val path=line.split(' ').getOrNull(1).orEmpty(); val uri=Uri.parse("http://127.0.0.1:8080$path"); val valid=uri.path=="/callback" && uri.getQueryParameter("state")==state; val error=if(valid)uri.getQueryParameter("error") else null; val candidate=if(valid)uri.getQueryParameter("code") else null
                        val text=if(candidate!=null)"<h2>Spotify authorization received</h2><a href='vibramusic://auth-complete'>Return to Vibra</a>" else "<p>Invalid or cancelled request. Return to Vibra.</p>"
                        val bytes=text.toByteArray(); s.getOutputStream().apply{write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray());write(bytes);flush()}; if(error!=null)throw IllegalStateException("Spotify authorization cancelled: $error"); result=candidate
                    } } catch(_:SocketTimeoutException){}
                    kotlinx.coroutines.currentCoroutineContext().ensureActiveCompat()
                }; result ?: error("Spotify login timed out.")
            }
            withContext(Dispatchers.IO){ require(id==clientId){"Client ID changed during login."}; save(token(mapOf("grant_type" to "authorization_code","client_id" to id,"code" to code,"redirect_uri" to redirect,"code_verifier" to verifier))) }
        } finally { server.close() }
    }
    private suspend fun bearer(force:Boolean=false):String=mutex.withLock { withContext(Dispatchers.IO){ if(force || access.isBlank() || System.currentTimeMillis()+45000>=expires){ require(refresh.isNotBlank()){"Connect Spotify first."}; save(token(mapOf("grant_type" to "refresh_token","refresh_token" to refresh,"client_id" to clientId))) }; access } }
    private suspend fun api(path:String,method:String="GET",body:String?=null):JSONObject { val t=bearer(); return try {withContext(Dispatchers.IO){request("https://api.spotify.com/v1$path",method,body,t)}} catch(e:IllegalStateException){ if(!e.message.orEmpty().contains("(401)"))throw e; val next=bearer(true); withContext(Dispatchers.IO){request("https://api.spotify.com/v1$path",method,body,next)} } }
    suspend fun search(q:String,offset:Int=0)=api("/search?type=track&limit=10&offset=$offset&q=${enc(q)}").optJSONObject("tracks")?.optJSONArray("items").objects().map{it.track()}
    suspend fun saved()=api("/me/tracks?limit=50").optJSONArray("items").objects().mapNotNull{it.optJSONObject("track")?.track()}
    suspend fun playlists()=api("/me/playlists?limit=50").optJSONArray("items").objects().map{Playlist(it.optString("id"),it.optString("name"),it.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty())}
    suspend fun playlist(id:String):List<Track> { val j=api("/playlists/${enc(id)}/items?limit=50"); return j.optJSONArray("items").objects().mapNotNull{(it.optJSONObject("item")?:it.optJSONObject("track"))?.takeIf{t->t.optString("type")=="track"}?.track()} }
    suspend fun podcasts(q:String)=api("/search?type=show&limit=10&q=${enc(q)}").optJSONObject("shows")?.optJSONArray("items").objects().map{Podcast(it.optString("id"),it.optString("name"),it.optString("publisher"),it.optJSONArray("images")?.optJSONObject(0)?.optString("url").orEmpty())}
    suspend fun episodes(id:String)=api("/shows/${enc(id)}/episodes?limit=20").optJSONArray("items").objects().map{it.episode()}
    suspend fun saveMix(name:String,tracks:List<Track>){require(name.isNotBlank()&&tracks.isNotEmpty());val id=api("/me/playlists","POST",JSONObject().put("name",name).put("public",false).toString()).getString("id");api("/playlists/${enc(id)}/items","POST",JSONObject().put("uris",JSONArray(tracks.map{it.uri})).toString())}
    suspend fun queue()=api("/me/player/queue").optJSONArray("queue").objects().filter{it.optString("type")=="track"}.map{it.track()}
    suspend fun enqueue(t:Track){api("/me/player/queue?uri=${enc(t.uri)}","POST")}
    suspend fun playMix(tracks:List<Track>){require(tracks.isNotEmpty());api("/me/player/play","PUT",JSONObject().put("uris",JSONArray(tracks.map{it.uri})).toString())}
    suspend fun profile()=api("/me").optString("display_name","Spotify listener")
    suspend fun playback():Playback { val j=api("/me/player"); val t=j.optJSONObject("item")?.let{when(it.optString("type")){"track"->it.track();"episode"->it.episode();else->null}}; return Playback(t,j.optBoolean("is_playing"),j.optInt("progress_ms"),t?.duration?:0) }
    suspend fun devices()=api("/me/player/devices").optJSONArray("devices").objects().filter{it.optString("id").isNotBlank()&&!it.optBoolean("is_restricted")}.map{Device(it.optString("id"),it.optString("name"),it.optBoolean("is_active"))}
    suspend fun transfer(id:String){api("/me/player","PUT",JSONObject().put("device_ids",JSONArray().put(id)).put("play",false).toString())}
    suspend fun play(t:Track){api("/me/player/play","PUT",JSONObject().put("uris",JSONArray().put(t.uri)).toString())}
    suspend fun command(name:String,position:Int=0){ when(name){"pause","play"->api("/me/player/$name","PUT");"next","previous"->api("/me/player/$name","POST");"seek"->api("/me/player/seek?position_ms=$position","PUT") } }
}
private fun kotlin.coroutines.CoroutineContext.ensureActiveCompat(){ val job=this[kotlinx.coroutines.Job]; if(job!=null&&!job.isActive)throw kotlinx.coroutines.CancellationException("Cancelled") }
