package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Round glass icon button. Icon comes from android:tag ("gear", "close", "back") or the constructor. */
public class IconButton extends View {

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint icon = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int type;

    public IconButton(Context c, AttributeSet a) {
        super(c, a);
        Object tag = getTag();
        type = Icons.fromName(tag == null ? "" : tag.toString());
        init();
    }

    public IconButton(Context c, int iconType) {
        super(c);
        type = iconType;
        init();
    }

    private void init() {
        float d = getResources().getDisplayMetrics().density;
        bg.setStyle(Paint.Style.FILL);
        bg.setColor(0x33000000);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.2f * d);
        edge.setColor(0x88B14CFF);
        icon.setStyle(Paint.Style.STROKE);
        icon.setStrokeCap(Paint.Cap.ROUND);
        icon.setStrokeJoin(Paint.Join.ROUND);
        icon.setStrokeWidth(2f * d);
        icon.setColor(0xFFF0E4FF);
        setClickable(true);
    }

    public void setIconType(int t) {
        type = t;
        invalidate();
    }

    @Override
    public void setPressed(boolean pressed) {
        super.setPressed(pressed);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth();
        float h = getHeight();
        float r = Math.min(w, h) / 2f - 1f;
        bg.setColor(isPressed() ? 0x66B14CFF : 0x55000000);
        c.drawCircle(w / 2f, h / 2f, r, bg);
        c.drawCircle(w / 2f, h / 2f, r, edge);
        Icons.draw(c, type, w / 2f, h / 2f, Math.min(w, h) * 0.46f, icon);
    }
}
