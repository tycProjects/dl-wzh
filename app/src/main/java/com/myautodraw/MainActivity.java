package com.myautodraw;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final int REQ_PICK = 100;
    private static final int MIN_DETAIL = 10;
    private static final int MIN_COLORS = 4;

    private ImageView imgPreview;
    private TextView txtInfo, txtEmpty, txtSeekValue, txtColorsValue, txtTolValue, txtShrinkValue, txtBgHint;
    private TextView btnPerm, btnService;
    private TextView segOff, segAuto, segPick, segViewOrig, segViewDraw;
    private View bgOptions, keySwatch;

    private Bitmap originalBmp;
    private Bitmap viewOrig, viewDraw;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicInteger requestId = new AtomicInteger();

    private int detail = 50;
    private int colorsUi = 32;      // 0 = tat ca
    private int bgMode = XmasCore.BG_OFF;
    private int tol = 30;
    private int shrink = 1;
    private int pickColor = 0;      // 0 = chua chon
    private int viewMode = 0;       // 0 anh, 1 ban ve

    // cache bitmap da xoa nen (chi dung tren luong worker)
    private String maskKey = "";
    private Bitmap maskBmp;

    private static class Result {
        Bitmap preview, shownOrig, shownDraw;
        int[] keys;
        int[][] layers;
        int w, h, blocks;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        android.view.ViewGroup content = (android.view.ViewGroup) findViewById(R.id.mainContent);
        Anim.stagger(content);
        Anim.pressAll(content);
        ((SnowView) findViewById(R.id.snow)).setCount(46);

        float d = getResources().getDisplayMetrics().density;
        imgPreview = (ImageView) findViewById(R.id.imgPreview);
        imgPreview.setBackground(new CheckerDrawable(9 * d, 14 * d));
        txtInfo = (TextView) findViewById(R.id.txtInfo);
        txtEmpty = (TextView) findViewById(R.id.txtDetailInfo);
        txtSeekValue = (TextView) findViewById(R.id.txtSeekValue);
        txtColorsValue = (TextView) findViewById(R.id.txtColorsValue);
        txtTolValue = (TextView) findViewById(R.id.txtTolValue);
        txtShrinkValue = (TextView) findViewById(R.id.txtShrinkValue);
        txtBgHint = (TextView) findViewById(R.id.txtBgHint);
        btnPerm = (TextView) findViewById(R.id.btnPerm);
        btnService = (TextView) findViewById(R.id.btnService);
        segOff = (TextView) findViewById(R.id.segBgOff);
        segAuto = (TextView) findViewById(R.id.segBgAuto);
        segPick = (TextView) findViewById(R.id.segBgPick);
        segViewOrig = (TextView) findViewById(R.id.segViewOrig);
        segViewDraw = (TextView) findViewById(R.id.segViewDraw);
        bgOptions = findViewById(R.id.bgOptions);
        keySwatch = findViewById(R.id.imgKeySwatch);
        ((TextView) findViewById(R.id.txtEngine)).setText(getString(R.string.app_ver)
                + (XmasCore.isNative() ? "  ·  ⚡ C++" : "  ·  ☕ Java"));

        // Neu da co anh tu lan truoc (activity bi tao lai) thi hien lai
        if (DrawData.preview != null && !DrawData.isEmpty()) {
            imgPreview.setImageBitmap(DrawData.preview);
            txtEmpty.setVisibility(View.GONE);
            txtInfo.setText("Kích thước: " + DrawData.w + "x" + DrawData.h + "  |  Số màu: " + DrawData.keys.length);
        }

        findViewById(R.id.btnLoad).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("image/*");
                i.addCategory(Intent.CATEGORY_OPENABLE);
                startActivityForResult(Intent.createChooser(i, "Chọn ảnh cần vẽ"), REQ_PICK);
            }
        });

        btnPerm.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, "Đã có quyền cửa sổ nổi!", Toast.LENGTH_SHORT).show();
                } else {
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                }
            }
        });

        btnService.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (DrawData.isEmpty()) {
                    Toast.makeText(MainActivity.this, "Vui lòng chọn ảnh trước!", Toast.LENGTH_SHORT).show();
                } else if (AutoDrawService.instance == null) {
                    Toast.makeText(MainActivity.this, "Hãy bật dịch vụ MyAutoDraw trong Trợ năng!", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } else {
                    AutoDrawService.instance.openMenuFromActivity();
                    Toast.makeText(MainActivity.this, "Đã hiện menu!", Toast.LENGTH_SHORT).show();
                    moveTaskToBack(true);
                }
            }
        });

        // ---- do chi tiet
        SeekBar seek = (SeekBar) findViewById(R.id.seekThresh);
        seek.setMax(400 - MIN_DETAIL);
        seek.setProgress(detail - MIN_DETAIL);
        txtSeekValue.setText(String.valueOf(detail));
        seek.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                detail = p + MIN_DETAIL;
                txtSeekValue.setText(String.valueOf(detail));
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                process();
            }
        });

        // ---- so mau toi da
        SeekBar seekColors = (SeekBar) findViewById(R.id.seekColors);
        txtColorsValue.setText(String.valueOf(colorsUi));
        seekColors.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                int v = MIN_COLORS + p;
                colorsUi = v > 64 ? 0 : v;
                txtColorsValue.setText(colorsUi == 0 ? "Tất cả" : String.valueOf(colorsUi));
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                process();
            }
        });

        // ---- xoa nen
        SeekBar seekTol = (SeekBar) findViewById(R.id.seekTol);
        seekTol.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                tol = p + 1;
                txtTolValue.setText(String.valueOf(tol));
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                if (bgMode != XmasCore.BG_OFF) process();
            }
        });
        SeekBar seekShrink = (SeekBar) findViewById(R.id.seekShrink);
        seekShrink.setOnSeekBarChangeListener(new Seek() {
            @Override
            public void onProgressChanged(SeekBar s, int p, boolean u) {
                shrink = p;
                txtShrinkValue.setText(String.valueOf(shrink));
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                if (bgMode != XmasCore.BG_OFF) process();
            }
        });

        segOff.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setBgMode(XmasCore.BG_OFF);
            }
        });
        segAuto.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setBgMode(XmasCore.BG_AUTO);
            }
        });
        segPick.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setBgMode(XmasCore.BG_PICK);
            }
        });
        segViewOrig.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setViewMode(0);
            }
        });
        segViewDraw.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setViewMode(1);
            }
        });

        // cham len anh de chon mau nen
        imgPreview.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (bgMode == XmasCore.BG_PICK && originalBmp != null) {
                    if (e.getAction() == MotionEvent.ACTION_UP) pickAt(e.getX(), e.getY());
                    return true;
                }
                return false;
            }
        });

        refreshSegs();
    }

    private abstract static class Seek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar s) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean overlayOk = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        btnPerm.setText(overlayOk ? "🔔  2. Quyền cửa sổ nổi  ✓" : "🔔  2. Cấp quyền cửa sổ nổi");
        btnService.setText(AutoDrawService.instance != null ? "🎄  3. HIỆN MENU VẼ" : "🎄  3. BẬT DỊCH VỤ & HIỆN MENU");
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        worker.shutdownNow();
    }

    // ------------------------------------------------------------ UI state

    private void setBgMode(int m) {
        bgMode = m;
        refreshSegs();
        if (originalBmp != null) process();
    }

    private void setViewMode(int m) {
        viewMode = m;
        refreshSegs();
        showCurrent();
    }

    private void refreshSegs() {
        seg(segOff, bgMode == XmasCore.BG_OFF);
        seg(segAuto, bgMode == XmasCore.BG_AUTO);
        seg(segPick, bgMode == XmasCore.BG_PICK);
        seg(segViewOrig, viewMode == 0);
        seg(segViewDraw, viewMode == 1);
        bgOptions.setVisibility(bgMode == XmasCore.BG_OFF ? View.GONE : View.VISIBLE);
        keySwatch.setVisibility(bgMode == XmasCore.BG_PICK && pickColor != 0 ? View.VISIBLE : View.GONE);
        if (bgMode == XmasCore.BG_OFF) {
            txtBgHint.setText("Tắt: vẽ toàn bộ ảnh (kể cả phần nền).");
        } else if (bgMode == XmasCore.BG_AUTO) {
            txtBgHint.setText("Tự nhận màu nền từ viền ảnh rồi xoá phần nền nối với viền. Kéo độ nhạy nếu còn sót nền hoặc mất chi tiết.");
        } else {
            txtBgHint.setText(pickColor == 0
                    ? "👆 Chạm vào màu nền trên ảnh để xoá mọi vùng cùng màu."
                    : "Đã chọn màu nền. Chạm điểm khác để đổi màu.");
        }
    }

    private void seg(TextView t, boolean on) {
        t.setBackgroundResource(on ? R.drawable.sh_seg_on : R.drawable.btn_seg_off);
        t.setTextColor(on ? 0xFFFFFFFF : 0xCCF8FBFF);
    }

    private void showCurrent() {
        Bitmap b = viewMode == 0 ? viewOrig : viewDraw;
        if (b != null) {
            imgPreview.setImageBitmap(b);
            txtEmpty.setVisibility(View.GONE);
        }
    }

    private void pickAt(float x, float y) {
        android.graphics.drawable.Drawable dr = imgPreview.getDrawable();
        if (dr == null) return;
        Matrix inv = new Matrix();
        if (!imgPreview.getImageMatrix().invert(inv)) return;
        float[] pt = {x - imgPreview.getPaddingLeft(), y - imgPreview.getPaddingTop()};
        inv.mapPoints(pt);
        float fx = pt[0] / Math.max(1, dr.getIntrinsicWidth());
        float fy = pt[1] / Math.max(1, dr.getIntrinsicHeight());
        if (fx < 0 || fy < 0 || fx >= 1 || fy >= 1) return;
        int ox = Math.min(originalBmp.getWidth() - 1, (int) (fx * originalBmp.getWidth()));
        int oy = Math.min(originalBmp.getHeight() - 1, (int) (fy * originalBmp.getHeight()));
        pickColor = originalBmp.getPixel(ox, oy) | 0xFF000000;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(pickColor);
        g.setStroke(Math.round(2 * getResources().getDisplayMetrics().density), 0xFFFFD166);
        keySwatch.setBackground(g);
        refreshSegs();
        process();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        try {
            Bitmap bmp = decodeBitmap(data.getData(), 1024);
            if (bmp == null) {
                Toast.makeText(this, "Không đọc được ảnh này!", Toast.LENGTH_SHORT).show();
                return;
            }
            originalBmp = bmp;
            pickColor = 0;
            maskKey = "";
            refreshSegs();
            Toast.makeText(this, "Đã tải ảnh 🎁", Toast.LENGTH_SHORT).show();
            process();
        } catch (Throwable t) {
            Toast.makeText(this, "Lỗi đọc ảnh: " + t.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- decode

    private Bitmap decodeBitmap(Uri uri, int maxSide) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        InputStream in = getContentResolver().openInputStream(uri);
        try {
            BitmapFactory.decodeStream(in, (Rect) null, o);
        } finally {
            if (in != null) in.close();
        }
        int sample = 1;
        while (o.outWidth / (sample * 2) >= maxSide && o.outHeight / (sample * 2) >= maxSide) {
            sample *= 2;
        }
        o.inJustDecodeBounds = false;
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap bmp;
        in = getContentResolver().openInputStream(uri);
        try {
            bmp = BitmapFactory.decodeStream(in, (Rect) null, o);
        } finally {
            if (in != null) in.close();
        }
        if (bmp == null) return null;

        int degrees = 0;
        if (Build.VERSION.SDK_INT >= 24) {
            try {
                InputStream in2 = getContentResolver().openInputStream(uri);
                try {
                    ExifInterface exif = new ExifInterface(in2);
                    int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                    if (ori == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180;
                    else if (ori == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270;
                } finally {
                    if (in2 != null) in2.close();
                }
            } catch (Throwable ignored) {
            }
        }
        if (degrees != 0) {
            Matrix m = new Matrix();
            m.postRotate(degrees);
            Bitmap rot = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            if (rot != bmp) bmp.recycle();
            bmp = rot;
        }
        return bmp;
    }

    // --------------------------------------------------------------- process

    private void process() {
        final Bitmap src = originalBmp;
        if (src == null) return;
        final int id = requestId.incrementAndGet();
        final int tw = detail, mc = colorsUi, mode = bgMode, tl = tol, sh = shrink, key = pickColor;
        txtInfo.setText("Đang xử lý...");
        try {
            worker.execute(new Runnable() {
                @Override
                public void run() {
                    if (id != requestId.get()) return;
                    final Result r = buildLayers(src, tw, mc, mode, tl, sh, key);
                    if (r == null) return;
                    uiHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (id != requestId.get()) return;
                            DrawData.set(r.keys, r.layers, r.preview, r.w, r.h);
                            viewOrig = r.shownOrig;
                            viewDraw = r.shownDraw;
                            showCurrent();
                            txtInfo.setText("Kích thước: " + r.w + "x" + r.h
                                    + "  |  Số màu: " + r.keys.length
                                    + "  |  " + r.blocks + " khối");
                        }
                    });
                }
            });
        } catch (Exception ignored) {
        }
    }

    /** Thu nho tung nac /2 cho muot, tranh rang cua khi thu nho manh. */
    private static Bitmap scaleSmooth(Bitmap src, int w, int h) {
        Bitmap cur = src;
        while (cur.getWidth() / 2 >= w && cur.getHeight() / 2 >= h) {
            Bitmap n = Bitmap.createScaledBitmap(cur, cur.getWidth() / 2, cur.getHeight() / 2, true);
            if (cur != src) cur.recycle();
            cur = n;
        }
        Bitmap out = Bitmap.createScaledBitmap(cur, w, h, true);
        if (cur != src && cur != out) cur.recycle();
        return out;
    }

    /** Anh da xoa nen (co cache theo tham so). Chay tren luong worker. */
    private Bitmap removeBg(Bitmap src, int mode, int tolerance, int shr, int key) {
        String k = mode + "|" + tolerance + "|" + shr + "|" + key + "|" + System.identityHashCode(src);
        if (k.equals(maskKey) && maskBmp != null) return maskBmp;
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        XmasCore.removeBackground(px, w, h, mode, tolerance, key, shr, Math.max(8, w * h / 5000));
        Bitmap out = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
        maskKey = k;
        maskBmp = out;
        return out;
    }

    private Result buildLayers(Bitmap src, int targetWidth, int maxColors, int mode, int tolerance, int shr, int key) {
        try {
            Bitmap base = src;
            boolean keyed = mode == XmasCore.BG_AUTO || (mode == XmasCore.BG_PICK && key != 0);
            if (keyed) base = removeBg(src, mode, tolerance, shr, key);

            int w = Math.max(MIN_DETAIL, targetWidth);
            // chia so thuc (chia nguyen => chieu cao = 0/1 => anh bi det)
            float ratio = (float) src.getHeight() / (float) src.getWidth();
            int h = Math.max(1, Math.round(w * ratio));

            Bitmap scaled = scaleSmooth(base, w, h);
            w = scaled.getWidth();
            h = scaled.getHeight();
            int[] px = new int[w * h];
            scaled.getPixels(px, 0, w, 0, 0, w, h);

            int[] raw = XmasCore.buildLayers(px, w, h, maxColors, keyed ? 128 : 50);
            int n = raw[0];
            int[] keys = new int[n];
            int[][] layers = new int[n][];
            int pos = 1 + n * 2, blocks = 0;
            for (int i = 0; i < n; i++) {
                keys[i] = raw[1 + i * 2];
                int cnt = raw[2 + i * 2];
                layers[i] = Arrays.copyOfRange(raw, pos, pos + cnt);
                pos += cnt;
                blocks += cnt;
            }

            // ban xem truoc "bam sat ban ve": to tung o bang mau da luong tu hoa
            int[] pix = new int[w * h];
            for (int i = 0; i < n; i++) {
                int[] L = layers[i];
                for (int j = 0; j < L.length; j++) pix[(L[j] >> 16) * w + (L[j] & 0xFFFF)] = keys[i];
            }
            Bitmap q = Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888);
            int up = Math.max(1, 720 / Math.max(w, h));
            Bitmap drawPrev = up > 1 ? Bitmap.createScaledBitmap(q, w * up, h * up, false) : q;

            Result r = new Result();
            r.preview = scaled;
            r.shownOrig = base;
            r.shownDraw = drawPrev;
            r.keys = keys;
            r.layers = layers;
            r.w = w;
            r.h = h;
            r.blocks = blocks;
            return r;
        } catch (Throwable t) {
            t.printStackTrace();
            return null;
        }
    }
}
