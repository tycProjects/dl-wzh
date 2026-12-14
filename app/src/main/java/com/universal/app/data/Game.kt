package com.universal.app.data

import org.json.JSONObject

data class Game(
    val id: String,
    val uri: String,
    val title: String,
    val fileName: String,
    val consoleId: String,
    val format: String,
    val size: Long,
    val addedAt: Long,
    val lastPlayed: Long = 0L,
    val playTimeMs: Long = 0L,
    val favorite: Boolean = false,
    val confidence: String = "CERTAIN",
    /** Empreinte rapide (taille + début + fin du fichier) pour repérer les doublons. */
    val fingerprint: String = "",
    /** Horodatage de la jaquette personnalisée (0 = aucune) ; sert aussi à rafraîchir l'affichage. */
    val coverRev: Long = 0L,
) {
    val console: GameConsole get() = GameConsole.valueOf(consoleId)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("uri", uri)
        .put("title", title)
        .put("fileName", fileName)
        .put("console", consoleId)
        .put("format", format)
        .put("size", size)
        .put("addedAt", addedAt)
        .put("lastPlayed", lastPlayed)
        .put("playTimeMs", playTimeMs)
        .put("favorite", favorite)
        .put("confidence", confidence)
        .put("fp", fingerprint)
        .put("coverRev", coverRev)

    companion object {
        fun fromJson(o: JSONObject): Game {
            val console = GameConsole.valueOf(o.getString("console"))
            return Game(
                id = o.getString("id"),
                uri = o.getString("uri"),
                title = o.getString("title"),
                fileName = o.optString("fileName", o.getString("title")),
                consoleId = console.name,
                format = o.optString("format", "?"),
                size = o.optLong("size", 0L),
                addedAt = o.optLong("addedAt", 0L),
                lastPlayed = o.optLong("lastPlayed", 0L),
                playTimeMs = o.optLong("playTimeMs", 0L),
                favorite = o.optBoolean("favorite", false),
                confidence = o.optString("confidence", "CERTAIN"),
                fingerprint = o.optString("fp", ""),
                coverRev = o.optLong("coverRev", 0L),
            )
        }
    }
}
