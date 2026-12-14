package com.faris.island.core

import android.app.PendingIntent
import android.app.RemoteInput
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color

/** One earlier message of a chat, shown in the expanded WhatsApp banner. Blank [sender] with [fromMe] = the user. */
data class WaLine(val sender: String, val text: String, val time: Long = 0L, val fromMe: Boolean = false)

sealed class IslandActivity {
    abstract val id: String
    abstract val priority: Int
    abstract val timestamp: Long

    data class Media(
        override val id: String,
        override val priority: Int = 10,
        override val timestamp: Long = System.currentTimeMillis(),
        val title: String,
        val artist: String,
        val album: String? = null,
        val artwork: Bitmap? = null,
        val isPlaying: Boolean = false,
        val position: Long = 0L,
        val duration: Long = 0L,
        val packageName: String = "",
        val accentColor: Color? = null,
        /** Hingga 3 warna berbeda dari artwork (paling dominan pertama). Kosong bila belum tersedia. */
        val accentColors: List<Color> = emptyList(),
        val lyrics: List<LyricLine> = emptyList(),
        val currentLyricIndex: Int = -1,
        /** Like/favorite state reported by the player (heart or thumb). Null when the app reports none. */
        val userLiked: Boolean? = null,
        /** Genre dari metadata sesi media (METADATA_KEY_GENRE). Null bila pemutar tidak mengisinya. */
        val genre: String? = null
    ) : IslandActivity()

    data class WhatsApp(
        override val id: String,
        override val priority: Int = 20,
        override val timestamp: Long = System.currentTimeMillis(),
        val senderName: String,
        val message: String,
        /** App that posted the notification; stack grouping and tap-to-open use it. */
        val packageName: String = "",
        val isGroup: Boolean = false,
        val groupName: String? = null,
        val avatar: Bitmap? = null,
        val messageCount: Int = 1,
        /** Earlier messages of this chat (oldest first, newest excluded), read from the notification itself. */
        val history: List<WaLine> = emptyList(),
        val conversationKey: String = "",
        /** True when Android identifies this as a message/conversation notification. */
        val isMessaging: Boolean = false,
        val replyAction: PendingIntent? = null,
        val replyRemoteInputs: Array<RemoteInput>? = null,
        val markReadAction: PendingIntent? = null,
        val contentIntent: PendingIntent? = null,
        val isSystemRemoving: Boolean = false
    ) : IslandActivity()

    /**
     * The user-summoned AI assistant card. It only ever appears in the EXPANDED state
     * (see [IslandBus.pushAi]) and never replaces a call. It carries no content of its
     * own: the chat session lives in com.faris.island.ai.AiSession.
     */
    data class Ai(
        override val id: String = "ai_assistant",
        override val priority: Int = 15,
        override val timestamp: Long = System.currentTimeMillis()
    ) : IslandActivity()

    /** An incoming or active phone call. Actions are the notification's own PendingIntents. */
    data class Call(
        override val id: String,
        override val priority: Int = 100,
        override val timestamp: Long = System.currentTimeMillis(),
        val callerName: String,
        val subtitle: String = "",
        val isIncoming: Boolean = true,
        val avatar: Bitmap? = null,
        val answerAction: PendingIntent? = null,
        val declineAction: PendingIntent? = null,
        val contentIntent: PendingIntent? = null,
        /** Waktu panggilan tersambung (ms, epoch). 0 selama masih berdering. */
        val connectedAt: Long = 0L,
    ) : IslandActivity() {
        /**
         * Panggilan sudah tersambung (bukan masih berdering). Nama kontak disembunyikan di kapsul dan banner
         * selama ini. Panggilan WhatsApp yang sedang berlangsung tidak punya connectedAt, jadi dikenali dari
         * notifikasi yang sedang berjalan (isIncoming = false).
         */
        val isConnected: Boolean
            get() = connectedAt > 0L || (!isIncoming && id == WHATSAPP_CALL_ID)
    }
}

data class LyricLine(
    val timeMs: Long,
    val text: String
)

enum class IslandState {
    HIDDEN,
    COMPACT,
    EXPANDED,
    BANNER
}

data class CutoutInfo(
    val type: CutoutType = CutoutType.NONE,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val centerX: Float = 0.5f
)

enum class CutoutType {
    NONE, NOTCH, WATERDROP, PUNCH_HOLE, CENTER_CUTOUT
}

data class IslandLayout(
    val x: Int = 0,
    val y: Int = 0,
    val width: Int = 120,
    val height: Int = 36,
    val cornerRadius: Float = 18f
)

data class GlassConfig(
    val transparency: Float = 0.62f,
    val ambientReflection: Float = 0.72f,
    /** Strength of the white optical veil over the artwork, 0..1. */
    val whiteOpacity: Float = 0.14f
)


enum class TapAction(val label: String) {
    EXPAND("Buka"),
    OPEN_APP("Buka app"),
    PLAY_PAUSE("Putar/Jeda"),
    NEXT_TRACK("Berikutnya"),
    OPEN_AI("Asisten AI"),
    NOTHING("Tidak ada")
}

enum class ExpandStyle {
    SPRING, INSTANT
}

/**
 * Mesin animasi island. BUILTIN = motion bawaan (island/IslandMotion.kt, jelly dan cover).
 * SIMPLE = mesin terpisah di motion/simple (satu pegas, fade bertahap, tanpa jelly).
 */
enum class MotionEngine {
    BUILTIN, SIMPLE
}

/** Elastisitas: redaman pegas morph dan besar deformasi jelly. Lihat [com.faris.island.island.jellyDamping] dan [com.faris.island.island.jellyStretchGain]. */
enum class Elasticity {
    NONE, LOW, MEDIUM, HIGH
}

/**
 * Gaya pantulan bawah. CLASSIC = memantul vertikal saja (perilaku v5). SQUASH = sisi ikut menyempit saat
 * melar dan melebar saat memantul (perilaku v6), dengan kekuatan dari IslandSettings.sideSquash.
 */
enum class BounceStyle {
    CLASSIC, SQUASH
}

/** Bentuk sampul kartu musik: biasa, berputar, atau piringan hitam. */
enum class NewArtworkStyle {
    STANDARD,
    SPIN,
    RECORD;

    companion object {
        /** Pengaturan lama hanya punya sakelar piringan; tanpa pilihan tersimpan, sakelar itu dipakai. */
        fun fromSaved(saved: String?, legacyRecord: Boolean): NewArtworkStyle =
            values().firstOrNull { it.name == saved } ?: if (legacyRecord) RECORD else STANDARD
    }
}

/** Id banner panggilan WhatsApp (VoIP), dibuat dari notifikasi panggilan, bukan status telepon. */
const val WHATSAPP_CALL_ID = "whatsapp-call"
