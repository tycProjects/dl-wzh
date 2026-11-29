package com.faris.island.engine.art;

/** Tes logika murni untuk ArtworkPolicy. Jalankan: lihat README di tools/engine-tests. */
public final class ArtworkPolicyTest {
    private static int failures = 0;

    private static void check(String name, boolean ok) {
        if (!ok) { failures++; System.out.println("FAIL " + name); }
        else System.out.println("ok   " + name);
    }

    public static void main(String[] args) {
        ArtworkPolicy.Decision d;

        // Layar hidup: selalu KEEP.
        d = ArtworkPolicy.decide(true, true, false, 0, 999_999, false, true);
        check("screen on keeps", d.action == ArtworkPolicy.KEEP);

        // Tidak ada artwork: tidak ada yang dilepas.
        d = ArtworkPolicy.decide(false, false, false, 999_999, 999_999, false, true);
        check("no art keeps", d.action == ArtworkPolicy.KEEP);

        // Layar mati belum cukup lama: RECHECK sisa waktu, bukan RELEASE.
        long idlePlaying = ArtworkPolicy.idleDelayMs(false, true);
        d = ArtworkPolicy.decide(false, true, false, 5_000, 999_999, false, true);
        check("early screen-off rechecks", d.action == ArtworkPolicy.RECHECK);
        check("recheck delay is remaining idle", d.delayMs == idlePlaying - 5_000);

        // Lewat jeda idle, artwork sudah lama: RELEASE.
        d = ArtworkPolicy.decide(false, true, false, idlePlaying, 999_999, false, true);
        check("idle and old releases", d.action == ArtworkPolicy.RELEASE);

        // Low-End memakai jeda lebih pendek.
        check("low-end idle is shorter",
              ArtworkPolicy.idleDelayMs(true, true) < ArtworkPolicy.idleDelayMs(false, true));
        check("paused idle is shorter than playing",
              ArtworkPolicy.idleDelayMs(false, false) < ArtworkPolicy.idleDelayMs(false, true));

        // Dekode sedang berjalan: jangan lepas, cek lagi sebentar.
        d = ArtworkPolicy.decide(false, true, true, idlePlaying, 999_999, false, true);
        check("decode in flight rechecks", d.action == ArtworkPolicy.RECHECK
                && d.delayMs == ArtworkPolicy.RECHECK_DECODE_MS);

        // Artwork baru belum bertahan minimal: cek lagi, jangan lepas (anti churn).
        d = ArtworkPolicy.decide(false, true, false, idlePlaying, 3_000, false, true);
        check("young art rechecks", d.action == ArtworkPolicy.RECHECK);
        check("young art delay is remaining hold",
              d.delayMs == ArtworkPolicy.MIN_HOLD_MS - 3_000);

        // Setelah masa tahan terpenuhi: RELEASE.
        d = ArtworkPolicy.decide(false, true, false, idlePlaying, ArtworkPolicy.MIN_HOLD_MS, false, true);
        check("hold reached releases", d.action == ArtworkPolicy.RELEASE);

        System.out.println(failures == 0 ? "ALL PASS" : failures + " FAILED");
        if (failures != 0) System.exit(1);
    }
}
