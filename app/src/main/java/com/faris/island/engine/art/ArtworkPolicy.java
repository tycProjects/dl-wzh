package com.faris.island.engine.art;

/**
 * Otak untuk artwork lagu: kapan salinan artwork boleh dilepas dari RAM.
 *
 * Murni logika waktu. Tanpa Android, tanpa bitmap, tanpa thread. Kotlin (ArtworkBrain)
 * memanggil {@link #decide} hanya pada transisi layar mati dan pada jadwal satu kali
 * yang diminta hasil sebelumnya (RECHECK), jadi tidak ada polling.
 *
 * Aturan:
 *  - layar hidup: selalu KEEP, artwork dibutuhkan UI;
 *  - layar mati, belum melewati jeda idle: RECHECK sisa waktu (jeda lebih pendek di Low-End
 *    dan saat musik dijeda, lebih panjang saat musik berjalan karena lagu masih mungkin berlanjut);
 *  - dekode sedang berjalan: RECHECK sebentar, jangan melepas yang sedang dibangun;
 *  - artwork baru belum bertahan {@link #MIN_HOLD_MS}: RECHECK. Ini mencegah siklus
 *    dekode-lepas-dekode saat layar sering mati-hidup;
 *  - selain itu RELEASE.
 */
public final class ArtworkPolicy {

    public static final int KEEP = 0;
    public static final int RELEASE = 1;
    public static final int RECHECK = 2;

    /** Artwork baru minimal bertahan selama ini sebelum boleh dilepas. */
    public static final long MIN_HOLD_MS = 15_000L;
    /** Jeda cek ulang saat dekode masih berjalan. */
    public static final long RECHECK_DECODE_MS = 2_000L;

    private static final long IDLE_LOW_END_MS = 10_000L;
    private static final long IDLE_PAUSED_MS = 20_000L;
    private static final long IDLE_PLAYING_MS = 45_000L;

    private ArtworkPolicy() {}

    /** Berapa lama layar harus mati sebelum artwork dipertimbangkan untuk dilepas. */
    public static long idleDelayMs(boolean lowEnd, boolean playing) {
        if (lowEnd) return IDLE_LOW_END_MS;
        return playing ? IDLE_PLAYING_MS : IDLE_PAUSED_MS;
    }

    /** Hasil keputusan: aksi dan, untuk RECHECK, berapa milidetik lagi harus dicek. */
    public static final class Decision {
        public final int action;
        public final long delayMs;

        Decision(int action, long delayMs) {
            this.action = action;
            this.delayMs = delayMs;
        }
    }

    /**
     * @param screenOn        layar sedang hidup
     * @param hasArt          ada salinan artwork yang bisa dilepas
     * @param decodeInFlight  dekode artwork sedang berjalan
     * @param screenOffMs     sudah berapa lama layar mati (0 bila hidup)
     * @param artAgeMs        sudah berapa lama artwork ini tersimpan
     * @param lowEnd          mode Low-End aktif
     * @param playing         musik sedang berjalan
     */
    public static Decision decide(boolean screenOn, boolean hasArt, boolean decodeInFlight,
                                  long screenOffMs, long artAgeMs, boolean lowEnd, boolean playing) {
        if (screenOn || !hasArt) return new Decision(KEEP, 0L);
        long idle = idleDelayMs(lowEnd, playing);
        if (screenOffMs < idle) return new Decision(RECHECK, idle - screenOffMs);
        if (decodeInFlight) return new Decision(RECHECK, RECHECK_DECODE_MS);
        if (artAgeMs < MIN_HOLD_MS) return new Decision(RECHECK, MIN_HOLD_MS - artAgeMs);
        return new Decision(RELEASE, 0L);
    }
}
