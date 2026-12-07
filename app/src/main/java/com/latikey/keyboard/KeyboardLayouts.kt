package com.latikey.keyboard

enum class KeyAction { SHIFT, DELETE, ENTER, SPACE, TO_SYMBOLS, TO_LETTERS }

sealed interface KeySpec {
    /** Ancho relativo de la tecla dentro de su fila. Cada fila suma 10. */
    val weight: Float
}

/** Tecla que escribe texto. [alternates] aparecen al mantenerla pulsada. */
data class TextKey(
    val text: String,
    val alternates: List<String> = emptyList(),
    override val weight: Float = 1f,
) : KeySpec

/** Tecla de función (shift, borrar, espacio, cambio de capa...). */
data class ActionKey(
    val action: KeyAction,
    val label: String,
    override val weight: Float = 1f,
) : KeySpec

object KeyboardLayouts {

    private val alternatesByLetter = mapOf(
        "a" to listOf("á"),
        "e" to listOf("é"),
        "i" to listOf("í"),
        "o" to listOf("ó"),
        "u" to listOf("ú", "ü"),
    )

    private fun lettersOf(chars: String): List<TextKey> =
        chars.map { c ->
            val s = c.toString()
            TextKey(s, alternatesByLetter[s].orEmpty())
        }

    private fun symbolsOf(chars: String): List<TextKey> =
        chars.map { TextKey(it.toString()) }

    /** QWERTY latino: la Ñ vive en la fila central, junto a la L. */
    val letters: List<List<KeySpec>> = listOf(
        lettersOf("qwertyuiop"),
        lettersOf("asdfghjklñ"),
        buildList {
            add(ActionKey(KeyAction.SHIFT, "", 1.5f))
            addAll(lettersOf("zxcvbnm"))
            add(ActionKey(KeyAction.DELETE, "", 1.5f))
        },
        listOf(
            ActionKey(KeyAction.TO_SYMBOLS, "123", 1.4f),
            TextKey(","),
            TextKey("¿"),
            ActionKey(KeyAction.SPACE, "español", 3.2f),
            TextKey("¡"),
            TextKey("."),
            ActionKey(KeyAction.ENTER, "", 1.4f),
        ),
    )

    /** Números y símbolos. La Ñ sigue a mano en la última fila. */
    val symbols: List<List<KeySpec>> = listOf(
        symbolsOf("1234567890"),
        symbolsOf("-/:;()\$&@\""),
        buildList {
            addAll(symbolsOf("#¿?¡!'%*"))
            add(ActionKey(KeyAction.DELETE, "", 2f))
        },
        listOf(
            ActionKey(KeyAction.TO_LETTERS, "ABC", 1.5f),
            TextKey("ñ"),
            ActionKey(KeyAction.SPACE, "español", 5f),
            TextKey("."),
            ActionKey(KeyAction.ENTER, "", 1.5f),
        ),
    )
}
