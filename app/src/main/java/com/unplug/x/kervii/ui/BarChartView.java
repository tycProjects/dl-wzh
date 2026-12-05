package com.unplug.x.kervii.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Simple bar chart over real values. The last bar is highlighted. */
public class BarChartView extends View {
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), lab = new Paint(Paint.ANTI_ALIAS_FLAG),
            grid = new Paint(), top = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long[] values = new long[0];
    private String[] labels = new String[0];
    private String maxLabel = "";
    private int highlight = -1;
    private final RectF rf = new RectF();

    public BarChartView(Context c) {
        super(c);
        lab.setColor(UI.MUTED); lab.setTextSize(UI.dp(c, 10)); lab.setTextAlign(Paint.Align.CENTER);
        top.setColor(UI.MUTED); top.setTextSize(UI.dp(c, 10)); top.setTextAlign(Paint.Align.LEFT);
        grid.setColor(0x14FFFFFF);
        setMinimumHeight(UI.dp(c, 150));
    }

    public void set(long[] v, String[] l, int hl, String maxText) {
        values = v; labels = l; highlight = hl; maxLabel = maxText;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), UI.dp(getContext(), 160));
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = values.length;
        if (n == 0) return;
        float left = 0, bottom = getHeight() - UI.dp(getContext(), 18), topY = UI.dp(getContext(), 14);
        long max = 1;
        for (long x : values) max = Math.max(max, x);
        c.drawLine(left, bottom, getWidth(), bottom, grid);
        c.drawLine(left, topY, getWidth(), topY, grid);
        c.drawText(maxLabel, 0, topY - UI.dp(getContext(), 3), top);
        float slot = getWidth() / (float) n;
        float bw = Math.max(UI.dp(getContext(), 3), slot * 0.56f);
        for (int i = 0; i < n; i++) {
            float h = (bottom - topY) * (values[i] / (float) max);
            float cx = slot * i + slot / 2f;
            bar.setColor(i == highlight ? UI.ACCENT : 0x66FFFFFF);
            rf.set(cx - bw / 2f, bottom - Math.max(h, values[i] > 0 ? UI.dp(getContext(), 2) : 0), cx + bw / 2f, bottom);
            c.drawRoundRect(rf, UI.dp(getContext(), 3), UI.dp(getContext(), 3), bar);
            if (i < labels.length && labels[i] != null && !labels[i].isEmpty()) c.drawText(labels[i], cx, getHeight() - UI.dp(getContext(), 4), lab);
        }
    }
}
