package com.hb.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

/**
 * A component in the keymap editor: a big circle (Trigger Area, with 4 resize handles) or a small circle (touch point).
 * Every component has a gear (configure) and a red X (delete). Drag the body to move it.
 */
public class CompView extends View {

    public interface Host {
        void onMoved(CompView v);

        void onResized(CompView v);

        void onGear(CompView v);

        void onDelete(CompView v);

        void onGuide(float x, float y, boolean on);
    }

    public final boolean isArea;
    public final Object model;
    public float cx, cy, r;
    public String label = "";

    private final float d;
    private final int pad;
    private final Host host;
    private final int slop;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handle = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int mode;           // 0 none, 1 move, 2 resize, 3 gear, 4 delete
    private float sx, sy, ocx, ocy;
    private boolean moved;

    public CompView(Context c, boolean isArea, Object model, float cx, float cy, float r, Host host) {
        super(c);
        this.d = c.getResources().getDisplayMetrics().density;
        this.pad = Math.round(42 * d);
        this.isArea = isArea;
        this.model = model;
        this.cx = cx;
        this.cy = cy;
        this.r = r;
        this.host = host;
        this.slop = Math.max(ViewConfiguration.get(c).getScaledTouchSlop(), Math.round(6 * d));
        fill.setStyle(Paint.Style.FILL);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(2f * d);
        handle.setStyle(Paint.Style.FILL);
        handle.setColor(0xFF4A5DFF);
        textP.setTextAlign(Paint.Align.CENTER);
        textP.setColor(0xFFFFFFFF);
        textP.setTextSize(12f * d);
        badge.setStyle(Paint.Style.FILL);
        glyph.setStyle(Paint.Style.STROKE);
        glyph.setStrokeCap(Paint.Cap.ROUND);
        glyph.setStrokeWidth(2f * d);
        glyph.setColor(0xFFFFFFFF);
    }

    public int sizePx() {
        return Math.round(2f * (r + pad));
    }

    /** Puts the view in the right place (and size) inside its FrameLayout parent. */
    public void place() {
        int s = sizePx();
        ViewGroupLp.apply(this, s);
        setX(cx - s / 2f);
        setY(cy - s / 2f);
        invalidate();
    }

    private static final class ViewGroupLp {
        static void apply(View v, int size) {
            android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (lp == null) {
                v.setLayoutParams(new FrameLayout.LayoutParams(size, size));
            } else {
                lp.width = size;
                lp.height = size;
                v.setLayoutParams(lp);
            }
        }
    }

    private float off() {
        return r * 0.7071f + 14f * d;
    }

    @Override
    protected void onDraw(Canvas c) {
        float mx = getWidth() / 2f;
        float my = getHeight() / 2f;
        if (isArea) {
            fill.setColor(0x99B14CFF);
            c.drawCircle(mx, my, r, fill);
            edge.setColor(0xFFFFFFFF);
            c.drawCircle(mx, my, r, edge);
            float hr = 7f * d;
            c.drawCircle(mx, my - r, hr, handle);
            c.drawCircle(mx, my + r, hr, handle);
            c.drawCircle(mx - r, my, hr, handle);
            c.drawCircle(mx + r, my, hr, handle);
        } else {
            fill.setColor(0xB0E040FB);
            c.drawCircle(mx, my, r, fill);
            edge.setColor(0xFFFFFFFF);
            c.drawCircle(mx, my, r, edge);
        }
        // label (one or two lines)
        String[] lines = label.split("\n");
        float y = my - (lines.length - 1) * 7f * d + 4f * d;
        for (int i = 0; i < lines.length; i++) {
            c.drawText(lines[i], mx, y + i * 14f * d, textP);
        }
        float o = off();
        float br = 13f * d;
        badge.setColor(0xFFFF9F1A);
        c.drawCircle(mx + o, my - o, br, badge);
        Icons.draw(c, Icons.GEAR, mx + o, my - o, 16f * d, glyph);
        badge.setColor(0xFFE53935);
        c.drawCircle(mx - o, my - o, br, badge);
        Icons.draw(c, Icons.CLOSE, mx - o, my - o, 16f * d, glyph);
    }

    private boolean near(float x, float y, float px, float py, float rad) {
        return Math.hypot(x - px, y - py) <= rad;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        float mx = getWidth() / 2f;
        float my = getHeight() / 2f;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                float x = e.getX();
                float y = e.getY();
                float o = off();
                float tap = 20f * d;
                if (near(x, y, mx + o, my - o, tap)) mode = 3;
                else if (near(x, y, mx - o, my - o, tap)) mode = 4;
                else if (isArea && (near(x, y, mx, my - r, tap) || near(x, y, mx, my + r, tap)
                        || near(x, y, mx - r, my, tap) || near(x, y, mx + r, my, tap))) mode = 2;
                else if (near(x, y, mx, my, r)) mode = 1;
                else return false;
                sx = e.getRawX();
                sy = e.getRawY();
                ocx = cx;
                ocy = cy;
                moved = false;
                if (mode == 1 || mode == 2) host.onGuide(cx, cy, true);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - sx;
                float dy = e.getRawY() - sy;
                if (!moved && Math.hypot(dx, dy) > slop) moved = true;
                if (!moved) return true;
                if (mode == 1) {
                    cx = ocx + dx;
                    cy = ocy + dy;
                    place();
                    host.onMoved(this);
                    host.onGuide(cx, cy, true);
                } else if (mode == 2) {
                    float nr = (float) Math.hypot(e.getRawX() - cx, e.getRawY() - cy);
                    r = Math.max(30f * d, Math.min(230f * d, nr));
                    place();
                    host.onResized(this);
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (!moved) {
                    if (mode == 3) host.onGear(this);
                    else if (mode == 4) host.onDelete(this);
                    else if (mode == 1 || mode == 2) host.onGear(this);
                }
                host.onGuide(0, 0, false);
                mode = 0;
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                host.onGuide(0, 0, false);
                mode = 0;
                return true;
            default:
                return true;
        }
    }
}
