package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Smooth gradient-filled line graph used by the Performance Monitor. */
public class LineGraphView extends View {

    private final float[] data = new float[40];
    private int count = 0;
    private float min = 0f;
    private float max = 100f;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grid = new Paint();
    private final Path path = new Path();
    private final Path area = new Path();

    public LineGraphView(Context c) {
        super(c);
        init();
    }

    public LineGraphView(Context c, AttributeSet a) {
        super(c, a);
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f * d);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(0xFFC77DFF);
        fill.setStyle(Paint.Style.FILL);
        dot.setStyle(Paint.Style.FILL);
        dot.setColor(0xFFFFFFFF);
        halo.setStyle(Paint.Style.FILL);
        halo.setColor(0x55E040FB);
        grid.setColor(0x22FFFFFF);
        grid.setStrokeWidth(1f);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        fill.setShader(new LinearGradient(0, 0, 0, h, 0x66B14CFF, 0x00B14CFF, Shader.TileMode.CLAMP));
    }

    public void setRange(float min, float max) {
        this.min = min;
        this.max = max > min ? max : min + 1f;
        invalidate();
    }

    public void add(float v) {
        if (count < data.length) {
            data[count++] = v;
        } else {
            System.arraycopy(data, 1, data, 0, data.length - 1);
            data[data.length - 1] = v;
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float d = getResources().getDisplayMetrics().density;
        float w = getWidth();
        float h = getHeight();
        for (int i = 0; i <= 2; i++) {
            float y = h * i / 2f;
            c.drawLine(0, y, w, y, grid);
        }
        if (count < 2) return;

        float step = w / (data.length - 1);
        float[] xs = new float[count];
        float[] ys = new float[count];
        for (int i = 0; i < count; i++) {
            float norm = (data[i] - min) / (max - min);
            if (norm < 0f) norm = 0f;
            if (norm > 1f) norm = 1f;
            xs[i] = i * step;
            ys[i] = h - norm * (h - 12f * d) - 6f * d;
        }

        path.reset();
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < count; i++) {
            float mx = (xs[i - 1] + xs[i]) / 2f;
            path.cubicTo(mx, ys[i - 1], mx, ys[i], xs[i], ys[i]);
        }

        area.set(path);
        area.lineTo(xs[count - 1], h);
        area.lineTo(xs[0], h);
        area.close();
        c.drawPath(area, fill);
        c.drawPath(path, line);

        c.drawCircle(xs[count - 1], ys[count - 1], 8f * d, halo);
        c.drawCircle(xs[count - 1], ys[count - 1], 3.5f * d, dot);
    }
}
