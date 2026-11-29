package com.anzas.vibramusic

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.ClearCredentialStateRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import coil.compose.AsyncImage
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

private val ink=Color(0xff080a11)
private val mint=Color(0xff8affd2)
private val muted=Color(0xffa2a7b8)
private val glass=Color(0xffdce5ff)

class MainActivity : ComponentActivity() {
    private lateinit var spotify:Spotify
    private val prefs by lazy { getSharedPreferences("native_config",Context.MODE_PRIVATE) }
    private val activityScope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var active by mutableStateOf(false)
    private var cutout by mutableStateOf<Rect?>(null)
    private var localTracks by mutableStateOf<List<Track>>(emptyList())
    private var localError by mutableStateOf("")
    private val picker=registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris ->
        activityScope.launch {
            val added=withContext(Dispatchers.IO){uris.mapNotNull{uri->runCatching{contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); readLocal(uri)}.getOrNull()}}
            localTracks=(localTracks+added).distinctBy{it.uri}; persistLocal(); if(added.size<uris.size)localError="Some files could not be opened."
        }
    }
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        spotify=Spotify(this)
        localTracks=runCatching { JSONArray(prefs.getString("local_tracks","[]")).objects().map{Track(it.optString("id"),it.optString("uri"),it.optString("title"),it.optString("artist"),duration=it.optInt("duration"),spotify=false)} }.getOrDefault(emptyList())
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if(Build.VERSION.SDK_INT>=28){
            window.attributes=window.attributes.apply{layoutInDisplayCutoutMode=if(Build.VERSION.SDK_INT>=30)android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES}
            window.decorView.setOnApplyWindowInsetsListener { _, insets -> cutout=insets.displayCutout?.boundingRects?.filter{it.top<100*resources.displayMetrics.density}?.minByOrNull{kotlin.math.abs(it.centerX()-resources.displayMetrics.widthPixels/2)}; insets }
        }
        setContent { MaterialTheme(colorScheme=darkColorScheme(primary=mint,secondary=Color(0xffb6b4ff),background=ink,surface=Color(0xff181c29),surfaceVariant=Color(0xff303a50),surfaceContainer=Color(0xff253047),surfaceContainerHigh=Color(0xff303b52),onSurface=Color.White)){ MusicApp() } }; window.decorView.requestApplyInsets()
    }
    override fun onResume(){super.onResume();active=true}
    override fun onPause(){active=false;super.onPause()}
    override fun onDestroy(){activityScope.cancel();super.onDestroy()}
    private fun readLocal(uri:Uri):Track {
        val fileName=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0) else null} ?: "Local audio"
        val retriever=MediaMetadataRetriever(); return try { retriever.setDataSource(this,uri); Track(uri.toString(),uri.toString(),retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?:fileName,retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?:"On this device",duration=retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toIntOrNull()?:0,spotify=false) } catch(_:Exception){Track(uri.toString(),uri.toString(),fileName,"On this device",spotify=false)} finally{runCatching{retriever.release()}}
    }
    private fun persistLocal(){prefs.edit().putString("local_tracks",JSONArray().apply{localTracks.forEach{put(JSONObject().put("id",it.id).put("uri",it.uri).put("title",it.title).put("artist",it.artist).put("duration",it.duration))}}.toString()).apply()}
    private fun localCommand(action:String,position:Int=0){ if(MediaPlaybackService.instance!=null)startService(Intent(this,MediaPlaybackService::class.java).setAction(action).putExtra(MediaPlaybackService.EXTRA_POSITION_MS,position)) }
    private fun playLocal(t:Track){
        val queue=JSONArray().apply{localTracks.forEach{put(MediaPlaybackService.PlaybackItem(it.id,it.uri,it.title,it.artist,"",it.duration).toJson())}}
        val intent=Intent(this,MediaPlaybackService::class.java).setAction(MediaPlaybackService.ACTION_PLAY_ITEM).putExtra(MediaPlaybackService.EXTRA_QUEUE_JSON,queue.toString()).putExtra(MediaPlaybackService.EXTRA_INDEX,localTracks.indexOf(t).coerceAtLeast(0))
        ContextCompat.startForegroundService(this,intent)
    }
    private fun localPlayback():Playback { val s=MediaPlaybackService.instance?.snapshotMap()?:return Playback(); val t=s["track"] as? Map<*,*> ?: return Playback(); return Playback(Track(t["id"].toString(),t["uri"].toString(),t["title"].toString(),t["artist"].toString(),duration=(s["durationMs"] as? Number)?.toInt()?:0,spotify=false),s["playing"]==true,(s["positionMs"] as? Number)?.toInt()?:0,(s["durationMs"] as? Number)?.toInt()?:0) }
    private fun openSpotify(t:Track){runCatching{startActivity(Intent(Intent.ACTION_VIEW,Uri.parse("https://open.spotify.com/${if(t.uri.startsWith("spotify:episode:"))"episode" else "track"}/${t.id}")))}}
    private suspend fun googleLogin(client:String):String {
        require(client.isNotBlank()){ "Enter the Google OAuth Web Client ID in Settings." }
        val option=GetSignInWithGoogleOption.Builder(client).build()
        val request=GetCredentialRequest.Builder().addCredentialOption(option).build()
        val result=CredentialManager.create(this).getCredential(this,request)
        val credential=result.credential
        require(credential is androidx.credentials.CustomCredential && credential.type==GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL){"Unexpected Google credential."}
        val google=GoogleIdTokenCredential.createFrom(credential.data)
        // Local profile only; ID token is not persisted or treated as a verified backend session.
        return google.displayName ?: google.id
    }
    @Composable private fun MusicApp(){
        val scope=rememberCoroutineScope()
        var page by remember { mutableStateOf("Home") }; var full by remember{mutableStateOf(false)}
        var connected by remember{mutableStateOf(spotify.connected)}; var spotifyName by remember{mutableStateOf("")}
        var client by remember{mutableStateOf(spotify.clientId)}; var googleClient by remember{mutableStateOf(prefs.getString("google_client","").orEmpty())}; var googleName by remember{mutableStateOf(prefs.getString("google_name","").orEmpty())}
        var error by remember{mutableStateOf("")}; var busy by remember{mutableStateOf(false)}
        var saved by remember{mutableStateOf<List<Track>>(emptyList())}; var playlists by remember{mutableStateOf<List<Playlist>>(emptyList())}; var selectedPlaylist by remember{mutableStateOf<Playlist?>(null)}; var playlistTracks by remember{mutableStateOf<List<Track>>(emptyList())}
        var query by remember{mutableStateOf("")}; var results by remember{mutableStateOf<List<Track>>(emptyList())}; var offset by remember{mutableIntStateOf(0)}; var lastQuery by remember{mutableStateOf("")}; var more by remember{mutableStateOf(false)}
        var remote by remember{mutableStateOf(Playback())}; var local by remember{mutableStateOf(Playback())}; var source by remember{mutableStateOf("auto")}; val playback=if(source=="local" || (source=="auto" && local.track!=null))local else remote
        val historyStore=remember{ListeningHistory(prefs)}
        var history by remember{mutableStateOf(historyStore.load())}
        var sleepDeadline by remember{mutableLongStateOf(0L)}
        var sleepRemaining by remember{mutableLongStateOf(0L)}
        var sleepAtEnd by remember{mutableStateOf(false)}
        var sleepTrack by remember{mutableStateOf("")}
        var queueTracks by remember{mutableStateOf<List<Track>>(emptyList())}
        var mood by remember{mutableStateOf("")}
        var podcastQuery by remember{mutableStateOf("")}
        var podcasts by remember{mutableStateOf<List<Podcast>>(emptyList())}
        var episodes by remember{mutableStateOf<List<Track>>(emptyList())}
        var podcastTitle by remember{mutableStateOf("")}
        var mixName by remember{mutableStateOf("Vibra Mix")}
        var info by remember{mutableStateOf("")}
        var mix by remember{mutableStateOf<List<Track>>(emptyList())}
        var lyrics by remember{mutableStateOf(Lyrics())}
        var lyricStatus by remember{mutableStateOf("")}
        var eq by remember{mutableStateOf<Map<String,Any>>(emptyMap())}
        fun effect(action:String, vararg extras:Pair<String,Any>){
            if(MediaPlaybackService.instance==null)return
            val intent=Intent(this@MainActivity,MediaPlaybackService::class.java).setAction(action)
            extras.forEach{(key,value)->when(value){is Int->intent.putExtra(key,value);is Boolean->intent.putExtra(key,value)}}
            startService(intent)
        }
        var devices by remember{mutableStateOf<List<Device>>(emptyList())}; var deviceDialog by remember{mutableStateOf(false)}
        var islandEnabled by remember{mutableStateOf(prefs.getBoolean("island",true))}; var autoCutout by remember{mutableStateOf(prefs.getBoolean("auto_cutout",true))}; var dx by remember{mutableFloatStateOf(prefs.getFloat("dx",0f))}; var dy by remember{mutableFloatStateOf(prefs.getFloat("dy",0f))}; var islandWidth by remember{mutableFloatStateOf(prefs.getFloat("island_w",132f))}; var islandHeight by remember{mutableFloatStateOf(prefs.getFloat("island_h",34f))}; var expanded by remember{mutableStateOf(false)}; var animate by remember{mutableStateOf(prefs.getBoolean("motion",true))}
        fun saveIsland(){prefs.edit().putBoolean("island",islandEnabled).putBoolean("auto_cutout",autoCutout).putFloat("dx",dx).putFloat("dy",dy).putFloat("island_w",islandWidth).putFloat("island_h",islandHeight).putBoolean("motion",animate).apply()}
        fun runAction(block:suspend ()->Unit){scope.launch{if(busy)return@launch;busy=true;error="";try{block()}catch(e:CancellationException){throw e}catch(e:Exception){error=e.message?:"Request failed"}finally{busy=false}}}
        suspend fun refreshLibrary(){ saved=spotify.saved(); playlists=spotify.playlists(); spotifyName=spotify.profile() }
        fun play(t:Track){ if(t.spotify)runAction{localCommand(MediaPlaybackService.ACTION_PAUSE);spotify.play(t);source="spotify";remote=spotify.playback()} else runAction{if(remote.playing&&connected)spotify.command("pause");playLocal(t);source="local"} }
        fun control(name:String,position:Int=0){if(playback.track?.spotify==false){localCommand(when(name){"pause"->MediaPlaybackService.ACTION_PAUSE;"play"->MediaPlaybackService.ACTION_RESUME;"next"->MediaPlaybackService.ACTION_NEXT;"previous"->MediaPlaybackService.ACTION_PREVIOUS;else->MediaPlaybackService.ACTION_SEEK},position)}else if(connected)runAction{spotify.command(name,position);remote=spotify.playback()}}
        LaunchedEffect(connected){if(connected){try{refreshLibrary()}catch(e:CancellationException){throw e}catch(e:Exception){error=e.message.orEmpty()}}else{saved=emptyList();playlists=emptyList();remote=Playback();spotifyName="";results=emptyList();more=false;selectedPlaylist=null;playlistTracks=emptyList()}}
        LaunchedEffect(active){while(active){local=localPlayback();delay(650)}}
        LaunchedEffect(active,connected){while(active&&connected){if(!busy){try{remote=spotify.playback()}catch(e:CancellationException){throw e}catch(_:Exception){}};delay(5000)}}
        LaunchedEffect(playback.track?.id,playback.playing,active){
            val t=playback.track ?: return@LaunchedEffect
            if(!playback.playing||!active)return@LaunchedEffect
            while(true){delay(1000);val now=System.currentTimeMillis();val first=history.firstOrNull();history=if(first!=null && first.track.id==t.id && now-first.at<3600000)listOf(first.copy(seconds=first.seconds+1))+history.drop(1) else listOf(ListenEntry(t,now,1))+history.take(499);if((history.firstOrNull()?.seconds ?: 0)%5==0)historyStore.save(history)}
        }
        LaunchedEffect(sleepDeadline){if(sleepDeadline>0){while(System.currentTimeMillis()<sleepDeadline){sleepRemaining=(sleepDeadline-System.currentTimeMillis()).coerceAtLeast(0)/1000;delay(500)};control("pause");sleepDeadline=0;sleepRemaining=0}}
        LaunchedEffect(playback.track?.id,sleepAtEnd){if(sleepAtEnd && playback.track?.id!=sleepTrack && playback.track!=null){control("pause");sleepAtEnd=false}}
        LaunchedEffect(page,playback.track?.id){if(page=="Lyrics"){lyrics=Lyrics();lyricStatus="Loading lyrics…";val t=playback.track;if(t==null){lyricStatus="Play a song first"}else try{lyrics=fetchLyrics(t);lyricStatus=if(lyrics.lines.isEmpty()&&lyrics.plain.isBlank())"No lyrics found" else "LRCLIB"}catch(e:CancellationException){throw e}catch(e:Exception){lyricStatus=e.message?:"Lyrics unavailable"}}}
        LaunchedEffect(page){while(page=="Audio effects"){eq=MediaPlaybackService.instance?.equalizerCapabilities().orEmpty();delay(700)}}
        BackHandler(full||expanded||selectedPlaylist!=null||page!="Home"){when{expanded->expanded=false;full->full=false;selectedPlaylist!=null->selectedPlaylist=null;else->page="Home"}}
        BoxWithConstraints(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xff253653),Color(0xff131c31),Color(0xff28223e),ink)))){
            val density=LocalDensity.current
            val statusTop=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val cameraX=if(autoCutout)cutout?.let{with(density){(it.centerX()-resources.displayMetrics.widthPixels/2).toDp().value}}?:0f else 0f
            val cameraY=if(autoCutout)cutout?.let{with(density){it.top.toDp().value}}?:4f else 4f
            val cameraWidth=if(autoCutout)cutout?.let{with(density){it.width().toDp().value}+20f}?:0f else 0f
            val cameraHeight=if(autoCutout)cutout?.let{with(density){it.height().toDp().value}+8f}?:0f else 0f
            val targetWidth=if(expanded)minOf(342f,(maxWidth.value-20f).coerceAtLeast(1f)) else maxOf(islandWidth,cameraWidth).coerceAtMost((maxWidth.value-12f).coerceAtLeast(1f))
            val targetHeight=if(expanded)118f else maxOf(islandHeight,cameraHeight)
            val xLimit=((maxWidth.value-targetWidth)/2).coerceAtLeast(0f)
            val islandX=(cameraX+dx).coerceIn(-xLimit,xLimit)
            val islandY=(cameraY+dy).coerceIn(0f,110f)
            val contentTop=if(islandEnabled)maxOf(statusTop.value,islandY+maxOf(islandHeight,cameraHeight)+12).dp else statusTop
            Column(Modifier.fillMaxSize().padding(top=contentTop).navigationBarsPadding().padding(horizontal=18.dp)){
                Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("VIBRA  /  NATIVE",color=mint,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=2.sp);Text(if(full)"Now playing" else page,fontSize=32.sp,fontWeight=FontWeight.Bold,color=Color.White)};IconButton(onClick={full=false;page="Settings"}){Icon(Icons.Default.Settings,"Settings")}}
                if(error.isNotBlank()||localError.isNotBlank()){Glass(Modifier.fillMaxWidth()){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Text(error.ifBlank{localError},Modifier.weight(1f),color=Color(0xffffc3cc),fontSize=13.sp);IconButton(onClick={error="";localError=""}){Icon(Icons.Default.Close,"Dismiss")}}}}
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom=6.dp),color=mint)
                Box(Modifier.weight(1f).fillMaxWidth()){
                    AnimatedContent(targetState=if(full)"Player" else page,transitionSpec={if(animate)(fadeIn(tween(220))+slideInVertically(tween(270)){it/12}).togetherWith(fadeOut(tween(150))) else EnterTransition.None.togetherWith(ExitTransition.None)},label="screen"){screen->
                        Glass(Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().padding(12.dp)) {
                        when(screen){
                            "Home"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=12.dp)){
                                item{Glass(Modifier.fillMaxWidth()){Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Your sound,\nyour space.",fontSize=34.sp,lineHeight=38.sp,fontWeight=FontWeight.Bold);Text(if(googleName.isNotBlank())"Hello, $googleName" else if(spotifyName.isNotBlank())"Hello, $spotifyName" else "Connect your account or play local audio.",color=muted);if(!connected)Button(onClick={page="Settings"}){Text("Connect Spotify")};OutlinedButton(onClick={picker.launch(arrayOf("audio/*"))}){Text("Import local music")}}}}
                                item{Section("Your listening");Glass(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){listOf("Smart DJ","Podcasts","Recently played","Listening stats","Queue","Sleep timer","Audio effects","Lyrics","Offline center").forEach{dest->TextButton(onClick={page=dest;full=false}){Text(dest)}}}}}
                                item{Section("Saved on Spotify")};if(saved.isEmpty())item{Text("Connect Spotify to load saved tracks.",color=muted)};items(saved.take(12)){TrackRow(it,{play(it)},{openSpotify(it)})}
                                item{Section("On this device")};items(localTracks.take(8)){TrackRow(it,{play(it)},{})}
                            }
                            "Search"->LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){
                                item{OutlinedTextField(query,{query=it},Modifier.fillMaxWidth(),singleLine=true,label={Text("Search songs on Spotify")},trailingIcon={IconButton(onClick={if(connected&&query.isNotBlank())runAction{lastQuery=query.trim();offset=0;results=spotify.search(lastQuery);more=results.size==10}}){Icon(Icons.Default.Search,"Search")}})}
                                item{Button(enabled=connected&&query.isNotBlank()&&!busy,onClick={runAction{lastQuery=query.trim();offset=0;results=spotify.search(lastQuery);more=results.size==10}}){Text("Search Spotify")}}
                                if(!connected)item{Text("Connect Spotify from Settings.",color=muted)};items(results){TrackRow(it,{play(it)},{openSpotify(it)})};if(more)item{OutlinedButton(onClick={runAction{val next=offset+10;val batch=spotify.search(lastQuery,next);offset=next;results=results+batch;more=batch.size==10}}){Text("Load more")}}
                                item{Section("Local matches")};items(localTracks.filter{query.isBlank()||it.title.contains(query,true)||it.artist.contains(query,true)}){TrackRow(it,{play(it)},{})}
                            }
                            "Library"->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){
                                if(selectedPlaylist!=null){item{TextButton(onClick={selectedPlaylist=null}){Text("‹ All playlists")};Section(selectedPlaylist?.title.orEmpty())};items(playlistTracks){TrackRow(it,{play(it)},{openSpotify(it)})}}
                                else{item{Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Section("Playlists");Spacer(Modifier.weight(1f));TextButton(onClick={if(connected)runAction{refreshLibrary()}}){Text("Refresh")}}};items(playlists){p->Glass(Modifier.fillMaxWidth().clickable{runAction{playlistTracks=spotify.playlist(p.id);selectedPlaylist=p}}){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Art(p.art,52);Spacer(Modifier.width(12.dp));Text(p.title,Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null)}}};item{Section("Liked songs")};items(saved){TrackRow(it,{play(it)},{openSpotify(it)})};item{Row(verticalAlignment=Alignment.CenterVertically){Section("Local music");Spacer(Modifier.weight(1f));TextButton(onClick={picker.launch(arrayOf("audio/*"))}){Text("Import")}}};items(localTracks){TrackRow(it,{play(it)},{})}}
                            }
                            "Settings"->LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=16.dp)){
                                item{Section("Accounts")};item{Glass(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text(if(connected)"Spotify connected • $spotifyName" else "Spotify",fontWeight=FontWeight.Bold);OutlinedTextField(client,{client=it},Modifier.fillMaxWidth(),label={Text("Spotify Client ID")},singleLine=true);Text("Redirect: http://127.0.0.1:8080/callback",fontSize=12.sp,color=muted);Button(enabled=!busy&&client.isNotBlank(),onClick={runAction{spotify.clientId=client;connected=spotify.connected;spotify.login(this@MainActivity);connected=true;refreshLibrary()}}){Text(if(connected)"Reconnect Spotify" else "Log in with Spotify")};if(connected)TextButton(onClick={if(!busy){spotify.logout();connected=false;source="auto"}}){Text("Disconnect Spotify")};Divider();Text(if(googleName.isBlank())"Google profile" else "Google: $googleName",fontWeight=FontWeight.Bold);OutlinedTextField(googleClient,{googleClient=it},Modifier.fillMaxWidth(),singleLine=true,label={Text("Google Web Client ID")});OutlinedButton(enabled=!busy&&googleClient.isNotBlank(),onClick={runAction{prefs.edit().putString("google_client",googleClient.trim()).apply();googleName=googleLogin(googleClient.trim());prefs.edit().putString("google_name",googleName).apply()}}){Text("Sign in with Google")};if(googleName.isNotBlank())TextButton(onClick={runAction{CredentialManager.create(this@MainActivity).clearCredentialState(ClearCredentialStateRequest());googleName="";prefs.edit().remove("google_name").apply()}}){Text("Sign out Google")};Text("Google is a local profile; Spotify access requires separate authorization.",color=muted,fontSize=12.sp)}}}
                                item{Section("Dynamic Island")};item{Glass(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Toggle("Show Dynamic Island",islandEnabled){islandEnabled=it;saveIsland()};Toggle("Auto-align to camera cutout",autoCutout){autoCutout=it;saveIsland()};Text(if(cutout==null)"No cutout reported • center fallback" else "Camera cutout detected",fontSize=12.sp,color=muted);SettingSlider("Horizontal offset",dx,-100f..100f,{dx=it;saveIsland()});SettingSlider("Vertical offset",dy,-30f..80f,{dy=it;saveIsland()});SettingSlider("Width",islandWidth,100f..240f,{islandWidth=it;saveIsland()});SettingSlider("Height",islandHeight,26f..64f,{islandHeight=it;saveIsland()});Toggle("Spring animations",animate){animate=it;saveIsland()};TextButton(onClick={dx=0f;dy=0f;islandWidth=132f;islandHeight=34f;autoCutout=true;saveIsland()}){Text("Reset alignment")}}}}
                                item{Section("Playback")};item{Glass(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp)){Text("Spotify Connect",fontWeight=FontWeight.Bold);OutlinedButton(enabled=connected&&!busy,onClick={runAction{devices=spotify.devices();deviceDialog=true}}){Text("Choose Spotify device")};Text("Spotify playback runs on the official Spotify player. Local audio plays directly in Vibra.",fontSize=12.sp,color=muted)}}}
                            }
                            "Recently played"->LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){item{Text("Listening history on this device",color=muted)};items(history.distinctBy{it.track.id}){e->TrackRow(e.track,{play(e.track)},{if(e.track.spotify)openSpotify(e.track)})}}
                            "Listening stats"->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){item{Section("Listening time (app observed)");Text("${history.sumOf{it.seconds}/60} minutes",fontSize=30.sp);Text("${history.map{it.track.id}.distinct().size} unique tracks");Section("Top artists")};items(history.groupBy{it.track.artist}.entries.sortedByDescending{e->e.value.sumOf{it.seconds}}.take(15)){e->Text("${e.key} • ${e.value.sumOf{it.seconds}/60} min")}}
                            "Offline center"->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){item{Section("On this device");Text("Local audio works offline. Spotify audio is not downloaded.",color=muted);Button(onClick={picker.launch(arrayOf("audio/*"))}){Text("Import audio")}};items(localTracks){TrackRow(it,{play(it)},{})}}
                            "Podcasts"->LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){item{OutlinedTextField(podcastQuery,{podcastQuery=it},Modifier.fillMaxWidth(),label={Text("Search podcasts")});Button(enabled=connected&&podcastQuery.isNotBlank()&&!busy,onClick={runAction{podcasts=spotify.podcasts(podcastQuery.trim());episodes=emptyList();podcastTitle=""}}){Text("Search shows")};if(podcastTitle.isNotBlank())TextButton(onClick={podcastTitle="";episodes=emptyList()}){Text("Back to shows")}};if(podcastTitle.isBlank()){items(podcasts){p->Glass(Modifier.fillMaxWidth().clickable{runAction{episodes=spotify.episodes(p.id);podcastTitle=p.title}}){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){Art(p.art,56);Column(Modifier.weight(1f).padding(8.dp)){Text(p.title);Text(p.publisher,color=muted)}}}}}else{item{Section(podcastTitle)};items(episodes){t->TrackRow(t,{play(t)},{openSpotify(t)})}}}
                            "Smart DJ"->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){item{Text("Build a mix from Spotify search (not AI-generated recommendations)",color=muted);OutlinedTextField(mood,{mood=it},Modifier.fillMaxWidth(),label={Text("Artist, genre or mood")});Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Indonesia galau","Chill","Throwback").forEach{m->TextButton(onClick={mood=m}){Text(m)}}};Button(enabled=connected&&mood.isNotBlank()&&!busy,onClick={runAction{mix=spotify.search(mood.trim())}}){Text("Generate mix")};OutlinedButton(enabled=connected&&mix.isNotEmpty()&&!busy,onClick={runAction{localCommand(MediaPlaybackService.ACTION_PAUSE);spotify.playMix(mix);source="spotify";remote=spotify.playback()}}){Text("Play mix")};OutlinedTextField(mixName,{mixName=it},Modifier.fillMaxWidth(),label={Text("Private playlist name")});OutlinedButton(enabled=connected&&mix.isNotEmpty()&&mixName.isNotBlank()&&!busy,onClick={runAction{spotify.saveMix(mixName.trim(),mix);info="Playlist saved";refreshLibrary()}}){Text("Save mix to Spotify")};if(info.isNotBlank())Text(info,color=mint)};items(mix){TrackRow(it,{play(it)},{openSpotify(it)})}}
                            "Queue"->LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){item{Text("Spotify remote queue / local library order",color=muted);Button(enabled=connected&&!busy,onClick={runAction{queueTracks=spotify.queue()}}){Text("Refresh Spotify queue")}};items(if(playback.track?.spotify==false)localTracks else queueTracks){TrackRow(it,{play(it)},{if(it.spotify)openSpotify(it)})}}
                            "Sleep timer"->Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Timer active while Vibra process is alive; Spotify timing depends on network.",color=muted);Text(if(sleepAtEnd)"Stop at track change" else if(sleepDeadline>0)"${sleepRemaining/60}:${(sleepRemaining%60).toString().padStart(2,'0')} remaining" else "Timer off",fontSize=24.sp);listOf(5,10,15,30,45,60).forEach{min->OutlinedButton(onClick={sleepAtEnd=false;sleepDeadline=System.currentTimeMillis()+min*60000L}){Text("$min minutes")}};OutlinedButton(enabled=playback.track!=null,onClick={sleepDeadline=0;sleepTrack=playback.track?.id.orEmpty();sleepAtEnd=true}){Text("End of track (app active)")};TextButton(onClick={sleepDeadline=0;sleepAtEnd=false}){Text("Cancel timer")}}
                            "Lyrics"->{val listState=rememberLazyListState();val current=lyrics.lines.indexOfLast{it.time<=playback.position};LaunchedEffect(current){if(current>=0)listState.animateScrollToItem(current+1)};LazyColumn(state=listState,verticalArrangement=Arrangement.spacedBy(12.dp)){item{Text(playback.track?.title.orEmpty(),fontSize=24.sp);Text(lyricStatus,color=muted)};if(lyrics.lines.isNotEmpty()){items(lyrics.lines.size){i->val line=lyrics.lines[i];Text(line.text,Modifier.fillMaxWidth().clickable{control("seek",line.time)}.padding(vertical=8.dp),fontSize=if(i==current)24.sp else 19.sp,color=if(i==current)mint else muted,fontWeight=if(i==current)FontWeight.Bold else FontWeight.Normal)}}else item{Text(lyrics.plain)}}}
                            "Audio effects"->LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){item{Text("Local playback only. Start a local song to configure device audio effects.",color=muted);Toggle("Equalizer",eq["enabled"]==true){effect(MediaPlaybackService.ACTION_SET_EQ_ENABLED,MediaPlaybackService.EXTRA_ENABLED to it)}};if(eq["supported"]==true){val bands=(eq["bands"] as? List<*>)?.mapNotNull{it as? Map<*,*>}.orEmpty();val min=(eq["minLevel"] as? Number)?.toFloat()?:-1500f;val max=(eq["maxLevel"] as? Number)?.toFloat()?:1500f;items(bands){b->val i=(b["index"] as Number).toInt();var level by remember(i){mutableFloatStateOf((b["level"] as Number).toFloat())};Column{Text("${b["frequencyHz"]} Hz • ${level/100} dB");Slider(level,{level=it},valueRange=min..max,onValueChangeFinished={effect(MediaPlaybackService.ACTION_SET_EQ_BAND,MediaPlaybackService.EXTRA_BAND to i,MediaPlaybackService.EXTRA_LEVEL to level.roundToInt())})}};item{Section("Presets");(eq["presets"] as? List<*>)?.forEach{v->val b=v as? Map<*,*>;val i=(b?.get("index") as? Number)?.toInt();if(i!=null)TextButton(onClick={effect(MediaPlaybackService.ACTION_USE_EQ_PRESET,MediaPlaybackService.EXTRA_PRESET to i)}){Text(b?.get("name").toString())}}}};item{var bass by remember{mutableFloatStateOf((eq["bassStrength"] as? Number)?.toFloat()?:0f)};Text("Bass boost");Slider(bass,{bass=it},valueRange=0f..1000f,enabled=eq["bassSupported"]==true,onValueChangeFinished={effect(MediaPlaybackService.ACTION_SET_BASS,MediaPlaybackService.EXTRA_STRENGTH to bass.roundToInt())});var fade by remember{mutableFloatStateOf((eq["crossfadeMs"] as? Number)?.toFloat()?:0f)};Text("Crossfade ${(fade/1000).roundToInt()} s (0 = gapless)");Slider(fade,{fade=it},valueRange=0f..10000f,steps=9,onValueChangeFinished={effect(MediaPlaybackService.ACTION_SET_CROSSFADE,MediaPlaybackService.EXTRA_CROSSFADE_MS to fade.roundToInt())})}}
                            "Player"->Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(18.dp)){
                                val t=playback.track; if(t==null){Text("Nothing playing",color=muted);TextButton(onClick={full=false}){Text("Back")}}else{Art(t.art, minOf(320,maxWidth.value.toInt()-48));Text(t.title,fontSize=27.sp,fontWeight=FontWeight.Bold,maxLines=2);Text(t.artist,color=muted);Seek(playback){control("seek",it)};Controls(playback,{control(it)});Row{TextButton(onClick={full=false;page="Lyrics"}){Text("Lyrics")};TextButton(onClick={full=false;page="Queue"}){Text("Queue")};TextButton(onClick={full=false;page="Sleep timer"}){Text("Timer")}};if(t.spotify)TextButton(onClick={runAction{spotify.enqueue(t)}}){Text("Add to Spotify queue")};if(t.spotify)TextButton(onClick={openSpotify(t)}){Text("Open in Spotify ↗")};TextButton(onClick={full=false}){Text("Close player")}}
                            }
                        }
                            }
                        }
                    }
                }
                if(!full&&playback.track!=null){Glass(Modifier.fillMaxWidth().padding(vertical=6.dp)){Row(Modifier.clickable{full=true}.padding(10.dp),verticalAlignment=Alignment.CenterVertically){Art(playback.track?.art.orEmpty(),48);Column(Modifier.weight(1f).padding(horizontal=12.dp)){Text(playback.track?.title.orEmpty(),maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold);Text(playback.track?.artist.orEmpty(),maxLines=1,overflow=TextOverflow.Ellipsis,color=muted,fontSize=12.sp)};IconButton(onClick={control(if(playback.playing)"pause" else "play")}){Icon(if(playback.playing)Icons.Default.Pause else Icons.Default.PlayArrow,"Play or pause")};IconButton(onClick={control("next")}){Icon(Icons.Default.SkipNext,"Next")}}}}
                Glass(Modifier.fillMaxWidth().padding(bottom=8.dp)){Row(Modifier.fillMaxWidth().padding(4.dp),horizontalArrangement=Arrangement.SpaceEvenly){listOf("Home" to Icons.Default.Home,"Search" to Icons.Default.Search,"Library" to Icons.Default.LibraryMusic,"Settings" to Icons.Default.Settings).forEach{(name,icon)->Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if(page==name&&!full)Color.White.copy(alpha=.10f) else Color.Transparent).clickable{page=name;full=false;selectedPlaylist=null}.padding(vertical=10.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(icon,name,tint=if(page==name&&!full)mint else muted);Text(name,fontSize=11.sp,color=if(page==name&&!full)mint else muted)}}}}
            }
            if(islandEnabled){
                val w by animateDpAsState(targetWidth.dp,if(animate)spring(dampingRatio=.78f,stiffness=Spring.StiffnessMediumLow)else snap(),label="island width");val h by animateDpAsState(targetHeight.dp,if(animate)spring(dampingRatio=.78f,stiffness=Spring.StiffnessMediumLow)else snap(),label="island height")
                Surface(Modifier.align(Alignment.TopCenter).offset(islandX.dp,islandY.dp).size(w,h),shape=RoundedCornerShape(if(expanded)28.dp else 100.dp),color=Color.Black,border=BorderStroke(1.dp,Color.White.copy(alpha=.16f)),shadowElevation=8.dp){
                    if(expanded){Column(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=8.dp),verticalArrangement=Arrangement.Bottom){Row(verticalAlignment=Alignment.CenterVertically){Text(playback.track?.title?:"Vibra Music",Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=14.sp,color=Color.White);IconButton(onClick={expanded=false},modifier=Modifier.size(30.dp)){Icon(Icons.Default.Close,"Collapse",tint=Color.White)}};Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){IconButton(onClick={control("previous")}){Icon(Icons.Default.SkipPrevious,"Previous",tint=Color.White)};IconButton(onClick={control(if(playback.playing)"pause" else "play")}){Icon(if(playback.playing)Icons.Default.Pause else Icons.Default.PlayArrow,"Play or pause",tint=mint)};IconButton(onClick={control("next")}){Icon(Icons.Default.SkipNext,"Next",tint=Color.White)};IconButton(onClick={full=true;expanded=false}){Icon(Icons.Default.OpenInFull,"Open player",tint=Color.White)}}}}
                    else{Row(Modifier.fillMaxSize().clickable{expanded=true}.padding(horizontal=9.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Icon(Icons.Default.MusicNote,"Expand island",Modifier.size(15.dp),tint=mint);Spacer(Modifier.weight(1f));PulseBars(playback.playing&&animate)}}
                }
            }
        }
        if(deviceDialog)AlertDialog(containerColor=Color(0xff26324a),shape=RoundedCornerShape(28.dp),onDismissRequest={deviceDialog=false},title={Text("Spotify devices")},text={Column{if(devices.isEmpty())Text("Open Spotify on a device first.");devices.forEach{d->TextButton(onClick={deviceDialog=false;runAction{spotify.transfer(d.id);remote=spotify.playback()}}){Text(d.name+if(d.active)" • Active" else "")}}}},confirmButton={TextButton(onClick={deviceDialog=false}){Text("Close")}})
    }
}
@Composable private fun Glass(modifier:Modifier=Modifier,content:@Composable ()->Unit){val shape=RoundedCornerShape(25.dp);Box(modifier.clip(shape).background(Brush.linearGradient(listOf(glass.copy(alpha=.15f),glass.copy(alpha=.045f)))).border(1.dp,Brush.linearGradient(listOf(Color.White.copy(alpha=.26f),Color.White.copy(alpha=.05f))),shape)){content()}}
@Composable private fun Section(s:String){Text(s,fontSize=19.sp,fontWeight=FontWeight.Bold,color=Color.White,modifier=Modifier.padding(top=6.dp,bottom=4.dp))}
@Composable private fun Art(url:String,size:Int){Box(Modifier.size(size.coerceAtLeast(40).dp).clip(RoundedCornerShape(14.dp)).background(Color(0xff343a4c)),contentAlignment=Alignment.Center){if(url.isNotBlank())AsyncImage(model=url,contentDescription="Album artwork",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)else Icon(Icons.Default.MusicNote,null,tint=mint,modifier=Modifier.size((size/2).coerceIn(20,90).dp))}}
@Composable private fun TrackRow(t:Track,play:()->Unit,open:()->Unit){Glass(Modifier.fillMaxWidth()){Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically){Art(t.art,52);Column(Modifier.weight(1f).clickable(onClick=play).padding(horizontal=12.dp)){Text(t.title,maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold);Text(t.artist,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=12.sp,color=muted);if(t.spotify)Text("Spotify",color=mint,fontSize=10.sp)};if(t.spotify)IconButton(onClick=open){Icon(Icons.Default.OpenInNew,"Open track in Spotify",modifier=Modifier.size(18.dp))};IconButton(onClick=play){Icon(Icons.Default.PlayArrow,"Play")}}}}
@Composable private fun Toggle(label:String,checked:Boolean,change:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),fontSize=14.sp);Switch(checked=checked,onCheckedChange=change)}}
@Composable private fun SettingSlider(label:String,value:Float,range:ClosedFloatingPointRange<Float>,change:(Float)->Unit){Text("$label  ${value.roundToInt()} dp",fontSize=13.sp,color=muted);Slider(value=value,onValueChange=change,valueRange=range)}
@Composable private fun PulseBars(playing:Boolean){val transition=rememberInfiniteTransition(label="wave");val pulse by transition.animateFloat(.25f,1f,infiniteRepeatable(tween(480),RepeatMode.Reverse),label="wave pulse");Row(horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically){for(i in 0..3)Box(Modifier.width(2.dp).height((if(playing)6f+12f*(if(i%2==0)pulse else 1f-pulse) else 5f).dp).clip(CircleShape).background(mint))}}
@Composable private fun Controls(p:Playback,control:(String)->Unit){Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(24.dp)){IconButton(onClick={control("previous")}){Icon(Icons.Default.SkipPrevious,"Previous",Modifier.size(36.dp))};FilledIconButton(onClick={control(if(p.playing)"pause" else "play")},modifier=Modifier.size(76.dp)){Icon(if(p.playing)Icons.Default.Pause else Icons.Default.PlayArrow,"Play or pause",Modifier.size(40.dp))};IconButton(onClick={control("next")}){Icon(Icons.Default.SkipNext,"Next",Modifier.size(36.dp))}}}
private fun clock(ms:Int):String{val s=ms.coerceAtLeast(0)/1000;return "%d:%02d".format(s/60,s%60)}
@Composable private fun Seek(p:Playback,seek:(Int)->Unit){var dragging by remember(p.track?.id){mutableStateOf(false)};var pos by remember(p.track?.id){mutableFloatStateOf(0f)};Column(Modifier.fillMaxWidth()){Slider(value=if(dragging)pos else p.position.toFloat().coerceIn(0f,p.duration.coerceAtLeast(1).toFloat()),onValueChange={dragging=true;pos=it},onValueChangeFinished={seek(pos.toInt());dragging=false},valueRange=0f..p.duration.coerceAtLeast(1).toFloat(),enabled=p.duration>0);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(clock(if(dragging)pos.toInt() else p.position),color=muted,fontSize=12.sp);Text(clock(p.duration),color=muted,fontSize=12.sp)}}}
