package com.myautodraw;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/**
 * Logo tron: anh + vong keo gay (do/trang chay cham) + vien vang + mu ong gia Noel.
 * Dung chung cho splash, dang nhap, man hinh chinh va icon thu nho cua overlay.
 */
public class XmasLogoView extends View {
    private final Paint pImg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRingW = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pRingR = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pGold = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hat = new Path();
    private final Path shade = new Path();
    private final RectF rf = new RectF();
    private final Matrix mx = new Matrix();
    private Bitmap bmp;
    private BitmapShader shader;
    private boolean animated = true;
    private boolean showHat = true;
    private float dashLen;

    public XmasLogoView(Context c) {
        super(c);
        init();
    }

    public XmasLogoView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        pRingW.setStyle(Paint.Style.STROKE);
        pRingW.setColor(0xFFF8FBFF);
        pRingR.setStyle(Paint.Style.STROKE);
        pRingR.setColor(0xFFE8283A);
        pGold.setStyle(Paint.Style.STROKE);
        pGold.setColor(0xFFFFD166);
        pFill.setStyle(Paint.Style.FILL);
        setBitmap(android.graphics.BitmapFactory.decodeResource(getResources(), R.drawable.icon));
    }

    public void setBitmap(Bitmap b) {
        bmp = b;
        shader = b == null ? null : new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        pImg.setShader(shader);
        layoutShader();
        invalidate();
    }

    public void setAnimated(boolean a) {
        animated = a;
        invalidate();
    }

    public void setHat(boolean h) {
        showHat = h;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float r = Math.min(w, h) / 2f;
        pGlow.setShader(new RadialGradient(w / 2f, h / 2f, r, new int[]{0x66E8283A, 0x2200C853, 0x00000000},
                new float[]{0.55f, 0.82f, 1f}, Shader.TileMode.CLAMP));
        float ring = r * 0.13f;
        pRingW.setStrokeWidth(ring);
        pRingR.setStrokeWidth(ring);
        pGold.setStrokeWidth(Math.max(1f, r * 0.03f));
        dashLen = ring * 1.6f;
        pRingR.setPathEffect(new DashPathEffect(new float[]{dashLen, dashLen}, 0));
        layoutShader();
    }

    private void layoutShader() {
        if (shader == null || bmp == null) return;
        float r = Math.min(getWidth(), getHeight()) / 2f * 0.78f;
        if (r <= 0) return;
        float s = Math.max(2 * r / bmp.getWidth(), 2 * r / bmp.getHeight());
        mx.setScale(s, s);
        mx.postTranslate(getWidth() / 2f - bmp.getWidth() * s / 2f, getHeight() / 2f - bmp.getHeight() * s / 2f);
        shader.setLocalMatrix(mx);
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float r = Math.min(cx, cy);
        if (r <= 0) return;
        c.drawCircle(cx, cy, r, pGlow);
        float rr = r * 0.78f;
        c.drawCircle(cx, cy, rr, pImg);
        // vong keo gay
        float ringR = rr + r * 0.065f;
        c.drawCircle(cx, cy, ringR, pRingW);
        float phase = animated ? (System.nanoTime() / 1e9f * dashLen * 1.2f) : 0f;
        pRingR.setPathEffect(new DashPathEffect(new float[]{dashLen, dashLen}, phase));
        rf.set(cx - ringR, cy - ringR, cx + ringR, cy + ringR);
        c.drawArc(rf, 0, 360, false, pRingR);
        c.drawCircle(cx, cy, ringR + r * 0.085f, pGold);
        c.drawCircle(cx, cy, rr - r * 0.01f, pGold);
        if (showHat) drawHat(c, cx, cy, r);
        if (animated) postInvalidateOnAnimation();
    }

    private void drawHat(Canvas c, float cx, float cy, float r) {
        float s = r * 1.02f; // canh o vuong cua mu
        c.save();
        c.translate(cx - r * 0.28f, cy - r * 0.98f);
        c.rotate(-16f, s * 0.5f, s * 0.8f);
        hat.reset();
        hat.moveTo(s * 0.06f, s * 0.78f);
        hat.quadTo(s * 0.10f, s * 0.20f, s * 0.74f, s * 0.14f);
        hat.quadTo(s * 0.97f, s * 0.32f, s * 0.94f, s * 0.78f);
        hat.close();
        pFill.setColor(0xFFE8283A);
        c.drawPath(hat, pFill);
        shade.reset();
        shade.moveTo(s * 0.60f, s * 0.30f);
        shade.quadTo(s * 0.92f, s * 0.38f, s * 0.94f, s * 0.78f);
        shade.lineTo(s * 0.66f, s * 0.78f);
        shade.quadTo(s * 0.70f, s * 0.50f, s * 0.60f, s * 0.30f);
        shade.close();
        pFill.setColor(0xFFA3111F);
        c.drawPath(shade, pFill);
        // vien long
        rf.set(0, s * 0.70f, s, s * 0.93f);
        pFill.setColor(0xFFF8FBFF);
        c.drawRoundRect(rf, s * 0.115f, s * 0.115f, pFill);
        rf.set(s * 0.02f, s * 0.84f, s * 0.98f, s * 0.93f);
        pFill.setColor(0xFFD3E2F0);
        c.drawRoundRect(rf, s * 0.05f, s * 0.05f, pFill);
        // bong
        pFill.setColor(0xFFF8FBFF);
        c.drawCircle(s * 0.78f, s * 0.14f, s * 0.115f, pFill);
        pFill.setColor(0xFFD3E2F0);
        c.drawCircle(s * 0.81f, s * 0.17f, s * 0.05f, pFill);
        c.restore();
    }
}
