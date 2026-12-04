package com.irham.blastbot;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.WindowManager;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.PixelFormat;

import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    public static final String ACTION_START = "com.irham.blastbot.action.START_CAPTURE";
    public static final String ACTION_STOP = "com.irham.blastbot.action.STOP_CAPTURE";
    public static final String EXTRA_RESULT_CODE = "result_code";
    public static final String EXTRA_RESULT_DATA = "result_data";
    private static final String CHANNEL_ID = "blastbot_capture";
    private static final int NOTIFICATION_ID = 4107;

    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private HandlerThread imageThread;
    private Handler imageHandler;
    private final BoardScanner scanner = new BoardScanner();
    private long lastAnalysisAt = 0L;
    private String lastActionFingerprint = null;
    private long lastActionAt = 0L;
    private long nextAutoActionAt = 0L;
    private String stableFingerprint = null;
    private int stableScanCount = 0;
    private int displayWidth;
    private int displayHeight;
    private int analysisWidth;
    private int analysisHeight;
    private int analysisContentWidth;
    private int analysisContentHeight;
    private boolean captureStarted = false;
    private int seenRunGeneration = -1;

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override public void onStop() {
            BotController.captureReady = false;
            BotController.stop("Screen capture dihentikan oleh Android.");
            stopSelf();
        }
    };

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            BotController.captureReady = false;
            BotController.stop("Screen capture dihentikan.");
            stopSelf();
            return START_NOT_STICKY;
        }
        if (captureStarted) return START_STICKY;

        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        Intent resultData;
        if (Build.VERSION.SDK_INT >= 33) {
            resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent.class);
        } else {
            //noinspection deprecation
            resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        }
        if (resultData == null || resultCode == 0) {
            BotController.captureReady = false;
            BotController.stop("Izin screen capture tidak diterima.");
            stopSelf();
            return START_NOT_STICKY;
        }

        try {
            createNotificationChannel();
            Notification notification = buildNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }

            MediaProjectionManager manager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            mediaProjection = manager.getMediaProjection(resultCode, resultData);
            if (mediaProjection == null) throw new IllegalStateException("MediaProjection tidak tersedia");
            mediaProjection.registerCallback(projectionCallback, new Handler(getMainLooper()));
            startCapturePipeline();
            captureStarted = true;
            BotController.captureReady = true;
            BotController.status = "Screen capture aktif. Buka Block Blast lalu tekan Mulai.";
        } catch (Exception error) {
            BotController.captureReady = false;
            BotController.stop("Gagal memulai screen capture: " + safeMessage(error));
            stopSelf();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private void startCapturePipeline() {
        DisplayMetrics metrics = new DisplayMetrics();
        WindowManager windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        Display display = windowManager.getDefaultDisplay();
        display.getRealMetrics(metrics);
        displayWidth = Math.max(1, metrics.widthPixels);
        displayHeight = Math.max(1, metrics.heightPixels);

        boolean autoResolution = SettingsStore.isAutoResolution(this);
        int requestedWidth = autoResolution ? displayWidth : SettingsStore.getReferenceWidth(this);
        int requestedHeight = autoResolution ? displayHeight : SettingsStore.getReferenceHeight(this);

        // Bound analysis memory while preserving the requested aspect ratio.
        final long maxAnalysisPixels = 8_000_000L;
        long requestedPixels = (long) requestedWidth * requestedHeight;
        if (requestedPixels > maxAnalysisPixels) {
            double reduction = Math.sqrt(maxAnalysisPixels / (double) requestedPixels);
            requestedWidth = Math.max(240, (int) Math.floor(requestedWidth * reduction));
            requestedHeight = Math.max(400, (int) Math.floor(requestedHeight * reduction));
        }
        analysisWidth = requestedWidth;
        analysisHeight = requestedHeight;

        // Fit the real display into the analysis canvas without stretching the game board.
        float fit = Math.min(analysisWidth / (float) displayWidth,
                analysisHeight / (float) displayHeight);
        analysisContentWidth = Math.max(1, Math.round(displayWidth * fit));
        analysisContentHeight = Math.max(1, Math.round(displayHeight * fit));
        BotController.analysisOffsetX = (analysisWidth - analysisContentWidth) * 0.5f;
        BotController.analysisOffsetY = (analysisHeight - analysisContentHeight) * 0.5f;
        BotController.scaleX = displayWidth / (float) analysisContentWidth;
        BotController.scaleY = displayHeight / (float) analysisContentHeight;
        if (analysisContentWidth < 240 || analysisContentHeight < 400) {
            throw new IllegalArgumentException("Resolusi analisis terlalu kecil setelah rasio layar disesuaikan. Gunakan Auto atau dimensi yang sesuai rasio layar.");
        }

        imageThread = new HandlerThread("BlastBotImageReader");
        imageThread.start();
        imageHandler = new Handler(imageThread.getLooper());
        imageReader = ImageReader.newInstance(displayWidth, displayHeight, PixelFormat.RGBA_8888, 3);
        imageReader.setOnImageAvailableListener(reader -> onImageAvailable(reader), imageHandler);
        virtualDisplay = mediaProjection.createVirtualDisplay(
                "BlastBotScreenCapture", displayWidth, displayHeight, metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(), null, imageHandler);
        if (virtualDisplay == null) throw new IllegalStateException("VirtualDisplay gagal dibuat");
    }

    private void onImageAvailable(ImageReader reader) {
        Image image = null;
        Bitmap fullBitmap = null;
        Bitmap analysisBitmap = null;
        Bitmap scaledBitmap = null;
        int frameGeneration = -1;
        try {
            // Snapshot the session before acquiring the frame. If Stop/Start happens
            // while ImageReader is handing over an image, that old frame is discarded.
            frameGeneration = BotController.runGeneration;
            image = reader.acquireLatestImage();
            if (image == null || !BotController.running
                    || BotController.runGeneration != frameGeneration) return;
            long now = System.currentTimeMillis();
            long analysisInterval = Math.max(250L, Math.min(650L, BotController.speedMs));
            if (now - lastAnalysisAt < analysisInterval) return;
            lastAnalysisAt = now;
            if (BotController.overlayMenuVisible) {
                BotController.status = "Menu overlay terbuka. Tutup menu atau konfirmasi langkah untuk melanjutkan.";
                return;
            }
            BotController.status = "Mengambil tangkapan layar…";
            fullBitmap = imageToBitmap(image);
            if (fullBitmap == null) {
                stableFingerprint = null;
                stableScanCount = 0;
                BotController.publish(null, null);
                BotController.status = "Gagal membaca tangkapan layar. Mencoba frame berikutnya…";
                return;
            }

            if (analysisWidth == displayWidth && analysisHeight == displayHeight
                    && BotController.analysisOffsetX == 0f && BotController.analysisOffsetY == 0f) {
                analysisBitmap = fullBitmap;
            } else {
                scaledBitmap = Bitmap.createScaledBitmap(fullBitmap, analysisContentWidth,
                        analysisContentHeight, true);
                analysisBitmap = Bitmap.createBitmap(analysisWidth, analysisHeight,
                        Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(analysisBitmap);
                canvas.drawColor(0xFF101820);
                canvas.drawBitmap(scaledBitmap, BotController.analysisOffsetX,
                        BotController.analysisOffsetY, null);
            }

            if (seenRunGeneration != frameGeneration) {
                seenRunGeneration = frameGeneration;
                lastActionFingerprint = null;
                stableFingerprint = null;
                stableScanCount = 0;
                nextAutoActionAt = now;
            }

            BotController.status = "Scanning papan dan tiga kepingan…";
            BoardScanner.ScanResult scan = scanner.scan(analysisBitmap);
            if (scan == null) {
                stableFingerprint = null;
                stableScanCount = 0;
                BotController.publish(null, null);
                return;
            }
            if (scan.fingerprint.equals(stableFingerprint)) {
                stableScanCount++;
            } else {
                stableFingerprint = scan.fingerprint;
                stableScanCount = 1;
            }
            if (stableScanCount < 2) {
                // Require two matching captures before a placement can be highlighted or dragged.
                BotController.publish(null, null);
                BotController.status = "Memastikan hasil scanning stabil…";
                return;
            }

            // A Stop/Start tap may occur while the frame is being analyzed. Never use that old frame
            // to dispatch a gesture in a newer run.
            if (!BotController.running || BotController.runGeneration != frameGeneration) return;
            BotController.status = "Menghitung posisi penempatan yang legal…";
            BlastSolver.Plan plan = BlastSolver.solve(scan.board, scan.pieces);
            if (!BotController.running || BotController.runGeneration != frameGeneration) return;
            BotController.publish(scan, plan);
            processPlayState(scan, plan, now, frameGeneration);
        } catch (Throwable error) {
            // A stale frame must not overwrite the status or scan state of a newer run.
            if (frameGeneration >= 0 && (!BotController.running
                    || BotController.runGeneration != frameGeneration)) return;
            stableFingerprint = null;
            stableScanCount = 0;
            BotController.publish(null, null);
            BotController.status = "Gagal saat scanning: " + safeMessage(error);
        } finally {
            if (scaledBitmap != null && !scaledBitmap.isRecycled()) scaledBitmap.recycle();
            if (analysisBitmap != null && analysisBitmap != fullBitmap && !analysisBitmap.isRecycled()) analysisBitmap.recycle();
            if (fullBitmap != null && !fullBitmap.isRecycled()) fullBitmap.recycle();
            if (image != null) image.close();
        }
    }

    private Bitmap imageToBitmap(Image image) {
        if (image == null || image.getFormat() != PixelFormat.RGBA_8888) return null;
        Image.Plane[] planes = image.getPlanes();
        if (planes == null || planes.length != 1) return null;

        Image.Plane plane = planes[0];
        ByteBuffer buffer = plane.getBuffer().duplicate().slice();
        int pixelStride = plane.getPixelStride();
        int rowStride = plane.getRowStride();
        int width = image.getWidth();
        int height = image.getHeight();
        if (pixelStride != 4 || rowStride < (long) width * pixelStride
                || width <= 0 || height <= 0) return null;

        long lastPixelEnd = (long) (height - 1) * rowStride
                + (long) (width - 1) * pixelStride + 4L;
        if (lastPixelEnd > buffer.limit()) return null;
        long pixelCount = (long) width * height;
        if (pixelCount > Integer.MAX_VALUE) return null;

        int[] pixels = new int[(int) pixelCount];
        int target = 0;
        for (int y = 0; y < height; y++) {
            int rowStart = y * rowStride;
            for (int x = 0; x < width; x++) {
                int offset = rowStart + x * pixelStride;
                int red = buffer.get(offset) & 0xFF;
                int green = buffer.get(offset + 1) & 0xFF;
                int blue = buffer.get(offset + 2) & 0xFF;
                pixels[target++] = 0xFF000000 | (red << 16) | (green << 8) | blue;
            }
        }
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height);
        return bitmap;
    }

    private void processPlayState(BoardScanner.ScanResult scan, BlastSolver.Plan plan, long now,
                                  int frameGeneration) {
        if (!BotController.running || BotController.runGeneration != frameGeneration || scan == null) return;
        // Re-check after image analysis to close the race where the panel opens mid-scan.
        if (BotController.overlayMenuVisible) {
            BotController.status = "Menu overlay terbuka. Tutup menu atau konfirmasi langkah untuk melanjutkan.";
            return;
        }
        if (scan.pieces.isEmpty()) {
            BotController.status = "Papan terbaca. Menunggu kepingan muncul di tray…";
            return;
        }
        if (plan == null || !plan.hasMove()) {
            BotController.stop("Tidak ada penempatan legal. Periksa apakah permainan sudah berakhir.");
            return;
        }
        if (BotController.gestureInFlight) {
            if (now - lastActionAt > 3000L) {
                BotController.stop("Gerakan drag tidak mengirim callback. Auto Play dihentikan demi keamanan.");
            }
            return;
        }

        if (lastActionFingerprint != null && !scan.fingerprint.equals(lastActionFingerprint)) {
            // The board/tray changed after the previous move, so a new action is safe to plan.
            lastActionFingerprint = null;
        }

        if (BotController.recommendationMode) {
            if (!BotController.confirmRequested) return;
            if (lastActionFingerprint != null) {
                long settleTimeout = Math.max(2500L, BotController.speedMs + 1500L);
                if (now - lastActionAt < settleTimeout) {
                    BotController.status = "Menunggu perubahan papan sebelum konfirmasi berikutnya…";
                    return;
                }
                BotController.stop("Papan belum berubah setelah drag. Langkah tidak diulang demi mencegah gerakan ganda.");
                return;
            }
            if (!BotController.consumeConfirmation()) return;
            dispatchFirstMove(scan, plan, now, frameGeneration);
            return;
        }

        if (lastActionFingerprint != null) {
            long settleTimeout = Math.max(2500L, BotController.speedMs + 1500L);
            if (now - lastActionAt < settleTimeout) return;
            BotController.stop("Papan belum berubah setelah drag. Auto Play dihentikan agar tidak mengirim langkah ganda.");
            return;
        }

        if (now < nextAutoActionAt) return;
        dispatchFirstMove(scan, plan, now, frameGeneration);
    }

    private void dispatchFirstMove(BoardScanner.ScanResult scan, BlastSolver.Plan plan, long now,
                                   int generation) {
        if (plan == null || plan.moves.isEmpty() || scan == null || scan.boardBounds == null) return;
        BlastSolver.Move move = plan.moves.get(0);
        if (move.piece == null || move.piece.cells.isEmpty()) {
            if (BotController.runGeneration == generation && BotController.running) {
                BotController.stop("Data kepingan tidak valid. Auto Play dihentikan.");
            }
            return;
        }

        float cell = scan.cellSize;
        // Reject coordinates that do not point from the visible tray into the board.
        // This is deliberately conservative: a missed move is safer than a random swipe.
        float boardBottom = scan.boardBounds.bottom;
        float trayLimit = boardBottom + cell * 4.5f;
        if (!Float.isFinite(move.piece.sourceX) || !Float.isFinite(move.piece.sourceY)
                || move.piece.sourceY <= boardBottom + cell * 0.10f
                || move.piece.sourceY >= trayLimit
                || move.piece.sourceX < 0f || move.piece.sourceX >= analysisWidth
                || move.piece.sourceY < 0f || move.piece.sourceY >= analysisHeight) {
            if (BotController.running && BotController.runGeneration == generation) {
                BotController.stop("Koordinat kepingan di tray tidak valid. Scan dihentikan agar tidak salah geser.");
            }
            return;
        }
        float targetX = (scan.boardBounds.left + (move.col + move.piece.anchorCol + 0.5f) * cell
                - BotController.analysisOffsetX) * BotController.scaleX;
        float targetY = (scan.boardBounds.top + (move.row + move.piece.anchorRow + 0.5f) * cell
                - BotController.analysisOffsetY) * BotController.scaleY;
        float sourceX = (move.piece.sourceX - BotController.analysisOffsetX) * BotController.scaleX;
        float sourceY = (move.piece.sourceY - BotController.analysisOffsetY) * BotController.scaleY;
        // Do not clamp an invalid point to a screen edge; that would turn a bad
        // detection into a valid-looking but unrelated drag.
        if (!Float.isFinite(sourceX) || !Float.isFinite(sourceY)
                || !Float.isFinite(targetX) || !Float.isFinite(targetY)
                || sourceX < 1f || sourceX >= displayWidth - 1f
                || sourceY < 1f || sourceY >= displayHeight - 1f
                || targetX < 1f || targetX >= displayWidth - 1f
                || targetY < 1f || targetY >= displayHeight - 1f) {
            if (BotController.running && BotController.runGeneration == generation) {
                BotController.stop("Koordinat drag di luar layar. Scan dihentikan demi keamanan.");
            }
            return;
        }

        // Commit the duplicate-drag guard before dispatchGesture can post its callback.
        // The callback and Stop/Start methods use the same lock, preventing a very fast
        // callback from clearing gestureInFlight before lastActionFingerprint is stored.
        synchronized (BotController.class) {
            if (!BotController.running || BotController.runGeneration != generation
                    || BotController.overlayMenuVisible || BotController.gestureInFlight) return;

            BotController.status = "Menyiapkan drag kepingan " + (move.trayIndex + 1) + "…";
            BotController.gestureInFlight = true;
            lastActionFingerprint = scan.fingerprint;
            lastActionAt = now;
            nextAutoActionAt = now + BotController.speedMs;

            boolean queued = GameAccessibilityService.performDrag(
                    sourceX, sourceY, targetX, targetY, generation);
            if (!queued) {
                if (BotController.running && BotController.runGeneration == generation) {
                    BotController.gestureInFlight = false;
                    lastActionFingerprint = null;
                    BotController.stop("Tidak bisa mengirim drag. Aktifkan izin Aksesibilitas BlastBot.");
                }
                return;
            }
            if (BotController.running && BotController.runGeneration == generation) {
                BotController.status = "Sedang menyeret block " + (move.trayIndex + 1) + " ke baris "
                        + (move.row + 1) + ", kolom " + (move.col + 1) + "…";
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "BlastBot Screen Capture", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Notifikasi saat BlastBot membaca layar Block Blast.");
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent launch = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 1, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        return builder.setContentTitle("BlastBot aktif")
                .setContentText("Screen capture berjalan untuk membaca papan Block Blast.")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .build();
    }

    private String safeMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.trim().isEmpty() ? error.getClass().getSimpleName() : message;
    }

    private float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public void onDestroy() {
        BotController.stop("Screen capture berhenti.");
        BotController.captureReady = false;
        if (virtualDisplay != null) virtualDisplay.release();
        if (imageReader != null) imageReader.close();
        if (mediaProjection != null) {
            try { mediaProjection.unregisterCallback(projectionCallback); } catch (Exception ignored) { }
            mediaProjection.stop();
        }
        if (imageThread != null) imageThread.quitSafely();
        stopForeground(true);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
