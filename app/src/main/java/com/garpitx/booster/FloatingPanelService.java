package com.garpitx.booster;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.net.TrafficStats;
import java.io.RandomAccessFile;
import java.util.Locale;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Draggable glass panel with in-panel customization and optional visual crosshair. */
public class FloatingPanelService extends Service {
  private WindowManager wm;
  private View panel, crosshair;
  private WindowManager.LayoutParams panelParams, crossParams;
  private boolean panelShown=false, crossShown=false;
  private final Handler handler=new Handler(Looper.getMainLooper());
  private TextView telemetry, sessionTelemetry;
  private boolean sessionExpanded=false;
  private long sessionStart=0, lastRx=-1, lastTx=-1, lastCpuTotal=-1, lastCpuIdle=-1;
  private final String PREF="garpitx_overlay";
  private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
  private int color(){return getSharedPreferences(PREF,0).getInt("color",0xff56d9ff);}
  private GradientDrawable glass(int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xee263d58,0xe9162034,0xe92a2850});d.setCornerRadius(dp(radius));d.setStroke(dp(1),0x997deaff);return d;}
  @Override public void onCreate(){super.onCreate();
    if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel("garpitx_overlay","GARPITX Gaming Panel",NotificationManager.IMPORTANCE_LOW);((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);Notification n=new Notification.Builder(this,"garpitx_overlay").setContentTitle("GARPITX BOOSTER").setContentText("Gaming overlay is active").setSmallIcon(android.R.drawable.ic_media_play).setOngoing(true).build();startForeground(41,n);}
    wm=(WindowManager)getSystemService(WINDOW_SERVICE);showPanel();getSharedPreferences(PREF,0).edit().putBoolean("panel_active",true).apply();handler.post(telemetryTick);
    if(getSharedPreferences(PREF,0).getBoolean("crosshair",false))showCrosshair();
  }
  private WindowManager.LayoutParams overlayParams(int w,int h){return new WindowManager.LayoutParams(w,h,Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);}
  private void showPanel(){if(panelShown)return;
    LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(13),dp(11),dp(13),dp(12));box.setBackground(glass(23));
    LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);TextView title=label("✦ GARPITX BOOST",14,color(),true);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));TextView close=label("×",23,0xffffffff,true);head.addView(close);box.addView(head);
    TextView hint=label("HOLD HEADER TO MOVE  •  TAP TOOLS",8,0xffb6c8dc,false);hint.setPadding(0,dp(3),0,dp(9));box.addView(hint);
    telemetry=label("DISPLAY -- Hz  •  THERMAL --",9,0xffb8d8ef,true);telemetry.setPadding(0,dp(5),0,dp(3));box.addView(telemetry);
    sessionTelemetry=label("SESSION MONITOR  •  TAP TO EXPAND",10,0xffdceeff,true);sessionTelemetry.setPadding(dp(10),dp(10),dp(10),dp(10));sessionTelemetry.setBackground(glass(15));LinearLayout.LayoutParams smp=new LinearLayout.LayoutParams(-1,-2);smp.topMargin=dp(7);box.addView(sessionTelemetry,smp);sessionTelemetry.setOnClickListener(v->{sessionExpanded=!sessionExpanded;updateSessionMonitor();});
    sessionStart=SystemClock.elapsedRealtime();
    addAction(box,"◉  SESSION MONITOR  ·  EXPAND / COLLAPSE",()->{sessionExpanded=!sessionExpanded;updateSessionMonitor();});
    addAction(box,"🎯  CROSSHAIR  ·  TOGGLE",()->toggleCrosshair());
    addAction(box,"⚙  CUSTOMIZE PANEL",()->showCustomize());
    addAction(box,"◉  FOCUS / DND SETTINGS",()->open("android.settings.SOUND_SETTINGS"));
    addAction(box,"ϟ  BATTERY SETTINGS",()->open("android.settings.BATTERY_SAVER_SETTINGS"));
    addAction(box,"▣  DISPLAY SETTINGS",()->open("android.settings.DISPLAY_SETTINGS"));
    addAction(box,"⌂  WIFI / INTERNET",()->open("android.settings.WIFI_SETTINGS"));
    addAction(box,"📸  SCREENSHOT GUIDE",()->Toast.makeText(this,"Most Android phones: press Power + Volume Down together",Toast.LENGTH_LONG).show());
    close.setOnClickListener(v->stopSelf());
    panelParams=overlayParams(dp(getSharedPreferences(PREF,0).getBoolean("compact",false)?225:270),-2);panelParams.gravity=Gravity.TOP|Gravity.LEFT;panelParams.x=dp(14);panelParams.y=dp(120);
    // Only the header is a drag handle, so buttons remain clickable.
    head.setOnTouchListener(new View.OnTouchListener(){float downX,downY;int startX,startY;public boolean onTouch(View v,MotionEvent e){switch(e.getAction()){case MotionEvent.ACTION_DOWN:downX=e.getRawX();downY=e.getRawY();startX=panelParams.x;startY=panelParams.y;return true;case MotionEvent.ACTION_MOVE:panelParams.x=startX+(int)(e.getRawX()-downX);panelParams.y=startY+(int)(e.getRawY()-downY);try{wm.updateViewLayout(box,panelParams);}catch(Exception ignored){}return true;default:return true;}}});
    panel=box;panel.setAlpha(getSharedPreferences(PREF,0).getInt("opacity",94)/100f);wm.addView(panel,panelParams);panelShown=true;
  }
  private TextView label(String s,int size,int c,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);if(bold)t.setTypeface(null,1);return t;}
  private void addAction(LinearLayout parent,String text,Runnable r){TextView t=label(text,10,0xfff3f8ff,true);t.setPadding(dp(10),dp(10),dp(8),dp(10));GradientDrawable b=new GradientDrawable();b.setColor(0x332e9ed0);b.setCornerRadius(dp(13));b.setStroke(dp(1),0x337fe7ff);t.setBackground(b);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(6);parent.addView(t,p);t.setOnClickListener(v->r.run());}
  private void open(String action){try{Intent i=new Intent(action);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);}catch(Exception e){Toast.makeText(this,"Setting is not available on this device",Toast.LENGTH_SHORT).show();}}
  private void toggleCrosshair(){if(crossShown)hideCrosshair();else showCrosshair();getSharedPreferences(PREF,0).edit().putBoolean("crosshair",crossShown).apply();}
  private void showCrosshair(){if(crossShown||Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this))return;
    CrosshairView view=new CrosshairView();int size=getSharedPreferences(PREF,0).getInt("size",48);crossParams=overlayParams(dp(size),dp(size));crossParams.gravity=Gravity.CENTER;crossParams.x=0;crossParams.y=0;crossParams.flags=WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
    view.setOnTouchListener(new View.OnTouchListener(){float sx,sy;int px,py;public boolean onTouch(View v,MotionEvent e){if(e.getAction()==0){sx=e.getRawX();sy=e.getRawY();px=crossParams.x;py=crossParams.y;return true;}if(e.getAction()==2){crossParams.x=px+(int)(e.getRawX()-sx);crossParams.y=py+(int)(e.getRawY()-sy);try{wm.updateViewLayout(crosshair,crossParams);}catch(Exception ignored){}return true;}return true;}});
    crosshair=view;try{wm.addView(crosshair,crossParams);crossShown=true;}catch(Exception ignored){}
  }
  private void hideCrosshair(){if(crossShown&&crosshair!=null){try{wm.removeView(crosshair);}catch(Exception ignored){}crossShown=false;crosshair=null;}}
  private class CrosshairView extends View {Paint p=new Paint(3);CrosshairView(){super(FloatingPanelService.this);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}protected void onDraw(Canvas c){super.onDraw(c);float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy)*.72f;p.setColor(color());p.setStrokeWidth(dp(2));p.setStyle(Paint.Style.STROKE);p.setShadowLayer(dp(3),0,0,color());c.drawCircle(cx,cy,r*.48f,p);p.setStyle(Paint.Style.FILL);c.drawCircle(cx,cy,dp(2.4f),p);p.setStyle(Paint.Style.STROKE);float gap=dp(6),len=dp(10);c.drawLine(cx-r,cy,cx-gap,cy,p);c.drawLine(cx+gap,cy,cx+r,cy,p);c.drawLine(cx,cy-r,cx,cy-gap,p);c.drawLine(cx,cy+gap,cx,cy+r,p);}}
  private void showCustomize(){LinearLayout content=new LinearLayout(this);content.setOrientation(1);content.setPadding(dp(18),dp(8),dp(18),dp(4));content.setBackground(glass(20));
    CheckBox ch=new CheckBox(this);ch.setText("Show visual crosshair overlay");ch.setTextColor(-1);ch.setButtonTintList(android.content.res.ColorStateList.valueOf(color()));ch.setChecked(crossShown);content.addView(ch);
    TextView sizeLabel=label("Crosshair size",12,-1,true);content.addView(sizeLabel);SeekBar size=new SeekBar(this);size.setMax(80);size.setProgress(getSharedPreferences(PREF,0).getInt("size",48)-24);content.addView(size);
    TextView alphaLabel=label("Crosshair color",12,-1,true);alphaLabel.setPadding(0,dp(10),0,dp(4));content.addView(alphaLabel);
    RadioGroup colors=new RadioGroup(this);colors.setOrientation(RadioGroup.HORIZONTAL);int[] cs={0xff56d9ff,0xffff5c9a,0xffa5ff62,0xffffd45c,0xffffffff};String[] names={"Cyan","Pink","Lime","Gold","White"};for(int i=0;i<cs.length;i++){RadioButton rb=new RadioButton(this);rb.setId(View.generateViewId());rb.setText(names[i]);rb.setTextSize(10);rb.setTextColor(-1);rb.setButtonTintList(android.content.res.ColorStateList.valueOf(cs[i]));rb.setTag(cs[i]);colors.addView(rb);if(cs[i]==color())rb.setChecked(true);}content.addView(colors);
    TextView opacityTitle=label("Panel transparency",12,-1,true);opacityTitle.setPadding(0,dp(10),0,dp(3));content.addView(opacityTitle);SeekBar opacity=new SeekBar(this);opacity.setMax(55);opacity.setProgress(getSharedPreferences(PREF,0).getInt("opacity",94)-45);content.addView(opacity);
    CheckBox compact=new CheckBox(this);compact.setText("Compact floating panel");compact.setTextColor(-1);compact.setChecked(getSharedPreferences(PREF,0).getBoolean("compact",false));content.addView(compact);
    AlertDialog dialog=new AlertDialog.Builder(this).setTitle("GARPITX • PANEL STUDIO").setView(content).setPositiveButton("APPLY",(d,w)->{int c=color();int id=colors.getCheckedRadioButtonId();if(id!=-1){View selected=colors.findViewById(id);if(selected instanceof RadioButton)c=(int)selected.getTag();}getSharedPreferences(PREF,0).edit().putInt("color",c).putInt("size",24+size.getProgress()).putBoolean("compact",compact.isChecked()).putInt("opacity",45+opacity.getProgress()).apply();if(panel!=null)panel.setAlpha((45+opacity.getProgress())/100f);if(ch.isChecked()&&!crossShown)showCrosshair();else if(!ch.isChecked())hideCrosshair();if(crosshair!=null)crosshair.invalidate();Toast.makeText(this,"Overlay preferences saved",Toast.LENGTH_SHORT).show();}).setNegativeButton("CANCEL",null).create();
    if(dialog.getWindow()!=null)dialog.getWindow().setType(Build.VERSION.SDK_INT>=26?WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY:WindowManager.LayoutParams.TYPE_PHONE);dialog.show();
  }
  private String thermalStatus(){if(Build.VERSION.SDK_INT>=29){try{PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);int st=pm.getCurrentThermalStatus();String[] names={"Normal","Light","Moderate","Severe","Critical","Emergency"};if(st>=0&&st<names.length)return names[st];}catch(Exception ignored){}}return "N/A";}
  private String batteryInfo(){try{Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(i!=null){int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100),temp=i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1);String pct=level>=0?Math.round(level*100f/Math.max(1,scale))+"%":"N/A";String t=temp>0?String.format(Locale.US,"%.1f°C",temp/10f):"N/A";return pct+"  •  "+t;}}catch(Exception ignored){}return "N/A";}
  private String cpuUsage(){try{RandomAccessFile f=new RandomAccessFile("/proc/stat","r");String line=f.readLine();f.close();if(line==null||!line.startsWith("cpu "))return "N/A";String[] a=line.trim().split("\\s+");long total=0;for(int i=1;i<a.length;i++)total+=Long.parseLong(a[i]);long idle=Long.parseLong(a[4])+(a.length>5?Long.parseLong(a[5]):0);String out="N/A";if(lastCpuTotal>=0){long dt=total-lastCpuTotal,di=idle-lastCpuIdle;if(dt>0)out=Math.max(0,Math.min(100,Math.round((dt-di)*100f/dt)))+"%";}lastCpuTotal=total;lastCpuIdle=idle;return out;}catch(Exception e){return "N/A";}}
  private String networkRate(){long rx=TrafficStats.getTotalRxBytes(),tx=TrafficStats.getTotalTxBytes();String out="N/A";if(lastRx>=0&&rx>=lastRx&&tx>=lastTx){long kb=((rx-lastRx)+(tx-lastTx))/1024;out=kb+" KB/2s";}lastRx=rx;lastTx=tx;return out;}
  private void updateSessionMonitor(){if(sessionTelemetry==null)return;if(!sessionExpanded){sessionTelemetry.setText("◉  SESSION MONITOR  •  TAP TO EXPAND");return;}ActivityManager.MemoryInfo mi=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);long total=mi.totalMem/1048576L,avail=mi.availMem/1048576L;int used=total>0?(int)((total-avail)*100/total):0;long elapsed=Math.max(0,(SystemClock.elapsedRealtime()-sessionStart)/1000);String duration=String.format(Locale.US,"%02d:%02d:%02d",elapsed/3600,(elapsed/60)%60,elapsed%60);String hz="N/A";try{hz=String.format(Locale.US,"%.0f Hz",wm.getDefaultDisplay().getRefreshRate());}catch(Exception ignored){}sessionTelemetry.setText("◉ LIVE SESSION  •  "+duration+"\nCPU LOAD     "+cpuUsage()+"\nRAM USED     "+used+"%  ("+(total-avail)+" / "+total+" MB)\nBATTERY       "+batteryInfo()+"\nTHERMAL       "+thermalStatus()+"\nDISPLAY        "+hz+"  (refresh rate, not game FPS)\nNETWORK      "+networkRate());}}
  private final Runnable telemetryTick=new Runnable(){@Override public void run(){if(telemetry!=null){String hz="N/A";try{hz=String.format(Locale.US,"%.0f Hz",wm.getDefaultDisplay().getRefreshRate());}catch(Exception ignored){}telemetry.setText("DISPLAY "+hz+"  •  THERMAL "+thermalStatus());updateSessionMonitor();}handler.postDelayed(this,2000);}};
  @Override public int onStartCommand(Intent i,int f,int id){if(i!=null&&"com.garpitx.booster.TOGGLE_CROSSHAIR".equals(i.getAction()))toggleCrosshair();else if(i!=null&&"com.garpitx.booster.RELOAD_PROFILE".equals(i.getAction()))reloadOverlay();return START_STICKY;}
  private void reloadOverlay(){boolean wantCross=getSharedPreferences(PREF,0).getBoolean("crosshair",false);if(panelShown&&panel!=null){try{wm.removeView(panel);}catch(Exception ignored){}panelShown=false;panel=null;}if(crossShown)hideCrosshair();showPanel();if(wantCross)showCrosshair();}
  @Override public void onDestroy(){handler.removeCallbacks(telemetryTick);telemetry=null;hideCrosshair();if(panelShown&&panel!=null){try{wm.removeView(panel);}catch(Exception ignored){}panelShown=false;}getSharedPreferences(PREF,0).edit().putBoolean("panel_active",false).putBoolean("crosshair",false).apply();stopForeground(true);super.onDestroy();}
  @Override public IBinder onBind(Intent i){return null;}
}
