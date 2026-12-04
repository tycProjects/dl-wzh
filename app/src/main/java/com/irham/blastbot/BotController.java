package com.irham.blastbot;

/** Process-wide state shared by capture, overlay and accessibility services. */
public final class BotController {
    public static volatile boolean running = false;
    public static volatile boolean gestureInFlight = false;
    public static volatile boolean confirmRequested = false;
    public static volatile boolean recommendationMode = false;
    public static volatile boolean overlayMenuVisible = false;
    public static volatile boolean captureReady = false;
    public static volatile int speedMs = 1000;
    public static volatile float scaleX = 1f;
    public static volatile float scaleY = 1f;
    public static volatile float analysisOffsetX = 0f;
    public static volatile float analysisOffsetY = 0f;
    public static volatile String status = "Siap. Buka Block Blast, lalu tekan Mulai.";
    public static volatile BoardScanner.ScanResult latestScan;
    public static volatile BlastSolver.Plan latestPlan;
    public static volatile long lastScanAt = 0L;
    public static volatile int movesCompleted = 0;
    public static volatile int runGeneration = 0;

    private BotController() { }

    public static synchronized void configure(String mode, int speed) {
        recommendationMode = SettingsStore.MODE_RECOMMEND.equals(mode);
        speedMs = Math.max(300, Math.min(2500, speed));
        confirmRequested = false;
        latestPlan = null;
        status = recommendationMode ? "Mode rekomendasi siap." : "Mode otomatis siap.";
    }

    public static synchronized void begin() {
        running = true;
        confirmRequested = false;
        gestureInFlight = false;
        latestPlan = null;
        movesCompleted = 0;
        runGeneration++;
        status = recommendationMode ? "Memindai papan untuk rekomendasi…" : "Auto Play aktif. Memindai papan…";
    }

    public static synchronized void stop(String reason) {
        running = false;
        confirmRequested = false;
        gestureInFlight = false;
        // Invalidate callbacks from a gesture started by the previous run.
        runGeneration++;
        status = reason == null ? "Auto Play dihentikan." : reason;
    }

    public static synchronized void requestConfirmation() {
        if (!running) {
            status = "Tekan Mulai terlebih dahulu.";
            return;
        }
        if (!recommendationMode) {
            status = "Ganti ke mode Rekomendasi untuk konfirmasi manual.";
            return;
        }
        if (gestureInFlight) {
            status = "Tunggu gerakan sebelumnya selesai.";
            return;
        }
        confirmRequested = true;
        status = "Konfirmasi diterima. Memastikan papan siap…";
    }

    public static synchronized void publish(BoardScanner.ScanResult scan, BlastSolver.Plan plan) {
        latestScan = scan;
        latestPlan = plan;
        lastScanAt = System.currentTimeMillis();
        if (scan == null) {
            status = running ? "Papan belum terdeteksi. Pastikan Block Blast terlihat penuh." : status;
        } else if (running && scan.pieces.isEmpty()) {
            status = "Papan terbaca. Menunggu kepingan muncul di tray…";
        } else if (running && (plan == null || !plan.hasMove())) {
            status = "Tidak ada penempatan legal yang terdeteksi.";
        } else if (running && recommendationMode && plan != null && plan.hasMove() && !confirmRequested) {
            BlastSolver.Move move = plan.moves.get(0);
            status = "Rekomendasi: tray " + (move.trayIndex + 1) + " • baris "
                    + (move.row + 1) + " • kolom " + (move.col + 1) + ". Tekan Konfirmasi.";
        }
    }

    public static synchronized boolean consumeConfirmation() {
        if (!confirmRequested || !running || !recommendationMode || gestureInFlight) return false;
        confirmRequested = false;
        return true;
    }

    public static synchronized void onGestureFinished(int generation, boolean success) {
        if (generation != runGeneration || !running) return;
        gestureInFlight = false;
        if (success) {
            movesCompleted++;
            status = "Gerakan dikirim. Memeriksa papan lagi…";
        } else {
            stop("Gerakan gagal. Periksa izin Aksesibilitas.");
        }
    }
}
