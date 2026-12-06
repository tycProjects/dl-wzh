package com.skyzenhub.voiceoverlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import java.io.InputStream;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

public class FloatingVoiceService extends Service {
    private static final String CHANNEL_ID = "skyzenhub_voice_channel";
    private WindowManager windowManager;
    private View bubbleRoot;
    private View cardRoot;
    private Button micToggleBtn;

    private volatile boolean micRunning = false;
    private volatile String currentPreset = "NORMAL";
    private Thread audioThread;

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable makeBox(String bgHex, String borderHex, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(Color.parseColor(bgHex));
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(2), Color.parseColor(borderHex));
        return gd;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        Notification notif = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("SkyZenHub Voice Overlay")
                .setContentText("Bubble kontrol suara aktif di atas aplikasi")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(1, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, notif);
        }

        setupOverlayWindows();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "SkyZenHub Voice", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private void setupOverlayWindows() {
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        int layoutType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int bubbleSize = dp(52);
        int cardW = Math.min((int) (screenW * 0.84f), dp(300));

        // 1. Draggable Circular Photo Bubble
        final WindowManager.LayoutParams bubbleParams = new WindowManager.LayoutParams(
                bubbleSize, bubbleSize, layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        bubbleParams.x = dp(10);
        bubbleParams.y = dp(180);

        ImageView bubbleView = new ImageView(this);
        try (InputStream is = getAssets().open("avatar.png")) {
            Bitmap bmp = BitmapFactory.decodeStream(is);
            bubbleView.setImageBitmap(bmp);
        } catch (Exception e) {
            bubbleView.setImageResource(android.R.drawable.ic_btn_speak_now);
        }
        bubbleView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        bubbleView.setBackground(makeBox("#F7F5F0", "#0D0D0D", 99));
        bubbleView.setPadding(dp(2), dp(2), dp(2), dp(2));
        bubbleView.setClipToOutline(true);
        bubbleView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        bubbleRoot = bubbleView;

        // 2. Centered Fixed Manga Control Card (Pas di layar HP, tidak meluber)
        WindowManager.LayoutParams cardParams = new WindowManager.LayoutParams(
                cardW, WindowManager.LayoutParams.WRAP_CONTENT, layoutType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        cardParams.gravity = Gravity.CENTER;

        FrameLayout cardFrame = new FrameLayout(this);
        cardFrame.setBackground(makeBox("#F7F5F0", "#0D0D0D", 14));
        cardFrame.setVisibility(View.GONE);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));

        // Header row with X close button
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("SKYZENHUB VOICE");
        title.setTextColor(Color.parseColor("#0D0D0D"));
        title.setTextSize(13);
        title.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(tLp);
        hdr.addView(title);

        Button xBtn = new Button(this);
        xBtn.setText("X");
        xBtn.setTextSize(12);
        xBtn.setMinimumWidth(0);
        xBtn.setMinWidth(0);
        xBtn.setPadding(dp(12), dp(4), dp(12), dp(4));
        xBtn.setBackground(makeBox("#ECE9E1", "#0D0D0D", 8));
        xBtn.setTextColor(Color.parseColor("#0D0D0D"));
        xBtn.setOnClickListener(v -> cardFrame.setVisibility(View.GONE));
        hdr.addView(xBtn);
        panel.addView(hdr);

        micToggleBtn = new Button(this);
        micToggleBtn.setText("AKTIFKAN MIC REAL-TIME");
        micToggleBtn.setBackground(makeBox("#E11D48", "#0D0D0D", 10));
        micToggleBtn.setTextColor(Color.WHITE);
        micToggleBtn.setTextSize(12);
        micToggleBtn.setTypeface(null, Typeface.BOLD);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLp.topMargin = dp(10);
        mLp.bottomMargin = dp(8);
        micToggleBtn.setLayoutParams(mLp);
        micToggleBtn.setOnClickListener(v -> toggleMicAudio());
        panel.addView(micToggleBtn);

        // 2-column preset grid
        String[][] rows = {{"NORMAL", "ROBOT"}, {"DEEP", "CHIPMUNK"}, {"RADIO", "ECHO"}};
        for (String[] pair : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(6);
            row.setLayoutParams(rLp);
            for (int c = 0; c < 2; c++) {
                final String p = pair[c];
                Button b = new Button(this);
                b.setText(p);
                b.setBackground(makeBox("#FFFFFF", "#0D0D0D", 8));
                b.setTextColor(Color.parseColor("#0D0D0D"));
                b.setTextSize(11);
                b.setTypeface(null, Typeface.BOLD);
                LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 0) bLp.rightMargin = dp(6);
                b.setLayoutParams(bLp);
                b.setOnClickListener(v -> currentPreset = p);
                row.addView(b);
            }
            panel.addView(row);
        }

        Button closeSvcBtn = new Button(this);
        closeSvcBtn.setText("MATIKAN BUBBLE");
        closeSvcBtn.setBackground(makeBox("#0D0D0D", "#0D0D0D", 10));
        closeSvcBtn.setTextColor(Color.WHITE);
        closeSvcBtn.setTextSize(11);
        closeSvcBtn.setTypeface(null, Typeface.BOLD);
        closeSvcBtn.setOnClickListener(v -> stopSelf());
        panel.addView(closeSvcBtn);

        cardFrame.addView(panel);
        cardRoot = cardFrame;

        // Drag bubble & tap to open/close centered fixed card
        bubbleView.setOnTouchListener(new View.OnTouchListener() {
            private int initX, initY;
            private float touchX, touchY;
            private boolean moved = false;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX = bubbleParams.x;
                        initY = bubbleParams.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = (int) (event.getRawX() - touchX);
                        int dy = (int) (event.getRawY() - touchY);
                        if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true;
                        bubbleParams.x = initX + dx;
                        bubbleParams.y = initY + dy;
                        windowManager.updateViewLayout(bubbleRoot, bubbleParams);
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) {
                            cardRoot.setVisibility(
                                    cardRoot.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                        }
                        return true;
                }
                return false;
            }
        });

        windowManager.addView(bubbleRoot, bubbleParams);
        windowManager.addView(cardRoot, cardParams);
    }

    private void toggleMicAudio() {
        if (micRunning) {
            stopMicAudio();
        } else {
            startMicAudio();
        }
    }

    private void startMicAudio() {
        micRunning = true;
        micToggleBtn.setText("MATIKAN MIC REAL-TIME");
        micToggleBtn.setBackground(makeBox("#16A34A", "#0D0D0D", 10));

        audioThread = new Thread(() -> {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
            int sampleRate = 44100;
            int minBuf = AudioRecord.getMinBufferSize(
                    sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int bufSamples = Math.max(1024, minBuf / 2);

            AudioRecord recorder = new AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufSamples * 2);

            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();

            short[] inBuf = new short[bufSamples];
            short[] outBuf = new short[bufSamples];
            short[] echoRing = new short[8820];
            int echoIdx = 0;
            double robotPhase = 0;

            recorder.startRecording();
            track.play();

            while (micRunning) {
                int read = recorder.read(inBuf, 0, inBuf.length);
                if (read <= 0) continue;

                String mode = currentPreset;
                for (int i = 0; i < read; i++) {
                    float s = inBuf[i] * 1.6f;
                    if ("ROBOT".equals(mode)) {
                        double mod = Math.sin(2.0 * Math.PI * 55.0 * robotPhase / sampleRate);
                        robotPhase += 1.0;
                        s = (float) (s * mod);
                    } else if ("RADIO".equals(mode)) {
                        s = Math.max(-14000f, Math.min(14000f, s * 2.0f));
                    } else if ("ECHO".equals(mode)) {
                        float delayed = echoRing[echoIdx];
                        float mixed = s + delayed * 0.45f;
                        echoRing[echoIdx] = (short) Math.max(-32767, Math.min(32767, mixed));
                        echoIdx = (echoIdx + 1) % echoRing.length;
                        s = mixed;
                    } else if ("DEEP".equals(mode)) {
                        int srcIdx = (int) (i * 0.72);
                        s = inBuf[Math.min(read - 1, srcIdx)] * 1.6f;
                    } else if ("CHIPMUNK".equals(mode)) {
                        int srcIdx = (int) ((i * 1.45) % read);
                        s = inBuf[srcIdx] * 1.6f;
                    }
                    outBuf[i] = (short) Math.max(-32767, Math.min(32767, s));
                }
                track.write(outBuf, 0, read);
            }

            recorder.stop();
            recorder.release();
            track.stop();
            track.release();
        });
        audioThread.start();
    }

    private void stopMicAudio() {
        micRunning = false;
        if (micToggleBtn != null) {
            micToggleBtn.setText("AKTIFKAN MIC REAL-TIME");
            micToggleBtn.setBackground(makeBox("#E11D48", "#0D0D0D", 10));
        }
    }

    @Override
    public void onDestroy() {
        stopMicAudio();
        if (bubbleRoot != null && windowManager != null) windowManager.removeView(bubbleRoot);
        if (cardRoot != null && windowManager != null) windowManager.removeView(cardRoot);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
