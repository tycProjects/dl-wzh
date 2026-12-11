package com.myautodraw;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Vong loading: song lan toa ra + cung gradient xoay + cac cham quay nguoc chieu. */
public class LoadingRingView extends View {
    private final Paint pulse = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc2 = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint base = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.RectF rect = new android.graphics.RectF();
    private SweepGradient sweep1;
    private SweepGradient sweep2;
    private float t = 0f;
    private ValueAnimator anim;

    public LoadingRingView(Context c) {
        super(c);
        init();
    }

    public LoadingRingView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        pulse.setStyle(Paint.Style.STROKE);
        pulse.setStrokeWidth(2f * d);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(5f * d);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc2.setStyle(Paint.Style.STROKE);
        arc2.setStrokeWidth(3f * d);
        arc2.setStrokeCap(Paint.Cap.ROUND);
        base.setStyle(Paint.Style.STROKE);
        base.setStrokeWidth(5f * d);
        base.setColor(0x1AFFFFFF);
        dot.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float cx = w / 2f;
        float cy = h / 2f;
        sweep1 = new SweepGradient(cx, cy, new int[]{0x00E8283A, 0xFFE8283A, 0xFFFFD166}, new float[]{0f, 0.75f, 1f});
        sweep2 = new SweepGradient(cx, cy, new int[]{0x001FA35B, 0xFF1FA35B, 0xFF4ADE95}, new float[]{0f, 0.7f, 1f});
        arc.setShader(sweep1);
        arc2.setShader(sweep2);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(2200);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                t = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float half = Math.min(cx, cy);
        float d = getResources().getDisplayMetrics().density;

        // song lan toa
        for (int i = 0; i < 2; i++) {
            float p = (t + i * 0.5f) % 1f;
            float r = half * (0.62f + 0.38f * p);
            pulse.setColor(0x00FFD166);
            pulse.setAlpha((int) (110 * (1f - p)));
            pulse.setColor((pulse.getColor() & 0x00FFFFFF) | ((int) (110 * (1f - p)) << 24));
            c.drawCircle(cx, cy, r, pulse);
        }

        // cung xoay ngoai
        float r1 = half * 0.78f;
        rect.set(cx - r1, cy - r1, cx + r1, cy + r1);
        c.drawCircle(cx, cy, r1, base);
        c.save();
        c.rotate(t * 360f, cx, cy);
        c.drawArc(rect, 0, 300, false, arc);
        c.restore();

        // cung xoay trong (nguoc chieu, nhanh hon)
        float r2 = half * 0.62f;
        rect.set(cx - r2, cy - r2, cx + r2, cy + r2);
        c.save();
        c.rotate(-t * 720f, cx, cy);
        c.drawArc(rect, 0, 200, false, arc2);
        c.restore();

        // cham quay quanh
        float rd = half * 0.92f;
        int[] cols = {0xFFFFD166, 0xFFE8283A, 0xFF4ADE95};
        for (int i = 0; i < 3; i++) {
            double ang = Math.toRadians(-t * 360f * 1.5f + i * 120f);
            float x = cx + (float) Math.cos(ang) * rd;
            float y = cy + (float) Math.sin(ang) * rd;
            dot.setColor(cols[i]);
            dot.setAlpha(60);
            c.drawCircle(x, y, 7f * d, dot);
            dot.setAlpha(255);
            c.drawCircle(x, y, 3.5f * d, dot);
        }
    }
}
