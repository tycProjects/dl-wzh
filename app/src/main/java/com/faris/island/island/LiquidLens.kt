package com.faris.island.island

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * Live glass tuning from Settings. IslandRoot syncs it after every settings change.
 * Backed by Compose state, so composables that read a value recompose when it changes
 * (a plain field would leave skipped composables showing stale values).
 */
object GlassTuning {
    var lowEnd: Int by mutableIntStateOf(0)
    var glassSurfaceOpacity: Float by mutableFloatStateOf(1f)
}
