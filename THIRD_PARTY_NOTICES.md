# Third-party notices — UNIVERSAL 0.5

## NES Emulator for Android (Cycloa)

UNIVERSAL 0.5 integrates `com.suzukiplan:nes-emulator-android:1.5.1` for the first playable system (Nintendo Entertainment System / NES).

- Upstream project: https://github.com/suzukiplan/nes-emulator-android
- License: GNU General Public License v3.0 (GPL-3.0)
- The upstream project uses Cycloa, also distributed under GPL-3.0.
- The emulator library is fetched by Gradle from the Verve Maven repository; no game ROM is bundled.

Because this dependency is GPL-3.0, distribution of a combined application must comply with GPL-3.0 and its corresponding source-code and notice requirements. Review the upstream license and include the full license text and corresponding source when distributing a release. The app does not include BIOS, firmware, or commercial games.

## Émulateurs externes (0.7)

UNIVERSAL 0.7 peut lancer PPSSPP (PSP), DuckStation (PS1) et NetherSX2/AetherSX2 (PS2) s'ils sont installés séparément. Ils ne sont ni embarqués, ni modifiés, ni redistribués par UNIVERSAL : ils restent soumis à leurs propres licences, que vous acceptez en les installant.

## Apache Commons Compress 1.26.2

Lecture des archives 7z. Licence Apache 2.0 (avec ses dépendances Commons IO et Commons Lang). https://commons.apache.org/proper/commons-compress/

## XZ for Java 1.9

Décompression LZMA / LZMA2 pour les archives 7z. Domaine public. https://tukaani.org/xz/java.html

## Émulateurs externes

UNIVERSAL ne contient aucun code de ces émulateurs : il les lance par intent s'ils sont installés (PPSSPP, DuckStation, NetherSX2 / AetherSX2, Dolphin, melonDS, Flycast, Snes9x EX+, GBC.emu, GBA.emu, NES.emu, MD.emu, Saturn.emu, mGBA, Pizza Boy, Mupen64Plus FZ, Azahar / Lime3DS / Citra, Eden / yuzu / Sudachi, Yaba Sanshiro 2). Chacun a sa propre licence et ses propres conditions d'obtention.
