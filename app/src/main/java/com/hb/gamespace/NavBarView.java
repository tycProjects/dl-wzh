package com.hb.gamespace;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Premium floating navigation bar: glass pill, neon border, sliding glow indicator,
 * lifted active icon and a raised centre "Mode" button that pulses while Gaming Mode is ON.
 */
public class NavBarView extends View {

    public interface OnTabListener {
        void onTab(int index);
    }

    private static final String[] LABELS = {"Home", "Games", "Mode", "Macro", "Perf"};
    private static final int[] ICONS = {Icons.HOME, Icons.GAMES, Icons.BOLT, Icons.MACRO, Icons.PERF};
    private static final int MUTED = 0xFF8E80AB;

    // remembered across screens so the indicator can glide from the previous tab
    private static int sLast = 0;
    private static int sLastReal = 0;

    private final float d;
    private final Paint barFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint radialPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Matrix matrix = new Matrix();

    private Shader strokeShader;
    private Shader centerShader;
    private Shader radialShader;

    private float pos = 0f;      // indicator position in tab units (0..4)
    private float alpha = 1f;    // indicator visibility
    private float pulse = 0f;
    private int selected = 0;
    private int pressed = -1;
    private boolean pulsing = false;

    private ValueAnimator moveAnim, alphaAnim, pulseAnim;
    private OnTabListener listener;

    public NavBarView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        init();
    }

    public NavBarView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        barFill.setStyle(Paint.Style.FILL);
        barFill.setColor(0xF2100820);
        barStroke.setStyle(Paint.Style.STROKE);
        barStroke.setStrokeWidth(1.3f * d);
        glowPaint.setStyle(Paint.Style.STROKE);
        pillPaint.setStyle(Paint.Style.FILL);
        pillPaint.setColor(0xFFE040FB);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);
        iconPaint.setStrokeWidth(2f * d);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(10f * d);
        centerPaint.setStyle(Paint.Style.FILL);
        ringPaint.setStyle(Paint.Style.FILL);
        radialPaint.setStyle(Paint.Style.FILL);
    }

    public void setOnTabListener(OnTabListener l) {
        listener = l;
    }

    /** index 0..4, or -1 when the current screen has no tab (Settings). */
    public void setSelectedIndex(int index) {
        selected = index;
        int from = sLast;
        cancel(moveAnim);
        cancel(alphaAnim);

        if (index < 0) {
            pos = sLastReal;
            if (from >= 0) {
                alpha = 1f;
                animateAlpha(1f, 0f);
            } else {
                alpha = 0f;
            }
        } else if (from < 0) {
            pos = index;
            alpha = 0f;
            animateAlpha(0f, 1f);
        } else if (from == index) {
            pos = index;
            alpha = 1f;
        } else {
            alpha = 1f;
            pos = from;
            moveAnim = ValueAnimator.ofFloat(from, index);
            moveAnim.setDuration(430L);
            moveAnim.setInterpolator(new OvershootInterpolator(1.15f));
            moveAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    pos = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            moveAnim.start();
        }
        sLast = index;
        if (index >= 0) sLastReal = index;
        invalidate();
    }

    private void animateAlpha(float from, float to) {
        alphaAnim = ValueAnimator.ofFloat(from, to);
        alphaAnim.setDuration(260L);
        alphaAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                alpha = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        alphaAnim.start();
    }

    private void cancel(ValueAnimator a) {
        if (a != null) a.cancel();
    }

    /** Pulsing glow on the centre button while Gaming Mode is ON. */
    public void setPulsing(boolean on) {
        if (pulsing == on) return;
        pulsing = on;
        if (on) startPulse();
        else stopPulse();
        invalidate();
    }

    private void startPulse() {
        if (pulseAnim == null) {
            pulseAnim = ValueAnimator.ofFloat(0f, 1f);
            pulseAnim.setDuration(1700L);
            pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
            pulseAnim.setInterpolator(new DecelerateInterpolator());
            pulseAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    pulse = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
        }
        if (isAttachedToWindow() && !pulseAnim.isRunning()) pulseAnim.start();
    }

    private void stopPulse() {
        if (pulseAnim != null) pulseAnim.cancel();
        pulse = 0f;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (pulsing) startPulse();
    }

    @Override
    protected void onDetachedFromWindow() {
        cancel(moveAnim);
        cancel(alphaAnim);
        if (pulseAnim != null) pulseAnim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        strokeShader = new LinearGradient(14 * d, 0, w - 14 * d, 0,
                new int[]{0x66B14CFF, 0xFFE040FB, 0x66B14CFF}, null, Shader.TileMode.CLAMP);
        centerShader = new LinearGradient(-27 * d, -27 * d, 27 * d, 27 * d,
                0xFF7B2FF7, 0xFFE040FB, Shader.TileMode.CLAMP);
        radialShader = new RadialGradient(0, 0, 36 * d, 0x66B14CFF, 0x00B14CFF, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth();
        float h = getHeight();
        float l = 14 * d;
        float r = w - 14 * d;
        float b = h - 14 * d;
        float t = b - 60 * d;
        float tabW = (r - l) / 5f;
        float rad = 30 * d;

        // soft neon halo around the bar
        rect.set(l, t, r, b);
        glowPaint.setColor(0xFFB14CFF);
        int[] ga = {0x10, 0x1A, 0x2C};
        float[] gw = {9 * d, 6 * d, 3 * d};
        for (int k = 0; k < 3; k++) {
            glowPaint.setStrokeWidth(gw[k]);
            glowPaint.setAlpha(ga[k]);
            c.drawRoundRect(rect, rad, rad, glowPaint);
        }
        c.drawRoundRect(rect, rad, rad, barFill);
        barStroke.setShader(strokeShader);
        c.drawRoundRect(rect, rad, rad, barStroke);

        // sliding glow + top pill
        float ix = l + tabW * (pos + 0.5f);
        if (alpha > 0.01f) {
            c.save();
            c.translate(ix, t + 23 * d);
            radialPaint.setShader(radialShader);
            radialPaint.setAlpha((int) (255 * alpha));
            c.drawCircle(0, 0, 36 * d, radialPaint);
            c.restore();

            pillPaint.setAlpha((int) (0x55 * alpha));
            rect.set(ix - 20 * d, t - 2 * d, ix + 20 * d, t + 4 * d);
            c.drawRoundRect(rect, 3 * d, 3 * d, pillPaint);
            pillPaint.setAlpha((int) (255 * alpha));
            rect.set(ix - 14 * d, t - 0.5f * d, ix + 14 * d, t + 2.5f * d);
            c.drawRoundRect(rect, 2 * d, 2 * d, pillPaint);
        }

        for (int i = 0; i < 5; i++) {
            float cx = l + tabW * (i + 0.5f);
            float p = Math.max(0f, 1f - Math.abs(pos - i)) * alpha;
            float press = (pressed == i) ? 0.88f : 1f;
            int col = Fx.lerpColor(MUTED, 0xFFFFFFFF, p);

            labelPaint.setColor(col);
            labelPaint.setFakeBoldText(p > 0.5f);

            if (i == 2) {
                drawCenter(c, cx, t, p, press);
            } else {
                float size = 22 * d * (1f + 0.14f * p) * press;
                float cy = t + 23 * d - 4 * d * p;
                iconPaint.setColor(col);
                Icons.draw(c, ICONS[i], cx, cy, size, iconPaint);
            }
            c.drawText(LABELS[i], cx, b - 10 * d, labelPaint);
        }
    }

    private void drawCenter(Canvas c, float cx, float t, float p, float press) {
        float cy = t + 8 * d;
        float rr = 27 * d * (1f + 0.06f * p) * press;
        c.save();
        c.translate(cx, cy);

        ringPaint.setStyle(Paint.Style.FILL);
        ringPaint.setColor(0xFFB14CFF);
        ringPaint.setAlpha(0x22);
        c.drawCircle(0, 0, rr + 9 * d, ringPaint);
        ringPaint.setAlpha(0x33);
        c.drawCircle(0, 0, rr + 5 * d, ringPaint);

        if (pulsing) {
            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(2 * d);
            ringPaint.setColor(0xFFE040FB);
            ringPaint.setAlpha((int) (0xAA * (1f - pulse)));
            c.drawCircle(0, 0, rr + 4 * d + pulse * 10 * d, ringPaint);
            ringPaint.setStyle(Paint.Style.FILL);
        }

        centerPaint.setShader(centerShader);
        c.drawCircle(0, 0, rr, centerPaint);

        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(1.5f * d);
        ringPaint.setColor(0xFFFFFFFF);
        ringPaint.setAlpha(0x66);
        c.drawCircle(0, 0, rr - 1 * d, ringPaint);

        iconPaint.setColor(0xFFFFFFFF);
        Icons.draw(c, Icons.BOLT, 0, 0, 24 * d * press, iconPaint);
        c.restore();
    }

    private int hit(float x, float y) {
        float l = 14 * d;
        float r = getWidth() - 14 * d;
        float b = getHeight() - 14 * d;
        float t = b - 60 * d;
        if (x < l || x > r) return -1;
        if (y < t - 26 * d || y > getHeight()) return -1;
        int i = (int) ((x - l) / ((r - l) / 5f));
        if (i < 0) i = 0;
        if (i > 4) i = 4;
        return i;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = hit(e.getX(), e.getY());
                invalidate();
                return pressed >= 0;
            case MotionEvent.ACTION_MOVE:
                if (pressed >= 0 && hit(e.getX(), e.getY()) != pressed) {
                    pressed = -1;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP: {
                int idx = hit(e.getX(), e.getY());
                boolean fire = idx >= 0 && idx == pressed;
                pressed = -1;
                invalidate();
                if (fire) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    if (idx != selected && listener != null) listener.onTab(idx);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                pressed = -1;
                invalidate();
                return true;
            default:
                return super.onTouchEvent(e);
        }
    }
}
