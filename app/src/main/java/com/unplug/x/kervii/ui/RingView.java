package com.unplug.x.kervii.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Progress ring with a mono centre label. */
public class RingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG),
            big = new Paint(Paint.ANTI_ALIAS_FLAG), small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress;
    private String main = "", sub = "";
    private final RectF r = new RectF();

    public RingView(Context c) {
        super(c);
        float w = UI.dp(c, 9);
        track.setStyle(Paint.Style.STROKE); track.setStrokeWidth(w); track.setColor(0x1FFFFFFF);
        arc.setStyle(Paint.Style.STROKE); arc.setStrokeWidth(w); arc.setStrokeCap(Paint.Cap.ROUND); arc.setColor(UI.ACCENT);
        big.setColor(UI.TEXT); big.setTextAlign(Paint.Align.CENTER); big.setTypeface(Typeface.MONOSPACE); big.setFakeBoldText(true);
        big.setTextSize(UI.dp(c, 24));
        small.setColor(UI.MUTED); small.setTextAlign(Paint.Align.CENTER); small.setTextSize(UI.dp(c, 11));
    }

    public void set(float p, String mainText, String subText, int color) {
        progress = Math.max(0, Math.min(1, p));
        main = mainText; sub = subText; arc.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float pad = track.getStrokeWidth();
        r.set(pad, pad, getWidth() - pad, getHeight() - pad);
        c.drawArc(r, 0, 360, false, track);
        c.drawArc(r, -90, 360 * progress, false, arc);
        float cy = getHeight() / 2f;
        c.drawText(main, getWidth() / 2f, cy + UI.dp(getContext(), 4), big);
        c.drawText(sub, getWidth() / 2f, cy + UI.dp(getContext(), 22), small);
    }
}
