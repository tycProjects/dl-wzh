package com.universal.app.data

import com.universal.app.data.GameConsole.*

enum class Confidence { CERTAIN, PROBABLE, AMBIGUOUS, UNKNOWN }

data class Detection(
    val console: GameConsole?,
    val confidence: Confidence,
    val candidates: List<GameConsole> = emptyList(),
    val note: String? = null,
    val rejection: String? = null,
)

/**
 * Identifie la console d'un fichier : signatures du contenu d'abord,
 * extension en dernier recours. Une extension seule n'est jamais "certaine".
 * Entrée : les premiers octets du fichier (4 Mo max).
 */
object GameDetector {
    const val HEAD_SIZE = 4 * 1024 * 1024

    // ZIP, 7z et GZ sont extraits à l'import (voir ZipImporter) ; les autres formats restent refusés.
    private val ARCHIVES = setOf("rar", "tar", "xz", "bz2", "zst", "tgz", "lz")
    private val SNES_EXT = setOf("sfc", "smc", "swc", "fig")
    private val DISC_EXT = setOf("iso", "bin", "img", "mdf", "nrg", "")
    private val DISC_CANDIDATES = listOf(PS1, PS2, PSP, PS3, SATURN, DC, XBOX, X360)

    private val EXT_MAP: Map<String, GameConsole> = mapOf(
        "nes" to NES, "fds" to FDS, "qd" to FDS,
        "sfc" to SNES, "smc" to SNES, "swc" to SNES, "fig" to SNES,
        "gb" to GB, "gbc" to GBC, "gba" to GBA, "vb" to VB, "vboy" to VB,
        "nds" to NDS, "dsi" to NDS,
        "3ds" to N3DS, "cci" to N3DS, "cxi" to N3DS, "cia" to N3DS, "3dsx" to N3DS,
        "n64" to N64, "z64" to N64, "v64" to N64, "ndd" to N64,
        "gcm" to GC, "gcz" to GC, "tgc" to GC, "wbfs" to WII, "wad" to WII,
        "wud" to WIIU, "wux" to WIIU, "rpx" to WIIU, "wua" to WIIU,
        "sms" to SMS, "gg" to GG, "md" to MD, "gen" to MD, "smd" to MD,
        "cdi" to DC, "gdi" to DC,
        "xex" to X360, "xiso" to XBOX, "xbe" to XBOX,
        "nsp" to SWITCH, "xci" to SWITCH, "nro" to SWITCH, "nso" to SWITCH, "nca" to SWITCH,
        "nsz" to SWITCH, "xcz" to SWITCH,
        "cso" to PSP,
    )

    fun detect(fileName: String, head: ByteArray, size: Long): Detection {
        val ext = fileName.substringAfterLast('.', "").lowercase()

        if (ext in ARCHIVES) {
            return reject("Archive non prise en charge : seul le format ZIP est géré. Extrayez le jeu avant l'import.")
        }
        if (ext == "cue") {
            return reject("Fichier CUE seul. Importez le BIN, l'ISO ou le CHD associé.")
        }
        if (head.isEmpty()) return reject("Fichier vide.")

        magic(head, ext)?.let { return it }
        if (ext in SNES_EXT && snesHeader(head)) {
            return Detection(SNES, Confidence.CERTAIN, listOf(SNES), "En-tête SNES valide (somme de contrôle).")
        }
        if (ext in DISC_EXT) discScan(head)?.let { return it }

        EXT_MAP[ext]?.let {
            return Detection(it, Confidence.PROBABLE, listOf(it), "Identifié par l'extension seulement.")
        }
        if (ext in DISC_EXT && head.find("CD001", 0, 0x10000) >= 0) {
            return Detection(null, Confidence.AMBIGUOUS, DISC_CANDIDATES, "Disque reconnu, console à confirmer.")
        }
        return Detection(null, Confidence.UNKNOWN, emptyList(), "Format non reconnu. Choisissez la console.")
    }

    private fun reject(msg: String) = Detection(null, Confidence.UNKNOWN, rejection = msg)

    private fun magic(h: ByteArray, ext: String): Detection? {
        fun one(c: GameConsole, conf: Confidence = Confidence.CERTAIN, note: String? = null) =
            Detection(c, conf, listOf(c), note)

        val sega = tmrSega(h)
        return when {
            h.at(0, 0x4E, 0x45, 0x53, 0x1A) -> one(NES)
            h.at(0, 0x46, 0x44, 0x53, 0x1A) || h.text(1, "*NINTENDO-HVC*") -> one(FDS)
            h.text(0, "WUX0") -> one(WIIU)
            h.text(0, "WUP-") -> one(WIIU, Confidence.PROBABLE, "Disque Wii U.")
            h.at(0, 0x57, 0x42, 0x46, 0x53) -> one(WII) // WBFS
            h.at(0, 0x52, 0x56, 0x5A, 0x01) || h.at(0, 0x57, 0x49, 0x41, 0x01) -> wia(h) // RVZ / WIA
            h.at(4, 0x24, 0xFF, 0xAE, 0x51) && h.size > 0xB2 && (h[0xB2].toInt() and 0xFF) == 0x96 -> one(GBA)
            h.at(0xC0, 0x24, 0xFF, 0xAE, 0x51, 0x69, 0x9A, 0xA2, 0x21) -> one(NDS)
            h.at(0x104, 0xCE, 0xED, 0x66, 0x66) ->
                if (h.size > 0x143 && (h[0x143].toInt() and 0x80) != 0) one(GBC) else one(GB)
            h.at(0, 0x80, 0x37, 0x12, 0x40) || h.at(0, 0x37, 0x80, 0x40, 0x12) || h.at(0, 0x40, 0x12, 0x37, 0x80) -> one(N64)
            h.text(0x100, "SEGA MEGA DRIVE") || h.text(0x100, "SEGA GENESIS") -> one(MD)
            sega != null -> one(sega)
            h.at(0x1C, 0xC2, 0x33, 0x9F, 0x3D) -> one(GC)
            h.at(0x18, 0x5D, 0x1C, 0x9E, 0xA3) -> one(WII)
            h.text(0x10000, "MICROSOFT*XBOX*MEDIA") ->
                Detection(XBOX, Confidence.PROBABLE, listOf(XBOX, X360), "Disque Xbox, génération à confirmer.")
            h.text(0, "XBEH") -> one(XBOX)
            h.text(0, "XEX2") -> one(X360)
            h.text(0, "LIVE") || h.text(0, "PIRS") || h.text(0, "CON ") ->
                one(X360, Confidence.PROBABLE, "Conteneur Xbox 360.")
            h.text(0x100, "NCSD") || h.text(0x100, "NCCH") || h.text(0, "3DSX") -> one(N3DS)
            h.text(0, "PFS0") -> one(SWITCH, Confidence.PROBABLE, "Conteneur NSP.")
            ext == "xci" && h.text(0x100, "HEAD") -> one(SWITCH, Confidence.PROBABLE, "Cartouche XCI.")
            h.text(0, "PS-X EXE") -> one(PS1, Confidence.PROBABLE, "Exécutable PlayStation (PS-X EXE).")
            h.at(0, 0x7F, 0x43, 0x4E, 0x54) -> one(PS4)
            h.at(0, 0x7F, 0x50, 0x4B, 0x47) ->
                Detection(null, Confidence.AMBIGUOUS, listOf(PS3, PSP), "Package Sony, console à confirmer.")
            h.text(0, "CISO") ->
                Detection(PSP, Confidence.PROBABLE, listOf(PSP, PS2), "CSO : PSP le plus probable.")
            h.text(0, "ZISO") ->
                Detection(null, Confidence.AMBIGUOUS, listOf(PSP, PS2), "ZSO : console à confirmer.")
            h.at(0, 0x00, 0x50, 0x42, 0x50) ->
                Detection(null, Confidence.AMBIGUOUS, listOf(PSP, PS1), "EBOOT : PSP ou PS1.")
            h.text(0, "MComprHD") ->
                Detection(null, Confidence.AMBIGUOUS, listOf(PS1, PS2, PSP, SATURN, DC), "CHD : console à confirmer.")
            else -> null
        }
    }

    /** « TMR SEGA » : le quartet de région (5 à 7) distingue la Game Gear de la Master System. */
    private fun tmrSega(h: ByteArray): GameConsole? {
        for (base in intArrayOf(0x7FF0, 0x3FF0, 0x1FF0)) {
            if (h.text(base, "TMR SEGA")) {
                val region = if (base + 0xF < h.size) (h[base + 0xF].toInt() and 0xF0) shr 4 else 0
                return if (region in 5..7) GG else SMS
            }
        }
        return null
    }

    /**
     * En-tête interne SNES (LoROM 0x7FC0 / HiROM 0xFFC0, avec ou sans en-tête de copieur de 512 octets) :
     * complément + somme de contrôle = 0xFFFF, et un titre en ASCII imprimable.
     */
    private fun snesHeader(h: ByteArray): Boolean {
        for (shift in intArrayOf(0, 0x200)) {
            for (base in intArrayOf(0x7FC0, 0xFFC0)) {
                val o = base + shift
                if (o + 0x20 > h.size) continue
                val comp = (h[o + 0x1C].toInt() and 0xFF) or ((h[o + 0x1D].toInt() and 0xFF) shl 8)
                val sum = (h[o + 0x1E].toInt() and 0xFF) or ((h[o + 0x1F].toInt() and 0xFF) shl 8)
                if (comp + sum != 0xFFFF) continue
                var printable = 0
                for (i in 0 until 21) {
                    val c = h[o + i].toInt() and 0xFF
                    if (c in 0x20..0x7E) printable++
                }
                if (printable >= 15) return true
            }
        }
        return false
    }

    private fun wia(h: ByteArray): Detection {
        val type = if (h.size >= 0x4C) {
            ((h[0x48].toInt() and 0xFF) shl 24) or ((h[0x49].toInt() and 0xFF) shl 16) or
                ((h[0x4A].toInt() and 0xFF) shl 8) or (h[0x4B].toInt() and 0xFF)
        } else 0
        return when (type) {
            1 -> Detection(GC, Confidence.PROBABLE, listOf(GC))
            2 -> Detection(WII, Confidence.PROBABLE, listOf(WII))
            else -> Detection(null, Confidence.AMBIGUOUS, listOf(GC, WII), "Image compressée, console à confirmer.")
        }
    }

    private fun discScan(h: ByteArray): Detection? {
        fun p(c: GameConsole, note: String) = Detection(c, Confidence.PROBABLE, listOf(c), note)
        return when {
            h.find("SEGA SEGASATURN", 0, 0x1000) >= 0 -> p(SATURN, "Signature disque Saturn.")
            h.find("SEGA SEGAKATANA", 0, 0x1000) >= 0 -> p(DC, "Signature disque Dreamcast.")
            h.find("PS3_GAME") >= 0 -> p(PS3, "Dossier PS3_GAME trouvé.")
            h.find("PSP_GAME") >= 0 -> p(PSP, "Dossier PSP_GAME trouvé.")
            h.find("BOOT2") >= 0 -> p(PS2, "SYSTEM.CNF PS2 trouvé.")
            h.find("BOOT = cdrom") >= 0 || h.find("BOOT=cdrom") >= 0 -> p(PS1, "SYSTEM.CNF PS1 trouvé.")
            else -> null
        }
    }

    // ---- helpers ----
    private fun ByteArray.at(off: Int, vararg v: Int): Boolean {
        if (off + v.size > size) return false
        for (i in v.indices) if ((this[off + i].toInt() and 0xFF) != v[i]) return false
        return true
    }

    private fun ByteArray.text(off: Int, s: String): Boolean {
        if (off + s.length > size) return false
        for (i in s.indices) if ((this[off + i].toInt() and 0xFF) != s[i].code) return false
        return true
    }

    private fun ByteArray.find(s: String, from: Int = 0, to: Int = size): Int {
        val end = minOf(to, size) - s.length
        val first = s[0].code
        var i = from
        while (i <= end) {
            if ((this[i].toInt() and 0xFF) == first && text(i, s)) return i
            i++
        }
        return -1
    }
}
