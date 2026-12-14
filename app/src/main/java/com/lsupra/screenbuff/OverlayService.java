package com.lsupra.screenbuff;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.SpannableStringBuilder;
import android.text.style.ScaleXSpan;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

public class OverlayService extends Service implements Choreographer.FrameCallback {
    static volatile String active = "";
    private static final int[] COLORS = {0xFFFF2D46, 0xFFFFFFFF, 0xFF38F08A, 0xFF2FD8FF, 0xFFFFE234};
    private final List<TextView> texts = new ArrayList<>();
    private WindowManager wm;
    private SharedPreferences sp;
    private TextView hud;
    private ImageView bubble;
    private View panel;
    private boolean pc;
    private long start;
    private int frames;
    private volatile boolean busy;
    private long lastDump;
    private float fake = 210;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        wm = getSystemService(WindowManager.class);
        sp = getSharedPreferences("s", 0);
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("o", "Overlay", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "o")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setContentTitle("LONG SUPRA X đang chạy").build();
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null || i.getAction() == null ? "" : i.getAction();
        switch (a) {
            case "game": case "pc": showHud(a.equals("pc")); break;
            case "fps_off": hideHud(); break;
            case "refresh":
                if (hud != null) styleHud();
                for (TextView v : texts) paint(v);
                if (bubble != null) styleBubble();
                break;
            case "menu": if (bubble == null) showBubble(); break;
            case "menu_off": remove(bubble); bubble = null; closePanel(); break;
            case "txt": loadTexts(); if (texts.isEmpty()) addText(newText("LSUPRA")); break;
            case "txt_add":
                loadTexts();
                addText(newText(i.getStringExtra("text")));
                break;
            case "txt_off": clearTexts(); break;
        }
        update();
        return START_NOT_STICKY;
    }

    private void update() {
        active = (hud == null ? "" : pc ? "pc," : "game,") + (texts.isEmpty() ? "" : "txt,")
                + (bubble == null ? "" : "menu");
        if (active.isEmpty() && panel == null) stopSelf();
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private GradientDrawable bg(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private WindowManager.LayoutParams lp(int gravity, int x, int y, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT);
        p.gravity = gravity;
        p.x = x;
        p.y = y;
        return p;
    }

    private void remove(View v) { if (v != null) wm.removeView(v); }

    // FPS luôn ghim góc dưới trái, không nhận chạm
    private void showHud(boolean isPc) {
        pc = isPc;
        lastDump = 0;
        String stats = "dumpsys SurfaceFlinger --timestats " + (pc ? "-disable -clear" : "-clear -enable");
        new Thread(() -> Shell.out(stats)).start();
        if (hud == null) {
            hud = new TextView(this);
            hud.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            WindowManager.LayoutParams p = lp(Gravity.BOTTOM | Gravity.LEFT, dp(6), dp(6),
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
            if (Build.VERSION.SDK_INT >= 30) {
                p.setFitInsetsTypes(0);
                p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            hud.setIncludeFontPadding(false);
            p.alpha = 0.8f;
            wm.addView(hud, p);
            start = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }
        styleHud();
        hud.setText("FPS --");
    }

    private void styleHud() {
        hud.setTextColor(Color.WHITE);
        hud.setTextSize(sp.getInt("hsize", 12));
        hud.setBackground(bg(Color.BLACK, sp.getInt("hrad", 6)));
        hud.setTypeface(sp.getInt("hfont", 0) == 0 ? Typeface.MONOSPACE : Typeface.SANS_SERIF, Typeface.BOLD);
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) hud.getLayoutParams();
        p.x = dp(sp.getInt("hx", 0));
        p.y = dp(sp.getInt("hy", 0));
        wm.updateViewLayout(hud, p);
        hud.setPadding(dp(4), dp(1), dp(4), dp(1));
    }

    private void hideHud() {
        Choreographer.getInstance().removeFrameCallback(this);
        if (hud != null && !pc)
            new Thread(() -> Shell.out("dumpsys SurfaceFlinger --timestats -disable -clear")).start();
        remove(hud);
        hud = null;
    }

    @Override public void doFrame(long now) {
        if (hud == null) return;
        // Game: đo mỗi 1 giây cho ổn định. PC: số ảo theo tốc độ cập nhật đã chọn
        long wait = (pc ? sp.getInt("hint", 500) : 1000) * 1_000_000L;
        if (start == 0) start = now;
        else if (now - start >= wait) {
            start = now;
            if (pc) {
                fake = Math.max(180, Math.min(240, fake + (float) (Math.random() * 16 - 8)));
                showFps(String.valueOf(Math.round(fake)), fake);
            } else measureGame();
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    // FPS thật của game: đếm số khung SurfaceFlinger đã đưa lên màn cho từng layer
    private void measureGame() {
        if (busy) return;
        if (!Shell.ready()) { showFps("--", 0); return; }
        busy = true;
        new Thread(() -> {
            String dump = Shell.out("dumpsys SurfaceFlinger --timestats -dump; dumpsys SurfaceFlinger --timestats -clear");
            long now = SystemClock.elapsedRealtime();
            int best = 0;
            String layer = null;
            for (String l : dump.split("\n")) {
                l = l.trim();
                if (l.startsWith("layerName")) layer = l;
                else if (l.startsWith("totalFrames") && layer != null) {
                    if (!layer.contains(getPackageName()) && !layer.contains("StatusBar")
                            && !layer.contains("NavigationBar"))
                        try { best = Math.max(best, Integer.parseInt(l.substring(l.indexOf('=') + 1).trim())); }
                        catch (NumberFormatException ignored) { }
                    layer = null;
                }
            }
            float fps = lastDump == 0 || best == 0 ? 0 : best * 1000f / (now - lastDump);
            lastDump = now;
            Shell.H.post(() -> {
                busy = false;
                if (hud != null && !pc) showFps(fps == 0 ? "--" : String.valueOf(Math.round(fps)), fps);
            });
        }).start();
    }

    private void showFps(String number, float fps) {
        SpannableStringBuilder s = new SpannableStringBuilder("FPS " + number);
        s.setSpan(new ScaleXSpan(sp.getInt("hgap", 10) / 10f), 3, 4, 0);
        if (pc) {
            if (sp.getInt("ms", 1) == 1) s.append(String.format(Locale.US, " · %.1fms", 1000 / fps));
            if (sp.getInt("ram", 1) == 1) {
                ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
                getSystemService(ActivityManager.class).getMemoryInfo(m);
                s.append(" · RAM " + (100 - m.availMem * 100 / m.totalMem) + "%");
            }
            if (sp.getInt("temp", 1) == 1) {
                Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (b != null) s.append(" · " + b.getIntExtra("temperature", 0) / 10 + "°");
            }
            if (sp.getInt("hzz", 0) == 1)
                s.append(" · " + Math.round(wm.getDefaultDisplay().getRefreshRate()) + "Hz");
        }
        hud.setText(s);
    }

    private JSONObject newText(String t) {
        JSONObject o = new JSONObject();
        try {
            o.put("t", t == null || t.trim().isEmpty() ? "Chữ mới" : t).put("s", sp.getInt("tsize", 22)).put("c", sp.getInt("tcolor", 0))
             .put("x", dp(40)).put("y", dp(120 + texts.size() * 40));
        } catch (JSONException ignored) { }
        return o;
    }

    private void loadTexts() {
        if (!texts.isEmpty()) return;
        try {
            JSONArray a = new JSONArray(sp.getString("texts", "[]"));
            for (int n = 0; n < a.length(); n++) addText(a.getJSONObject(n));
        } catch (JSONException ignored) { }
    }

    private void save() {
        JSONArray a = new JSONArray();
        for (TextView v : texts) a.put(v.getTag());
        sp.edit().putString("texts", a.toString()).apply();
    }

    private void paint(TextView v) {
        JSONObject o = (JSONObject) v.getTag();
        v.setText(o.optString("t"));
        v.setTextSize(o.optInt("s"));
        v.setTextColor(COLORS[o.optInt("c")]);
        v.setTypeface(sp.getInt("tbold", 1) == 1 ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        v.setShadowLayer(sp.getInt("tshadow", 1) == 1 ? 8 : 0, 0, 0, Color.BLACK);
        v.setBackground(sp.getInt("tbg", 0) == 1 ? bg(0xB0000000, 8) : null);
        v.setPadding(dp(6), dp(2), dp(6), dp(2));
        v.setAlpha(sp.getInt("talpha", 100) / 100f);
    }

    private void addText(JSONObject o) {
        TextView v = new TextView(this);
        v.setTag(o);
        paint(v);
        WindowManager.LayoutParams p = lp(Gravity.TOP | Gravity.LEFT, o.optInt("x"), o.optInt("y"),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        wm.addView(v, p);
        texts.add(v);
        drag(v, p, () -> editor(v), () -> {
            try { o.put("x", p.x).put("y", p.y); } catch (JSONException ignored) { }
            save();
        });
        save();
    }

    private void clearTexts() {
        closePanel();
        for (TextView v : texts) wm.removeView(v);
        texts.clear();
    }

    private void drag(View v, WindowManager.LayoutParams p, Runnable tap, Runnable moved) {
        v.setOnTouchListener(new View.OnTouchListener() {
            float x, y; int px, py; boolean drag;
            public boolean onTouch(View view, MotionEvent e) {
                float dx = e.getRawX() - x, dy = e.getRawY() - y;
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        x = e.getRawX(); y = e.getRawY(); px = p.x; py = p.y; drag = false; break;
                    case MotionEvent.ACTION_MOVE:
                        if ((drag || Math.hypot(dx, dy) > dp(8))
                                && !(texts.contains(view) && sp.getInt("tlock", 0) == 1)) {
                            drag = true;
                            p.x = px + (int) dx;
                            p.y = py + (int) dy;
                            wm.updateViewLayout(view, p);
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        if (drag) moved.run(); else tap.run();
                        break;
                }
                return true;
            }
        });
    }

    private LinearLayout card() {
        closePanel();
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(bg(0xF5FFFFFF, 18));
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        return c;
    }

    private void show(View c, int flags) {
        panel = c;
        WindowManager.LayoutParams p = lp(Gravity.CENTER, 0, 0, flags);
        p.width = dp(200);
        wm.addView(c, p);
    }

    private void closePanel() { remove(panel); panel = null; }

    private void item(LinearLayout c, String label, Runnable r) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextColor(0xFF14151A);
        b.setTextSize(14);
        b.setGravity(Gravity.CENTER);
        b.setBackground(bg(0xFFEEF0F4, 10));
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(36));
        p.topMargin = dp(5);
        c.addView(b, p);
    }

    private void small(LinearLayout row, String label, Runnable r) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setTextSize(13);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setBackground(bg(0xFF242630, 7));
        b.setOnClickListener(x -> r.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(30), 1);
        p.setMargins(dp(2), dp(2), dp(2), 0);
        row.addView(b, p);
    }

    private void editor(TextView v) {
        JSONObject o = (JSONObject) v.getTag();
        LinearLayout c = card();
        c.setBackground(bg(0xF2121319, 12));
        c.setPadding(dp(6), dp(4), dp(6), dp(6));
        EditText in = new EditText(this);
        in.setTextColor(Color.WHITE);
        in.setTextSize(14);
        in.setSingleLine(true);
        in.setText(o.optString("t"));
        c.addView(in);
        Runnable apply = () -> {
            try { String t = in.getText().toString(); o.put("t", t.trim().isEmpty() ? "Chữ mới" : t); } catch (JSONException ignored) { }
            paint(v);
            save();
        };
        LinearLayout r = line(c);
        small(r, "A−", () -> { bump(o, "s", Math.max(10, o.optInt("s") - 2)); apply.run(); });
        small(r, "A+", () -> { bump(o, "s", Math.min(60, o.optInt("s") + 2)); apply.run(); });
        small(r, "Màu", () -> { bump(o, "c", (o.optInt("c") + 1) % COLORS.length); apply.run(); });
        small(r, "Xoá", () -> { closePanel(); remove(v); texts.remove(v); save(); update(); });
        r = line(c);
        small(r, "+ Thêm", () -> { apply.run(); closePanel(); addText(newText("Chữ mới")); update(); });
        small(r, "✓ Xong", () -> { apply.run(); closePanel(); update(); });
        show(c, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
    }

    private void bump(JSONObject o, String k, int n) {
        try { o.put(k, n); } catch (JSONException ignored) { }
    }

    private void showBubble() {
        bubble = new ImageView(this);
        bubble.setImageResource(R.drawable.icon);
        bubble.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bubble.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline out) { out.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        bubble.setClipToOutline(true);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(2), 0xFFFF2D46);
        bubble.setForeground(ring);
        WindowManager.LayoutParams p = lp(Gravity.TOP | Gravity.LEFT, 0, dp(220),
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        wm.addView(bubble, p);
        styleBubble();
        bubble.setScaleX(0);
        bubble.setScaleY(0);
        bubble.animate().scaleX(1).scaleY(1).setDuration(350)
                .setInterpolator(new android.view.animation.OvershootInterpolator()).start();
        drag(bubble, p, () -> {
            bubble.animate().rotationBy(360).setDuration(400).start(); if (panel == null) menu(); else closePanel(); }, () -> {
            // Thả tay thì hít vào cạnh gần nhất
            int w = getResources().getDisplayMetrics().widthPixels;
            p.x = p.x + p.width / 2 < w / 2 ? 0 : w - p.width;
            wm.updateViewLayout(bubble, p);
        });
    }

    private void styleBubble() {
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) bubble.getLayoutParams();
        p.width = p.height = dp(sp.getInt("bsize", 36));
        bubble.setAlpha(sp.getInt("balpha", 90) / 100f);
        wm.updateViewLayout(bubble, p);
    }

    private LinearLayout line(LinearLayout parent) {
        LinearLayout l = new LinearLayout(this);
        parent.addView(l, new LinearLayout.LayoutParams(-1, -2));
        return l;
    }

    private void chip(LinearLayout row, String label, boolean on, Runnable r) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(bg(on ? 0xFFE0102F : 0xFF242630, 8));
        t.setOnClickListener(v -> { closePanel(); r.run(); update(); });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(28), 1);
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        row.addView(t, p);
    }

    private void menu() {
        LinearLayout c = card();
        c.setBackground(bg(0xF2121319, 14));
        c.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout r = line(c);
        chip(r, "FPS Game", hud != null && !pc, () -> { if (hud != null && !pc) hideHud(); else showHud(false); });
        chip(r, "FPS PC", hud != null && pc, () -> { if (hud != null && pc) hideHud(); else showHud(true); });
        r = line(c);
        chip(r, "Chữ nổi", !texts.isEmpty(), () -> {
            if (texts.isEmpty()) { loadTexts(); if (texts.isEmpty()) addText(newText("LSUPRA")); }
            else clearTexts();
        });
        chip(r, "Đọc cmt", sp.getInt("cm", 0) == 1, () -> {
            sp.edit().putInt("cm", 1 - sp.getInt("cm", 0)).apply();
            if (CommentService.instance == null) Toast.makeText(this, "Hãy bật quyền Trợ năng trong app", Toast.LENGTH_SHORT).show();
        });
        r = line(c);
        chip(r, "Ẩn bóng", false, () -> { remove(bubble); bubble = null; });
        r = line(c);
        for (int n : new int[]{60, 90, 120, 144})
            chip(r, String.valueOf(n), false, () -> new Thread(() -> {
                String res = Shell.hz(n);
                Shell.H.post(() -> Toast.makeText(this, res.equals("OK") ? "Đã ép " + n + " Hz" : res, Toast.LENGTH_SHORT).show());
            }).start());
        WindowManager.LayoutParams b = (WindowManager.LayoutParams) bubble.getLayoutParams();
        int w = dp(156), screen = getResources().getDisplayMetrics().widthPixels;
        int x = b.x + b.width / 2 < screen / 2 ? b.x + b.width + dp(6) : b.x - w - dp(6);
        panel = c;
        WindowManager.LayoutParams p = lp(Gravity.TOP | Gravity.LEFT, x, b.y,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        p.width = w;
        c.setAlpha(0);
        c.setScaleX(0.85f);
        c.setScaleY(0.85f);
        wm.addView(c, p);
        c.animate().alpha(1).scaleX(1).scaleY(1).setDuration(180).start();
    }

    @Override public void onDestroy() {
        hideHud();
        clearTexts();
        remove(bubble);
        bubble = null;
        active = "";
        super.onDestroy();
    }
}
