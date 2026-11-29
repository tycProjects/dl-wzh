package com.hb.gamespace;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/** Big neon power button for Gaming Mode: glow, rotating comet ring and pulse while ON. */
public class PowerButtonView extends View {

    public interface OnToggleListener {
        void onToggle(boolean on);
    }

    private final float d;
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sweep = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint inner = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private Shader sweepShader;
    private Shader innerShader;

    private boolean on = false;
    private boolean pressed = false;
    private float prog = 0f;   // 0 = off, 1 = on
    private float t = 0f;      // looping 0..1
    private ValueAnimator progAnim, loopAnim;
    private OnToggleListener listener;

    public PowerButtonView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        init();
    }

    public PowerButtonView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        glow.setStyle(Paint.Style.FILL);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(5 * d);
        sweep.setStyle(Paint.Style.STROKE);
        sweep.setStrokeWidth(5 * d);
        sweep.setStrokeCap(Paint.Cap.ROUND);
        inner.setStyle(Paint.Style.FILL);
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeCap(Paint.Cap.ROUND);
        icon.setStrokeWidth(4.5f * d);
    }

    public void setOnToggleListener(OnToggleListener l) {
        listener = l;
    }

    public boolean isOn() {
        return on;
    }

    public void setOn(boolean value, boolean animate) {
        if (value == on) return;
        on = value;
        if (progAnim != null) progAnim.cancel();
        if (!animate) {
            prog = on ? 1f : 0f;
            if (on) startLoop();
            else stopLoop();
            invalidate();
            return;
        }
        if (on) startLoop();
        progAnim = ValueAnimator.ofFloat(prog, on ? 1f : 0f);
        progAnim.setDuration(450L);
        progAnim.setInterpolator(new DecelerateInterpolator());
        progAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                prog = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        progAnim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (!on) stopLoop();
            }
        });
        progAnim.start();
    }

    private void startLoop() {
        if (loopAnim == null) {
            loopAnim = ValueAnimator.ofFloat(0f, 1f);
            loopAnim.setDuration(2400L);
            loopAnim.setRepeatCount(ValueAnimator.INFINITE);
            loopAnim.setInterpolator(new LinearInterpolator());
            loopAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    t = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
        }
        if (isAttachedToWindow() && !loopAnim.isRunning()) loopAnim.start();
    }

    private void stopLoop() {
        if (loopAnim != null) loopAnim.cancel();
        t = 0f;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (on) startLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (progAnim != null) progAnim.cancel();
        if (loopAnim != null) loopAnim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        float r = Math.min(w, h) / 2f;
        sweepShader = new SweepGradient(0, 0,
                new int[]{0x00B14CFF, 0xFFB14CFF, 0xFFE040FB}, new float[]{0f, 0.7f, 1f});
        innerShader = new RadialGradient(0, -r * 0.1f, r * 0.55f, 0xFF2A1250, 0xFF0B0518, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth();
        float h = getHeight();
        float r = Math.min(w, h) / 2f;
        float sc = pressed ? 0.95f : 1f;

        c.save();
        c.translate(w / 2f, h / 2f);
        c.scale(sc, sc);

        glow.setColor(0xFFB14CFF);
        glow.setAlpha((int) (0x14 + 0x34 * prog));
        c.drawCircle(0, 0, r * 0.98f, glow);
        glow.setAlpha((int) (0x1A + 0x38 * prog));
        c.drawCircle(0, 0, r * 0.84f, glow);

        if (prog > 0.01f) {
            ring.setColor(0xFFE040FB);
            ring.setStrokeWidth(2 * d);
            ring.setAlpha((int) (0x99 * (1f - t) * prog));
            c.drawCircle(0, 0, r * 0.64f + t * r * 0.3f, ring);
        }

        ring.setStrokeWidth(5 * d);
        ring.setColor(Fx.lerpColor(0xFF3A2A5C, 0xFF7B2FF7, prog));
        c.drawCircle(0, 0, r * 0.62f, ring);

        if (prog > 0.01f) {
            c.save();
            c.rotate(t * 360f);
            sweep.setShader(sweepShader);
            sweep.setAlpha((int) (255 * prog));
            c.drawCircle(0, 0, r * 0.62f, sweep);
            c.restore();
        }

        inner.setShader(innerShader);
        c.drawCircle(0, 0, r * 0.52f, inner);

        icon.setColor(Fx.lerpColor(0xFF8E80AB, 0xFFFFFFFF, prog));
        float ir = r * 0.2f;
        oval.set(-ir, -ir, ir, ir);
        c.drawArc(oval, -55f, 290f, false, icon);
        c.drawLine(0, -ir * 1.15f, 0, -ir * 0.1f, icon);
        c.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = true;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP: {
                pressed = false;
                invalidate();
                float dx = e.getX() - getWidth() / 2f;
                float dy = e.getY() - getHeight() / 2f;
                float r = Math.min(getWidth(), getHeight()) / 2f;
                if (Math.hypot(dx, dy) <= r) {
                    performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK);
                    setOn(!on, true);
                    if (listener != null) listener.onToggle(on);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                pressed = false;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
