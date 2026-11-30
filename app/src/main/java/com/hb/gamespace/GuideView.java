package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Thin crossing guide lines with the coordinates, shown while a component is dragged in the keymap editor. */
public class GuideView extends View {

    private final float d;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float gx, gy;
    private boolean on;

    public GuideView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        line.setColor(0xCCFF9F1A);
        line.setStrokeWidth(1.2f * d);
        text.setColor(0xFFFFFFFF);
        text.setTextSize(11f * d);
        text.setShadowLayer(3f * d, 0, 0, 0xFF000000);
    }

    public void setGuide(float x, float y, boolean visible) {
        gx = x;
        gy = y;
        on = visible;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!on) return;
        c.drawLine(0, gy, getWidth(), gy, line);
        c.drawLine(gx, 0, gx, getHeight(), line);
        c.drawText("(" + Math.round(gx) + "," + Math.round(gy) + ")", gx + 8f * d, gy - 8f * d, text);
    }
}
