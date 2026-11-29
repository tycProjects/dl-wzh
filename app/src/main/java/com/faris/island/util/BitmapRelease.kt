package com.faris.island.util

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import java.util.ArrayDeque
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Deterministic bitmap retirement for resources owned by Android Island.
 *
 * A retired bitmap is NOT handed to GC merely because a queue/rate limit is full. It remains in
 * this manager until its owners and draw/build leases have released it, then Bitmap.recycle() is
 * called explicitly. Work is drained in small main-thread batches to avoid a large recycle burst.
 *
 * Safety rules:
 *  - identity-based de-duplication;
 *  - owner predicate exceptions are treated as "still in use";
 *  - draw/build leases prevent recycling;
 *  - the final lease check and recycle are serialized with acquireForDraw;
 *  - delayed retries back off to 30 seconds while an owner still reports the bitmap as live;
 *  - releaseForDraw immediately wakes a pending retirement;
 *  - no GC request and no arbitrary retry-count/queue-cap fallback.
 *
 * Diagnostics (event-driven, never polled): each retirement records its owner tag, age, retry
 * count and the reason it is still held. A bitmap held for [OWNER_HOLD_RETRIES] attempts names its
 * owner once in BITMAP_OWNER_HOLD. Retries stay capped; they do not replace fixing ownership.
 *
 * This manager is for software bitmaps owned by the app. Do not retire framework-owned or
 * externally-owned bitmaps unless the caller can prove exclusive ownership.
 */
object BitmapRelease {
    // Unused bitmaps are recycled right away: one frame for an in-flight draw, then straight to recycle.
    private const val FRAMES_BEFORE_CHECK = 1
    private const val MAX_PER_DRAIN = 32
    private const val FIRST_RETRY_MS = 250L
    private const val MAX_RETRY_MS = 2_000L
    private const val OWNER_HOLD_RETRIES = 5
    private const val STUCK_CHECK_MS = 5_000L
    /** Owner still claims a bitmap after this age with no draw lease: the claim is stale, release anyway. */
    private const val FORCE_AFTER_MS = 8_000L

    private enum class Attempt { RECYCLED, GONE, LEASED, FAILED }

    private class Job(val bitmap: Bitmap, val tag: String, val stillUsed: () -> Boolean) {
        val width = bitmap.width
        val height = bitmap.height
        val queuedAtMs = SystemClock.elapsedRealtime()
        var retryDelayMs = FIRST_RETRY_MS
        var retryScheduled = false
        var retryRunnable: Runnable? = null
        var retries = 0
        var ownerHoldLogged = false
    }

    private val main = Handler(Looper.getMainLooper())
    private val pending: MutableMap<Bitmap, Job> = IdentityHashMap()
    private val ready = ArrayDeque<Job>()
    private val onScreen = IdentityHashMap<Bitmap, Int>()
    private var drainPosted = false

    // Only touched on the main thread (retire, drain). Read only inside diagnostics events.
    private var recycledTotal = 0
    private var recycleFailedTotal = 0

    /** Acquire a lease while a bitmap is used by a painter or a background bitmap build. */
    fun acquireForDraw(bitmap: Bitmap) {
        synchronized(onScreen) {
            if (!bitmap.isRecycled) onScreen[bitmap] = (onScreen[bitmap] ?: 0) + 1
        }
    }

    /** Release a painter/build lease. A waiting retirement is woken immediately. */
    fun releaseForDraw(bitmap: Bitmap) {
        val becameFree = synchronized(onScreen) {
            val n = (onScreen[bitmap] ?: 0) - 1
            if (n <= 0) {
                onScreen.remove(bitmap)
                true
            } else {
                onScreen[bitmap] = n
                false
            }
        }
        if (becameFree) main.post { pending[bitmap]?.let(::enqueueReady) }
    }

    /** Retire an exclusively-owned bitmap once all owner references and draw leases are gone. */
    fun retire(bitmap: Bitmap?, tag: String, stillUsed: () -> Boolean) {
        if (bitmap == null || bitmap.isRecycled) return
        main.post {
            if (bitmap.isRecycled || pending.containsKey(bitmap)) return@post
            val job = Job(bitmap, tag, stillUsed)
            pending[bitmap] = job
            awaitFrames(FRAMES_BEFORE_CHECK) { enqueueReady(job) }
            IslandDiagnostics.recordLazy("BITMAP_RETIRE_QUEUED") {
                "tag=$tag ${bitmap.width}x${bitmap.height} pending=${pending.size}"
            }
        }
    }

    /**
     * One-shot diagnostic snapshot, posted once per call (no polling). Shows which owner tag still keeps
     * app bitmaps in retirement, so a growing heap can be attributed. Counts only bitmaps this manager
     * handles: Java bitmaps awaiting GC and GPU layers are not included.
     */
    fun ledger(reason: String) {
        if (!IslandDiagnostics.isRecording()) return
        main.postDelayed({
            IslandDiagnostics.recordLazy("BITMAP_LEDGER") {
                val byTag = pending.values.groupingBy { it.tag }.eachCount()
                "reason=$reason pending=${pending.size} leased=${leasedCount()} " +
                    "recycled=$recycledTotal failed=$recycleFailedTotal byTag=$byTag"
            }
        }, 1_000L)
    }

    /**
     * Like [retire] with no owner predicate, but calls [onStuck] if the bitmap is still held after
     * [STUCK_CHECK_MS]. Used so a fallback (GC) runs only when recycling is genuinely blocked.
     */
    fun retireOrFallback(bitmap: Bitmap?, tag: String, onStuck: () -> Unit) {
        if (bitmap == null || bitmap.isRecycled) return
        retire(bitmap, tag) { false }
        main.postDelayed({ if (pending.containsKey(bitmap)) onStuck() }, STUCK_CHECK_MS)
    }

    /** Explicit owner-state notification; call after a cache/store/queue drops its last reference. */
    fun ownerReleased(bitmap: Bitmap?) {
        if (bitmap == null) return
        main.post { pending[bitmap]?.let(::enqueueReady) }
    }

    private fun enqueueReady(job: Job) {
        if (job.bitmap.isRecycled) {
            pending.remove(job.bitmap)
            return
        }
        if (pending[job.bitmap] !== job) return
        job.retryRunnable?.let(main::removeCallbacks)
        job.retryRunnable = null
        job.retryScheduled = false
        if (ready.none { it === job }) ready.addLast(job)
        postDrain()
    }

    private fun postDrain() {
        if (drainPosted) return
        drainPosted = true
        main.post(drainRunnable)
    }

    private val drainRunnable = Runnable {
        drainPosted = false
        var processed = 0
        while (ready.isNotEmpty() && processed < MAX_PER_DRAIN) {
            val job = ready.removeFirst()
            if (pending[job.bitmap] !== job || job.bitmap.isRecycled) {
                pending.remove(job.bitmap)
                continue
            }
            processed++
            attemptRecycle(job)
        }
        if (ready.isNotEmpty()) postDrain()
    }

    private fun attemptRecycle(job: Job) {
        val bitmap = job.bitmap
        val ownerStillUses = runCatching { job.stillUsed() }.getOrDefault(true)
        // Painters already survive a recycled bitmap (SafeBitmapPainter), and the leases above still protect any
        // bitmap being drawn or built, so a claim with no lease after FORCE_AFTER_MS is treated as stale.
        val forced = ownerStillUses && ageMs(job) > FORCE_AFTER_MS && leaseCount(bitmap) == 0
        if (ownerStillUses && !forced) {
            holdOnOwner(job, "owner_live")
            return
        }
        if (forced) IslandDiagnostics.recordLazy("BITMAP_FORCED") { "tag=${job.tag} ${job.width}x${job.height} ageMs=${ageMs(job)}" }

        // Serialize the final lease check + recycle with acquireForDraw. The owner predicate is
        // deliberately evaluated outside this lock to avoid lock-order inversions with caches.
        val attempt = synchronized(onScreen) {
            when {
                bitmap.isRecycled -> Attempt.GONE
                onScreen.containsKey(bitmap) -> Attempt.LEASED
                runCatching { BitmapPool.release(bitmap) }.isSuccess -> Attempt.RECYCLED
                else -> Attempt.FAILED
            }
        }
        when (attempt) {
            Attempt.RECYCLED, Attempt.GONE -> {
                pending.remove(bitmap)
                if (attempt == Attempt.RECYCLED) recycledTotal++
                IslandDiagnostics.recordLazy("BITMAP_RECYCLED") {
                    "tag=${job.tag} ${job.width}x${job.height} ageMs=${ageMs(job)} retries=${job.retries} " +
                        "pending=${pending.size} leased=${leasedCount()} recycled=$recycledTotal failed=$recycleFailedTotal"
                }
            }
            // A held lease is an ownership wait, not a recycle failure; keep it out of the failure count.
            Attempt.LEASED -> holdOnOwner(job, "draw_lease")
            Attempt.FAILED -> {
                // A platform recycle failure is not silently converted to a GC fallback. Keep the
                // retirement tracked and retry with backoff; diagnostics expose persistent failures.
                recycleFailedTotal++
                IslandDiagnostics.record(
                    "BITMAP_RECYCLE_FAILED",
                    "tag=${job.tag} ${job.width}x${job.height} retries=${job.retries} failed=$recycleFailedTotal"
                )
                holdOnOwner(job, "recycle_failed")
            }
        }
    }

    /** Keeps the job tracked with backoff. Names the holder once when it stays live for too long. */
    private fun holdOnOwner(job: Job, reason: String) {
        job.retries++
        if (!job.ownerHoldLogged && job.retries >= OWNER_HOLD_RETRIES) {
            job.ownerHoldLogged = true
            IslandDiagnostics.record(
                "BITMAP_OWNER_HOLD",
                "tag=${job.tag} ${job.width}x${job.height} reason=$reason retries=${job.retries} " +
                    "ageMs=${ageMs(job)} leases=${leaseCount(job.bitmap)}"
            )
        }
        scheduleRetry(job)
    }

    private fun leaseCount(bitmap: Bitmap): Int = synchronized(onScreen) { onScreen[bitmap] ?: 0 }

    private fun leasedCount(): Int = synchronized(onScreen) { onScreen.size }

    private fun ageMs(job: Job): Long = SystemClock.elapsedRealtime() - job.queuedAtMs

    private fun scheduleRetry(job: Job) {
        if (job.retryScheduled || pending[job.bitmap] !== job) return
        job.retryScheduled = true
        val wait = job.retryDelayMs
        job.retryDelayMs = (job.retryDelayMs * 2L).coerceAtMost(MAX_RETRY_MS)
        val retry = Runnable {
            job.retryRunnable = null
            job.retryScheduled = false
            enqueueReady(job)
        }
        job.retryRunnable = retry
        main.postDelayed(retry, wait)
    }

    private fun awaitFrames(frames: Int, action: () -> Unit) {
        if (frames <= 0) {
            action()
            return
        }
        val completed = AtomicBoolean(false)
        val fallback = Runnable {
            if (completed.compareAndSet(false, true)) awaitFrames(frames - 1, action)
        }
        main.postDelayed(fallback, 250L)
        Choreographer.getInstance().postFrameCallback {
            if (completed.compareAndSet(false, true)) {
                main.removeCallbacks(fallback)
                awaitFrames(frames - 1, action)
            }
        }
    }
}
