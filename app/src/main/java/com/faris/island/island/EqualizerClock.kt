package com.faris.island.island

import android.os.SystemClock
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import com.faris.island.core.DeviceProfile
import com.faris.island.core.ScreenState

/**
 * SATU sumber tick untuk semua equalizer (MiniWaveform) yang tampil.
 *
 * Sebelumnya setiap MiniWaveform menjalankan loop `while(true) { delay(equalizerTickMs) }`
 * miliknya sendiri — saat morph compact ↔ expanded (atau kapsul game ↔ panel game) dua loop
 * berjalan bersamaan. Kini hanya ada satu loop master (reference counted) yang memancarkan
 * timestamp tick; setiap instance menghitung phase-nya sendiri dari dt tick, sehingga:
 *
 *  - tidak ada duplikasi loop delay (satu bangun timer per interval, bukan N);
 *  - perilaku per instance tidak berubah: phase tetap per-instance, diff-gate piksel tetap
 *    menahan tulisan state saat tinggi bar tidak berubah minimal 1 px;
 *  - saat layar mati, loop master park di [ScreenState.awaitVisible] dan tidak ada instance
 *    yang menerima tick;
 *  - interval tetap mengikuti [DeviceProfile.equalizerTickMs] (33 ms normal / 66 ms
 *    power-save/Low-End).
 */
object EqualizerClock {

    private val scope by lazy { CoroutineScope(Dispatchers.Main.immediate + SupervisorJob() + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> com.faris.island.util.IslandDiagnostics.recordError("EqualizerClock", "coroutine", e) }) }
    private var refs = 0
    private var tickCount = 0
    private var tickWindowStart = 0L
    private var job: Job? = null

    // Conflated: collector yang kelebihan beban hanya mengambil tick terbaru; dt tetap benar
    // karena timestamp membawa waktu absolut.
    private val _ticks = MutableSharedFlow<Long>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val ticks: SharedFlow<Long> = _ticks

    @Synchronized
    fun acquire() {
        refs++
        if (job?.isActive != true) {
            val ticker = scope.launch(start = CoroutineStart.LAZY) { loop() }
            job = ticker
            ticker.start()
        }
    }

    @Synchronized
    fun release() {
        refs = (refs - 1).coerceAtLeast(0)
        if (refs == 0) {
            job?.cancel()
            job = null
        }
    }

    private suspend fun loop() {
        try {
            while (refs > 0) {
                ScreenState.awaitVisible()
                if (refs <= 0) break
                delay(DeviceProfile.equalizerTickMs)
                if (refs <= 0) break
                val now = SystemClock.uptimeMillis()
                _ticks.tryEmit(now)
                tickCount++
                if (now - tickWindowStart >= 10_000L) {
                    val count = tickCount
                    val windowMs = now - tickWindowStart
                    com.faris.island.util.IslandDiagnostics.recordLazy("EQ_TICKS") { "count=$count windowMs=$windowMs" }
                    tickCount = 0
                    tickWindowStart = now
                }
            }
        } finally {
            if (job === currentCoroutineContext()[Job]) job = null
        }
    }
}
