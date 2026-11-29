package com.faris.island.island

/**
 * STAGE170 routing of an EXPAND tap on the capsule (pure, unit tested).
 * - Music actually playing: the capsule always opens the music expand (never the message replay).
 * - No music playing: queued unanswered messages are replayed; otherwise a WhatsApp capsule opens
 *   WhatsApp and any other capsule expands normally.
 * The side indicator is not routed here: it always starts the saved-message replay.
 */
object TapRouting {
    enum class Route { EXPAND_MEDIA_FROM_BANNER, EXPAND, REPLAY_WHATSAPP, OPEN_WHATSAPP }

    fun resolve(
        musicPlaying: Boolean,
        mediaWaiting: Boolean,
        hasQueuedWhatsApp: Boolean,
        activityIsCall: Boolean,
        activityIsWhatsApp: Boolean
    ): Route = when {
        musicPlaying && mediaWaiting -> Route.EXPAND_MEDIA_FROM_BANNER
        musicPlaying -> Route.EXPAND
        hasQueuedWhatsApp && !activityIsCall -> Route.REPLAY_WHATSAPP
        activityIsWhatsApp -> Route.OPEN_WHATSAPP
        else -> Route.EXPAND
    }

    /** A double-tap window (and its small single-tap latency) only exists for a music capsule. */
    fun doubleTapWindowEnabled(configured: Boolean, activityIsMedia: Boolean): Boolean =
        configured && activityIsMedia
}
