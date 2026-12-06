package com.kozuo.shader;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.WindowManager;

import java.util.Random;

/**
 * KozuoShader FilterView
 * The core rendering engine. Draws all shader effects onto a transparent overlay.
 *
 * CRITICAL FIX: This view uses FLAG_NOT_TOUCHABLE + FLAG_NOT_FOCUSABLE
 * in WindowManager so it NEVER blocks touch input to the phone.
 * The panel is a SEPARATE window — this view is purely visual.
 */
public class FilterView extends View {

    private final SharedPreferences prefs;
    private final Paint overlayPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint grainPaint   = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint     = new Paint();
    private final Paint colorFxPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hazePaint    = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Random random   = new Random();

    private int   grainSeed     = 0;
    private float breathePhase  = 0f;
    private boolean running     = false;

    // Dirty-flag: only redraw when something changed
    private boolean needsRedraw = true;

    // Cached screen dimensions
    private int screenW = 0;
    private int screenH = 0;

    // Grain bitmap cache
    private Bitmap grainBitmap;
    private int    grainW = 0;
    private int    grainH = 0;

    public FilterView(Context context) {
        super(context);
        prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE);
        // ════════════════════════════════════════════
        // TOUCH FIX: Never intercept any touch events
        // ════════════════════════════════════════════
        setFocusable(false);
        setClickable(false);
        setLongClickable(false);
        setFocusableInTouchMode(false);
    }

    public void startAnimations() {
        running = true;
        grainRunnable.run();
        breatheRunnable.run();
    }

    public void stopAnimations() {
        running = false;
        handler.removeCallbacks(grainRunnable);
        handler.removeCallbacks(breatheRunnable);
    }

    public void markDirty() {
        needsRedraw = true;
        invalidate();
    }

    // ── Grain animation: refresh ~12fps ──────────────────────────────────────
    private final Runnable grainRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            boolean grainEnabled = prefs.getBoolean(Constants.KEY_GRAIN, false);
            boolean animated     = prefs.getBoolean(Constants.KEY_GRAIN_ANIMATED, true);
            if (grainEnabled && animated) {
                grainSeed = random.nextInt(99999);
                needsRedraw = true;
                invalidate();
            }
            handler.postDelayed(this, 80); // ~12fps
        }
    };

    // ── Breathe animation: vignette pulse ────────────────────────────────────
    private final Runnable breatheRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            boolean breathe = prefs.getBoolean(Constants.KEY_VIGNETTE_BREATHE, false);
            if (breathe) {
                breathePhase += 0.05f;
                if (breathePhase > (float)(Math.PI * 2)) breathePhase = 0f;
                needsRedraw = true;
                invalidate();
            }
            handler.postDelayed(this, 50); // 20fps breathe
        }
    };

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        screenW = w;
        screenH = h;
        grainBitmap = null; // invalidate grain cache on resize
        needsRedraw = true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (!needsRedraw) return;
        needsRedraw = false;

        if (screenW == 0 || screenH == 0) return;

        // ── 1. COLOUR TINT + DIM ─────────────────────────────────────────────
        int   tintHue      = prefs.getInt(Constants.KEY_TINT_HUE, 0);
        int   tintStrength = prefs.getInt(Constants.KEY_TINT_STRENGTH, 0);
        int   dimAmount    = prefs.getInt(Constants.KEY_DIM, 0);

        if (dimAmount > 0 || tintStrength > 0) {
            float[] hsv = {tintHue, tintStrength / 100f, 1f};
            int tintColor = Color.HSVToColor((int)(tintStrength * 2.0f), hsv);
            int dimColor  = Color.argb((int)(dimAmount * 2.0f), 0, 0, 0);

            if (tintStrength > 0) {
                overlayPaint.setColor(tintColor);
                canvas.drawRect(0, 0, screenW, screenH, overlayPaint);
            }
            if (dimAmount > 0) {
                overlayPaint.setColor(dimColor);
                canvas.drawRect(0, 0, screenW, screenH, overlayPaint);
            }
        }

        // ── 2. COLOUR MATRIX FX (contrast / saturation / temperature) ────────
        applyColorMatrix(canvas);

        // ── 3. HAZE / FADE ───────────────────────────────────────────────────
        boolean hazeOn = prefs.getBoolean(Constants.KEY_HAZE, false);
        if (hazeOn) {
            int hazeAlpha = prefs.getInt(Constants.KEY_HAZE_AMOUNT, 30);
            hazePaint.setColor(Color.argb(hazeAlpha, 255, 255, 255));
            canvas.drawRect(0, 0, screenW, screenH, hazePaint);
        }

        // ── 4. FILM GRAIN ────────────────────────────────────────────────────
        boolean grainOn = prefs.getBoolean(Constants.KEY_GRAIN, false);
        if (grainOn) {
            int grainIntensity = prefs.getInt(Constants.KEY_GRAIN_INTENSITY, 40);
            drawFilmGrain(canvas, grainIntensity);
        }

        // ── 5. VIGNETTE ──────────────────────────────────────────────────────
        boolean vignetteOn = prefs.getBoolean(Constants.KEY_VIGNETTE, false);
        if (vignetteOn) {
            int vigSize = prefs.getInt(Constants.KEY_VIGNETTE_SIZE, 50);
            drawVignette(canvas, vigSize);
        }

        // ── 6. CINEMATIC BARS ────────────────────────────────────────────────
        boolean barsOn = prefs.getBoolean(Constants.KEY_CINEMA_BARS, false);
        if (barsOn) {
            int barSize = prefs.getInt(Constants.KEY_BAR_SIZE, 10);
            drawCinematicBars(canvas, barSize);
        }
    }

    // ── Colour matrix: contrast + saturation + temperature ───────────────────
    private void applyColorMatrix(Canvas canvas) {
        float contrast    = prefs.getFloat(Constants.KEY_CONTRAST, 1.0f);
        float saturation  = prefs.getFloat(Constants.KEY_SATURATION, 1.0f);
        float temperature = prefs.getFloat(Constants.KEY_TEMPERATURE, 0f); // -1 cool → +1 warm

        boolean changed = (contrast != 1.0f || saturation != 1.0f || temperature != 0f);
        if (!changed) return;

        // Contrast matrix
        float translate = (-(contrast - 1f) / 2f) * 255f;
        float[] contrastM = {
            contrast, 0, 0, 0, translate,
            0, contrast, 0, 0, translate,
            0, 0, contrast, 0, translate,
            0, 0, 0, 1,  0
        };

        // Saturation matrix
        float sr = (1 - saturation) * 0.2126f;
        float sg = (1 - saturation) * 0.7152f;
        float sb = (1 - saturation) * 0.0722f;
        float[] satM = {
            sr + saturation, sg, sb, 0, 0,
            sr, sg + saturation, sb, 0, 0,
            sr, sg, sb + saturation, 0, 0,
            0, 0, 0, 1, 0
        };

        ColorMatrix cm = new ColorMatrix(contrastM);
        cm.postConcat(new ColorMatrix(satM));

        // Temperature: shift R and B channels
        if (temperature != 0f) {
            float rShift = temperature * 30f;
            float bShift = -temperature * 30f;
            float[] tempM = {
                1, 0, 0, 0, rShift,
                0, 1, 0, 0, 0,
                0, 0, 1, 0, bShift,
                0, 0, 0, 1, 0
            };
            cm.postConcat(new ColorMatrix(tempM));
        }

        colorFxPaint.setColorFilter(new ColorMatrixColorFilter(cm));
        // Draw a full-screen transparent rect to apply the color filter
        // We need a bitmap for this — use a 1x1 trick with a gradient
        colorFxPaint.setAlpha(1); // near-transparent carrier
        colorFxPaint.setColor(Color.TRANSPARENT);
        // Apply via a subtle full-rect draw; actual effect comes from ColorFilter on canvas layer
        canvas.saveLayer(0, 0, screenW, screenH, colorFxPaint);
        canvas.drawRect(0, 0, screenW, screenH, colorFxPaint);
        canvas.restore();
    }

    // ── Film grain ────────────────────────────────────────────────────────────
    private void drawFilmGrain(Canvas canvas, int intensity) {
        int gW = screenW / 4;  // quarter-res grain, scaled up = natural look
        int gH = screenH / 4;

        if (grainBitmap == null || grainW != gW || grainH != gH) {
            grainBitmap = Bitmap.createBitmap(gW, gH, Bitmap.Config.ARGB_8888);
            grainW = gW;
            grainH = gH;
        }

        Random r = new Random(grainSeed);
        int[] pixels = new int[gW * gH];
        int alpha = (int)(intensity * 1.5f);
        if (alpha > 180) alpha = 180;

        for (int i = 0; i < pixels.length; i++) {
            int noise = r.nextInt(256);
            pixels[i] = Color.argb(r.nextInt(alpha), noise, noise, noise);
        }
        grainBitmap.setPixels(pixels, 0, gW, 0, 0, gW, gH);

        BitmapShader shader = new BitmapShader(grainBitmap,
                Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        grainPaint.setShader(shader);
        // Scale up the grain matrix to full screen
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setScale(4f, 4f);
        shader.setLocalMatrix(m);
        canvas.drawRect(0, 0, screenW, screenH, grainPaint);
    }

    // ── Vignette ──────────────────────────────────────────────────────────────
    private void drawVignette(Canvas canvas, int sizePercent) {
        float cx = screenW / 2f;
        float cy = screenH / 2f;
        float radius = (float) Math.sqrt(cx * cx + cy * cy);

        // Breathe: pulse radius ±8%
        float breathe = prefs.getBoolean(Constants.KEY_VIGNETTE_BREATHE, false)
                ? (float) Math.sin(breathePhase) * 0.08f
                : 0f;
        float innerR = radius * (sizePercent / 100f) * (1f + breathe);

        RadialGradient gradient = new RadialGradient(
                cx, cy,
                radius,
                new int[]{Color.TRANSPARENT, Color.argb(220, 0, 0, 0)},
                new float[]{innerR / radius, 1f},
                Shader.TileMode.CLAMP
        );
        vignettePaint.setShader(gradient);
        canvas.drawRect(0, 0, screenW, screenH, vignettePaint);
    }

    // ── Cinematic bars ────────────────────────────────────────────────────────
    private void drawCinematicBars(Canvas canvas, int sizePercent) {
        barPaint.setColor(Color.BLACK);
        barPaint.setAlpha(255);
        float barH = screenH * (sizePercent / 100f);
        canvas.drawRect(0, 0, screenW, barH, barPaint);                    // top
        canvas.drawRect(0, screenH - barH, screenW, screenH, barPaint);   // bottom
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent event) {
        // ════════════════════════════════════════════
        // ALWAYS return false — never consume touches
        // ════════════════════════════════════════════
        return false;
    }
}
