package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Styles: 0 Dot, 1 Square Cross, 2 Circle Cross, 3 Circle, 4 Cross, 5 Dot Only. */
public class CrosshairView extends View {

    public static final String[] STYLE_NAMES = {"Dot", "Square Cross", "Circle Cross", "Circle", "Cross", "Dot Only"};

    private final float d;
    private final int style;
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    public CrosshairView(Context c, int style, int color) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        this.style = style;
        outline.setColor(0xAA000000);
        outline.setStrokeCap(Paint.Cap.ROUND);
        fill.setColor(color);
        fill.setStrokeCap(Paint.Cap.ROUND);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2) {
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(4f * d);
        c.drawLine(x1, y1, x2, y2, outline);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(2f * d);
        c.drawLine(x1, y1, x2, y2, fill);
    }

    private void ring(Canvas c, float cx, float cy, float rad) {
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(4f * d);
        c.drawCircle(cx, cy, rad, outline);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(2f * d);
        c.drawCircle(cx, cy, rad, fill);
    }

    private void box(Canvas c, float cx, float cy, float half) {
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(4f * d);
        c.drawRect(cx - half, cy - half, cx + half, cy + half, outline);
        fill.setStyle(Paint.Style.STROKE);
        fill.setStrokeWidth(2f * d);
        c.drawRect(cx - half, cy - half, cx + half, cy + half, fill);
    }

    private void dot(Canvas c, float cx, float cy, float rad) {
        outline.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, rad + 1.5f * d, outline);
        fill.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, rad, fill);
    }

    @Override
    protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) / 2f - 3f * d;
        switch (style) {
            case 0: {
                float gap = r * 0.22f;
                line(c, cx - r, cy, cx - gap, cy);
                line(c, cx + gap, cy, cx + r, cy);
                line(c, cx, cy - r, cx, cy - gap);
                line(c, cx, cy + gap, cx, cy + r);
                dot(c, cx, cy, Math.max(1.5f * d, r * 0.1f));
                break;
            }
            case 1: {
                box(c, cx, cy, r * 0.85f);
                line(c, cx - r * 0.85f, cy, cx + r * 0.85f, cy);
                line(c, cx, cy - r * 0.85f, cx, cy + r * 0.85f);
                break;
            }
            case 2: {
                ring(c, cx, cy, r * 0.85f);
                line(c, cx - r, cy, cx + r, cy);
                line(c, cx, cy - r, cx, cy + r);
                break;
            }
            case 3:
                ring(c, cx, cy, r * 0.85f);
                break;
            case 4: {
                float gap = r * 0.18f;
                line(c, cx - r, cy, cx - gap, cy);
                line(c, cx + gap, cy, cx + r, cy);
                line(c, cx, cy - r, cx, cy - gap);
                line(c, cx, cy + gap, cx, cy + r);
                break;
            }
            default:
                dot(c, cx, cy, Math.max(2f * d, r * 0.3f));
                break;
        }
    }
}
