package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Curved side-panel background: gradient ellipse, dashed ring ticks, a neon block on the edge and thin
 * accent arcs. Draws for the LEFT edge; the service mirrors it with setScaleX(-1) for the right edge.
 */
public class ArcPanelView extends View {

    private final float d;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint block = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thin = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ellipse = new Path();
    private final RectF oval = new RectF();
    private float cx, cy, rx, ry;

    public ArcPanelView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        fill.setStyle(Paint.Style.FILL);
        tick.setStyle(Paint.Style.STROKE);
        tick.setStrokeWidth(3.4f * d);
        tick.setStrokeCap(Paint.Cap.ROUND);
        block.setStyle(Paint.Style.STROKE);
        block.setStrokeWidth(13f * d);
        block.setStrokeCap(Paint.Cap.ROUND);
        thin.setStyle(Paint.Style.STROKE);
        thin.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        cx = -0.38f * w;
        cy = h / 2f;
        rx = (w - 12f * d) - cx;
        ry = h * 0.66f;
        oval.set(cx - rx, cy - ry, cx + rx, cy + ry);
        ellipse.reset();
        ellipse.addOval(oval, Path.Direction.CW);
        fill.setShader(new LinearGradient(0, 0, w, 0,
                new int[]{Skin.PANEL_LEFT, Skin.PANEL_MID, Skin.PANEL_RIGHT},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawPath(ellipse, fill);

        // dashed ring
        for (float a = -64f; a <= 64f; a += 2.4f) {
            double r = Math.toRadians(a);
            float ca = (float) Math.cos(r);
            float sa = (float) Math.sin(r);
            float px = cx + rx * ca;
            float py = cy + ry * sa;
            float nx = ca / rx;
            float ny = sa / ry;
            float len = (float) Math.sqrt(nx * nx + ny * ny);
            nx /= len;
            ny /= len;
            float fade = 1f - Math.abs(a) / 100f;
            tick.setColor(0xFFF1E6FF);
            tick.setAlpha((int) (255 * Math.max(0.25f, fade)));
            c.drawLine(px + nx * 2f * d, py + ny * 2f * d, px - nx * 10f * d, py - ny * 10f * d, tick);
        }

        // neon block on the edge
        RectF o2 = new RectF(oval);
        o2.inset(-9f * d, -9f * d);
        block.setColor(Skin.ACCENT);
        c.drawArc(o2, -15f, 30f, false, block);

        // thin accent arcs
        RectF o3 = new RectF(oval);
        o3.inset(30f * d, 30f * d);
        thin.setStrokeWidth(2f * d);
        thin.setColor(Skin.ACCENT);
        c.drawArc(o3, 52f, 52f, false, thin);

        RectF o4 = new RectF(oval);
        o4.inset(-16f * d, -16f * d);
        thin.setStrokeWidth(3f * d);
        thin.setColor(0x88FFFFFF);
        c.drawArc(o4, -72f, 26f, false, thin);
    }
}
