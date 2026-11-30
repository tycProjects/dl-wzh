package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Hexagon tool tile (icon inside a hex, label underneath), like the in-game panels of gaming spaces. */
public class HexTileView extends View {

    private final float d;
    private int tileW;
    private int icon = Icons.GEAR;
    private String label = "";
    private boolean active = false;
    private boolean dimmed = false;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path hex = new Path();

    public HexTileView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        init();
    }

    // The XML constructor must pass the attributes to View, or android:id and layout params are lost.
    public HexTileView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        init();
    }

    private void init() {
        tileW = Math.round(100 * d);
        fillPaint.setStyle(Paint.Style.FILL);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2.5f * d);
        borderPaint.setStrokeJoin(Paint.Join.ROUND);
        glowPaint.setStyle(Paint.Style.STROKE);
        glowPaint.setStrokeWidth(8f * d);
        glowPaint.setStrokeJoin(Paint.Join.ROUND);
        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);
        iconPaint.setStrokeWidth(2.4f * d);
        textPaint.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
    }

    public void setTileWidth(int px) {
        tileW = px;
        requestLayout();
        invalidate();
    }

    public void setIcon(int type) {
        icon = type;
        invalidate();
    }

    public void setLabel(String s) {
        label = s;
        invalidate();
    }

    public void setActive(boolean on) {
        active = on;
        invalidate();
    }

    public void setDimmed(boolean on) {
        dimmed = on;
        invalidate();
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(tileW, Math.round(tileW * 1.4f));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = tileW;
        float rad = w * 0.42f;
        float cx = w / 2f;
        float cy = rad + w * 0.04f;
        float sc = isPressed() ? 0.92f : 1f;

        hex.reset();
        for (int k = 0; k < 6; k++) {
            double a = Math.toRadians(-90.0 + 60.0 * k);
            float x = cx + rad * (float) Math.cos(a);
            float y = cy + rad * (float) Math.sin(a);
            if (k == 0) hex.moveTo(x, y);
            else hex.lineTo(x, y);
        }
        hex.close();

        c.save();
        c.scale(sc, sc, cx, cy);

        fillPaint.setShader(new LinearGradient(0, cy - rad, 0, cy + rad, Skin.TILE_TOP, Skin.TILE_BOTTOM,
                Shader.TileMode.CLAMP));
        c.drawPath(hex, fillPaint);

        if (active) {
            glowPaint.setColor(Skin.ACCENT);
            glowPaint.setAlpha(0x55);
            c.drawPath(hex, glowPaint);
        }
        borderPaint.setColor(active ? Skin.ACCENT : Skin.TILE_OFF);
        borderPaint.setAlpha(dimmed ? 0x66 : 0xFF);
        c.drawPath(hex, borderPaint);

        iconPaint.setColor(active ? Skin.TEXT : 0xFFD8CCF0);
        iconPaint.setAlpha(dimmed ? 0x77 : 0xFF);
        Icons.draw(c, icon, cx, cy, rad * 0.95f, iconPaint);
        c.restore();

        float size = 11f * d * (w / (100f * d));
        textPaint.setTextSize(size);
        float maxW = w - 2f * d;
        String[] lines = splitLabel(label, maxW);
        while (size > 7f * d && (textPaint.measureText(lines[0]) > maxW
                || (lines.length > 1 && textPaint.measureText(lines[1]) > maxW))) {
            size -= 0.5f * d;
            textPaint.setTextSize(size);
        }
        textPaint.setColor(dimmed ? 0x88FFFFFF : Skin.TEXT);
        float y = cy + rad + 16f * d;
        for (int i = 0; i < lines.length; i++) {
            c.drawText(lines[i], cx, y, textPaint);
            y += size * 1.2f;
        }
    }

    private String[] splitLabel(String s, float maxW) {
        if (s == null || textPaint.measureText(s) <= maxW || s.indexOf(' ') < 0) {
            return new String[]{s == null ? "" : s};
        }
        int mid = s.length() / 2;
        int best = -1;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == ' ' && (best < 0 || Math.abs(i - mid) < Math.abs(best - mid))) best = i;
        }
        return new String[]{s.substring(0, best), s.substring(best + 1)};
    }
}
