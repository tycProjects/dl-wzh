package com.unplug.x.kervii.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

/** Breathing circle: 4 s in, 4 s out, repeating. */
public class BreathView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float t = 0.4f;
    private ValueAnimator anim;

    public BreathView(Context c) {
        super(c);
        fill.setColor(UI.rgbAlpha(UI.ACCENT, 50));
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(UI.dp(c, 2)); ring.setColor(UI.ACCENT);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        anim = ValueAnimator.ofFloat(0.35f, 1f);
        anim.setDuration(4000);
        anim.setRepeatMode(ValueAnimator.REVERSE);
        anim.setRepeatCount(ValueAnimator.INFINITE);
        anim.setInterpolator(new AccelerateDecelerateInterpolator());
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) { t = (Float) a.getAnimatedValue(); invalidate(); }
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
        float r = Math.min(getWidth(), getHeight()) / 2f * t;
        c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, fill);
        c.drawCircle(getWidth() / 2f, getHeight() / 2f, r, ring);
    }
}
