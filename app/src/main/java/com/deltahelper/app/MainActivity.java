package com.deltahelper.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

public class MainActivity extends Activity {
    private int dp(float n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private TextView state, opacityValue, sizeValue;
    private SeekBar opacity, size;
    private android.content.SharedPreferences prefs;
    private int accent = Color.rgb(57,214,174);

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("delta_helper", MODE_PRIVATE);
        getWindow().setStatusBarColor(Color.rgb(11,17,16));
        getWindow().setNavigationBarColor(Color.rgb(11,17,16));
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(20),dp(24),dp(20),dp(20)); root.setBackgroundColor(Color.rgb(11,17,16));
        TextView brand = text("DELTA HELPER",25,Color.WHITE,true); brand.setGravity(Gravity.CENTER); root.addView(brand,lp(-1,dp(48)));
        TextView sub = text("IN-GAME FLOATING PANEL  •  v1.6.1",11,0xff91a49d,true); sub.setGravity(Gravity.CENTER); root.addView(sub,lp(-1,dp(28)));
        LinearLayout card = new LinearLayout(this); card.setOrientation(1); card.setPadding(dp(16),dp(14),dp(16),dp(14)); card.setBackgroundColor(0xff17221f); LinearLayout.LayoutParams cp=lp(-1,-2); cp.topMargin=dp(22); root.addView(card,cp);
        state=text("●  MENU ĐANG TẮT",14,0xffffc66d,true); card.addView(state,lp(-1,dp(34)));
        Button on=button("BẬT MENU NỔI"); card.addView(on,lp(-1,dp(52))); on.setOnClickListener(v->startOverlay());
        Button off=button("TẮT MENU NỔI"); LinearLayout.LayoutParams op=lp(-1,dp(48)); op.topMargin=dp(8); card.addView(off,op); off.setOnClickListener(v->{stopService(new Intent(this,FloatingMenuService.class)); setState(false);});
        TextView ot=text("ĐỘ TRONG SUỐT",12,0xffd8e5df,true); LinearLayout.LayoutParams t1=lp(-1,dp(28));t1.topMargin=dp(18);card.addView(ot,t1);
        opacity=new SeekBar(this); opacity.setMax(80); opacity.setProgress(prefs.getInt("opacity",70)); card.addView(opacity,lp(-1,dp(36)));
        opacityValue=text("88%",12,accent,true);card.addView(opacityValue); opacity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){int a=70+p;opacityValue.setText(a+"%");prefs.edit().putInt("opacity",p).apply();sendUpdate();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        TextView st=text("KÍCH THƯỚC MENU",12,0xffd8e5df,true);LinearLayout.LayoutParams t2=lp(-1,dp(28));t2.topMargin=dp(10);card.addView(st,t2);
        size=new SeekBar(this);size.setMax(140);size.setProgress(prefs.getInt("size",60));card.addView(size,lp(-1,dp(36)));
        sizeValue=text("100%",12,accent,true);card.addView(sizeValue);size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){sizeValue.setText((70+p)+"%");prefs.edit().putInt("size",p).apply();sendUpdate();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
        TextView note=text("Tiện ích giao diện בלבד. Không đọc dữ liệu trận đấu, không ESP xuyên tường, aimbot hoặc tự động ngắm.",12,0xff9aaba4,false);LinearLayout.LayoutParams np=lp(-1,-2);np.topMargin=dp(18);root.addView(note,np);
        TextView hint=text("Cần cấp quyền ‘Hiển thị trên ứng dụng khác’ để dùng menu nổi.",11,0xff71837c,false);LinearLayout.LayoutParams hp=lp(-1,-2);hp.topMargin=dp(12);root.addView(hint,hp);
        setContentView(root);
    }
    private TextView text(String s,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;}
    private Button button(String s){Button b=new Button(this);b.setText(s);b.setTextColor(Color.rgb(7,22,18));b.setTextSize(13);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(accent));return b;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private void setState(boolean on){state.setText(on?"●  MENU ĐANG BẬT":"●  MENU ĐANG TẮT");state.setTextColor(on?accent:0xffffc66d);}
    private void startOverlay(){if(!Settings.canDrawOverlays(this)){Intent i=new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:"+getPackageName()));startActivity(i);return;}startService(new Intent(this,FloatingMenuService.class));setState(true);}
    private void sendUpdate(){Intent i=new Intent(this,FloatingMenuService.class);i.setAction(FloatingMenuService.ACTION_UPDATE);startService(i);}
    @Override protected void onResume(){super.onResume();if(Settings.canDrawOverlays(this)){} }
}
