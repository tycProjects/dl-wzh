package com.myautodraw;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Nen o vuong (xanh thong toi / sang) de thay phan trong suot khi xoa nen. */
public class CheckerDrawable extends Drawable {
    private final Paint p = new Paint();
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final float radius;

    public CheckerDrawable(float cell, float radiusPx) {
        int s = Math.max(4, Math.round(cell));
        Bitmap t = Bitmap.createBitmap(s * 2, s * 2, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(t);
        Paint q = new Paint();
        q.setColor(0xFF12301F);
        c.drawRect(0, 0, s * 2, s * 2, q);
        q.setColor(0xFF1A4029);
        c.drawRect(0, 0, s, s, q);
        c.drawRect(s, s, s * 2, s * 2, q);
        p.setShader(new BitmapShader(t, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        border.setStyle(Paint.Style.STROKE);
        border.setColor(0x66FFD166);
        border.setStrokeWidth(2f);
        radius = radiusPx;
    }

    @Override
    public void draw(Canvas c) {
        rf.set(getBounds());
        rf.inset(1f, 1f);
        c.drawRoundRect(rf, radius, radius, p);
        c.drawRoundRect(rf, radius, radius, border);
    }

    @Override
    public void setAlpha(int a) {
    }

    @Override
    public void setColorFilter(ColorFilter cf) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
