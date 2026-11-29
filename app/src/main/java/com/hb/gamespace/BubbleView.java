package com.hb.gamespace;

import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/** The floating neon "HB" logo bubble (drawn in code, soft glow, small and round). */
public class BubbleView extends View {

    private final float d;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint crown = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path crownPath = new Path();

    public BubbleView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        setLayerType(LAYER_TYPE_SOFTWARE, null);
        fill.setStyle(Paint.Style.FILL);
        fill.setColor(0xCC120826);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(4f * d);
        glow.setColor(Skin.ACCENT_SOFT);
        glow.setMaskFilter(new BlurMaskFilter(5f * d, BlurMaskFilter.Blur.NORMAL));
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.5f * d);
        ring.setColor(Skin.ACCENT);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC));
        text.setTextSize(16f * d);
        text.setColor(0xFFF3E6FF);
        text.setShadowLayer(6f * d, 0, 0, Skin.ACCENT_SOFT);
        crown.setStyle(Paint.Style.FILL);
        crown.setColor(0xFFE9C8FF);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f;
        float r = Math.min(w, h) / 2f - 6f * d;
        c.drawCircle(cx, cy, r, fill);
        c.drawCircle(cx, cy, r, glow);
        c.drawCircle(cx, cy, r, ring);

        crownPath.reset();
        crownPath.moveTo(cx - 7f * d, cy - 7f * d);
        crownPath.lineTo(cx - 7f * d, cy - 14f * d);
        crownPath.lineTo(cx - 3.5f * d, cy - 10f * d);
        crownPath.lineTo(cx, cy - 15f * d);
        crownPath.lineTo(cx + 3.5f * d, cy - 10f * d);
        crownPath.lineTo(cx + 7f * d, cy - 14f * d);
        crownPath.lineTo(cx + 7f * d, cy - 7f * d);
        crownPath.close();
        c.drawPath(crownPath, crown);

        Paint.FontMetrics fm = text.getFontMetrics();
        float base = cy - (fm.ascent + fm.descent) / 2f + 4f * d;
        c.drawText("HB", cx, base, text);
    }
}
