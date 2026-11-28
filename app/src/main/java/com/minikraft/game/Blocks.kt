package com.minikraft.game

object B {
    const val AIR = 0; const val GRASS = 1; const val DIRT = 2; const val STONE = 3; const val SAND = 4
    const val WOOD = 5; const val LEAVES = 6; const val WATER = 7; const val SNOW = 8; const val PLANKS = 9
    const val COBBLE = 10; const val COAL_ORE = 11; const val IRON_ORE = 12; const val BAMBOO = 13
    const val TALLGRASS = 14; const val FLOWER = 15; const val WHEAT = 16; const val CARROT = 17
    const val TORCH = 18; const val TABLE = 19; const val NUM = 20
    // item (bukan blok)
    const val STICK = 100; const val WOOD_PICK = 101; const val STONE_PICK = 102; const val IRON_PICK = 103
    const val WOOD_SWORD = 104; const val STONE_SWORD = 105; const val IRON_SWORD = 106
    const val COAL = 107; const val IRON = 108; const val WHEAT_I = 109; const val CARROT_I = 110
    const val BREAD = 111; const val HONEY = 112; const val FISH = 113; const val BEEF = 114

    private val NAMES = arrayOf("Udara", "Rumput", "Tanah", "Batu", "Pasir", "Kayu", "Daun", "Air", "Salju", "Papan",
        "Batu Bulat", "Bijih Batubara", "Bijih Besi", "Bambu", "Rumput Tinggi", "Bunga", "Gandum", "Wortel", "Obor", "Meja Kerja")

    fun name(id: Int): String = if (id < NUM) NAMES[id] else when (id) {
        STICK -> "Tongkat"; WOOD_PICK -> "Beliung Kayu"; STONE_PICK -> "Beliung Batu"; IRON_PICK -> "Beliung Besi"
        WOOD_SWORD -> "Pedang Kayu"; STONE_SWORD -> "Pedang Batu"; IRON_SWORD -> "Pedang Besi"
        COAL -> "Batubara"; IRON -> "Besi"; WHEAT_I -> "Gandum"; CARROT_I -> "Wortel"; BREAD -> "Roti"
        HONEY -> "Madu"; FISH -> "Ikan"; BEEF -> "Daging"; else -> "?"
    }

    fun cross(id: Int) = id in BAMBOO..TORCH
    fun solid(id: Int) = id != AIR && id != WATER && !cross(id)
    fun targetable(id: Int) = id != AIR && id != WATER
    fun rock(id: Int) = id == STONE || id == COBBLE || id == COAL_ORE || id == IRON_ORE

    fun hardness(id: Int): Float = when (id) {
        GRASS -> 0.9f; DIRT, SAND -> 0.75f; STONE, COBBLE -> 4f; COAL_ORE, IRON_ORE -> 5f
        WOOD, TABLE -> 2f; PLANKS -> 1.5f; LEAVES, SNOW -> 0.3f; else -> 0.05f
    }
    fun breakTime(id: Int, tool: Int): Float {
        val m = if (rock(id)) when (tool) { WOOD_PICK -> 2f; STONE_PICK -> 3.5f; IRON_PICK -> 6f; else -> 0.4f } else 1f
        return hardness(id) / m
    }
    fun drop(id: Int): Int = when (id) {
        GRASS -> DIRT; STONE -> COBBLE; COAL_ORE -> COAL; IRON_ORE -> IRON; WHEAT -> WHEAT_I; CARROT -> CARROT_I; else -> id
    }
    fun placeAs(item: Int): Int = when {
        item in 1 until NUM && item != WATER -> item
        item == WHEAT_I -> WHEAT; item == CARROT_I -> CARROT; else -> 0
    }
    fun food(item: Int): Int = when (item) { BREAD -> 6; CARROT_I -> 3; HONEY -> 4; FISH -> 3; BEEF -> 6; else -> 0 }
    fun damage(tool: Int): Float = when (tool) {
        WOOD_SWORD -> 4f; STONE_SWORD -> 5f; IRON_SWORD -> 6f; WOOD_PICK -> 2f; STONE_PICK -> 3f; IRON_PICK -> 4f; else -> 1f
    }
    fun maxStack(id: Int) = if (id in WOOD_PICK..IRON_SWORD) 1 else 64

    private val tTop = IntArray(NUM); private val tSide = IntArray(NUM); private val tBot = IntArray(NUM)
    init {
        fun s(id: Int, t: Int, sd: Int = t, b: Int = t) { tTop[id] = t; tSide[id] = sd; tBot[id] = b }
        s(GRASS, Tex.GRASS_TOP, Tex.GRASS_SIDE, Tex.DIRT); s(DIRT, Tex.DIRT); s(STONE, Tex.STONE); s(SAND, Tex.SAND)
        s(WOOD, Tex.WOOD_TOP, Tex.WOOD_SIDE, Tex.WOOD_TOP); s(LEAVES, Tex.LEAVES); s(WATER, Tex.WATER)
        s(SNOW, Tex.SNOW); s(PLANKS, Tex.PLANKS); s(COBBLE, Tex.COBBLE); s(COAL_ORE, Tex.COAL_ORE)
        s(IRON_ORE, Tex.IRON_ORE); s(BAMBOO, Tex.BAMBOO); s(TALLGRASS, Tex.TALLGRASS); s(FLOWER, Tex.FLOWER)
        s(WHEAT, Tex.WHEAT); s(CARROT, Tex.CARROT); s(TORCH, Tex.TORCH)
        s(TABLE, Tex.TABLE_TOP, Tex.TABLE_SIDE, Tex.PLANKS)
    }
    fun tile(id: Int, face: Int): Int = when (face) { 2 -> tTop[id]; 3 -> tBot[id]; else -> tSide[id] }
}
