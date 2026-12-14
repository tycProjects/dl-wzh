package com.universal.app.data

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs

/** Contrôles normalisés, indépendants des noms de boutons propres à chaque fabricant. */
enum class UniversalButton {
    UP, DOWN, LEFT, RIGHT,
    FACE_SOUTH, FACE_EAST, FACE_WEST, FACE_NORTH,
    START, SELECT, L1, R1, L2, R2,
    LEFT_STICK, RIGHT_STICK, L3, R3,
    UNKNOWN
}

data class UniversalInputEvent(
    val button: UniversalButton? = null,
    val pressed: Boolean = false,
    val axisX: Float = 0f,
    val axisY: Float = 0f,
    val source: String = "unknown",
)

data class ControllerStatus(
    val connected: Boolean = false,
    val deviceName: String = "Aucune manette détectée",
    val lastInput: String = "En attente d'une entrée",
    val axisX: Float = 0f,
    val axisY: Float = 0f,
)

/**
 * Pont d'entrée Android : normalise les manettes physiques et alimente directement
 * l'état NES (sans passer par un flux asynchrone, pour éviter toute touche bloquée).
 */
object InputBridge {
    private val _status = MutableStateFlow(ControllerStatus())
    val status = _status.asStateFlow()

    private val _events = MutableSharedFlow<UniversalInputEvent>(extraBufferCapacity = 64)
    val events = _events.asSharedFlow()

    fun onKeyEvent(event: KeyEvent): Boolean {
        val fromPad = event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_DPAD) ||
            event.isFromSource(InputDevice.SOURCE_JOYSTICK)
        if (!fromPad) return false

        val button = mapKey(event.keyCode)
        // Touches inconnues (ex. Retour) : on laisse Android les gérer.
        if (button == UniversalButton.UNKNOWN) return false
        // Répétitions automatiques : déjà appuyé, on ignore mais on consomme.
        if (event.repeatCount > 0) return true

        val pressed = event.action == KeyEvent.ACTION_DOWN
        val label = KeyEvent.keyCodeToString(event.keyCode).removePrefix("KEYCODE_")
        _status.update {
            it.copy(
                connected = true,
                deviceName = event.device?.name ?: "Manette Android",
                lastInput = label + if (pressed) " · appuyé" else " · relâché",
            )
        }
        nesBit(button)?.let { NesInputState.setBit(NesInputState.SRC_KEYS, it, pressed) }
        _events.tryEmit(UniversalInputEvent(button, pressed, source = "physical"))
        return true
    }

    fun onMotionEvent(event: MotionEvent): Boolean {
        if (!event.isFromSource(InputDevice.SOURCE_JOYSTICK)) return false
        if (event.action != MotionEvent.ACTION_MOVE) return false

        val stickX = deadZone(event.getAxisValue(MotionEvent.AXIS_X))
        val stickY = deadZone(event.getAxisValue(MotionEvent.AXIS_Y))
        // Beaucoup de manettes envoient leur croix directionnelle via le « hat ».
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val x = if (hatX != 0f) hatX else stickX
        val y = if (hatY != 0f) hatY else stickY

        var mask = 0
        if (x < -AXIS_THRESHOLD) mask = mask or Nes.LEFT
        if (x > AXIS_THRESHOLD) mask = mask or Nes.RIGHT
        if (y < -AXIS_THRESHOLD) mask = mask or Nes.UP
        if (y > AXIS_THRESHOLD) mask = mask or Nes.DOWN
        NesInputState.setMask(NesInputState.SRC_AXIS, mask)

        _status.update {
            it.copy(
                connected = true,
                deviceName = event.device?.name ?: "Manette Android",
                lastInput = "Joystick · X ${"%.2f".format(x)} / Y ${"%.2f".format(y)}",
                axisX = x,
                axisY = y,
            )
        }
        _events.tryEmit(UniversalInputEvent(axisX = x, axisY = y, source = "physical"))
        return true
    }

    /** À appeler quand l'app perd le focus : plus aucune touche ne doit rester « enfoncée ». */
    fun releaseAll() {
        NesInputState.clear()
    }

    fun virtualButton(button: UniversalButton, pressed: Boolean) {
        _events.tryEmit(UniversalInputEvent(button, pressed, source = "touch"))
    }

    private const val AXIS_THRESHOLD = 0.5f

    private fun deadZone(value: Float): Float = if (abs(value) < 0.16f) 0f else value

    /** Disposition « RetroArch » : bouton du bas = B NES, bouton de droite = A NES. */
    private fun nesBit(button: UniversalButton): Int? {
        val bit = baseNesBit(button)
        if (!NesInputState.swapAB) return bit
        return when (bit) {
            Nes.A -> Nes.B
            Nes.B -> Nes.A
            else -> bit
        }
    }

    private fun baseNesBit(button: UniversalButton): Int? = when (button) {
        UniversalButton.UP -> Nes.UP
        UniversalButton.DOWN -> Nes.DOWN
        UniversalButton.LEFT -> Nes.LEFT
        UniversalButton.RIGHT -> Nes.RIGHT
        UniversalButton.FACE_SOUTH, UniversalButton.FACE_WEST -> Nes.B
        UniversalButton.FACE_EAST, UniversalButton.FACE_NORTH -> Nes.A
        UniversalButton.START, UniversalButton.R1 -> Nes.START
        UniversalButton.SELECT, UniversalButton.L1 -> Nes.SELECT
        else -> null
    }

    private fun mapKey(keyCode: Int): UniversalButton = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> UniversalButton.UP
        KeyEvent.KEYCODE_DPAD_DOWN -> UniversalButton.DOWN
        KeyEvent.KEYCODE_DPAD_LEFT -> UniversalButton.LEFT
        KeyEvent.KEYCODE_DPAD_RIGHT -> UniversalButton.RIGHT
        KeyEvent.KEYCODE_BUTTON_A -> UniversalButton.FACE_SOUTH
        KeyEvent.KEYCODE_BUTTON_B -> UniversalButton.FACE_EAST
        KeyEvent.KEYCODE_BUTTON_X -> UniversalButton.FACE_WEST
        KeyEvent.KEYCODE_BUTTON_Y -> UniversalButton.FACE_NORTH
        KeyEvent.KEYCODE_BUTTON_START -> UniversalButton.START
        KeyEvent.KEYCODE_BUTTON_SELECT -> UniversalButton.SELECT
        KeyEvent.KEYCODE_BUTTON_L1 -> UniversalButton.L1
        KeyEvent.KEYCODE_BUTTON_R1 -> UniversalButton.R1
        KeyEvent.KEYCODE_BUTTON_L2 -> UniversalButton.L2
        KeyEvent.KEYCODE_BUTTON_R2 -> UniversalButton.R2
        KeyEvent.KEYCODE_BUTTON_THUMBL -> UniversalButton.L3
        KeyEvent.KEYCODE_BUTTON_THUMBR -> UniversalButton.R3
        else -> UniversalButton.UNKNOWN
    }
}
