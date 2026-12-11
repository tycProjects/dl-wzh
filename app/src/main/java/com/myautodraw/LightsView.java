package com.myautodraw;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Day den Noel treo vong cung, bong nhap nhay do / vang / xanh / xanh bien. */
public class LightsView extends View {
    private static final int[] COLS = {0xFFFF3B4B, 0xFFFFD166, 0xFF3BD98B, 0xFF4DB8FF, 0xFFFF8FD0};
    private final Paint wire = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bulb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint cap = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rf = new RectF();
    private final Shader[] glows = new Shader[COLS.length];
    private float d = 1f;
    private boolean animated = true;
    private float gr = 0f; // ban kinh glow

    public LightsView(Context c) {
        super(c);
        init();
    }

    public LightsView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        d = getResources().getDisplayMetrics().density;
        wire.setStyle(Paint.Style.STROKE);
        wire.setStrokeWidth(1.6f * d);
        wire.setColor(0xFF1B3A2B);
        wire.setStrokeCap(Paint.Cap.ROUND);
        cap.setColor(0xFF2A3F34);
        setClickable(false);
        setFocusable(false);
    }

    public void setAnimated(boolean a) {
        animated = a;
        invalidate();
    }

    @Override
    protected void onMeasure(int wms, int hms) {
        int h = MeasureSpec.getMode(hms) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hms) : Math.round(46 * d);
        setMeasuredDimension(resolveSize(Math.round(300 * d), wms), h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        gr = 11f * d;
        for (int i = 0; i < COLS.length; i++) {
            glows[i] = new RadialGradient(0, 0, gr, (COLS[i] & 0x00FFFFFF) | 0x99000000, COLS[i] & 0x00FFFFFF,
                    Shader.TileMode.CLAMP);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || glows[0] == null) return;
        float t = animated ? (System.nanoTime() / 1e9f) : 0f;
        int swags = Math.max(2, Math.round(w / (92 * d)));
        float sw = w / (float) swags;
        float sag = Math.min(h * 0.62f, 22 * d);
        float top = 2 * d;
        path.reset();
        path.moveTo(-4 * d, top);
        for (int s = 0; s < swags; s++) {
            float x0 = s * sw, x1 = x0 + sw;
            path.quadTo((x0 + x1) / 2f, top + sag * 2f, x1, top);
        }
        c.drawPath(path, wire);
        int per = 4;
        int idx = 0;
        for (int s = 0; s < swags; s++) {
            float x0 = s * sw, x1 = x0 + sw;
            for (int k = 1; k <= per; k++) {
                float u = k / (float) (per + 1);
                // diem tren duong cong bac 2
                float bx = (1 - u) * (1 - u) * x0 + 2 * (1 - u) * u * ((x0 + x1) / 2f) + u * u * x1;
                float by = (1 - u) * (1 - u) * top + 2 * (1 - u) * u * (top + sag * 2f) + u * u * top;
                int ci = idx % COLS.length;
                float tw = animated ? 0.55f + 0.45f * (float) Math.sin(t * 2.6f + idx * 1.7f) : 1f;
                // tim dung huong treo: bong thong xuong
                c.save();
                c.translate(bx, by);
                glow.setShader(glows[ci]);
                glow.setAlpha((int) (255 * tw));
                c.drawCircle(0, 5 * d, gr, glow);
                glow.setShader(null);
                rf.set(-1.8f * d, 0, 1.8f * d, 3 * d);
                c.drawRoundRect(rf, d, d, cap);
                bulb.setColor(COLS[ci]);
                bulb.setAlpha((int) (140 + 115 * tw));
                rf.set(-3.4f * d, 2.4f * d, 3.4f * d, 9.4f * d);
                c.drawOval(rf, bulb);
                bulb.setColor(0xFFFFFFFF);
                bulb.setAlpha((int) (150 * tw));
                c.drawCircle(-1.1f * d, 4.6f * d, 1.1f * d, bulb);
                c.restore();
                idx++;
            }
        }
        if (animated) postInvalidateOnAnimation();
    }
}
