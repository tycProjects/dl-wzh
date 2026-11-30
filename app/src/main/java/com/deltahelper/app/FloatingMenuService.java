package com.deltahelper.app;

import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingMenuService extends Service {
    public static final String ACTION_UPDATE="com.deltahelper.app.UPDATE";
    private WindowManager wm; private View panel; private WindowManager.LayoutParams params;
    private int dp(float x){return (int)(x*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(){super.onCreate();wm=(WindowManager)getSystemService(WINDOW_SERVICE);createPanel();}
    @Override public int onStartCommand(Intent i,int flags,int id){if(i!=null&&ACTION_UPDATE.equals(i.getAction()))updatePanel();else if(panel==null)createPanel();return START_NOT_STICKY;}
    private void createPanel(){
        android.content.SharedPreferences p=getSharedPreferences("delta_helper",MODE_PRIVATE);
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(14),dp(11),dp(14),dp(12));box.setBackgroundColor(Color.argb(225,18,29,26));
        TextView title=new TextView(this);title.setText("DELTA HELPER     ⋮");title.setTextColor(Color.rgb(57,214,174));title.setTextSize(13);title.setTypeface(null,1);box.addView(title);
        TextView line=new TextView(this);line.setText("MENU TIỆN ÍCH ĐANG BẬT");line.setTextColor(Color.WHITE);line.setTextSize(12);line.setPadding(0,dp(8),0,dp(3));box.addView(line);
        TextView desc=new TextView(this);desc.setText("Kéo thanh tiêu đề để di chuyển\nTùy chỉnh trong ứng dụng chính");desc.setTextColor(0xffb9c9c2);desc.setTextSize(11);box.addView(desc);
        params=new WindowManager.LayoutParams(dp(250),WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);params.gravity=Gravity.TOP|Gravity.CENTER_HORIZONTAL;params.y=dp(150);
        box.setOnTouchListener(new View.OnTouchListener(){int sx,sy,ox,oy;public boolean onTouch(View v,MotionEvent e){switch(e.getAction()){case MotionEvent.ACTION_DOWN:sx=(int)e.getRawX();sy=(int)e.getRawY();ox=params.x;oy=params.y;return true;case MotionEvent.ACTION_MOVE:params.x=ox+(int)e.getRawX()-sx;params.y=oy+(int)e.getRawY()-sy;wm.updateViewLayout(panel,params);return true;}return false;}});
        panel=box;wm.addView(panel,params);updatePanel();
    }
    private void updatePanel(){if(panel==null)return;android.content.SharedPreferences p=getSharedPreferences("delta_helper",MODE_PRIVATE);int alpha=70+p.getInt("opacity",70);panel.setAlpha(alpha/100f);float scale=(70+p.getInt("size",60))/100f;panel.setScaleX(scale);panel.setScaleY(scale);}
    @Override public void onDestroy(){if(panel!=null){wm.removeView(panel);panel=null;}super.onDestroy();}
    @Override public IBinder onBind(Intent i){return null;}
}
