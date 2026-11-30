package com.hb.gamespace;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Hand-drawn vector icons so nothing depends on emoji fonts or image assets. */
public final class Icons {
    public static final int HOME = 0;
    public static final int GAMES = 1;
    public static final int BOLT = 2;
    public static final int MACRO = 3;
    public static final int PERF = 4;
    public static final int GEAR = 5;
    public static final int TIMER = 6;
    public static final int LOCK = 7;
    public static final int DND = 8;
    public static final int MONITOR = 9;
    public static final int VOLUME = 10;
    public static final int SUN = 11;
    public static final int SCREEN = 12;
    public static final int TUNE = 13;
    public static final int CLOSE = 14;
    public static final int BACK = 15;
    public static final int CHECK = 16;
    public static final int EYE_OFF = 17;
    public static final int CROSSHAIR = 18;
    public static final int EYE = 19;
    public static final int KEYMAP = 20;
    public static final int KEYBOARD = 21;
    public static final int TAP = 22;
    public static final int ACCOUNT = 23;

    private Icons() {
    }

    public static int fromName(String name) {
        if ("gear".equals(name)) return GEAR;
        if ("close".equals(name)) return CLOSE;
        if ("back".equals(name)) return BACK;
        return HOME;
    }

    private static void fill(Canvas c, Path path, Paint p) {
        Paint.Style old = p.getStyle();
        p.setStyle(Paint.Style.FILL);
        c.drawPath(path, p);
        p.setStyle(old);
    }

    private static void dot(Canvas c, float x, float y, float r, Paint p) {
        Paint.Style old = p.getStyle();
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, r, p);
        p.setStyle(old);
    }

    /** Draws icon of box size s centred at (cx, cy). Paint should be STROKE with round caps. */
    public static void draw(Canvas c, int type, float cx, float cy, float s, Paint p) {
        float h = s / 2f;
        Path path = new Path();
        switch (type) {
            case HOME: {
                path.moveTo(cx - h * 0.95f, cy - h * 0.05f);
                path.lineTo(cx, cy - h * 0.9f);
                path.lineTo(cx + h * 0.95f, cy - h * 0.05f);
                path.moveTo(cx - h * 0.65f, cy - h * 0.25f);
                path.lineTo(cx - h * 0.65f, cy + h * 0.85f);
                path.lineTo(cx + h * 0.65f, cy + h * 0.85f);
                path.lineTo(cx + h * 0.65f, cy - h * 0.25f);
                path.moveTo(cx - h * 0.2f, cy + h * 0.85f);
                path.lineTo(cx - h * 0.2f, cy + h * 0.3f);
                path.lineTo(cx + h * 0.2f, cy + h * 0.3f);
                path.lineTo(cx + h * 0.2f, cy + h * 0.85f);
                c.drawPath(path, p);
                break;
            }
            case GAMES: {
                RectF r = new RectF(cx - h, cy - h * 0.55f, cx + h, cy + h * 0.55f);
                c.drawRoundRect(r, h * 0.55f, h * 0.55f, p);
                c.drawLine(cx - h * 0.62f, cy, cx - h * 0.2f, cy, p);
                c.drawLine(cx - h * 0.41f, cy - h * 0.21f, cx - h * 0.41f, cy + h * 0.21f, p);
                dot(c, cx + h * 0.28f, cy - h * 0.12f, h * 0.11f, p);
                dot(c, cx + h * 0.55f, cy + h * 0.12f, h * 0.11f, p);
                break;
            }
            case BOLT: {
                path.moveTo(cx + h * 0.2f, cy - h);
                path.lineTo(cx - h * 0.55f, cy + h * 0.1f);
                path.lineTo(cx - h * 0.05f, cy + h * 0.1f);
                path.lineTo(cx - h * 0.2f, cy + h);
                path.lineTo(cx + h * 0.55f, cy - h * 0.1f);
                path.lineTo(cx + h * 0.05f, cy - h * 0.1f);
                path.close();
                fill(c, path, p);
                break;
            }
            case MACRO: {
                float r = h * 0.75f;
                RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
                c.drawArc(o, -60f, 280f, false, p);
                double a = Math.toRadians(220.0);
                float px = cx + r * (float) Math.cos(a);
                float py = cy + r * (float) Math.sin(a);
                float tx = -(float) Math.sin(a);
                float ty = (float) Math.cos(a);
                float len = h * 0.5f;
                for (int sgn = -1; sgn <= 1; sgn += 2) {
                    double rot = Math.toRadians(40.0 * sgn);
                    float bx = -tx;
                    float by = -ty;
                    float rx = (float) (bx * Math.cos(rot) - by * Math.sin(rot));
                    float ry = (float) (bx * Math.sin(rot) + by * Math.cos(rot));
                    c.drawLine(px, py, px + rx * len, py + ry * len, p);
                }
                break;
            }
            case PERF: {
                c.drawLine(cx - h * 0.6f, cy + h * 0.8f, cx - h * 0.6f, cy + h * 0.1f, p);
                c.drawLine(cx, cy + h * 0.8f, cx, cy - h * 0.35f, p);
                c.drawLine(cx + h * 0.6f, cy + h * 0.8f, cx + h * 0.6f, cy - h * 0.85f, p);
                break;
            }
            case GEAR: {
                c.drawCircle(cx, cy, h * 0.38f, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45.0);
                    float ca = (float) Math.cos(a);
                    float sa = (float) Math.sin(a);
                    c.drawLine(cx + ca * h * 0.66f, cy + sa * h * 0.66f, cx + ca * h * 0.95f, cy + sa * h * 0.95f, p);
                }
                break;
            }
            case TIMER: {
                c.drawCircle(cx, cy + h * 0.12f, h * 0.72f, p);
                c.drawLine(cx - h * 0.22f, cy - h * 0.8f, cx + h * 0.22f, cy - h * 0.8f, p);
                c.drawLine(cx, cy + h * 0.12f, cx, cy - h * 0.38f, p);
                c.drawLine(cx, cy + h * 0.12f, cx + h * 0.32f, cy + h * 0.3f, p);
                break;
            }
            case LOCK: {
                RectF body = new RectF(cx - h * 0.62f, cy - h * 0.05f, cx + h * 0.62f, cy + h * 0.85f);
                c.drawRoundRect(body, h * 0.15f, h * 0.15f, p);
                RectF arc = new RectF(cx - h * 0.38f, cy - h * 0.85f, cx + h * 0.38f, cy - h * 0.1f);
                c.drawArc(arc, 180f, 180f, false, p);
                c.drawLine(cx - h * 0.38f, cy - h * 0.475f, cx - h * 0.38f, cy - h * 0.05f, p);
                c.drawLine(cx + h * 0.38f, cy - h * 0.475f, cx + h * 0.38f, cy - h * 0.05f, p);
                dot(c, cx, cy + h * 0.4f, h * 0.09f, p);
                break;
            }
            case DND: {
                c.drawCircle(cx, cy, h * 0.85f, p);
                c.drawLine(cx - h * 0.6f, cy + h * 0.6f, cx + h * 0.6f, cy - h * 0.6f, p);
                break;
            }
            case MONITOR: {
                RectF scr = new RectF(cx - h, cy - h * 0.72f, cx + h, cy + h * 0.45f);
                c.drawRoundRect(scr, h * 0.12f, h * 0.12f, p);
                c.drawLine(cx, cy + h * 0.45f, cx, cy + h * 0.85f, p);
                c.drawLine(cx - h * 0.4f, cy + h * 0.85f, cx + h * 0.4f, cy + h * 0.85f, p);
                path.moveTo(cx - h * 0.7f, cy - h * 0.1f);
                path.lineTo(cx - h * 0.3f, cy - h * 0.1f);
                path.lineTo(cx - h * 0.1f, cy - h * 0.45f);
                path.lineTo(cx + h * 0.15f, cy + h * 0.2f);
                path.lineTo(cx + h * 0.35f, cy - h * 0.1f);
                path.lineTo(cx + h * 0.7f, cy - h * 0.1f);
                c.drawPath(path, p);
                break;
            }
            case VOLUME: {
                path.moveTo(cx - h * 0.9f, cy - h * 0.3f);
                path.lineTo(cx - h * 0.5f, cy - h * 0.3f);
                path.lineTo(cx - h * 0.05f, cy - h * 0.75f);
                path.lineTo(cx - h * 0.05f, cy + h * 0.75f);
                path.lineTo(cx - h * 0.5f, cy + h * 0.3f);
                path.lineTo(cx - h * 0.9f, cy + h * 0.3f);
                path.close();
                c.drawPath(path, p);
                c.drawArc(new RectF(cx - h * 0.3f, cy - h * 0.45f, cx + h * 0.4f, cy + h * 0.45f), -45f, 90f, false, p);
                c.drawArc(new RectF(cx - h * 0.3f, cy - h * 0.8f, cx + h * 0.8f, cy + h * 0.8f), -45f, 90f, false, p);
                break;
            }
            case SUN: {
                c.drawCircle(cx, cy, h * 0.4f, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45.0);
                    float ca = (float) Math.cos(a);
                    float sa = (float) Math.sin(a);
                    c.drawLine(cx + ca * h * 0.65f, cy + sa * h * 0.65f, cx + ca * h * 0.95f, cy + sa * h * 0.95f, p);
                }
                break;
            }
            case SCREEN: {
                RectF ph = new RectF(cx - h * 0.55f, cy - h * 0.95f, cx + h * 0.55f, cy + h * 0.95f);
                c.drawRoundRect(ph, h * 0.18f, h * 0.18f, p);
                dot(c, cx, cy + h * 0.7f, h * 0.07f, p);
                c.drawLine(cx - h * 0.25f, cy - h * 0.3f, cx + h * 0.25f, cy - h * 0.3f, p);
                c.drawLine(cx - h * 0.25f, cy, cx + h * 0.25f, cy, p);
                break;
            }
            case TUNE: {
                float[] xs = {-0.6f, 0f, 0.6f};
                float[] ks = {-0.2f, 0.35f, -0.45f};
                for (int i = 0; i < 3; i++) {
                    c.drawLine(cx + h * xs[i], cy - h * 0.8f, cx + h * xs[i], cy + h * 0.8f, p);
                    c.drawCircle(cx + h * xs[i], cy + h * ks[i], h * 0.2f, p);
                }
                break;
            }
            case CLOSE: {
                c.drawLine(cx - h * 0.6f, cy - h * 0.6f, cx + h * 0.6f, cy + h * 0.6f, p);
                c.drawLine(cx + h * 0.6f, cy - h * 0.6f, cx - h * 0.6f, cy + h * 0.6f, p);
                break;
            }
            case BACK: {
                path.moveTo(cx + h * 0.3f, cy - h * 0.7f);
                path.lineTo(cx - h * 0.4f, cy);
                path.lineTo(cx + h * 0.3f, cy + h * 0.7f);
                c.drawPath(path, p);
                break;
            }
            case CHECK: {
                path.moveTo(cx - h * 0.7f, cy);
                path.lineTo(cx - h * 0.2f, cy + h * 0.5f);
                path.lineTo(cx + h * 0.7f, cy - h * 0.5f);
                c.drawPath(path, p);
                break;
            }
            case EYE_OFF: {
                c.drawArc(new RectF(cx - h, cy - h * 0.6f, cx + h, cy + h * 0.6f), 200f, 140f, false, p);
                c.drawArc(new RectF(cx - h, cy - h * 0.6f, cx + h, cy + h * 0.6f), 20f, 140f, false, p);
                c.drawLine(cx - h * 0.7f, cy + h * 0.7f, cx + h * 0.7f, cy - h * 0.7f, p);
                break;
            }
            case CROSSHAIR: {
                c.drawCircle(cx, cy, h * 0.55f, p);
                c.drawLine(cx, cy - h * 0.2f, cx, cy - h, p);
                c.drawLine(cx, cy + h * 0.2f, cx, cy + h, p);
                c.drawLine(cx - h * 0.2f, cy, cx - h, cy, p);
                c.drawLine(cx + h * 0.2f, cy, cx + h, cy, p);
                dot(c, cx, cy, h * 0.08f, p);
                break;
            }
            case EYE: {
                RectF eye = new RectF(cx - h, cy - h * 0.65f, cx + h, cy + h * 0.65f);
                c.drawArc(eye, 200f, 140f, false, p);
                c.drawArc(eye, 20f, 140f, false, p);
                c.drawCircle(cx, cy, h * 0.3f, p);
                break;
            }
            case KEYMAP: {
                path.moveTo(cx - h * 0.5f, cy - h * 0.8f);
                path.lineTo(cx - h * 0.5f, cy + h * 0.5f);
                path.lineTo(cx - h * 0.15f, cy + h * 0.15f);
                path.lineTo(cx + h * 0.15f, cy + h * 0.8f);
                path.lineTo(cx + h * 0.35f, cy + h * 0.7f);
                path.lineTo(cx + h * 0.05f, cy + h * 0.1f);
                path.lineTo(cx + h * 0.5f, cy + h * 0.1f);
                path.close();
                c.drawPath(path, p);
                break;
            }
            case KEYBOARD: {
                RectF kb = new RectF(cx - h, cy - h * 0.6f, cx + h, cy + h * 0.6f);
                c.drawRoundRect(kb, h * 0.2f, h * 0.2f, p);
                for (int i = 0; i < 3; i++) {
                    dot(c, cx - h * 0.5f + i * h * 0.5f, cy - h * 0.25f, h * 0.07f, p);
                    dot(c, cx - h * 0.5f + i * h * 0.5f, cy + h * 0.02f, h * 0.07f, p);
                }
                c.drawLine(cx - h * 0.5f, cy + h * 0.33f, cx + h * 0.5f, cy + h * 0.33f, p);
                break;
            }
            case TAP: {
                dot(c, cx, cy, h * 0.22f, p);
                c.drawCircle(cx, cy, h * 0.55f, p);
                c.drawArc(new RectF(cx - h * 0.95f, cy - h * 0.95f, cx + h * 0.95f, cy + h * 0.95f), -40f, 80f, false, p);
                c.drawArc(new RectF(cx - h * 0.95f, cy - h * 0.95f, cx + h * 0.95f, cy + h * 0.95f), 140f, 80f, false, p);
                break;
            }
            case ACCOUNT: {
                c.drawCircle(cx, cy - h * 0.38f, h * 0.34f, p);
                c.drawArc(new RectF(cx - h * 0.8f, cy + h * 0.12f, cx + h * 0.8f, cy + h * 1.4f), 180f, 180f, false, p);
                c.drawLine(cx - h * 0.8f, cy + h * 0.76f, cx + h * 0.8f, cy + h * 0.76f, p);
                break;
            }
            default:
                break;
        }
    }
}
