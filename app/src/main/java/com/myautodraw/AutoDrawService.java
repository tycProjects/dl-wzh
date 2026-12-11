package com.myautodraw;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * MyAutoDraw - Noel edition.
 *
 * Engine ve:
 *  - Net ve duoc gop bang loi C++ (XmasCore): cac o lien ke thanh duong lien, chi giu diem
 *    dau/cuoi cua moi doan thang => it diem hon rat nhieu.
 *  - Nhieu net duoc gui trong MOT lan dispatchGesture (moi net co startTime rieng) va doi
 *    onCompleted truoc khi gui lan tiep => khong bi huy net, khong don ung hang doi cu chi.
 */
public class AutoDrawService extends AccessibilityService {
    private static final String CONFIG_FILE_NAME = "autodraw_config.txt";
    private static final int STATE_STOPPED = 0;
    private static final int STATE_DRAWING = 1;
    private static final int STATE_PAUSED = 2;

    // NOEL palette
    private static final int C_ACCENT = 0xFFFFD166;   // vang
    private static final int C_GREEN = 0xFF1FA35B;    // xanh thong
    private static final int C_GREEN_L = 0xFF3BD98B;
    private static final int C_AMBER = 0xFFFFD166;
    private static final int C_RED = 0xFFE8283A;
    private static final int C_RED_L = 0xFFFF4B58;
    private static final int C_SNOW = 0xFFF8FBFF;

    private static final int MAX_PTS_PER_STROKE = 48;

    public static AutoDrawService instance;

    private WindowManager wm;
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread gestureThread;
    private Handler gestureHandler;
    private float density = 3f;
    private int screenW = 1080;
    private int screenH = 1920;

    // --- views
    private LinearLayout menuView;
    private LinearLayout setupView;
    private LinearLayout minimizedView;
    private LinearLayout frameContainer;
    private LinearLayout crosshairLayout;
    private TextView frameHandle;
    private DrawingFrame frameView;
    private View crossView;
    private TextView txtCrosshairLabel;

    private WindowManager.LayoutParams paramsMenu;
    private WindowManager.LayoutParams paramsIcon;
    private WindowManager.LayoutParams paramsFrame;
    private WindowManager.LayoutParams paramsCrosshair;

    private View colorPreviewBox;
    private LinearLayout layoutColorDetail;
    private TextView txtColorDetail;
    private TextView txtIndex;
    private TextView txtDetail;
    private TextView txtAlphaInfo;
    private TextView txtDelayInfo;
    private TextView txtSizeInfo;
    private SeekBar seekSize;
    private GradientProgressView progressBar;
    private TextView btnStart;
    private TextView btnPause;
    private TextView btnResume;
    private TextView btnStop;
    private TextView mBtnPlay;
    private TextView mBtnPause;
    private TextView mBtnStop;
    private TextView rowH;
    private TextView rowS;
    private TextView rowV;
    private TextView rowBtn;

    // --- state / settings
    private int menuX = -1;
    private int menuY = -1;
    private int frameX = -1;
    private int frameY = -1;
    private int targetX = 300;
    private int targetY = 500;
    private boolean isMinimized = true;
    private volatile int drawState = STATE_STOPPED;
    private volatile int runId = 0;
    private volatile boolean switching = false;
    private boolean colorSynced = false;

    private int[] colorKeys = new int[0];
    // ke hoach net cua lop mau hien tai (xem XmasCore.buildStrokes)
    private volatile int[] plan = new int[]{0};
    private volatile int[] strokeOff = new int[0];
    private volatile int[] cellPrefix = new int[]{0};
    private volatile int strokeCount = 0;
    private volatile int currentColorIndex = 0;
    private volatile int currentStrokeIndex = 0;
    private long lastUi = 0;

    private int frameWidth = 0;
    private int frameHeight = 0;
    private int drawSpeed = 20;
    private int imageAlpha = 100;
    private final int autoDelaySMs = 150;

    private ColorSlider sliderH = new ColorSlider(360f);
    private ColorSlider sliderS = new ColorSlider(100f);
    private ColorSlider sliderV = new ColorSlider(100f);
    private Point gamePanelBtnPoint = null;
    private int calibratingMode = -1;
    private int calibrationStep = 0;

    // ================================================================ helpers

    private int dp(float v) {
        return Math.round(v * density);
    }

    private int overlayType() {
        // Overlay cua AccessibilityService khong can cap quyen "hien tren ung dung khac"
        return Build.VERSION.SDK_INT >= 22 ? 2032 : 2002;
    }

    private WindowManager.LayoutParams newParams(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, overlayType(), 8, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        return p;
    }

    private void toast(String s) {
        Toast.makeText(getApplicationContext(), s, Toast.LENGTH_SHORT).show();
    }

    private GradientDrawable roundRect(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    /** The con: nen toi + vien vang mo. */
    private GradientDrawable card(int fill, float radiusDp) {
        GradientDrawable g = roundRect(fill, radiusDp);
        g.setStroke(Math.max(1, dp(1)), 0x55FFD166);
        return g;
    }

    /** Nut Noel: gradient doc + bong sang tren + vien sang. Nhan xuong => toi di. */
    private Drawable btnBg(int c1, int c2, float r) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, btnLayer(c1, c2, r, true));
        s.addState(new int[]{}, btnLayer(c1, c2, r, false));
        return s;
    }

    private Drawable btnLayer(int c1, int c2, float r, boolean pressed) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c1, c2});
        base.setCornerRadius(dp(r));
        base.setStroke(Math.max(1, dp(1)), pressed ? 0x66FFF4C2 : 0xAAFFF4C2);
        if (pressed) base.setColorFilter(0x55000000, PorterDuff.Mode.SRC_ATOP);
        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{pressed ? 0x22FFFFFF : 0x55FFFFFF, 0x12FFFFFF, 0x00FFFFFF});
        gloss.setCornerRadius(dp(r));
        return new LayerDrawable(new Drawable[]{base, gloss});
    }

    private TextView label(String text, int color, float sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(sp);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private TextView btn(String text, int c1, int c2, int textColor, float sp) {
        TextView t = label(text, textColor, sp, true);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setBackground(btnBg(c1, c2, 12));
        t.setPadding(dp(6), 0, dp(6), 0);
        return t;
    }

    /** Nut nho kieu kinh (—, X, +, -). */
    private TextView iconBtn(String text, int color, float sp) {
        TextView t = label(text, color, sp, true);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setBackground(btnBg(0x44F8FBFF, 0x18F8FBFF, 12));
        return t;
    }

    private LinearLayout.LayoutParams lp(int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private void styleSeek(SeekBar s) {
        try {
            s.setProgressDrawable(getResources().getDrawable(R.drawable.seek_xmas));
            s.setThumb(getResources().getDrawable(R.drawable.seek_thumb));
            s.setPadding(dp(13), dp(2), dp(13), dp(2));
        } catch (Exception ignored) {
        }
    }

    private void clampPositions() {
        int maxX = Math.max(0, screenW - dp(48));
        int maxY = Math.max(0, screenH - dp(48));
        menuX = Math.max(0, Math.min(menuX, maxX));
        menuY = Math.max(0, Math.min(menuY, maxY));
        frameX = Math.max(0, Math.min(frameX, maxX));
        frameY = Math.max(0, Math.min(frameY, maxY));
    }

    private int computeFrameHeight() {
        Bitmap b = DrawData.preview;
        if (b != null && b.getWidth() > 0) {
            // chia so thuc (chia nguyen => frameHeight = 0 => khung khong hien anh)
            return Math.max(dp(20), Math.round(frameWidth * ((float) b.getHeight() / (float) b.getWidth())));
        }
        return frameWidth;
    }

    // ============================================================ custom views

    /** Nen bo goc: anh (center-crop) + lop phu toi de chu de doc. Khong co kich thuoc co san. */
    private class PanelBg extends Drawable {
        private final Paint pBmp = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pScrim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Bitmap bmp;
        private final BitmapShader shader;
        private final float radius;

        PanelBg(Bitmap b, float radiusPx, int scrim, int stroke) {
            bmp = b;
            radius = radiusPx;
            pScrim.setColor(scrim);
            pStroke.setStyle(Paint.Style.STROKE);
            pStroke.setStrokeWidth(Math.max(1.5f, density * 1.3f));
            pStroke.setColor(stroke);
            if (b != null) {
                shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                pBmp.setShader(shader);
            } else {
                shader = null;
            }
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            rect.set(bounds);
            float inset = pStroke.getStrokeWidth() / 2f;
            rect.inset(inset, inset);
            if (shader != null && bmp != null && bounds.width() > 0 && bounds.height() > 0) {
                float s = Math.max(bounds.width() / (float) bmp.getWidth(), bounds.height() / (float) bmp.getHeight());
                Matrix m = new Matrix();
                m.setScale(s, s);
                m.postTranslate((bounds.width() - bmp.getWidth() * s) / 2f, (bounds.height() - bmp.getHeight() * s) / 2f);
                shader.setLocalMatrix(m);
            }
        }

        @Override
        public void draw(Canvas c) {
            if (shader != null) c.drawRoundRect(rect, radius, radius, pBmp);
            c.drawRoundRect(rect, radius, radius, pScrim);
            if (pStroke.getColor() != 0) c.drawRoundRect(rect, radius, radius, pStroke);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private Bitmap decodeRes(int resId, int sample) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            return BitmapFactory.decodeResource(getResources(), resId, o);
        } catch (Throwable t) {
            return null;
        }
    }

    private class CrossView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        CrossView(Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(cx, cy);
            float gap = r * 0.25f;
            p.setColor(C_RED_L);
            p.setStrokeWidth(Math.max(2f, density * 1.5f));
            canvas.drawLine(cx, 0, cx, cy - gap, p);
            canvas.drawLine(cx, cy + gap, cx, getHeight(), p);
            canvas.drawLine(0, cy, cx - gap, cy, p);
            canvas.drawLine(getWidth(), cy, cx + gap, cy, p);
            p.setColor(C_ACCENT);
            p.setStrokeWidth(Math.max(2f, density));
            canvas.drawCircle(cx, cy, r * 0.6f, p);
            p.setColor(C_SNOW);
            p.setStrokeWidth(Math.max(3f, density * 2f));
            canvas.drawPoint(cx, cy, p);
        }
    }

    private class DrawingFrame extends View {
        Bitmap ghost;
        final Paint borderW = new Paint();
        final Paint borderR = new Paint();
        final Paint cross = new Paint();
        final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Rect dst = new Rect();

        DrawingFrame(Context c) {
            super(c);
            float sw = Math.max(2f, density * 1.5f);
            borderW.setStyle(Paint.Style.STROKE);
            borderW.setColor(C_SNOW);
            borderW.setStrokeWidth(sw);
            borderR.setStyle(Paint.Style.STROKE);
            borderR.setColor(C_RED);
            borderR.setStrokeWidth(sw);
            borderR.setPathEffect(new DashPathEffect(new float[]{density * 8, density * 8}, 0));
            cross.setStyle(Paint.Style.STROKE);
            cross.setColor(0x88FFD166);
            cross.setStrokeWidth(Math.max(1f, density * 0.8f));
            img.setFilterBitmap(true);
            img.setDither(true);
            img.setAlpha(imageAlpha);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (ghost != null && !ghost.isRecycled() && img.getAlpha() > 0) {
                dst.set(0, 0, getWidth(), getHeight());
                canvas.drawBitmap(ghost, null, dst, img);
            }
            float h = borderW.getStrokeWidth() / 2f;
            canvas.drawRect(h, h, getWidth() - h, getHeight() - h, borderW);
            canvas.drawRect(h, h, getWidth() - h, getHeight() - h, borderR);
            canvas.drawLine(getWidth() / 2f, 0, getWidth() / 2f, getHeight(), cross);
            canvas.drawLine(0, getHeight() / 2f, getWidth(), getHeight() / 2f, cross);
        }

        void setGhost(Bitmap b) {
            ghost = b;
            invalidate();
        }

        void setOpacity(int a) {
            img.setAlpha(Math.max(0, Math.min(255, a)));
            invalidate();
        }
    }

    private class ColorSlider {
        int sx, sy, ex, ey;
        boolean isSet = false;
        final float max;

        ColorSlider(float max) {
            this.max = max;
        }

        void fromString(String s) {
            String[] a = s.split(",");
            sx = Integer.parseInt(a[0].trim());
            sy = Integer.parseInt(a[1].trim());
            ex = Integer.parseInt(a[2].trim());
            ey = Integer.parseInt(a[3].trim());
            isSet = true;
        }

        Point getPoint(float v) {
            float f = Math.max(0f, Math.min(max, v)) / max;
            return new Point((int) (sx + (ex - sx) * f), (int) (sy + (ey - sy) * f));
        }

        void setStart(int x, int y) {
            sx = x;
            sy = y;
        }

        void setEnd(int x, int y) {
            ex = x;
            ey = y;
            isSet = true;
        }

        @Override
        public String toString() {
            return sx + "," + sy + "," + ex + "," + ey;
        }
    }

    // =============================================================== dragging

    private interface Mover {
        void moved(int x, int y);
    }

    /** Keo `handle` de di chuyen cua so `target`. Cham nhanh (khong keo) => performClick. */
    private void makeDraggable(final View handle, final View target, final WindowManager.LayoutParams p, final Mover mover) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            int startX, startY;
            float downX, downY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = p.x;
                        startY = p.y;
                        downX = e.getRawX();
                        downY = e.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = e.getRawX() - downX;
                        float dy = e.getRawY() - downY;
                        if (!moved && Math.abs(dx) < dp(6) && Math.abs(dy) < dp(6)) return true;
                        moved = true;
                        p.x = Math.max(0, Math.min(screenW - dp(40), startX + (int) dx));
                        p.y = Math.max(0, Math.min(screenH - dp(40), startY + (int) dy));
                        if (target.getParent() != null) {
                            try {
                                wm.updateViewLayout(target, p);
                            } catch (Exception ignored) {
                            }
                        }
                        if (mover != null) mover.moved(p.x, p.y);
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            handle.performClick();
                        } else {
                            saveConfigFile();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        return true;
                    default:
                        return false;
                }
            }
        });
    }

    private final Mover menuMover = new Mover() {
        @Override
        public void moved(int x, int y) {
            menuX = x;
            menuY = y;
        }
    };

    // ================================================================ UI build

    private void initFrame() {
        paramsFrame = newParams(frameWidth, WindowManager.LayoutParams.WRAP_CONTENT);
        paramsFrame.x = frameX;
        paramsFrame.y = frameY;
        frameContainer = new LinearLayout(this);
        frameContainer.setOrientation(LinearLayout.VERTICAL);

        frameHandle = label("🎄 Giữ & kéo để di chuyển khung 🎄", C_SNOW, 10, true);
        frameHandle.setGravity(Gravity.CENTER);
        GradientDrawable hb = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xEE0B6B3A, 0xEE1FA35B, 0xEE0B6B3A});
        float rr = dp(8);
        hb.setCornerRadii(new float[]{rr, rr, rr, rr, 0, 0, 0, 0});
        hb.setStroke(Math.max(1, dp(1)), 0xAAFFD166);
        frameHandle.setBackground(hb);
        frameHandle.setPadding(0, dp(5), 0, dp(5));
        makeDraggable(frameHandle, frameContainer, paramsFrame, new Mover() {
            @Override
            public void moved(int x, int y) {
                frameX = x;
                frameY = y;
            }
        });
        frameContainer.addView(frameHandle, new LinearLayout.LayoutParams(-1, -2));

        frameView = new DrawingFrame(this);
        frameContainer.addView(frameView, new LinearLayout.LayoutParams(-1, frameHeight));
        if (DrawData.preview != null) frameView.setGhost(DrawData.preview);
    }

    private void initIconUI() {
        paramsIcon = newParams(-2, -2);
        minimizedView = new LinearLayout(this);
        minimizedView.setOrientation(LinearLayout.VERTICAL);
        minimizedView.setGravity(Gravity.CENTER_HORIZONTAL);

        XmasLogoView icon = new XmasLogoView(this);
        icon.setAnimated(false); // overlay: khong ve lien tuc de khong ton CPU khi dang ve
        Bitmap ib = decodeRes(R.drawable.ic_menu_edit, 2);
        if (ib != null) icon.setBitmap(ib);
        minimizedView.addView(icon, lp(dp(60), dp(60), 0, 0, 0, 0, 4));
        makeDraggable(icon, minimizedView, paramsIcon, menuMover);
        icon.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu();
            }
        });

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackground(card(0xE606140E, 22));
        row.setPadding(dp(6), dp(4), dp(6), dp(4));
        mBtnPlay = label("▶", C_GREEN_L, 18, true);
        mBtnPause = label("⏸", C_AMBER, 18, true);
        mBtnStop = label("⏹", C_RED_L, 18, true);
        TextView[] bs = {mBtnPlay, mBtnPause, mBtnStop};
        for (TextView t : bs) {
            t.setGravity(Gravity.CENTER);
            t.setClickable(true);
            row.addView(t, lp(dp(40), dp(40), 0, 1, 0, 1, 0));
        }
        minimizedView.addView(row, new LinearLayout.LayoutParams(-2, -2));

        mBtnPlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (drawState == STATE_PAUSED) doResume();
                else startDrawing();
            }
        });
        mBtnPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (drawState == STATE_PAUSED) doResume();
                else doPause();
            }
        });
        mBtnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                forceStop();
            }
        });
        fastTap(mBtnPlay);
        fastTap(mBtnPause);
        fastTap(mBtnStop);
        updateButtonState();
    }

    private void initMenuUI() {
        int menuW = Math.min(dp(304), screenW - dp(20));
        paramsMenu = newParams(menuW, -2);
        paramsMenu.x = menuX;
        paramsMenu.y = menuY;

        menuView = new LinearLayout(this);
        menuView.setOrientation(LinearLayout.VERTICAL);
        menuView.setBackground(new PanelBg(decodeRes(R.drawable.menu_bg, 2), dp(20), 0xD0061410, 0x99FFD166));
        menuView.setPadding(dp(12), 0, dp(12), dp(12));

        // ---- day den (keo de di chuyen)
        LightsView lights = new LightsView(this);
        lights.setAnimated(false);
        menuView.addView(lights, new LinearLayout.LayoutParams(-1, dp(34)));
        makeDraggable(lights, menuView, paramsMenu, menuMover);

        // ---- header (keo de di chuyen)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        XmasLogoView logo = new XmasLogoView(this);
        logo.setAnimated(false);
        header.addView(logo, lp(dp(42), dp(42), 0, 0, 0, 8, 0));
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        TextView title = label("MYAUTODRAW", C_ACCENT, 14, true);
        title.setShadowLayer(8, 0, 0, C_RED);
        TextView sub = label("🎄 Merry Christmas · @alzm091", 0xCCF8FBFF, 10, false);
        titleBox.addView(title);
        titleBox.addView(sub);
        TextView bMin = iconBtn("—", C_AMBER, 18);
        TextView bClose = iconBtn("✕", C_RED_L, 16);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1f));
        header.addView(bMin, lp(dp(38), dp(38), 0, 0, 0, 6, 0));
        header.addView(bClose, new LinearLayout.LayoutParams(dp(38), dp(38)));
        menuView.addView(header, new LinearLayout.LayoutParams(-1, -2));
        makeDraggable(header, menuView, paramsMenu, menuMover);

        // ---- mau hien tai
        LinearLayout colorRow = new LinearLayout(this);
        colorRow.setOrientation(LinearLayout.HORIZONTAL);
        colorRow.setGravity(Gravity.CENTER_VERTICAL);
        colorRow.setPadding(dp(8), dp(8), dp(8), dp(8));
        colorRow.setBackground(card(0x44000000, 14));
        colorPreviewBox = new View(this);
        GradientDrawable box = roundRect(0xFF888888, 10);
        box.setStroke(dp(2), C_SNOW);
        colorPreviewBox.setBackground(box);
        colorRow.addView(colorPreviewBox, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, dp(6), 0);
        txtIndex = label("Màu 0/0", C_AMBER, 14, true);
        txtDetail = label("Đang tải...", 0xFFF8FBFF, 11, false);
        info.addView(txtIndex);
        info.addView(txtDetail);
        colorRow.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView bSetup = btn("⚙ SETUP", 0xFF168A4B, 0xFF0B6B3A, C_SNOW, 11);
        colorRow.addView(bSetup, new LinearLayout.LayoutParams(dp(80), dp(36)));
        menuView.addView(colorRow, lp(-1, -2, 0, 0, 8, 0, 0));

        progressBar = new GradientProgressView(this);
        progressBar.setAnimated(false);
        menuView.addView(progressBar, lp(-1, dp(8), 0, 2, 8, 2, 0));

        layoutColorDetail = new LinearLayout(this);
        layoutColorDetail.setOrientation(LinearLayout.VERTICAL);
        layoutColorDetail.setVisibility(View.GONE);
        layoutColorDetail.setPadding(dp(8), dp(4), dp(8), dp(4));
        layoutColorDetail.setBackground(card(0x33000000, 10));
        txtColorDetail = label("", C_GREEN_L, 10, false);
        layoutColorDetail.addView(txtColorDetail);
        menuView.addView(layoutColorDetail, lp(-1, -2, 0, 0, 6, 0, 0));

        // ---- sliders
        LinearLayout sliders = new LinearLayout(this);
        sliders.setOrientation(LinearLayout.VERTICAL);
        sliders.setPadding(dp(10), dp(6), dp(10), dp(6));
        sliders.setBackground(card(0x44000000, 14));

        txtAlphaInfo = label("❄ Độ mờ ảnh: " + imageAlpha, C_SNOW, 11, true);
        SeekBar seekAlpha = new SeekBar(this);
        seekAlpha.setMax(255);
        styleSeek(seekAlpha);
        seekAlpha.setProgress(imageAlpha);
        seekAlpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                imageAlpha = v;
                txtAlphaInfo.setText("❄ Độ mờ ảnh: " + v);
                if (frameView != null) frameView.setOpacity(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                saveConfigFile();
            }
        });

        txtDelayInfo = label("⚡ Delay: " + drawSpeed + "ms", C_ACCENT, 11, true);
        SeekBar seekDelay = new SeekBar(this);
        seekDelay.setMax(200);
        styleSeek(seekDelay);
        seekDelay.setProgress(drawSpeed);
        seekDelay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                drawSpeed = Math.max(1, v);
                txtDelayInfo.setText("⚡ Delay: " + drawSpeed + "ms");
                loadCurrentColorInfo();
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                saveConfigFile();
            }
        });

        txtSizeInfo = label("📐 Kích thước khung: " + frameWidth + "px", C_SNOW, 11, true);
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        sizeRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView sizeMinus = iconBtn("−", C_SNOW, 16);
        TextView sizePlus = iconBtn("+", C_SNOW, 16);
        seekSize = new SeekBar(this);
        styleSeek(seekSize);
        seekSize.setMax(Math.max(10, screenW - minFrameW()));
        seekSize.setProgress(Math.max(0, Math.min(seekSize.getMax(), frameWidth - minFrameW())));
        seekSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (user) setFrameWidth(minFrameW() + v, false);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                saveConfigFile();
            }
        });
        sizeRow.addView(sizeMinus, new LinearLayout.LayoutParams(dp(34), dp(34)));
        sizeRow.addView(seekSize, new LinearLayout.LayoutParams(0, -2, 1f));
        sizeRow.addView(sizePlus, new LinearLayout.LayoutParams(dp(34), dp(34)));
        sizeMinus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setFrameWidth(frameWidth - dp(4), true);
            }
        });
        sizePlus.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setFrameWidth(frameWidth + dp(4), true);
            }
        });

        sliders.addView(txtAlphaInfo);
        sliders.addView(seekAlpha);
        sliders.addView(txtDelayInfo);
        sliders.addView(seekDelay);
        sliders.addView(txtSizeInfo);
        sliders.addView(sizeRow);
        menuView.addView(sliders, lp(-1, -2, 0, 0, 8, 0, 0));

        // ---- chon mau
        LinearLayout navRow = new LinearLayout(this);
        navRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView bPrev = btn("◀ TRƯỚC", 0x66F8FBFF, 0x22F8FBFF, C_SNOW, 12);
        TextView bNext = btn("TIẾP ▶", 0x66F8FBFF, 0x22F8FBFF, C_SNOW, 12);
        navRow.addView(bPrev, lp(0, dp(40), 1f, 0, 0, 4, 0));
        navRow.addView(bNext, lp(0, dp(40), 1f, 4, 0, 0, 0));
        menuView.addView(navRow, lp(-1, -2, 0, 0, 8, 0, 0));

        // ---- dieu khien
        LinearLayout ctl = new LinearLayout(this);
        ctl.setOrientation(LinearLayout.HORIZONTAL);
        btnStart = btn("🎄 VẼ", C_GREEN_L, 0xFF0B6B3A, C_SNOW, 14);
        btnPause = btn("⏸ TẠM DỪNG", 0xFFFFE08A, 0xFFE0A526, 0xFF3A2400, 12);
        btnResume = btn("▶ TIẾP TỤC", C_GREEN_L, 0xFF0B6B3A, C_SNOW, 12);
        btnStop = btn("⏹ DỪNG", C_RED_L, 0xFFA3111F, C_SNOW, 12);
        ctl.addView(btnStart, lp(0, dp(46), 1f, 0, 0, 0, 0));
        ctl.addView(btnPause, lp(0, dp(46), 1f, 0, 0, 0, 0));
        ctl.addView(btnResume, lp(0, dp(46), 1f, 0, 0, 0, 0));
        ctl.addView(btnStop, lp(0, dp(46), 1f, 6, 0, 0, 0));
        menuView.addView(ctl, lp(-1, -2, 0, 0, 8, 0, 0));

        // ---- su kien
        bSetup.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchMenu(false);
            }
        });
        bMin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showIcon();
            }
        });
        bClose.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeMenu();
            }
        });
        bPrev.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                forceStop();
                changeLayer(-1);
            }
        });
        bNext.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                forceStop();
                changeLayer(1);
            }
        });
        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startDrawing();
            }
        });
        btnPause.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doPause();
            }
        });
        btnResume.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doResume();
            }
        });
        btnStop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                forceStop();
            }
        });
        fastTap(btnStart);
        fastTap(btnPause);
        fastTap(btnResume);
        fastTap(btnStop);
        colorPreviewBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                layoutColorDetail.setVisibility(layoutColorDetail.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
            }
        });
        updateButtonState();
    }

    /**
     * Nut dieu khien an NGAY khi cham xuong (khong cho nha tay): luc dang ve, cac cu chi
     * tu dong lam he thong huy cu cham that cua nguoi dung nen onClick thuong khong chay.
     */
    private void fastTap(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                int a = e.getAction();
                if (a == MotionEvent.ACTION_DOWN) {
                    view.setPressed(true);
                    view.performClick();
                } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                    view.setPressed(false);
                }
                return true;
            }
        });
    }

    private TextView calibrationRow(LinearLayout parent, String text, final int mode) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        final TextView t = label(text, 0xFFF0F6F2, 12, false);
        TextView b = btn("ĐỊNH VỊ", C_RED_L, 0xFFA3111F, C_SNOW, 11);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(b, new LinearLayout.LayoutParams(dp(84), dp(34)));
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startCalibrationMode(mode);
            }
        });
        parent.addView(row, lp(-1, -2, 0, 0, 4, 0, 4));
        return t;
    }

    private void refreshSetupMarks() {
        if (rowBtn == null) return;
        rowBtn.setText((gamePanelBtnPoint != null ? "✓ " : "") + "1. Nút BẢNG MÀU");
        rowH.setText((sliderH.isSet ? "✓ " : "") + "2. Thanh H (Màu)");
        rowS.setText((sliderS.isSet ? "✓ " : "") + "3. Thanh S (Đậm)");
        rowV.setText((sliderV.isSet ? "✓ " : "") + "4. Thanh V (Sáng)");
    }

    private void initSetupUI() {
        int w = Math.min(dp(304), screenW - dp(20));
        setupView = new LinearLayout(this);
        setupView.setOrientation(LinearLayout.VERTICAL);
        setupView.setBackground(new PanelBg(decodeRes(R.drawable.menu_bg, 2), dp(20), 0xE0061410, 0xAAE8283A));
        setupView.setPadding(dp(14), dp(10), dp(14), dp(14));
        setupView.setMinimumWidth(w);

        TextView title = label("🎁 SETUP AUTO CHỈNH MÀU", C_ACCENT, 14, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(4), 0, dp(4));
        setupView.addView(title, new LinearLayout.LayoutParams(-1, -2));
        makeDraggable(title, setupView, paramsMenu, menuMover);

        TextView hint = label("Cài đặt được lưu tự động", 0xB3F8FBFF, 11, false);
        hint.setPadding(0, dp(4), 0, dp(8));
        setupView.addView(hint);

        rowBtn = calibrationRow(setupView, "1. Nút BẢNG MÀU", 3);
        View line = new View(this);
        line.setBackgroundColor(0x44FFD166);
        setupView.addView(line, new LinearLayout.LayoutParams(-1, 1));
        rowH = calibrationRow(setupView, "2. Thanh H (Màu)", 0);
        rowS = calibrationRow(setupView, "3. Thanh S (Đậm)", 1);
        rowV = calibrationRow(setupView, "4. Thanh V (Sáng)", 2);

        TextView done = btn("XONG (QUAY LẠI)", C_GREEN_L, 0xFF0B6B3A, C_SNOW, 13);
        setupView.addView(done, lp(-1, dp(46), 0, 0, 10, 0, 0));
        done.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchMenu(true);
            }
        });
        refreshSetupMarks();
    }

    private void initCrosshairUI() {
        paramsCrosshair = newParams(-2, -2);
        paramsCrosshair.x = targetX;
        paramsCrosshair.y = targetY;
        crosshairLayout = new LinearLayout(this);
        crosshairLayout.setOrientation(LinearLayout.HORIZONTAL);
        crosshairLayout.setGravity(Gravity.CENTER_VERTICAL);

        TextView ok = btn("OK", 0xFFFFE08A, 0xFFE0A526, 0xFF3A2400, 15);
        crosshairLayout.addView(ok, lp(dp(60), dp(44), 0, 0, 0, 10, 0));
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmCalibration();
            }
        });

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        txtCrosshairLabel = label("Kéo tâm", C_ACCENT, 12, true);
        txtCrosshairLabel.setGravity(Gravity.CENTER);
        txtCrosshairLabel.setShadowLayer(4, 0, 0, 0xFF000000);
        box.addView(txtCrosshairLabel, new LinearLayout.LayoutParams(-2, -2));
        crossView = new CrossView(this);
        box.addView(crossView, new LinearLayout.LayoutParams(dp(56), dp(56)));
        crosshairLayout.addView(box);

        makeDraggable(box, crosshairLayout, paramsCrosshair, new Mover() {
            @Override
            public void moved(int x, int y) {
                targetX = x;
                targetY = y;
            }
        });
    }

    // ========================================================= frame / windows

    private int minFrameW() {
        return dp(60);
    }

    private void setFrameWidth(int w, boolean syncSeek) {
        frameWidth = Math.max(minFrameW(), Math.min(screenW, w));
        frameHeight = computeFrameHeight();
        updateFrameSize();
        if (txtSizeInfo != null) txtSizeInfo.setText("📐 Kích thước khung: " + frameWidth + "px");
        if (syncSeek && seekSize != null) {
            seekSize.setProgress(Math.max(0, Math.min(seekSize.getMax(), frameWidth - minFrameW())));
            saveConfigFile();
        }
    }

    private void updateFrameSize() {
        if (frameView == null || paramsFrame == null) return;
        paramsFrame.width = frameWidth;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) frameView.getLayoutParams();
        lp.height = frameHeight;
        frameView.setLayoutParams(lp);
        if (frameContainer.getParent() != null) {
            try {
                wm.updateViewLayout(frameContainer, paramsFrame);
            } catch (Exception ignored) {
            }
        }
    }

    /** Khung chi nhan cham (de keo) khi menu dang mo va khong dang ve. Luc khac cham xuyen qua game. */
    private void applyFrameMode() {
        if (paramsFrame == null || frameContainer == null || frameContainer.getParent() == null) return;
        boolean touchable = !isMinimized && drawState != STATE_DRAWING;
        paramsFrame.flags = touchable ? 8 : 24;
        frameHandle.setVisibility(touchable ? View.VISIBLE : View.INVISIBLE);
        try {
            wm.updateViewLayout(frameContainer, paramsFrame);
        } catch (Exception ignored) {
        }
    }

    private void removeQuietly(View v) {
        try {
            if (v != null && v.getParent() != null) wm.removeView(v);
        } catch (Exception ignored) {
        }
    }

    private void closeMenu() {
        forceStop();
        removeQuietly(menuView);
        removeQuietly(minimizedView);
        removeQuietly(frameContainer);
        removeQuietly(setupView);
        removeQuietly(crosshairLayout);
        isMinimized = true;
        toast("Đã tắt overlay");
    }

    private void showIcon() {
        try {
            removeQuietly(menuView);
            removeQuietly(setupView);
            removeQuietly(crosshairLayout);
            isMinimized = true;
            paramsIcon.x = menuX;
            paramsIcon.y = menuY;
            if (minimizedView.getParent() == null) wm.addView(minimizedView, paramsIcon);
            else wm.updateViewLayout(minimizedView, paramsIcon);
            applyFrameMode();
            updateButtonState();
        } catch (Exception ignored) {
        }
    }

    private void showMenu() {
        try {
            removeQuietly(minimizedView);
            isMinimized = false;
            paramsMenu.x = menuX;
            paramsMenu.y = menuY;
            if (menuView.getParent() == null) wm.addView(menuView, paramsMenu);
            applyFrameMode();
            updateButtonState();
            loadCurrentColorInfo();
        } catch (Exception ignored) {
        }
    }

    private void switchMenu(boolean toMain) {
        try {
            paramsMenu.x = menuX;
            paramsMenu.y = menuY;
            if (toMain) {
                removeQuietly(setupView);
                if (menuView.getParent() == null) wm.addView(menuView, paramsMenu);
            } else {
                removeQuietly(menuView);
                refreshSetupMarks();
                if (setupView.getParent() == null) wm.addView(setupView, paramsMenu);
            }
        } catch (Exception ignored) {
        }
    }

    // ============================================================ calibration

    private void startCalibrationMode(int mode) {
        calibratingMode = mode;
        calibrationStep = 0;
        removeQuietly(setupView);
        updateCrosshairText();
        if (crosshairLayout.getParent() == null) {
            paramsCrosshair.x = targetX;
            paramsCrosshair.y = targetY;
            try {
                wm.addView(crosshairLayout, paramsCrosshair);
            } catch (Exception ignored) {
            }
        }
    }

    private void confirmCalibration() {
        int[] loc = new int[2];
        crossView.getLocationOnScreen(loc);
        handleCalibStep(loc[0] + crossView.getWidth() / 2, loc[1] + crossView.getHeight() / 2);
    }

    private void handleCalibStep(int x, int y) {
        if (calibratingMode == 3) {
            gamePanelBtnPoint = new Point(x, y);
            toast("Đã lưu nút!");
            finishCalibration();
            return;
        }
        ColorSlider s = calibratingMode == 0 ? sliderH : (calibratingMode == 1 ? sliderS : sliderV);
        if (calibrationStep == 0) {
            s.setStart(x, y);
            calibrationStep = 1;
            toast("Đã lưu MIN → kéo tâm đến MAX rồi bấm OK");
            updateCrosshairText();
        } else {
            s.setEnd(x, y);
            toast("Xong thanh này!");
            finishCalibration();
        }
    }

    private void finishCalibration() {
        saveConfigFile();
        removeQuietly(crosshairLayout);
        refreshSetupMarks();
        try {
            paramsMenu.x = menuX;
            paramsMenu.y = menuY;
            if (setupView.getParent() == null) wm.addView(setupView, paramsMenu);
        } catch (Exception ignored) {
        }
    }

    private void updateCrosshairText() {
        String s;
        if (calibratingMode == 3) {
            s = "Kéo tâm vào nút\nBẢNG MÀU";
        } else {
            String which = calibratingMode == 0 ? "HUE" : (calibratingMode == 1 ? "SAT" : "VAL");
            s = "Kéo vào " + (calibrationStep == 0 ? "MIN (0)" : "MAX (100)") + "\nthanh " + which;
        }
        txtCrosshairLabel.setText(s);
    }

    // ============================================================== drawing

    private void changeLayer(int delta) {
        if (colorKeys.length == 0) return;
        currentColorIndex = Math.max(0, Math.min(colorKeys.length - 1, currentColorIndex + delta));
        currentStrokeIndex = 0;
        colorSynced = false;
        loadLayerPoints();
        loadCurrentColorInfo();
    }

    /** Dung ke hoach net cho lop mau hien tai bang loi C++ (hoac Java neu khong co .so). */
    private void loadLayerPoints() {
        int[][] layers = DrawData.layers;
        int[] pts = null;
        if (colorKeys.length > 0 && currentColorIndex < colorKeys.length && currentColorIndex < layers.length) {
            pts = layers[currentColorIndex];
        }
        if (pts == null) pts = new int[0];
        int[] pl = XmasCore.buildStrokes(pts, pts.length, 2, MAX_PTS_PER_STROKE);
        int n = pl[0];
        int[] off = new int[n];
        int[] pre = new int[n + 1];
        int p = 1;
        for (int s = 0; s < n; s++) {
            off[s] = p;
            pre[s + 1] = pre[s] + pl[p + 1];
            p += 2 + pl[p];
        }
        strokeOff = off;
        cellPrefix = pre;
        plan = pl;
        strokeCount = n;
    }

    private void startDrawing() {
        if (colorKeys.length == 0) {
            loadDataFromMain();
            if (colorKeys.length == 0) {
                toast("Chưa có ảnh! Hãy chọn ảnh trong app trước.");
                return;
            }
        }
        if (drawState == STATE_PAUSED) {
            doResume();
            return;
        }
        if (drawState == STATE_DRAWING) return;
        loadLayerPoints();
        colorSynced = currentStrokeIndex > 0;
        drawState = STATE_DRAWING;
        runId++;
        applyFrameMode();
        updateButtonState();
        final int id = runId;
        new Thread(new Runnable() {
            @Override
            public void run() {
                drawLoop(id);
            }
        }, "autodraw").start();
    }

    private void doPause() {
        if (drawState != STATE_DRAWING) return;
        drawState = STATE_PAUSED;
        applyFrameMode();
        updateButtonState();
    }

    private void doResume() {
        if (drawState != STATE_PAUSED) return;
        if (currentStrokeIndex > 2) currentStrokeIndex -= 2; // lui lai 2 net cho chac
        drawState = STATE_DRAWING; // luong ve van dang cho => tu chay tiep
        applyFrameMode();
        updateButtonState();
    }

    private void forceStop() {
        drawState = STATE_STOPPED;
        runId++;
        switching = false;
        applyFrameMode();
        updateButtonState();
        loadCurrentColorInfo();
    }

    private boolean alive(int id) {
        return id == runId && drawState != STATE_STOPPED;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private void notifyMain(final String msg) {
        main.post(new Runnable() {
            @Override
            public void run() {
                toast(msg);
                loadCurrentColorInfo();
            }
        });
    }

    private int clampI(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private void drawLoop(int id) {
        final int perPt = Math.max(1, Math.min(drawSpeed, 4));
        int maxStrokes = 10;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                maxStrokes = Math.max(1, Math.min(10, GestureDescription.getMaxStrokeCount()));
            } catch (Throwable ignored) {
            }
        }
        int fails = 0;
        while (alive(id)) {
            if (drawState == STATE_PAUSED) {
                sleep(200);
                continue;
            }
            if (!colorSynced) {
                colorSynced = true;
                if (currentStrokeIndex == 0) performAutoColorSync(id);
                if (!alive(id)) return;
            }
            final int[] pl = plan;
            final int[] offs = strokeOff;
            final int n = strokeCount;
            if (n == 0 || currentStrokeIndex >= n) {
                if (!finishLayer(id)) return;
                continue;
            }
            if (frameView == null) {
                sleep(50);
                continue;
            }
            // vi tri + ti le khung: lay 1 lan / vong ngoai
            int[] loc = new int[2];
            frameView.getLocationOnScreen(loc);
            int bw = 1, bh = 1;
            Bitmap pb = DrawData.preview;
            if (pb != null) {
                bw = Math.max(1, pb.getWidth());
                bh = Math.max(1, pb.getHeight());
            }
            final float sx = (float) frameView.getWidth() / bw;
            final float sy = (float) frameView.getHeight() / bh;
            final int ox = loc[0];
            final int oy = loc[1];
            final int speed = Math.max(1, drawSpeed);
            final int gap = Math.max(2, speed / 5);

            while (alive(id) && drawState == STATE_DRAWING && currentStrokeIndex < n) {
                int start = currentStrokeIndex;
                int end = start;
                int t = 0;
                GestureDescription.Builder gb = new GestureDescription.Builder();
                int added = 0;
                try {
                    while (end < n && added < maxStrokes && t < 700) {
                        int o = offs[end];
                        int np = pl[o];
                        int cells = pl[o + 1];
                        Path path = new Path();
                        for (int k = 0; k < np; k++) {
                            int q = pl[o + 2 + k];
                            int px = clampI(ox + Math.round(((q & 0xFFFF) + 0.5f) * sx), 0, screenW - 1);
                            int py = clampI(oy + Math.round(((q >> 16) + 0.5f) * sy), 0, screenH - 1);
                            if (k == 0) path.moveTo(px, py);
                            else path.lineTo(px, py);
                        }
                        int dur = clampI(Math.max(cells * speed, np * perPt), 1, 600);
                        gb.addStroke(new GestureDescription.StrokeDescription(path, t, dur));
                        t += dur + gap;
                        added++;
                        end++;
                    }
                } catch (Throwable e) {
                    // net loi: bo qua de khong bi ket
                    currentStrokeIndex = Math.max(end, start + 1);
                    continue;
                }
                if (added == 0) {
                    currentStrokeIndex = start + 1;
                    continue;
                }
                boolean ok = dispatchAndWait(gb.build(), t + 600L);
                if (ok || ++fails >= 3) {
                    currentStrokeIndex = end;
                    fails = 0;
                } else {
                    sleep(20); // thu lai cung lo net
                }
                long now = System.currentTimeMillis();
                if (now - lastUi > 160) {
                    lastUi = now;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            refreshProgressInfo();
                        }
                    });
                }
            }
        }
    }

    /** @return false neu da xong het hoac bi dung. */
    private boolean finishLayer(int id) {
        if (currentColorIndex >= colorKeys.length - 1) {
            notifyMain("🎄 ĐÃ XONG TẤT CẢ!");
            main.post(new Runnable() {
                @Override
                public void run() {
                    forceStop();
                    currentColorIndex = 0;
                    currentStrokeIndex = 0;
                    loadLayerPoints();
                    loadCurrentColorInfo();
                }
            });
            return false;
        }
        switching = true;
        notifyMain("Đợi 5s qua màu mới...");
        for (int i = 0; i < 50; i++) {
            while (alive(id) && drawState == STATE_PAUSED) sleep(200);
            if (!alive(id)) return false;
            sleep(100);
        }
        if (!alive(id)) return false;
        currentColorIndex++;
        currentStrokeIndex = 0;
        colorSynced = false;
        loadLayerPoints();
        switching = false;
        notifyMain("Vẽ màu " + (currentColorIndex + 1));
        return true;
    }

    private void performAutoColorSync(int id) {
        if (!(sliderH.isSet || gamePanelBtnPoint != null)) return;
        if (colorKeys.length == 0) return;
        notifyMain("Auto chỉnh màu...");
        float[] hsv = new float[3];
        Color.colorToHSV(colorKeys[currentColorIndex], hsv);
        float h = hsv[0];
        float s = hsv[1] * 100f;
        float v = hsv[2] * 100f;
        if (gamePanelBtnPoint != null) {
            click(gamePanelBtnPoint);
            sleep(1200);
        }
        if (!alive(id)) return;
        if (sliderH.isSet) {
            click(sliderH.getPoint(h));
            sleep(250);
        }
        if (sliderS.isSet) {
            click(sliderS.getPoint(s));
            sleep(autoDelaySMs);
        }
        if (sliderV.isSet) {
            click(sliderV.getPoint(v));
            sleep(250);
        }
        if (gamePanelBtnPoint != null) {
            sleep(400);
            click(gamePanelBtnPoint);
            sleep(900);
        }
    }

    /** Gui 1 cu chi va CHO he thong bao xong (hoac bi huy / het gio). */
    private boolean dispatchAndWait(GestureDescription g, long timeoutMs) {
        if (Build.VERSION.SDK_INT < 24) return false;
        final CountDownLatch latch = new CountDownLatch(1);
        final boolean[] ok = {false};
        boolean accepted;
        try {
            accepted = dispatchGesture(g, new GestureResultCallback() {
                @Override
                public void onCompleted(GestureDescription gestureDescription) {
                    ok[0] = true;
                    latch.countDown();
                }

                @Override
                public void onCancelled(GestureDescription gestureDescription) {
                    latch.countDown();
                }
            }, gestureHandler);
        } catch (Throwable e) {
            return false;
        }
        if (!accepted) return false;
        try {
            latch.await(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {
        }
        return ok[0];
    }

    private void click(int x, int y) {
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                GestureDescription.Builder b = new GestureDescription.Builder();
                Path path = new Path();
                path.moveTo(clampI(x, 0, screenW - 1), clampI(y, 0, screenH - 1));
                b.addStroke(new GestureDescription.StrokeDescription(path, 0, 20));
                dispatchAndWait(b.build(), 400);
            } catch (Throwable ignored) {
            }
        }
    }

    private void click(Point p) {
        click(p.x, p.y);
    }

    // =========================================================== info / state

    private void refreshProgressInfo() {
        if (txtDetail == null || progressBar == null) return;
        int[] pre = cellPrefix;
        int n = strokeCount;
        int total = pre[Math.min(n, pre.length - 1)];
        int done = pre[Math.min(Math.max(0, currentStrokeIndex), pre.length - 1)];
        int remain = Math.max(0, total - done);
        progressBar.setProgress(total > 0 ? done / (float) total : 0f);
        if (drawState == STATE_DRAWING) {
            txtDetail.setText(remain + " khối | " + (total > 0 ? Math.round(100f * done / total) : 0) + "%");
        } else {
            txtDetail.setText(switching ? "Chuyển màu sau 5s..." : remain + " khối | " + estimateTime());
        }
    }

    /** Uoc luong thoi gian con lai theo cung cong thuc do dai net voi drawLoop. */
    private String estimateTime() {
        int[] pl = plan;
        int[] offs = strokeOff;
        int n = strokeCount;
        int speed = Math.max(1, drawSpeed);
        int perPt = Math.max(1, Math.min(speed, 4));
        int gap = Math.max(2, speed / 5);
        long ms = 0;
        int from = Math.max(0, currentStrokeIndex);
        for (int s = from; s < n; s++) {
            int o = offs[s];
            ms += clampI(Math.max(pl[o + 1] * speed, pl[o] * perPt), 1, 600) + gap;
        }
        ms += Math.max(0, n - from) / 10L * 25L; // ~25ms he thong moi lo 10 net
        float sec = ms / 1000f;
        return sec > 60 ? String.format("%.1fp", sec / 60f) : String.format("%.0fs", sec);
    }

    private void loadCurrentColorInfo() {
        if (txtIndex == null || colorPreviewBox == null) return;
        if (colorKeys.length == 0 || currentColorIndex >= colorKeys.length) {
            txtIndex.setText("Chưa có ảnh");
            txtDetail.setText("Chọn ảnh trong app");
            if (progressBar != null) progressBar.setProgress(0f);
            return;
        }
        int c = colorKeys[currentColorIndex];
        GradientDrawable g = roundRect(c | 0xFF000000, 10);
        g.setStroke(dp(2), C_SNOW);
        colorPreviewBox.setBackground(g);
        txtIndex.setText("Màu " + (currentColorIndex + 1) + "/" + colorKeys.length);
        refreshProgressInfo();
        if (txtColorDetail != null) {
            float[] hsv = new float[3];
            Color.colorToHSV(c, hsv);
            txtColorDetail.setText(String.format("HEX: #%06X\nH:%d  S:%d  V:%d", 0xFFFFFF & c,
                    (int) hsv[0], (int) (hsv[1] * 100), (int) (hsv[2] * 100)));
        }
    }

    private void updateButtonState() {
        if (menuView != null && btnStart != null) {
            btnStart.setVisibility(drawState == STATE_STOPPED ? View.VISIBLE : View.GONE);
            btnPause.setVisibility(drawState == STATE_DRAWING ? View.VISIBLE : View.GONE);
            btnResume.setVisibility(drawState == STATE_PAUSED ? View.VISIBLE : View.GONE);
            btnStop.setVisibility(drawState != STATE_STOPPED ? View.VISIBLE : View.GONE);
        }
        if (minimizedView != null && mBtnPlay != null) {
            if (drawState == STATE_STOPPED) {
                mBtnPlay.setVisibility(View.VISIBLE);
                mBtnPause.setVisibility(View.GONE);
                mBtnStop.setVisibility(View.GONE);
            } else {
                mBtnPlay.setVisibility(View.GONE);
                mBtnPause.setVisibility(View.VISIBLE);
                mBtnStop.setVisibility(View.VISIBLE);
                mBtnPause.setText(drawState == STATE_PAUSED ? "▶" : "⏸");
            }
        }
    }

    private void loadDataFromMain() {
        if (DrawData.isEmpty()) return;
        colorKeys = DrawData.keys.clone();
        if (drawState == STATE_STOPPED) {
            currentColorIndex = Math.min(currentColorIndex, colorKeys.length - 1);
            currentStrokeIndex = 0;
            colorSynced = false;
            loadLayerPoints();
        }
        if (frameView != null && DrawData.preview != null) {
            frameView.setGhost(DrawData.preview);
        }
        frameHeight = computeFrameHeight();
    }

    // ============================================================== config

    private File configFile() {
        File dir = null;
        try {
            dir = getExternalFilesDir(null);
        } catch (Exception ignored) {
        }
        if (dir == null) dir = getFilesDir();
        return new File(dir, CONFIG_FILE_NAME);
    }

    private void loadConfigFile() {
        File f = configFile();
        if (!f.exists()) return;
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f)));
            String line;
            while ((line = r.readLine()) != null) {
                int idx = line.indexOf(':');
                if (idx <= 0) continue;
                String k = line.substring(0, idx);
                String v = line.substring(idx + 1).trim();
                try {
                    if (k.equals("BTN")) {
                        String[] a = v.split(",");
                        gamePanelBtnPoint = new Point(Integer.parseInt(a[0]), Integer.parseInt(a[1]));
                    } else if (k.equals("H")) sliderH.fromString(v);
                    else if (k.equals("S")) sliderS.fromString(v);
                    else if (k.equals("V")) sliderV.fromString(v);
                    else if (k.equals("SPEED")) drawSpeed = Math.max(1, Integer.parseInt(v));
                    else if (k.equals("WIDTH2")) frameWidth = Integer.parseInt(v);
                    else if (k.equals("ALPHA")) imageAlpha = Integer.parseInt(v);
                    else if (k.equals("FRAME_POS2")) {
                        String[] a = v.split(",");
                        frameX = Integer.parseInt(a[0]);
                        frameY = Integer.parseInt(a[1]);
                    } else if (k.equals("MENU_POS2")) {
                        String[] a = v.split(",");
                        menuX = Integer.parseInt(a[0]);
                        menuY = Integer.parseInt(a[1]);
                    }
                } catch (Exception ignored) {
                }
            }
            r.close();
        } catch (Exception ignored) {
        }
    }

    private void saveConfigFile() {
        try {
            FileOutputStream fos = new FileOutputStream(configFile());
            OutputStreamWriter w = new OutputStreamWriter(fos);
            if (gamePanelBtnPoint != null) w.append("BTN:" + gamePanelBtnPoint.x + "," + gamePanelBtnPoint.y + "\n");
            if (sliderH.isSet) w.append("H:" + sliderH + "\n");
            if (sliderS.isSet) w.append("S:" + sliderS + "\n");
            if (sliderV.isSet) w.append("V:" + sliderV + "\n");
            w.append("SPEED:" + drawSpeed + "\n");
            w.append("WIDTH2:" + frameWidth + "\n");
            w.append("ALPHA:" + imageAlpha + "\n");
            w.append("FRAME_POS2:" + frameX + "," + frameY + "\n");
            w.append("MENU_POS2:" + menuX + "," + menuY + "\n");
            w.close();
            fos.close();
        } catch (Exception ignored) {
        }
    }

    // ========================================================== service hooks

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        DisplayMetrics dm = getResources().getDisplayMetrics();
        density = dm.density;
        screenW = dm.widthPixels;
        screenH = dm.heightPixels;
        if (gestureThread == null) {
            // callback cu chi chay tren luong rieng => khong lam giat UI overlay khi ve 1ms
            gestureThread = new HandlerThread("xmas-gesture");
            gestureThread.start();
            gestureHandler = new Handler(gestureThread.getLooper());
        }
        loadConfigFile();
        if (menuX < 0) menuX = dp(16);
        if (menuY < 0) menuY = dp(110);
        if (frameX < 0) frameX = dp(30);
        if (frameY < 0) frameY = dp(200);
        if (frameWidth <= 0) frameWidth = Math.min(screenW - dp(40), dp(260));
        frameWidth = Math.max(minFrameW(), Math.min(screenW, frameWidth));
        clampPositions();
    }

    @Override
    public boolean onUnbind(Intent intent) {
        teardown();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        teardown();
        super.onDestroy();
    }

    private void teardown() {
        drawState = STATE_STOPPED;
        runId++;
        removeQuietly(menuView);
        removeQuietly(minimizedView);
        removeQuietly(frameContainer);
        removeQuietly(setupView);
        removeQuietly(crosshairLayout);
        if (gestureThread != null) {
            gestureThread.quitSafely();
            gestureThread = null;
            gestureHandler = null;
        }
        if (instance == this) instance = null;
    }

    /** Duoc goi tu MainActivity (nut "HIEN MENU VE"). */
    public void openMenuFromActivity() {
        if (menuView == null) {
            frameHeight = computeFrameHeight();
            initFrame();
            initMenuUI();
            initIconUI();
            initSetupUI();
            initCrosshairUI();
        }
        loadDataFromMain();
        frameHeight = computeFrameHeight();
        removeQuietly(frameContainer);
        updateFrameSize();
        try {
            wm.addView(frameContainer, paramsFrame);
        } catch (Exception ignored) {
        }
        if (seekSize != null) {
            seekSize.setMax(Math.max(10, screenW - minFrameW()));
            seekSize.setProgress(Math.max(0, Math.min(seekSize.getMax(), frameWidth - minFrameW())));
        }
        if (txtSizeInfo != null) txtSizeInfo.setText("📐 Kích thước khung: " + frameWidth + "px");
        loadCurrentColorInfo();
        showIcon();
    }
}
