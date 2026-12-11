package com.myautodraw;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Thanh tien trinh kieu keo gay: soc do/trang chay cheo + vet sang. */
public class GradientProgressView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stripe = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path stripes = new Path();
    private final Path clip = new Path();
    private float progress = 0f;
    private boolean animated = true;

    public GradientProgressView(Context c) {
        super(c);
        init();
    }

    public GradientProgressView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        track.setColor(0x33F8FBFF);
        fill.setColor(0xFFF8FBFF);
        stripe.setColor(0xFFE8283A);
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(0x88FFD166);
        edge.setStrokeWidth(getResources().getDisplayMetrics().density);
    }

    public void setAnimated(boolean a) {
        animated = a;
        invalidate();
    }

    public void setProgress(float p) {
        progress = Math.max(0f, Math.min(1f, p));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        shine.setShader(new LinearGradient(0, 0, 0, h, new int[]{0x66FFFFFF, 0x00FFFFFF, 0x22000000}, null,
                Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        float rad = h / 2f;
        r.set(0, 0, w, h);
        c.drawRoundRect(r, rad, rad, track);
        if (progress > 0f) {
            float fw = Math.max(h, w * progress);
            r.set(0, 0, fw, h);
            c.save();
            clip.reset();
            clip.addRoundRect(r, rad, rad, Path.Direction.CW);
            c.clipPath(clip);
            c.drawRect(0, 0, fw, h, fill);
            // soc cheo do chay
            float period = h * 1.7f;
            float off = animated ? ((System.nanoTime() / 1_000_000L) % 900L) / 900f * period : 0f;
            stripes.reset();
            for (float x = -period * 2 + off; x < fw + period; x += period) {
                stripes.moveTo(x, h);
                stripes.lineTo(x + period * 0.5f, h);
                stripes.lineTo(x + period * 0.5f + h, 0);
                stripes.lineTo(x + h, 0);
                stripes.close();
            }
            c.drawPath(stripes, stripe);
            c.drawRect(0, 0, fw, h, shine);
            c.restore();
        }
        r.set(0, 0, w, h);
        r.inset(edge.getStrokeWidth() / 2f, edge.getStrokeWidth() / 2f);
        c.drawRoundRect(r, rad, rad, edge);
        if (animated && progress > 0f && progress < 1f) postInvalidateOnAnimation();
    }
}
