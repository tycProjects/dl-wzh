package com.minikraft.game

object B {
    const val AIR = 0; const val GRASS = 1; const val DIRT = 2; const val STONE = 3; const val SAND = 4
    const val WOOD = 5; const val LEAVES = 6; const val WATER = 7; const val SNOW = 8; const val PLANKS = 9

    private fun c(r: Int, g: Int, b: Int) = floatArrayOf(r / 255f, g / 255f, b / 255f)

    val top = arrayOf(c(0,0,0), c(95,170,65), c(134,96,67), c(128,128,128), c(219,207,142),
        c(150,120,70), c(50,130,50), c(50,100,200), c(240,245,250), c(170,130,80))
    val side = arrayOf(c(0,0,0), c(120,110,62), c(134,96,67), c(128,128,128), c(219,207,142),
        c(102,81,50), c(50,130,50), c(50,100,200), c(225,230,235), c(170,130,80))
    val bottom = side.copyOf().also { it[GRASS] = it[DIRT]; it[SNOW] = it[DIRT] }
    val names = arrayOf("Udara", "Rumput", "Tanah", "Batu", "Pasir", "Kayu", "Daun", "Air", "Salju", "Papan")
    val hotbar = intArrayOf(DIRT, STONE, SAND, WOOD, PLANKS, LEAVES, GRASS, SNOW)

    fun solid(id: Int) = id != AIR && id != WATER
}
