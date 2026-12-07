package com.materialisland
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.*
class SnakeProgressView(context:Context, private val accent:Int):View(context){
 var progress=0.28f
 private val track=Paint(3).apply{color=0xFF514B59.toInt();style=Paint.Style.STROKE;strokeWidth=dp(3f);strokeCap=Paint.Cap.ROUND}
 private val active=Paint(3).apply{color=accent;style=Paint.Style.STROKE;strokeWidth=dp(3.5f);strokeCap=Paint.Cap.ROUND}
 private val knob=Paint(3).apply{color=accent}
 private fun dp(v:Float)=v*resources.displayMetrics.density
 private fun pt(t:Float,w:Float,h:Float):Pair<Float,Float>{val x=dp(5f)+t*(w-dp(10f));val y=h/2+sin(t*Math.PI*6).toFloat()*h*.28f;return x to y}
 override fun onDraw(c:Canvas){super.onDraw(c);val w=width.toFloat();val h=height.toFloat();val p=Path();for(i in 0..180){val(x,y)=pt(i/180f,w,h);if(i==0)p.moveTo(x,y)else p.lineTo(x,y)};c.drawPath(p,track)
 val a=Path();val n=(progress.coerceIn(0f,1f)*180).toInt().coerceAtLeast(1);for(i in 0..n){val(x,y)=pt(i/180f,w,h);if(i==0)a.moveTo(x,y)else a.lineTo(x,y)};c.drawPath(a,active);val(x,y)=pt(progress.coerceIn(0f,1f),w,h);c.drawCircle(x,y,dp(5f),knob)}
}