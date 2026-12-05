package com.cosmic.proxy

import android.os.Bundle
import android.content.Context
import android.os.StrictMode
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*
import java.net.InetSocketAddress
import java.net.Socket
import java.security.MessageDigest
import java.util.concurrent.Executors

private val io = Executors.newFixedThreadPool(4)
private val http = OkHttpClient.Builder().callTimeout(java.time.Duration.ofSeconds(20)).build()
private const val API = BuildConfig.API_BASE_URL
private fun request(path:String, method:String="GET", token:String?=null, body:JSONObject?=null): JSONObject {
    require(API.startsWith("https://")) { "Set API_BASE_URL to your HTTPS backend URL in app/build.gradle.kts" }
    val b=Request.Builder().url(API.trimEnd('/')+path)
    if(token!=null) b.header("Authorization","Bearer $token")
    val rb=body?.toString()?.toRequestBody("application/json".toMediaType())
    when(method){"POST"->b.post(rb?:"{}".toRequestBody("application/json".toMediaType()));"PATCH"->b.patch(rb?:"{}".toRequestBody("application/json".toMediaType()));else->b.get()}
    http.newCall(b.build()).execute().use { r -> val txt=r.body?.string().orEmpty(); if(!r.isSuccessful) throw Exception(JSONObject(txt.ifBlank{"{}"}).optString("detail","Request failed (${r.code})")); return JSONObject(txt.ifBlank{"{}"}) }
}
private fun JSONObject.str(k:String)=optString(k,"")

class MainActivity:ComponentActivity(){ override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState); setContent { CosmicApp(this) } } }

@Composable fun CosmicApp(ctx:Context){
    val prefs=remember { ctx.getSharedPreferences("cosmic",Context.MODE_PRIVATE) }
    var token by remember { mutableStateOf(prefs.getString("token",null)) }
    var user by remember { mutableStateOf<JSONObject?>(null) }
    var page by remember { mutableStateOf("auth") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    LaunchedEffect(token){ CosmicSession.token=token; if(token!=null){busy=true; io.execute { try { val u=request("/auth/me",token=token); android.os.Handler(ctx.mainLooper).post { user=u;page="home";busy=false } } catch(e:Exception){android.os.Handler(ctx.mainLooper).post { token=null;prefs.edit().remove("token").apply();busy=false } } } } }
    MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFB14CFF),secondary=Color(0xFFDAA9FF),background=Color(0xFF08060D),surface=Color(0xFF15111E))) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF090611),Color(0xFF160B26),Color(0xFF07050B))))) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically){ Icon(Icons.Default.AutoAwesome,null,tint=Color(0xFFC77AFF),modifier=Modifier.size(28.dp)); Spacer(Modifier.width(9.dp)); Text("COSMIC",fontSize=22.sp,fontWeight=FontWeight.Black,color=Color.White); Text(" PROXY GENERATOR",fontSize=12.sp,color=Color(0xFFD5B8FF),fontWeight=FontWeight.Bold) }
                Spacer(Modifier.height(18.dp))
                AnimatedContent(targetState=page,transitionSpec={fadeIn(tween(220))+slideInHorizontally { it/12 } togetherWith fadeOut(tween(160))},label="page") { p ->
                    when(p){
                        "auth" -> AuthScreen(busy,message,{m->message=m},{username,password,register-> busy=true;io.execute{try{val res=request(if(register)"/auth/register" else "/auth/login","POST",body=JSONObject().put("username",username).put("password",password));val t=res.str("token");android.os.Handler(ctx.mainLooper).post{token=t;prefs.edit().putString("token",t).apply();user=res.getJSONObject("user");page="home";busy=false;message=""}}catch(e:Exception){android.os.Handler(ctx.mainLooper).post{busy=false;message=e.message?:"Connection error"}}}})
                        "home" -> HomeScreen(user,busy,message,{m->message=m},{page=it},{ val t=token; if(t!=null){busy=true;io.execute{try{request("/auth/logout","POST",t);android.os.Handler(ctx.mainLooper).post{token=null;user=null;page="auth";busy=false}}catch(_:Exception){android.os.Handler(ctx.mainLooper).post{token=null;user=null;page="auth";busy=false}}}} })
                        "admin" -> AdminScreen(token?:"",{page="home"},{m->message=m})
                        "proxy" -> ProxyScreen({page="home"},{m->message=m})
                        else -> AuthScreen(busy,message,{message=it},{_,_,_->})
                    }
                }
                if(message.isNotBlank()) { Spacer(Modifier.height(12.dp)); Text(message,color=Color(0xFFFFC1D5),fontSize=13.sp) }
            }
            if(busy) Box(Modifier.fillMaxSize().background(Color(0x99090611)),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){CircularProgressIndicator(color=Color(0xFFBD6CFF));Spacer(Modifier.height(12.dp));Text("SYNCING COSMIC SYSTEM",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)}}
        }
    }
}

@Composable private fun Panel(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit){Column(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xFF21172F),Color(0xFF100D18)))).border(1.dp,Color(0x55B66BFF),RoundedCornerShape(22.dp)).padding(17.dp),content=content)}
@Composable private fun Field(value:String,onChange:(String)->Unit,label:String,secret:Boolean=false){OutlinedTextField(value,onChange,label={Text(label)},modifier=Modifier.fillMaxWidth(),singleLine=true,visualTransformation=if(secret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=Color(0xFFB14CFF),unfocusedBorderColor=Color(0xFF51415F),focusedTextColor=Color.White,unfocusedTextColor=Color.White,focusedLabelColor=Color(0xFFD9B4FF),unfocusedLabelColor=Color.LightGray))}
@Composable private fun Action(text:String,icon:@Composable (() -> Unit)?=null,enabled:Boolean=true,onClick:()->Unit){Button(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().height(50.dp),shape=RoundedCornerShape(15.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF8E35D6),contentColor=Color.White)){if(icon!=null){icon();Spacer(Modifier.width(8.dp))};Text(text,fontWeight=FontWeight.Bold)}}
@Composable private fun AuthScreen(busy:Boolean,msg:String,onMsg:(String)->Unit,onSubmit:(String,String,Boolean)->Unit){var username by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var register by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally){Spacer(Modifier.height(22.dp));Image(painterResource(R.drawable.cosmic_logo),contentDescription="Cosmic logo",modifier=Modifier.size(118.dp).clip(RoundedCornerShape(28.dp)),contentScale=androidx.compose.ui.layout.ContentScale.Crop);Spacer(Modifier.height(16.dp));Text("COSMIC PROXY GENERATOR",fontSize=21.sp,fontWeight=FontWeight.Black,color=Color.White);Text("SECURE ACCESS • MANUAL PLANS • 1-HOUR TRIAL",fontSize=9.sp,color=Color(0xFFD0A6FF));Spacer(Modifier.height(25.dp));Panel {Text(if(register)"Create your account" else "Welcome back",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Color.White);Spacer(Modifier.height(14.dp));Field(username,{username=it},"Username");Spacer(Modifier.height(10.dp));Field(password,{password=it},"Password (8+ characters)",true);Spacer(Modifier.height(16.dp));Action(if(register)"CREATE ACCOUNT • START 1H TRIAL" else "LOGIN",enabled=!busy){onMsg("");onSubmit(username,password,register)};TextButton(onClick={register=!register;onMsg("")},modifier=Modifier.align(Alignment.CenterHorizontally)){Text(if(register)"Already have an account? Login" else "New here? Create account",color=Color(0xFFD5B3FF))} };Spacer(Modifier.height(18.dp));Text("Need a plan or assistance?",color=Color.LightGray);Text("Telegram: @LEGITCosmicDev",color=Color(0xFFD1A0FF),fontWeight=FontWeight.Bold)} }
@Composable private fun HomeScreen(user:JSONObject?,busy:Boolean,msg:String,onMsg:(String)->Unit,navigate:(String)->Unit,logout:()->Unit){val u=user?:JSONObject();val active=u.optBoolean("access_active");var code by remember{mutableStateOf("")};val admin=u.str("role")=="admin"
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())){Panel {Text("DASHBOARD",color=Color(0xFFCFA0FF),fontSize=11.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp));Text("Hello, ${u.str("username")}",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.height(12.dp));Row(verticalAlignment=Alignment.CenterVertically){Text("ACCESS STATUS",color=Color.LightGray,fontSize=11.sp);Spacer(Modifier.weight(1f));Text(if(active)"ACTIVE" else "EXPIRED",color=if(active)Color(0xFF83F0B0) else Color(0xFFFF8C9E),fontWeight=FontWeight.Black)};Text("Plan: ${u.str("plan").ifBlank { if(u.optLong("trial_started")>0)"Free Trial" else "No plan" }}",color=Color.White);Text("Access until: ${if(u.optLong("access_until")>0)java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.US).format(java.util.Date(u.optLong("access_until")*1000)) else "—"}",color=Color.LightGray,fontSize=12.sp);Spacer(Modifier.height(12.dp));Text("Plans are assigned manually by the admin after payment.",color=Color(0xFFD4BDEB),fontSize=12.sp)}
        Spacer(Modifier.height(14.dp));Panel {Text("REDEEM ACCESS CODE",color=Color.White,fontWeight=FontWeight.Bold);Spacer(Modifier.height(10.dp));Field(code,{code=it},"Enter your access code");Spacer(Modifier.height(10.dp));Action("REDEEM CODE"){val token=CosmicSession.token; if(token==null)onMsg("Please login again") else {onMsg("Redeeming...");io.execute{try{val r=request("/access/redeem","POST",token,JSONObject().put("code",code));android.os.Handler(android.os.Looper.getMainLooper()).post{onMsg("Access activated!");code=""}}catch(e:Exception){android.os.Handler(android.os.Looper.getMainLooper()).post{onMsg(e.message?:"Redeem failed")}}}}} }
        Spacer(Modifier.height(14.dp));Action("OPEN PROXY TOOL",{Icon(Icons.Default.Security,null)}){navigate("proxy")};if(admin){Spacer(Modifier.height(10.dp));Action("ADMIN CONTROL PANEL",{Icon(Icons.Default.AdminPanelSettings,null)}){navigate("admin")}};Spacer(Modifier.height(10.dp));OutlinedButton(onClick=logout,modifier=Modifier.fillMaxWidth()){Text("LOG OUT")};Spacer(Modifier.height(12.dp));Text("Support: @LEGITCosmicDev",color=Color(0xFFD3ADFF),modifier=Modifier.align(Alignment.CenterHorizontally))
    }
}
private object CosmicSession { @Volatile var token:String?=null }
@Composable private fun ProxyScreen(back:()->Unit,onMsg:(String)->Unit){var text by remember{mutableStateOf("")};var result by remember{mutableStateOf("")};var running by remember{mutableStateOf(false)}
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())){TextButton(onClick=back){Text("← DASHBOARD",color=Color(0xFFD3A5FF))};Panel {Text("PROXY CHECKER",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold);Text("Paste proxy endpoints you own or are authorized to test. Format: IP:PORT, one per line.",color=Color.LightGray,fontSize=12.sp);Spacer(Modifier.height(12.dp));OutlinedTextField(text,{text=it},modifier=Modifier.fillMaxWidth().height(180.dp),placeholder={Text("127.0.0.1:8080\n192.0.2.10:1080")},colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White));Spacer(Modifier.height(12.dp));Action(if(running)"CHECKING..." else "CHECK TCP REACHABILITY",enabled=!running){running=true;result="Checking...";io.execute{val lines=text.lines().map{it.trim()}.filter{it.contains(":")}.distinct();val good=mutableListOf<String>();val bad=mutableListOf<String>();lines.forEach{line->try{val parts=line.split(":");require(parts.size==2);val port=parts[1].toInt();Socket().use{it.connect(InetSocketAddress(parts[0],port),2500)};good.add(line)}catch(_:Exception){bad.add(line)}};android.os.Handler(android.os.Looper.getMainLooper()).post{running=false;result="Reachable: ${good.size} / ${lines.size}\n\n${good.joinToString("\n")}"}}};Spacer(Modifier.height(12.dp));Text(result,color=Color(0xFFD6C3EB),fontSize=12.sp);Text("Note: TCP reachability alone does not prove proxy authentication, anonymity, or compatibility with any third-party service.",color=Color(0xFFFFD49B),fontSize=11.sp)} }
}
@Composable private fun AdminScreen(token:String,back:()->Unit,onMsg:(String)->Unit){var overview by remember{mutableStateOf<JSONObject?>(null)};var users by remember{mutableStateOf(listOf<JSONObject>())};var plans by remember{mutableStateOf(listOf<JSONObject>())};var codes by remember{mutableStateOf(listOf<JSONObject>())};var logs by remember{mutableStateOf(listOf<JSONObject>())};var planName by remember{mutableStateOf("")};var duration by remember{mutableStateOf("2592000")};var planId by remember{mutableStateOf("1")};var quantity by remember{mutableStateOf("1")};var search by remember{mutableStateOf("")};var assignPlanId by remember{mutableStateOf("1")};var status by remember{mutableStateOf("Loading admin data...")}
    fun refresh(){io.execute{try{val o=request("/admin/overview",token=token);val us=requestArray("/admin/users",token);val ps=requestArray("/admin/plans",token);val cs=requestArray("/admin/codes",token);val ls=requestArray("/admin/audit",token);android.os.Handler(android.os.Looper.getMainLooper()).post{overview=o;users=us;plans=ps;codes=cs;logs=ls;status="Admin data synchronized"}}catch(e:Exception){android.os.Handler(android.os.Looper.getMainLooper()).post{status=e.message?:"Load failed"}}}}
    LaunchedEffect(Unit){refresh()}
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())){TextButton(onClick=back){Text("← DASHBOARD",color=Color(0xFFD3A5FF))};Text("ADMIN CONTROL CENTER",fontSize=20.sp,color=Color.White,fontWeight=FontWeight.Black);Text(status,color=Color(0xFFD2B6E8),fontSize=11.sp);Spacer(Modifier.height(10.dp));overview?.let{o->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Metric("USERS",o.optInt("users"),Modifier.weight(1f));Metric("ACTIVE",o.optInt("active_access"),Modifier.weight(1f));Metric("CODES",o.optInt("unused_codes"),Modifier.weight(1f))}};Spacer(Modifier.height(12.dp));Panel {Text("PLAN MANAGER",color=Color.White,fontWeight=FontWeight.Bold);Spacer(Modifier.height(8.dp));Field(planName,{planName=it},"Plan name");Spacer(Modifier.height(8.dp));Field(duration,{duration=it},"Duration seconds");Spacer(Modifier.height(8.dp));Action("CREATE PLAN"){io.execute{try{request("/admin/plans","POST",token,JSONObject().put("name",planName).put("duration_seconds",duration.toLong()).put("description","Manual access plan"));android.os.Handler(android.os.Looper.getMainLooper()).post{status="Plan created";refresh()}}catch(e:Exception){android.os.Handler(android.os.Looper.getMainLooper()).post{status=e.message?:"Error"}}}}}
        Spacer(Modifier.height(12.dp));Panel {Text("ACCESS CODE GENERATOR",color=Color.White,fontWeight=FontWeight.Bold);Field(planId,{planId=it},"Plan ID");Spacer(Modifier.height(8.dp));Field(quantity,{quantity=it},"Quantity (1-100)");Spacer(Modifier.height(8.dp));Action("GENERATE ONE-TIME CODES"){io.execute{try{val r=request("/admin/codes","POST",token,JSONObject().put("plan_id",planId.toInt()).put("quantity",quantity.toInt()));android.os.Handler(android.os.Looper.getMainLooper()).post{status="New codes: "+r.getJSONArray("codes").toString();refresh()}}catch(e:Exception){android.os.Handler(android.os.Looper.getMainLooper()).post{status=e.message?:"Error"}}}}}
        Spacer(Modifier.height(12.dp));Panel {Text("USER MANAGEMENT",color=Color.White,fontWeight=FontWeight.Bold);Field(search,{search=it},"Search username");Spacer(Modifier.height(8.dp));Field(assignPlanId,{assignPlanId=it},"Plan ID for manual assignment");Spacer(Modifier.height(8.dp));Action("REFRESH USERS"){refresh()};users.filter{it.str("username").contains(search,true)}.forEach{u->Spacer(Modifier.height(10.dp));Text("${u.str("username")} • ${u.str("plan").ifBlank{"No plan"}}",color=Color.White,fontWeight=FontWeight.Bold);Text("${u.str("status")} | access_until=${u.optLong("access_until")}",color=Color.LightGray,fontSize=11.sp);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){TextButton(onClick={patchUser(token,u.optInt("id"),JSONObject().put("status",if(u.str("status")=="active")"disabled" else "active"),onMsg,refresh)}){Text(if(u.str("status")=="active")"DISABLE" else "ENABLE")};TextButton(onClick={patchUser(token,u.optInt("id"),JSONObject().put("plan_id",assignPlanId.toInt()).put("access_until",System.currentTimeMillis()/1000+30*86400),onMsg,refresh)}){Text("ASSIGN PLAN +30D")};TextButton(onClick={patchUser(token,u.optInt("id"),JSONObject().put("access_until",0),onMsg,refresh)}){Text("REVOKE")}}} }
        Spacer(Modifier.height(12.dp));Panel {Text("RECENT ACCESS CODES",color=Color.White,fontWeight=FontWeight.Bold);codes.take(30).forEach{Text("#${it.optInt("id")} • ${it.str("plan")} • ${if(it.isNull("redeemed_by"))"Unused" else "Redeemed"} • ${if(it.optInt("active")==1)"Active" else "Disabled"}",color=Color.LightGray,fontSize=11.sp)}};Spacer(Modifier.height(12.dp));Panel {Text("AUDIT LOG",color=Color.White,fontWeight=FontWeight.Bold);logs.take(25).forEach{Text("${it.str("action")} — ${it.str("detail")}",color=Color.LightGray,fontSize=10.sp)}};Spacer(Modifier.height(18.dp))
    }
}
private fun requestArray(path:String,token:String):List<JSONObject>{val req=Request.Builder().url(API.trimEnd('/')+path).header("Authorization","Bearer $token").build();http.newCall(req).execute().use{r->val a=JSONArray(r.body?.string().orEmpty());return (0 until a.length()).map{a.getJSONObject(it)}}}
private fun patchUser(token:String,id:Int,body:JSONObject,onMsg:(String)->Unit,refresh:()->Unit){io.execute{try{request("/admin/users/$id","PATCH",token,body);android.os.Handler(android.os.Looper.getMainLooper()).post{onMsg("User updated");refresh()}}catch(e:Exception){android.os.Handler(android.os.Looper.getMainLooper()).post{onMsg(e.message?:"Update failed")}}}}
@Composable private fun Metric(label:String,value:Int,modifier:Modifier=Modifier){Column(modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xFF21172F)).padding(12.dp)){Text(value.toString(),fontSize=22.sp,color=Color.White,fontWeight=FontWeight.Black);Text(label,fontSize=9.sp,color=Color(0xFFD0A9F2))}}
