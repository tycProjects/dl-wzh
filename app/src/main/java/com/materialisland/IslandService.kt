package com.materialisland
import android.app.Service
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*

class IslandService:Service(){
 companion object{
 @Volatile var running=false
 @Volatile var latestNotification="Ожидание уведомлений"
 @Volatile var instance:IslandService?=null
 fun updateNotification(s:String){latestNotification=s;instance?.handler?.post{instance?.notice?.text=s.take(100)}}
 }
 private lateinit var wm:WindowManager
 val handler=Handler(Looper.getMainLooper())
 private var root:LinearLayout?=null
 private var panel:LinearLayout?=null
 var notice:TextView?=null
 private var battery:TextView?=null
 private var snake:SnakeProgressView?=null
 private var progress=.25f
 private var playing=true
 private var mode="compact"
 private val accent by lazy{getSharedPreferences("island_settings",MODE_PRIVATE).getInt("accent",0xFFBEA0FF.toInt())}
 private fun bg(c:Int,r:Float)=GradientDrawable().apply{setColor(c);cornerRadius=r}
 private fun label(s:String,size:Float,c:Int,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(c);if(bold)typeface=Typeface.DEFAULT_BOLD}
 private val tick=object:Runnable{override fun run(){if(mode=="music"&&playing){progress=(progress+.003f)%1f;snake?.progress=progress};handler.postDelayed(this,250)}}
 private val batt=object:BroadcastReceiver(){override fun onReceive(c:Context?,i:Intent?){val l=i?.getIntExtra(BatteryManager.EXTRA_LEVEL,-1)?:-1;val s=i?.getIntExtra(BatteryManager.EXTRA_SCALE,100)?:100;val p=if(l>=0&&s>0)l*100/s else 0;val plug=(i?.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)?:0)!=0;battery?.text=if(plug)"⚡ $p%" else "▰ $p%"}}
 override fun onCreate(){super.onCreate();running=true;instance=this;wm=getSystemService(WINDOW_SERVICE) as WindowManager;registerReceiver(batt,IntentFilter(Intent.ACTION_BATTERY_CHANGED));build();handler.post(tick)}
 override fun onStartCommand(i:Intent?,f:Int,id:Int):Int{when(i?.getStringExtra("mode")){"music"->show("music");"timer"->show("timer")};return START_STICKY}
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun build(){
  val box=LinearLayout(this).apply{orientation=1;setPadding(dp(15),dp(10),dp(15),dp(10));background=bg(0xFF19171F.toInt(),dp(38).toFloat());elevation=dp(12).toFloat()}
  val head=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  head.addView(label("●",11f,accent,true));head.addView(label("  Material Island",12f,Color.WHITE,true));battery=label("  ▰ --%",11f,0xFFD8D1E2.toInt());head.addView(battery);box.addView(head)
  panel=LinearLayout(this).apply{orientation=1;visibility=View.GONE;setPadding(0,dp(12),0,dp(2))}
  notice=label(latestNotification,12f,0xFFF6F2FA.toInt());panel!!.addView(notice);box.addView(panel)
  box.setOnClickListener{show(if(mode=="compact")"music" else "compact")};root=box
  val type=if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
  val lp=WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.WRAP_CONTENT,type,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;y=dp(8)}
  wm.addView(box,lp)
 }
 private fun show(m:String){
  mode=m;val p=panel?:return;p.removeAllViews();p.visibility=if(m=="compact")View.GONE else View.VISIBLE
  if(m=="music"){
   val row=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
   row.addView(TextView(this).apply{text="♫";textSize=25f;gravity=Gravity.CENTER;setTextColor(0xFF19171F.toInt());background=bg(accent,dp(16).toFloat())},LinearLayout.LayoutParams(dp(48),dp(48)))
   val info=LinearLayout(this).apply{orientation=1;setPadding(dp(10),0,0,0)}
   info.addView(label("Midnight City",14f,Color.WHITE,true));info.addView(label("M83 · Hurry Up, We're Dreaming",10f,0xFFC9C2D3.toInt()))
   row.addView(info,LinearLayout.LayoutParams(0,-2,1f));row.addView(label("▮▮▮",14f,accent,true));p.addView(row)
   val times=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL};times.addView(label("1:09",9f,0xFFBEB7C8.toInt()));times.addView(Space(this),LinearLayout.LayoutParams(0,1,1f));times.addView(label("4:04",9f,0xFFBEB7C8.toInt()));p.addView(times)
   snake=SnakeProgressView(this,accent).apply{progress=this@IslandService.progress};p.addView(snake,LinearLayout.LayoutParams(dp(210),dp(28)))
   val controls=LinearLayout(this).apply{gravity=Gravity.CENTER}
   controls.addView(label("|◀",17f,Color.WHITE).apply{setPadding(dp(8),0,dp(8),0)})
   val play=TextView(this).apply{text=if(playing)"Ⅱ" else "▶";textSize=18f;gravity=Gravity.CENTER;setTextColor(0xFF19171F.toInt());background=bg(accent,dp(28).toFloat());setPadding(dp(22),dp(6),dp(22),dp(6))}
   play.setOnClickListener{playing=!playing;play.text=if(playing)"Ⅱ" else "▶"}
   controls.addView(play);controls.addView(label("▶|",17f,Color.WHITE).apply{setPadding(dp(8),0,dp(8),0)});p.addView(controls)
  }else if(m=="timer"){p.addView(label("◌   00:07    Ⅱ",21f,Color.WHITE,true));p.addView(label("Таймер · демонстрация",11f,0xFFC9C2D3.toInt()))}
  else {p.addView(label(latestNotification,12f,Color.WHITE))}
 }
 override fun onDestroy(){handler.removeCallbacks(tick);try{unregisterReceiver(batt)}catch(_:Exception){};try{root?.let{wm.removeView(it)}}catch(_:Exception){};root=null;running=false;instance=null;super.onDestroy()}
 override fun onBind(i:Intent?):IBinder?=null
}