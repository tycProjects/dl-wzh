package com.universal.app.data

enum class Maker(val label: String) {
    SONY("Sony PlayStation"),
    NINTENDO("Nintendo"),
    MICROSOFT("Microsoft Xbox"),
    SEGA("SEGA"),
}

enum class GameConsole(val label: String, val maker: Maker, val experimental: Boolean = false) {
    PS1("PlayStation", Maker.SONY),
    PS2("PlayStation 2", Maker.SONY),
    PSP("PSP", Maker.SONY),
    PS3("PlayStation 3", Maker.SONY, true),
    PS4("PlayStation 4", Maker.SONY, true),

    NES("NES", Maker.NINTENDO),
    FDS("Famicom Disk System", Maker.NINTENDO),
    SNES("Super Nintendo", Maker.NINTENDO),
    GB("Game Boy", Maker.NINTENDO),
    GBC("Game Boy Color", Maker.NINTENDO),
    GBA("Game Boy Advance", Maker.NINTENDO),
    VB("Virtual Boy", Maker.NINTENDO),
    NDS("Nintendo DS", Maker.NINTENDO),
    N3DS("Nintendo 3DS", Maker.NINTENDO, true),
    N64("Nintendo 64", Maker.NINTENDO),
    GC("GameCube", Maker.NINTENDO),
    WII("Wii", Maker.NINTENDO, true),
    WIIU("Wii U", Maker.NINTENDO, true),
    SWITCH("Switch", Maker.NINTENDO, true),

    XBOX("Xbox", Maker.MICROSOFT),
    X360("Xbox 360", Maker.MICROSOFT, true),
    XONE("Xbox One", Maker.MICROSOFT, true),

    SMS("Master System", Maker.SEGA),
    GG("Game Gear", Maker.SEGA),
    MD("Mega Drive", Maker.SEGA),
    SATURN("Saturn", Maker.SEGA),
    DC("Dreamcast", Maker.SEGA),
}
