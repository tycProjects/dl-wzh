package com.universal.app.data

/** Bits attendus par NESView.tick(). */
object Nes {
    const val A = 1
    const val B = 2
    const val SELECT = 4
    const val START = 8
    const val UP = 16
    const val DOWN = 32
    const val LEFT = 64
    const val RIGHT = 128
}

/**
 * État de la manette NES partagé entre l'UI tactile, les manettes physiques et la boucle d'émulation.
 *
 * Chaque source (croix tactile, boutons tactiles, clavier/manette, joystick) possède son propre masque :
 * ainsi, relâcher un doigt ne coupe jamais une touche encore tenue par une autre source.
 */
object NesInputState {
    const val SRC_DPAD = 0
    const val SRC_ACTION = 1
    const val SRC_MENU = 2
    const val SRC_KEYS = 3
    const val SRC_AXIS = 4
    private const val SRC_COUNT = 5

    /** Inverse A et B pour les manettes physiques (réglage utilisateur). */
    @Volatile var swapAB = false

    private val masks = IntArray(SRC_COUNT)
    @Volatile private var merged = 0

    @Synchronized fun setMask(source: Int, mask: Int) {
        masks[source] = mask
        recompute()
    }

    @Synchronized fun setBit(source: Int, bit: Int, pressed: Boolean) {
        masks[source] = if (pressed) masks[source] or bit else masks[source] and bit.inv()
        recompute()
    }

    @Synchronized fun clear() {
        masks.fill(0)
        merged = 0
    }

    /** Code à passer à NESView.tick() ; lecture sans verrou, appelée à chaque image. */
    fun code(): Int = merged

    private fun recompute() {
        var m = 0
        for (x in masks) m = m or x
        // Directions opposées simultanées : impossibles sur une vraie manette NES.
        if ((m and Nes.UP) != 0 && (m and Nes.DOWN) != 0) m = m and (Nes.UP or Nes.DOWN).inv()
        if ((m and Nes.LEFT) != 0 && (m and Nes.RIGHT) != 0) m = m and (Nes.LEFT or Nes.RIGHT).inv()
        merged = m
    }
}
