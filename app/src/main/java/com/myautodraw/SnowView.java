package com.myautodraw;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * Tuyet roi nhieu lop (xa/gan) co lac ngang. Khong chan cham (khong clickable).
 * Chi ve khi dang hien tren man hinh; tu dung khi view bi an/thoat.
 */
public class SnowView extends View {
    private static final int N = 70;
    private final float[] x = new float[N];
    private final float[] y = new float[N];
    private final float[] r = new float[N];
    private final float[] v = new float[N];
    private final float[] ph = new float[N];
    private final float[] sw = new float[N];
    private final int[] al = new int[N];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arm = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long last = 0;
    private float density = 1f;
    private boolean seeded = false;
    private int count = N;
    private final java.util.Random rnd = new java.util.Random(1225);

    public SnowView(Context c) {
        super(c);
        init();
    }

    public SnowView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;
        p.setStyle(Paint.Style.FILL);
        arm.setStyle(Paint.Style.STROKE);
        arm.setStrokeCap(Paint.Cap.ROUND);
        setWillNotDraw(false);
        setClickable(false);
        setFocusable(false);
    }

    public void setCount(int n) {
        count = Math.max(8, Math.min(N, n));
    }

    private void seed(int i, boolean anywhere) {
        float depth = rnd.nextFloat();
        r[i] = (1.1f + depth * depth * 3.6f) * density;
        v[i] = (20f + depth * 70f) * density;
        sw[i] = (6f + depth * 22f) * density;
        ph[i] = rnd.nextFloat() * 6.28f;
        al[i] = 90 + (int) (depth * 150);
        x[i] = rnd.nextFloat() * Math.max(1, getWidth());
        y[i] = anywhere ? rnd.nextFloat() * Math.max(1, getHeight()) : -r[i] * 3;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (!seeded && w > 0 && h > 0) {
            for (int i = 0; i < N; i++) seed(i, true);
            seeded = true;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!seeded) return;
        long now = System.nanoTime();
        float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        float t = now / 1e9f;
        int w = getWidth(), h = getHeight();
        for (int i = 0; i < count; i++) {
            y[i] += v[i] * dt;
            float px = x[i] + (float) Math.sin(t * 0.9f + ph[i]) * sw[i];
            if (y[i] - r[i] > h) {
                seed(i, false);
                continue;
            }
            p.setColor(0xFFFFFFFF);
            p.setAlpha(al[i]);
            if (r[i] > 3.2f * density) {
                // hoa tuyet 6 canh cho hat lon
                arm.setColor(0xFFFFFFFF);
                arm.setAlpha(al[i]);
                arm.setStrokeWidth(Math.max(1f, r[i] * 0.28f));
                float rr = r[i] * 1.5f;
                for (int k = 0; k < 3; k++) {
                    double a = Math.PI / 3 * k + t * 0.4 + ph[i];
                    float dx = (float) Math.cos(a) * rr, dy = (float) Math.sin(a) * rr;
                    c.drawLine(px - dx, y[i] - dy, px + dx, y[i] + dy, arm);
                }
                c.drawCircle(px, y[i], r[i] * 0.35f, p);
            } else {
                c.drawCircle(px, y[i], r[i], p);
            }
        }
        if (w > 0) postInvalidateOnAnimation();
    }

    @Override
    protected void onVisibilityChanged(View changed, int vis) {
        super.onVisibilityChanged(changed, vis);
        if (vis == VISIBLE) {
            last = 0;
            postInvalidateOnAnimation();
        }
    }
}
