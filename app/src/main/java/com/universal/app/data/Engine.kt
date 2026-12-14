package com.universal.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/** Contract for independently integrated emulator engines. */
interface EmulatorEngine {
    val id: String
    val name: String
    val consoles: Set<GameConsole>
    val requiredFiles: List<String>
    fun isAvailable(): Boolean
}

enum class Compat(val label: String) {
    NO_ENGINE("Aucun moteur"),
    READY("Moteur intégré"),
    EXTERNAL_READY("Moteur externe installé"),
    EXTERNAL_MISSING("Moteur externe à installer"),
}

/** Moteur intégré : la bibliothèque GPL-3.0 NES de suzukiplan (Cycloa). */
object NesEngine : EmulatorEngine {
    override val id = "nes-cycloa"
    override val name = "NES Emulator for Android (Cycloa)"
    override val consoles = setOf(GameConsole.NES)
    override val requiredFiles = emptyList<String>()
    override fun isAvailable() = true
}

/**
 * Moteur externe : un émulateur Android indépendant, installé à part, auquel UNIVERSAL
 * transmet le fichier du jeu (intent). Rien n'est embarqué ni copié ; l'émulation, le son,
 * les commandes et les sauvegardes sont gérés par l'application externe.
 */
class ExternalEngine(
    override val id: String,
    override val name: String,
    override val consoles: Set<GameConsole>,
    override val requiredFiles: List<String>,
    /** Noms de paquet possibles, par ordre de préférence. */
    val packages: List<String>,
    /** Activité de lancement (nom de classe complet), ou null pour viser seulement le paquet. */
    val activity: String? = null,
    /** Action de l'intent de lancement. */
    val action: String = Intent.ACTION_VIEW,
    /** Extras à ajouter ; « {uri} » est remplacé par l'URI du jeu. */
    val extras: Map<String, String> = emptyMap(),
    val formats: String,
    val installUrl: String? = null,
    val installHint: String,
) : EmulatorEngine {
    /** Toujours proposé : le lanceur est intégré ; l'installation de l'émulateur est vérifiée à part. */
    override fun isAvailable() = true

    @Suppress("DEPRECATION")
    fun installedPackage(context: Context): String? = packages.firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        } catch (e: Exception) {
            false
        }
    }

    fun isInstalled(context: Context) = installedPackage(context) != null

    /** Nom réel de l'application installée (utile quand plusieurs paquets sont possibles). */
    @Suppress("DEPRECATION")
    fun installedLabel(context: Context): String? {
        val pkg = installedPackage(context) ?: return null
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            null
        }
    }
}

/** PSP — PPSSPP (gratuit ou Gold). Ne demande aucun BIOS. */
val PpssppEngine = ExternalEngine(
    id = "ppsspp",
    name = "PPSSPP",
    consoles = setOf(GameConsole.PSP),
    requiredFiles = emptyList(),
    packages = listOf("org.ppsspp.ppssppgold", "org.ppsspp.ppsspp"),
    activity = "org.ppsspp.ppsspp.PpssppActivity",
    formats = "ISO, CSO, PBP",
    installUrl = "https://play.google.com/store/apps/details?id=org.ppsspp.ppsspp",
    installHint = "PPSSPP est sur le Play Store (version gratuite ou Gold).",
)

/** PS1 — DuckStation. Un BIOS PS1 est recommandé. */
val DuckStationEngine = ExternalEngine(
    id = "duckstation",
    name = "DuckStation",
    consoles = setOf(GameConsole.PS1),
    requiredFiles = listOf("BIOS PlayStation (dump de ta propre console), à placer dans le dossier BIOS de DuckStation"),
    packages = listOf("com.github.stenzek.duckstation"),
    activity = "com.github.stenzek.duckstation.EmulationActivity",
    action = Intent.ACTION_MAIN,
    extras = mapOf("bootPath" to "{uri}"),
    formats = "BIN, ISO, IMG, CHD, PBP",
    installUrl = "https://www.duckstation.org/",
    installHint = "Voir le site officiel de DuckStation pour la version Android disponible.",
)

/** PS2 — NetherSX2 / AetherSX2. Un BIOS PS2 est obligatoire. */
val Ps2Engine = ExternalEngine(
    id = "nethersx2",
    name = "NetherSX2 / AetherSX2",
    consoles = setOf(GameConsole.PS2),
    requiredFiles = listOf("BIOS PS2 (dump de ta propre console), à configurer dans l'émulateur"),
    packages = listOf("xyz.aethersx2.android"),
    activity = "xyz.aethersx2.android.EmulationActivity",
    action = Intent.ACTION_MAIN,
    extras = mapOf("bootPath" to "{uri}"),
    formats = "ISO, BIN, CHD, CSO, ZSO",
    installHint = "AetherSX2 n'est plus sur le Play Store : installe NetherSX2 ou AetherSX2 depuis la source de ton choix.",
)

/** GameCube / Wii — Dolphin. */
val DolphinEngine = ExternalEngine(
    id = "dolphin",
    name = "Dolphin",
    consoles = setOf(GameConsole.GC, GameConsole.WII),
    requiredFiles = emptyList(),
    packages = listOf("org.dolphinemu.dolphinemu"),
    activity = "org.dolphinemu.dolphinemu.ui.main.MainActivity",
    action = Intent.ACTION_MAIN,
    extras = mapOf("AutoStartFile" to "{uri}"),
    formats = "ISO, GCM, RVZ, WBFS, WIA",
    installUrl = "https://dolphin-emu.org/download/",
    installHint = "Dolphin Android est disponible sur le site officiel dolphin-emu.org.",
)

/** Nintendo DS — melonDS. Un BIOS est recommandé (sinon BIOS libre intégré). */
val MelonDsEngine = ExternalEngine(
    id = "melonds",
    name = "melonDS",
    consoles = setOf(GameConsole.NDS),
    requiredFiles = listOf("BIOS DS recommandé (bios7.bin, bios9.bin, firmware.bin) ; sinon BIOS libre"),
    packages = listOf("me.magnum.melonds"),
    activity = "me.magnum.melonds.ui.emulator.EmulatorActivity",
    action = "me.magnum.melonds.LAUNCH_ROM",
    extras = mapOf("uri" to "{uri}"),
    formats = "NDS",
    installUrl = "https://play.google.com/store/apps/details?id=me.magnum.melonds",
    installHint = "melonDS est sur le Play Store.",
)

/** Dreamcast — Flycast. */
val FlycastEngine = ExternalEngine(
    id = "flycast",
    name = "Flycast",
    consoles = setOf(GameConsole.DC),
    requiredFiles = listOf("BIOS Dreamcast recommandé (dc_boot.bin, dc_flash.bin)"),
    packages = listOf("com.flycast.emulator"),
    activity = "com.flycast.emulator.MainActivity",
    formats = "GDI, CHD, CDI",
    installUrl = "https://play.google.com/store/apps/details?id=com.flycast.emulator",
    installHint = "Flycast est sur le Play Store.",
)

/** Super Nintendo — Snes9x EX+. */
val Snes9xEngine = ExternalEngine(
    id = "snes9x-ex",
    name = "Snes9x EX+",
    consoles = setOf(GameConsole.SNES),
    requiredFiles = emptyList(),
    packages = listOf("com.explusalpha.Snes9xPlus"),
    formats = "SFC, SMC, SWC, FIG",
    installUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.Snes9xPlus",
    installHint = "Snes9x EX+ est sur le Play Store.",
)

/** Game Boy / Game Boy Color — GBC.emu ou mGBA. */
val GbcEngine = ExternalEngine(
    id = "gbc-emu",
    name = "GBC.emu",
    consoles = setOf(GameConsole.GB, GameConsole.GBC),
    requiredFiles = emptyList(),
    packages = listOf("com.explusalpha.GbcEmu", "io.mgba"),
    formats = "GB, GBC",
    installUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.GbcEmu",
    installHint = "GBC.emu ou mGBA, sur le Play Store.",
)

/** Game Boy Advance — GBA.emu, mGBA ou Pizza Boy GBA. */
val GbaEngine = ExternalEngine(
    id = "gba-emu",
    name = "GBA.emu",
    consoles = setOf(GameConsole.GBA),
    requiredFiles = listOf("BIOS GBA facultatif (dump de ta propre console) ; sinon BIOS libre de l'émulateur"),
    packages = listOf(
        "com.explusalpha.GbaEmu", "io.mgba", "it.dbtecno.pizzaboygbapro", "it.dbtecno.pizzaboygba",
    ),
    formats = "GBA",
    installUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.GbaEmu",
    installHint = "GBA.emu, mGBA ou Pizza Boy GBA, sur le Play Store.",
)

/** Famicom Disk System — NES.emu. */
val FdsEngine = ExternalEngine(
    id = "nes-emu",
    name = "NES.emu",
    consoles = setOf(GameConsole.FDS),
    requiredFiles = listOf("BIOS Disk System (disksys.rom), dump de ta propre console"),
    packages = listOf("com.explusalpha.NesEmu"),
    formats = "FDS",
    installUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.NesEmu",
    installHint = "NES.emu est sur le Play Store.",
)

/** Nintendo 64 — Mupen64Plus FZ. */
val Mupen64Engine = ExternalEngine(
    id = "mupen64plus-fz",
    name = "Mupen64Plus FZ",
    consoles = setOf(GameConsole.N64),
    requiredFiles = emptyList(),
    packages = listOf("org.mupen64plusae.v3.fzurita", "org.mupen64plusae.v3.fzurita.pro"),
    formats = "Z64, N64, V64",
    installUrl = "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita",
    installHint = "Mupen64Plus FZ est sur le Play Store.",
)

/** Nintendo 3DS — Azahar, Lime3DS ou Citra (selon ce qui est installé). */
val Nintendo3dsEngine = ExternalEngine(
    id = "azahar",
    name = "Azahar",
    consoles = setOf(GameConsole.N3DS),
    requiredFiles = listOf("Fichiers système 3DS facultatifs (dump de ta propre console)"),
    packages = listOf(
        "org.azahar_emu.azahar", "io.github.lime3ds.android", "org.citra.citra_emu",
        "org.citra.citra_emu.canary", "org.citra.emu",
    ),
    formats = "3DS, CCI, CXI, CIA, 3DSX",
    installUrl = "https://azahar-emu.org/",
    installHint = "Azahar (ou Lime3DS) : voir leur site officiel pour la version Android.",
)

// Wii U : aucun émulateur Android fiable n'existe à ce jour ; le jeu est importé et classé seulement.

/** Switch — Eden (ou un équivalent installé). Clés et firmware de ta propre console requis. */
val SwitchEngine = ExternalEngine(
    id = "switch",
    name = "Eden",
    consoles = setOf(GameConsole.SWITCH),
    requiredFiles = listOf("prod.keys et firmware, extraits de ta propre console, à configurer dans l'émulateur"),
    packages = listOf(
        "dev.eden.eden_emulator", "org.yuzu.yuzu_emu", "org.yuzu.yuzu_emu.ea", "org.sudachi.sudachi_emu",
    ),
    formats = "NSP, XCI, NRO",
    installUrl = "https://eden-emu.dev/",
    installHint = "Voir le site officiel de l'émulateur Switch de ton choix pour la version Android.",
)

/** Master System / Game Gear / Mega Drive — MD.emu. */
val MdEngine = ExternalEngine(
    id = "md-emu",
    name = "MD.emu",
    consoles = setOf(GameConsole.SMS, GameConsole.GG, GameConsole.MD),
    requiredFiles = emptyList(),
    packages = listOf("com.explusalpha.MdEmu"),
    formats = "SMS, GG, MD, GEN, SMD, BIN",
    installUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu",
    installHint = "MD.emu est sur le Play Store.",
)

/** Saturn — Saturn.emu ou Yaba Sanshiro 2. */
val SaturnEngine = ExternalEngine(
    id = "saturn",
    name = "Saturn.emu",
    consoles = setOf(GameConsole.SATURN),
    requiredFiles = listOf("BIOS Saturn recommandé (dump de ta propre console)"),
    packages = listOf("com.explusalpha.SaturnEmu", "org.devmiyax.yabasanshioro2"),
    formats = "CHD, CUE, ISO",
    installUrl = "https://play.google.com/store/apps/details?id=com.explusalpha.SaturnEmu",
    installHint = "Saturn.emu ou Yaba Sanshiro 2, sur le Play Store.",
)

object EngineRegistry {
    val engines: List<EmulatorEngine> = listOf(
        NesEngine, FdsEngine, Snes9xEngine, GbcEngine, GbaEngine, Mupen64Engine,
        DolphinEngine, MelonDsEngine, Nintendo3dsEngine, SwitchEngine,
        PpssppEngine, DuckStationEngine, Ps2Engine,
        MdEngine, SaturnEngine, FlycastEngine,
    )

    fun enginesFor(console: GameConsole): List<EmulatorEngine> =
        engines.filter { console in it.consoles && it.isAvailable() }

    /** Moteur externe prévu pour cette console, installé ou non. */
    fun external(console: GameConsole): ExternalEngine? =
        enginesFor(console).filterIsInstance<ExternalEngine>().firstOrNull()

    fun compat(console: GameConsole, context: Context): Compat {
        val list = enginesFor(console)
        if (list.isEmpty()) return Compat.NO_ENGINE
        if (list.any { it !is ExternalEngine }) return Compat.READY
        return if (list.filterIsInstance<ExternalEngine>().any { it.isInstalled(context) })
            Compat.EXTERNAL_READY else Compat.EXTERNAL_MISSING
    }
}
