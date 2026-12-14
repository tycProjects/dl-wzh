package com.lsupra.screenbuff;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.view.accessibility.*;
import java.util.*;

// Đọc comment đang hiện trên màn live TikTok
public class CommentService extends AccessibilityService {
    static volatile CommentService instance;
    static volatile String last = "";
    static volatile boolean seenBox;
    private final LinkedHashSet<String> seen = new LinkedHashSet<>();
    private TextToSpeech tts;
    private boolean ready;
    private long scanned, busyUntil;

    @Override protected void onServiceConnected() {
        instance = this;
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS)
                ready = tts.setLanguage(new Locale("vi", "VN")) >= 0;
        });
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        SharedPreferences sp = getSharedPreferences("s", 0);
        if (sp.getInt("cm", 0) == 0) { if (tts != null && tts.isSpeaking()) tts.stop(); return; }
        long now = SystemClock.elapsedRealtime();
        if (now - scanned < 600) return;
        scanned = now;
        // Tự tìm mọi cửa sổ của TikTok, kể cả khung chat nổi trên game
        int h = getResources().getDisplayMetrics().heightPixels;
        boolean found = false;
        for (AccessibilityWindowInfo win : getWindows()) {
            AccessibilityNodeInfo root = win.getRoot();
            if (root == null || root.getPackageName() == null) continue;
            String pkg = root.getPackageName().toString();
            if (win.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD || !allowed(pkg, sp)) continue;
            Rect r = new Rect();
            win.getBoundsInScreen(r);
            boolean floating = r.height() < h * 0.75f;
            int lists = find(root, sp, floating ? 0 : (int) (h * 0.4f), 0);
            found |= floating || lists > 0;
            // Khung nổi không có danh sách cuộn: đọc từng dòng chữ có từ 2 từ trở lên
            if (floating && lists == 0) {
                List<String> parts = new ArrayList<>();
                texts(root, parts, 0);
                for (String p : parts) if (p.contains(" ")) read(Collections.singletonList(p), sp);
            }
        }
        seenBox = found;
    }

    // Chỉ đọc gói TikTok đã chọn: 0 = tự động, 1 = trill, 2 = musically
    private boolean allowed(String pkg, SharedPreferences sp) {
        int c = sp.getInt("cmpkg", 0);
        return (c != 2 && pkg.equals("com.ss.android.ugc.trill"))
                || (c != 1 && pkg.equals("com.zhiliaoapp.musically"));
    }

    // Trả về số danh sách cuộn được (vùng comment) tìm thấy
    private int find(AccessibilityNodeInfo n, SharedPreferences sp, int minTop, int depth) {
        if (n == null || depth > 40) return 0;
        Rect r = new Rect();
        n.getBoundsInScreen(r);
        if (n.isScrollable() && n.isVisibleToUser() && r.top >= minTop) {
            for (int i = 0; i < n.getChildCount(); i++) {
                List<String> parts = new ArrayList<>();
                texts(n.getChild(i), parts, 0);
                if (!parts.isEmpty()) read(parts, sp);
            }
            return 1;
        }
        int count = 0;
        for (int i = 0; i < n.getChildCount(); i++) count += find(n.getChild(i), sp, minTop, depth + 1);
        return count;
    }

    private void texts(AccessibilityNodeInfo n, List<String> out, int depth) {
        if (n == null || depth > 10 || !n.isVisibleToUser() || n.isEditable() || n.isPassword()) return;
        CharSequence t = n.getText() != null ? n.getText() : n.getContentDescription();
        if (t != null && t.toString().trim().length() > 0) out.add(t.toString().trim());
        for (int i = 0; i < n.getChildCount(); i++) texts(n.getChild(i), out, depth + 1);
    }

    private void read(List<String> parts, SharedPreferences sp) {
        String all = String.join(" ", parts);
        if (!seen.add(all)) return;
        if (seen.size() > 300) seen.remove(seen.iterator().next());
        String say = all;
        if (parts.size() > 1) {
            String msg = String.join(" ", parts.subList(1, parts.size()));
            say = sp.getInt("cmname", 1) == 1 ? parts.get(0) + " nói: " + msg : msg;
        }
        String low = say.toLowerCase();
        for (String w : sp.getString("cmfilter", "").toLowerCase().split(","))
            if (!w.trim().isEmpty() && low.contains(w.trim())) return;
        speak(say.length() > 140 ? say.substring(0, 140) : say);
    }

    void speak(String s) {
        if (!ready) { last = "Máy chưa có giọng đọc tiếng Việt"; return; }
        long now = SystemClock.elapsedRealtime();
        // Comment dồn dập thì bỏ bớt để không đọc trễ quá xa
        if (busyUntil - now > 12000) return;
        int rate = getSharedPreferences("s", 0).getInt("cmrate", 110);
        busyUntil = Math.max(busyUntil, now) + s.length() * 8000L / rate;
        tts.setSpeechRate(rate / 100f);
        tts.speak(s, TextToSpeech.QUEUE_ADD, null, "c" + now);
        last = s;
    }

    @Override public void onInterrupt() { if (tts != null) tts.stop(); }

    @Override public void onDestroy() {
        instance = null;
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
