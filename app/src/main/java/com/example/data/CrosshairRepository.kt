package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BgRemovalMode
import com.example.model.CrosshairConfig
import com.example.model.CrosshairStyle
import com.example.model.CustomCrosshairItem
import com.example.model.SequenceEntry
import com.example.model.SoundEffectPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.aimForgeDataStore: DataStore<Preferences> by preferencesDataStore(name = "aimforge_prefs")

class CrosshairRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _config = MutableStateFlow(CrosshairConfig())
    val config: StateFlow<CrosshairConfig> = _config.asStateFlow()

    private val customDir: File = File(appContext.filesDir, "custom_crosshairs").apply { mkdirs() }

    private object Keys {
        val ACTIVE_STYLE = stringPreferencesKey("active_style")
        val ACTIVE_CUSTOM_ID = stringPreferencesKey("active_custom_id")
        val COLOR_ARGB = longPreferencesKey("color_argb")
        val SIZE_DP = floatPreferencesKey("size_dp")
        val THICKNESS_DP = floatPreferencesKey("thickness_dp")
        val GAP_DP = floatPreferencesKey("gap_dp")
        val OPACITY = floatPreferencesKey("opacity")
        val CENTER_DOT = booleanPreferencesKey("center_dot")
        val SHOW_GLOW = booleanPreferencesKey("show_glow")
        val SHOW_OUTLINE = booleanPreferencesKey("show_outline")
        val PULSE_ANIM = booleanPreferencesKey("pulse_anim")
        val OFFSET_X = intPreferencesKey("offset_x")
        val OFFSET_Y = intPreferencesKey("offset_y")
        val SOUND_PACK = stringPreferencesKey("sound_pack")
        val SOUND_VOL = floatPreferencesKey("sound_vol")
        val AUTO_MINIMIZE = booleanPreferencesKey("auto_minimize")
        val FLOAT_SCALE = floatPreferencesKey("float_scale")
        val CUSTOM_ITEMS_JSON = stringPreferencesKey("custom_items_json")
        val SEQUENCE_JSON = stringPreferencesKey("sequence_json")
        val SEQUENCE_INDEX = intPreferencesKey("sequence_index")
    }

    init {
        scope.launch {
            loadInitial()
        }
    }

    private suspend fun loadInitial() {
        val prefs = appContext.aimForgeDataStore.data.first()
        val styleName = prefs[Keys.ACTIVE_STYLE]
        val activeStyle = CrosshairStyle.entries.find { it.name == styleName } ?: CrosshairStyle.TACTICAL_CROSS
        val soundName = prefs[Keys.SOUND_PACK]
        val soundPack = SoundEffectPack.entries.find { it.name == soundName } ?: SoundEffectPack.CYBER_DING
        val customItems = parseCustomItems(prefs[Keys.CUSTOM_ITEMS_JSON])
        val sequence = parseSequence(prefs[Keys.SEQUENCE_JSON]) ?: CrosshairConfig.defaultSequence()
        val seqIdx = (prefs[Keys.SEQUENCE_INDEX] ?: 0).coerceIn(0, (sequence.size - 1).coerceAtLeast(0))

        _config.value = _config.value.copy(
            activeStyle = activeStyle,
            activeCustomId = prefs[Keys.ACTIVE_CUSTOM_ID]?.takeIf { it.isNotBlank() },
            colorArgb = prefs[Keys.COLOR_ARGB] ?: 0xFF00F0FF,
            sizeDp = prefs[Keys.SIZE_DP] ?: 38f,
            thicknessDp = prefs[Keys.THICKNESS_DP] ?: 2.6f,
            gapDp = prefs[Keys.GAP_DP] ?: 6f,
            opacity = prefs[Keys.OPACITY] ?: 0.95f,
            showCenterDot = prefs[Keys.CENTER_DOT] ?: true,
            showGlow = prefs[Keys.SHOW_GLOW] ?: true,
            showOutline = prefs[Keys.SHOW_OUTLINE] ?: true,
            pulseAnimation = prefs[Keys.PULSE_ANIM] ?: false,
            offsetX = prefs[Keys.OFFSET_X] ?: 0,
            offsetY = prefs[Keys.OFFSET_Y] ?: 0,
            soundPack = soundPack,
            soundVolume = prefs[Keys.SOUND_VOL] ?: 0.85f,
            autoMinimizeOnLaunch = prefs[Keys.AUTO_MINIMIZE] ?: true,
            floatingButtonScale = prefs[Keys.FLOAT_SCALE] ?: 1.0f,
            customItems = customItems,
            sequence = sequence,
            sequenceIndex = seqIdx
        )
    }

    fun updateConfig(transform: (CrosshairConfig) -> CrosshairConfig) {
        val updated = transform(_config.value)
        _config.value = updated
        scope.launch { persist(updated) }
    }

    fun setServiceStatus(running: Boolean, visible: Boolean = _config.value.isCrosshairVisible) {
        _config.value = _config.value.copy(
            isServiceRunning = running,
            isCrosshairVisible = visible
        )
    }

    fun toggleCrosshairVisibility(): Boolean {
        val next = !_config.value.isCrosshairVisible
        _config.value = _config.value.copy(isCrosshairVisible = next)
        return next
    }

    fun cycleNextInSequence(): SequenceEntry? {
        val current = _config.value
        if (current.sequence.isEmpty()) return null
        val nextIndex = (current.sequenceIndex + 1) % current.sequence.size
        val entry = current.sequence[nextIndex]
        val updated = current.copy(
            activeStyle = entry.style,
            activeCustomId = entry.customItemId,
            colorArgb = entry.colorArgb,
            sequenceIndex = nextIndex,
            isCrosshairVisible = true
        )
        _config.value = updated
        scope.launch { persist(updated) }
        return entry
    }

    fun applySequenceIndex(index: Int) {
        val current = _config.value
        if (index !in current.sequence.indices) return
        val entry = current.sequence[index]
        val updated = current.copy(
            activeStyle = entry.style,
            activeCustomId = entry.customItemId,
            colorArgb = entry.colorArgb,
            sequenceIndex = index
        )
        _config.value = updated
        scope.launch { persist(updated) }
    }

    suspend fun saveCustomCrosshair(
        name: String,
        bitmap: Bitmap,
        mode: BgRemovalMode,
        threshold: Int,
        addToSequence: Boolean = true
    ): CustomCrosshairItem {
        val id = UUID.randomUUID().toString().take(8)
        val outFile = File(customDir, "reticle_$id.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
        val item = CustomCrosshairItem(
            id = id,
            name = name.ifBlank { "เป้ากำหนดเอง" },
            filePath = outFile.absolutePath,
            bgRemovalMode = mode,
            threshold = threshold,
            createdAt = System.currentTimeMillis()
        )
        val current = _config.value
        val newCustomList = listOf(item) + current.customItems
        val newSeq = if (addToSequence) {
            current.sequence + SequenceEntry(
                id = "seq_$id",
                label = item.name,
                style = CrosshairStyle.CUSTOM_IMAGE,
                customItemId = item.id,
                colorArgb = current.colorArgb
            )
        } else {
            current.sequence
        }
        val updated = current.copy(
            activeStyle = CrosshairStyle.CUSTOM_IMAGE,
            activeCustomId = item.id,
            customItems = newCustomList,
            sequence = newSeq,
            sequenceIndex = if (addToSequence) newSeq.lastIndex else current.sequenceIndex
        )
        _config.value = updated
        persist(updated)
        return item
    }

    fun deleteCustomCrosshair(itemId: String) {
        val current = _config.value
        val target = current.customItems.find { it.id == itemId }
        target?.let { runCatching { File(it.filePath).delete() } }

        val remainingCustom = current.customItems.filterNot { it.id == itemId }
        val remainingSeq = current.sequence.filterNot { it.customItemId == itemId }
            .ifEmpty { CrosshairConfig.defaultSequence() }

        val nextActiveCustom = if (current.activeCustomId == itemId) remainingCustom.firstOrNull()?.id else current.activeCustomId
        val nextStyle = if (current.activeCustomId == itemId && nextActiveCustom == null) {
            CrosshairStyle.TACTICAL_CROSS
        } else {
            current.activeStyle
        }

        val updated = current.copy(
            customItems = remainingCustom,
            sequence = remainingSeq,
            sequenceIndex = current.sequenceIndex.coerceIn(0, remainingSeq.lastIndex),
            activeCustomId = nextActiveCustom,
            activeStyle = nextStyle
        )
        _config.value = updated
        scope.launch { persist(updated) }
    }

    fun loadCustomBitmap(customId: String?): Bitmap? {
        if (customId == null) return null
        val item = _config.value.customItems.find { it.id == customId } ?: return null
        val file = File(item.filePath)
        if (!file.exists()) return null
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    private suspend fun persist(cfg: CrosshairConfig) {
        appContext.aimForgeDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_STYLE] = cfg.activeStyle.name
            prefs[Keys.ACTIVE_CUSTOM_ID] = cfg.activeCustomId.orEmpty()
            prefs[Keys.COLOR_ARGB] = cfg.colorArgb
            prefs[Keys.SIZE_DP] = cfg.sizeDp
            prefs[Keys.THICKNESS_DP] = cfg.thicknessDp
            prefs[Keys.GAP_DP] = cfg.gapDp
            prefs[Keys.OPACITY] = cfg.opacity
            prefs[Keys.CENTER_DOT] = cfg.showCenterDot
            prefs[Keys.SHOW_GLOW] = cfg.showGlow
            prefs[Keys.SHOW_OUTLINE] = cfg.showOutline
            prefs[Keys.PULSE_ANIM] = cfg.pulseAnimation
            prefs[Keys.OFFSET_X] = cfg.offsetX
            prefs[Keys.OFFSET_Y] = cfg.offsetY
            prefs[Keys.SOUND_PACK] = cfg.soundPack.name
            prefs[Keys.SOUND_VOL] = cfg.soundVolume
            prefs[Keys.AUTO_MINIMIZE] = cfg.autoMinimizeOnLaunch
            prefs[Keys.FLOAT_SCALE] = cfg.floatingButtonScale
            prefs[Keys.CUSTOM_ITEMS_JSON] = encodeCustomItems(cfg.customItems)
            prefs[Keys.SEQUENCE_JSON] = encodeSequence(cfg.sequence)
            prefs[Keys.SEQUENCE_INDEX] = cfg.sequenceIndex
        }
    }

    private fun encodeCustomItems(items: List<CustomCrosshairItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("filePath", item.filePath)
                put("mode", item.bgRemovalMode.name)
                put("threshold", item.threshold)
                put("createdAt", item.createdAt)
            })
        }
        return arr.toString()
    }

    private fun parseCustomItems(json: String?): List<CustomCrosshairItem> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val path = obj.getString("filePath")
                    if (File(path).exists()) {
                        add(
                            CustomCrosshairItem(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                filePath = path,
                                bgRemovalMode = BgRemovalMode.entries.find {
                                    it.name == obj.optString("mode")
                                } ?: BgRemovalMode.SMART_AUTO,
                                threshold = obj.optInt("threshold", 48),
                                createdAt = obj.optLong("createdAt", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeSequence(seq: List<SequenceEntry>): String {
        val arr = JSONArray()
        seq.forEach { entry ->
            arr.put(JSONObject().apply {
                put("id", entry.id)
                put("label", entry.label)
                put("style", entry.style.name)
                put("customItemId", entry.customItemId ?: "")
                put("colorArgb", entry.colorArgb)
            })
        }
        return arr.toString()
    }

    private fun parseSequence(json: String?): List<SequenceEntry>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(json)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val style = CrosshairStyle.entries.find { it.name == obj.optString("style") }
                        ?: CrosshairStyle.TACTICAL_CROSS
                    add(
                        SequenceEntry(
                            id = obj.getString("id"),
                            label = obj.getString("label"),
                            style = style,
                            customItemId = obj.optString("customItemId").takeIf { it.isNotBlank() },
                            colorArgb = obj.optLong("colorArgb", 0xFF00F0FF)
                        )
                    )
                }
            }
            list.ifEmpty { null }
        }.getOrNull()
    }

    companion object {
        @Volatile
        private var INSTANCE: CrosshairRepository? = null

        fun getInstance(context: Context): CrosshairRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CrosshairRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
