package com.hb.gamespace;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Animated 270° circular gauge. The label comes from android:tag. */
public class GaugeView extends View {

    private final float d;
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint center = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint name = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private String label = "";
    private String centerText = "";
    private float shown = 0f;
    private int color = Skin.ACCENT_SOFT;
    private ValueAnimator anim;

    public GaugeView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        Object tag = getTag();
        label = tag == null ? "" : tag.toString();
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(7f * d);
        track.setStrokeCap(Paint.Cap.ROUND);
        track.setColor(0x26FFFFFF);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(7f * d);
        arc.setStrokeCap(Paint.Cap.ROUND);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(14f * d);
        glow.setStrokeCap(Paint.Cap.ROUND);
        center.setTextAlign(Paint.Align.CENTER);
        center.setColor(0xFFFFFFFF);
        center.setFakeBoldText(true);
        center.setTextSize(17f * d);
        name.setTextAlign(Paint.Align.CENTER);
        name.setColor(0xFFA99BC4);
        name.setTextSize(11f * d);
    }

    /** fraction 0..1, text shown in the middle, arc colour. Animates from the previous value. */
    public void setValue(float fraction, String text, int arcColor) {
        float target = Math.max(0f, Math.min(1f, fraction));
        centerText = text;
        color = arcColor;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(shown, target);
        anim.setDuration(800L);
        anim.setInterpolator(new DecelerateInterpolator(1.6f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                shown = (Float) a.getAnimatedValue();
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
        float w = getWidth();
        float h = getHeight();
        float size = Math.min(w, h - 16f * d) - 20f * d;
        float cx = w / 2f;
        float cy = (h - 16f * d) / 2f + 4f * d;
        oval.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f);

        c.drawArc(oval, 135f, 270f, false, track);
        if (shown > 0.002f) {
            glow.setColor(color);
            glow.setAlpha(0x33);
            c.drawArc(oval, 135f, 270f * shown, false, glow);
            arc.setColor(color);
            c.drawArc(oval, 135f, 270f * shown, false, arc);
        }
        Paint.FontMetrics fm = center.getFontMetrics();
        c.drawText(centerText, cx, cy - (fm.ascent + fm.descent) / 2f, center);
        c.drawText(label, cx, h - 4f * d, name);
    }
}
