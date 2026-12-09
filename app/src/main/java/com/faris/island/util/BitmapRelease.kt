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
 * Deterministic retirement for app-owned software bitmaps.
 *
 * A bitmap is recycled only after BOTH conditions are true:
 *  1. no state/cache/queue owner still references it;
 *  2. no painter or in-flight build holds a draw lease.
 *
 * Owner changes and lease releases wake the queue directly. There is no GC fallback, no timed
 * force-recycle, and no idle bitmap pool retaining old artwork. Failed platform recycle calls
 * remain tracked for a few bounded retries, then wait for the next real owner/pressure event.
 *
 * All queue mutations and recycle operations run on the main thread. Lease counts are synchronized
 * because decode/build work can acquire or release a lease from a worker thread.
 */
object BitmapRelease {
    private const val FRAMES_BEFORE_CHECK = 1
    private const val MAX_PER_DRAIN = 24
    private const val FIRST_FAILURE_RETRY_MS = 500L
    private const val MAX_FAILURE_RETRIES = 3
    private const val OWNER_HOLD_LOG_AFTER_MS = 8_000L

    private enum class Attempt { RECYCLED, GONE, LEASED, FAILED }

    private class Job(val bitmap: Bitmap, val tag: String, firstOwnerCheck: () -> Boolean) {
        // A bitmap may be retired by more than one cache/store. Keep every distinct owner category
        // so the first caller can never hide a later owner, without retaining duplicate lambdas.
        val ownerTags = hashSetOf(tag)
        val ownerChecks = arrayListOf(firstOwnerCheck)
        val width = bitmap.width
        val height = bitmap.height
        val queuedAtMs = SystemClock.elapsedRealtime()
        var retryDelayMs = FIRST_FAILURE_RETRY_MS
        var retryScheduled = false
        var queuedReady = false
        var retryRunnable: Runnable? = null
        var retries = 0
        var ownerHoldLogged = false
        var predicateFailureLogged = false
    }

    private val main = Handler(Looper.getMainLooper())
    private val pending: MutableMap<Bitmap, Job> = IdentityHashMap()
    private val ready = ArrayDeque<Job>()
    private val leases = IdentityHashMap<Bitmap, Int>()
    private var drainPosted = false
    private var recycledTotal = 0L
    private var recycleFailedTotal = 0L

    /** Hold a bitmap while a painter or background operation can still touch its pixels. */
    fun acquireForDraw(bitmap: Bitmap) {
        synchronized(leases) {
            if (!bitmap.isRecycled) leases[bitmap] = (leases[bitmap] ?: 0) + 1
        }
    }

    /** Release a painter/build lease; the retirement queue is woken as soon as the last lease ends. */
    fun releaseForDraw(bitmap: Bitmap) {
        // Keep the lease through one rendered frame after disposal. Compose can hand the last draw
        // to the HW renderer asynchronously; recycling on the same frame as onDispose is too early.
        main.post {
            awaitFrames(FRAMES_BEFORE_CHECK) {
                val becameFree = synchronized(leases) {
                    val count = leases[bitmap] ?: 0
                    when {
                        count <= 0 -> false
                        count == 1 -> {
                            leases.remove(bitmap)
                            true
                        }
                        else -> {
                            leases[bitmap] = count - 1
                            false
                        }
                    }
                }
                if (becameFree) pending[bitmap]?.let(::enqueueReady)
            }
        }
    }

    /**
     * Schedule an app-owned bitmap for explicit recycle. The predicate must report whether a
     * state/cache/queue still owns this exact bitmap instance.
     */
    fun retire(bitmap: Bitmap?, tag: String, stillUsed: () -> Boolean) {
        if (bitmap == null || bitmap.isRecycled) return
        main.post {
            if (bitmap.isRecycled) return@post
            val existing = pending[bitmap]
            if (existing != null) {
                if (existing.ownerTags.add(tag)) existing.ownerChecks += stillUsed
                enqueueReady(existing)
                return@post
            }
            val job = Job(bitmap, tag, stillUsed)
            pending[bitmap] = job
            awaitFrames(FRAMES_BEFORE_CHECK) { enqueueReady(job) }
            IslandDiagnostics.recordLazy("BITMAP_RETIRE_QUEUED") {
                "tag=$tag ${job.width}x${job.height} pending=${pending.size}"
            }
        }
    }

    /** Wake every retired bitmap after a state/cache/queue ownership transition. No polling is used. */
    fun ownerStateChanged() {
        main.post {
            if (pending.isEmpty()) return@post
            pending.values.forEach(::enqueueReady)
        }
    }

    /** Wake one bitmap after its known owner dropped the last reference. */
    fun ownerReleased(bitmap: Bitmap?) {
        if (bitmap == null) return
        main.post { pending[bitmap]?.let(::enqueueReady) }
    }

    /** Re-check retired resources on memory pressure; active owners and active draw leases stay safe. */
    fun onMemoryPressure() = ownerStateChanged()

    /** One-shot ledger for app-managed bitmaps currently awaiting safe release. */
    fun ledger(reason: String) {
        if (!IslandDiagnostics.isRecording()) return
        main.post {
            IslandDiagnostics.recordLazy("BITMAP_LEDGER") {
                val byTag = pending.values.groupingBy { it.tag }.eachCount()
                "reason=$reason pending=${pending.size} leased=${leaseCount()} " +
                    "recycled=$recycledTotal failed=$recycleFailedTotal byTag=$byTag"
            }
        }
    }

    private fun enqueueReady(job: Job) {
        val bitmap = job.bitmap
        if (bitmap.isRecycled) {
            pending.remove(bitmap)
            return
        }
        if (pending[bitmap] !== job) return
        job.retryRunnable?.let(main::removeCallbacks)
        job.retryRunnable = null
        job.retryScheduled = false
        if (!job.queuedReady) {
            ready.addLast(job)
            job.queuedReady = true
        }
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
            job.queuedReady = false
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
        val ownerStillUses = job.ownerChecks.any { check ->
            try {
                check()
            } catch (error: Throwable) {
                if (!job.predicateFailureLogged) {
                    job.predicateFailureLogged = true
                    IslandDiagnostics.recordLazy("BITMAP_OWNER_CHECK_FAILED") {
                        "tag=${job.tag} error=${error.javaClass.simpleName}"
                    }
                }
                true
            }
        }

        if (ownerStillUses) {
            if (!job.ownerHoldLogged && ageMs(job) >= OWNER_HOLD_LOG_AFTER_MS) {
                job.ownerHoldLogged = true
                IslandDiagnostics.recordLazy("BITMAP_OWNER_HOLD") {
                    "tag=${job.tag} ${job.width}x${job.height} leases=${leaseCount()} ageMs=${ageMs(job)}"
                }
            }
            // Do not poll while a real owner holds it. Its next state/cache/queue change wakes us.
            return
        }

        val attempt = synchronized(leases) {
            when {
                bitmap.isRecycled -> Attempt.GONE
                leases.containsKey(bitmap) -> Attempt.LEASED
                else -> try {
                    // No pool: old pixels are released now instead of being retained by size buckets.
                    bitmap.recycle()
                    Attempt.RECYCLED
                } catch (_: Throwable) {
                    Attempt.FAILED
                }
            }
        }

        when (attempt) {
            Attempt.RECYCLED, Attempt.GONE -> {
                pending.remove(bitmap)
                if (attempt == Attempt.RECYCLED) recycledTotal++
                IslandDiagnostics.recordLazy("BITMAP_RECYCLED") {
                    "tag=${job.tag} ${job.width}x${job.height} ageMs=${ageMs(job)} " +
                        "recycled=$recycledTotal failed=$recycleFailedTotal pending=${pending.size}"
                }
            }
            Attempt.LEASED -> {
                // releaseForDraw() wakes this job when the final lease ends.
            }
            Attempt.FAILED -> {
                recycleFailedTotal++
                IslandDiagnostics.recordLazy("BITMAP_RECYCLE_FAILED") {
                    "tag=${job.tag} ${job.width}x${job.height} retries=${job.retries} failed=$recycleFailedTotal"
                }
                scheduleRecycleFailureRetry(job)
            }
        }
    }

    private fun scheduleRecycleFailureRetry(job: Job) {
        if (job.retryScheduled || pending[job.bitmap] !== job || job.retries >= MAX_FAILURE_RETRIES) return
        val waitMs = job.retryDelayMs
        job.retryDelayMs *= 2L
        job.retries++
        job.retryScheduled = true
        val retry = Runnable {
            job.retryRunnable = null
            job.retryScheduled = false
            enqueueReady(job)
        }
        job.retryRunnable = retry
        main.postDelayed(retry, waitMs)
    }

    private fun leaseCount(): Int = synchronized(leases) { leases.size }
    private fun ageMs(job: Job): Long = SystemClock.elapsedRealtime() - job.queuedAtMs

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
