package com.minikraft.game

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.sqrt

/** Atlas tekstur 32x32 per tile, dibuat prosedural saat game start (tanpa file gambar). */
object Tex {
    const val TS = 32; const val N = 8
    const val GRASS_TOP = 0; const val GRASS_SIDE = 1; const val DIRT = 2; const val STONE = 3; const val SAND = 4
    const val WOOD_SIDE = 5; const val WOOD_TOP = 6; const val LEAVES = 7; const val WATER = 8; const val SNOW = 9
    const val PLANKS = 10; const val COBBLE = 11; const val COAL_ORE = 12; const val IRON_ORE = 13
    const val BAMBOO = 14; const val TALLGRASS = 15; const val FLOWER = 16; const val WHEAT = 17
    const val CARROT = 18; const val TORCH = 19; const val TABLE_TOP = 20; const val TABLE_SIDE = 21
    const val OUTLINE = 22; const val CRACK = 23
    const val COW_BROWN = 29; const val COW_WHITE = 30; const val HORSE_BROWN = 31; const val HORSE_DARK = 32
    const val SPIDER = 33; const val SPIDER_EYE = 34; const val BEE_YELLOW = 35; const val BEE_BLACK = 36
    const val SHARK = 37; const val SHARK_WHITE = 38; const val FISH_ORANGE = 39; const val FISH_BLUE = 40
    const val ZOMBIE_GREEN = 41; const val ZOMBIE_BLUE = 42; const val SKELETON = 43; const val VILL_ROBE = 44
    const val VILL_SKIN = 45; const val GOLEM = 46; const val GOLEM_VINE = 47; const val ARROW = 48
    const val WHITE = 49; const val DARK = 50

    private val COLORS = arrayOf(
        intArrayOf(110, 75, 45), intArrayOf(235, 230, 220), intArrayOf(140, 90, 50), intArrayOf(50, 35, 25),
        intArrayOf(45, 40, 40), intArrayOf(200, 30, 30), intArrayOf(240, 190, 40), intArrayOf(40, 35, 30),
        intArrayOf(110, 125, 140), intArrayOf(225, 230, 235), intArrayOf(235, 130, 50), intArrayOf(80, 140, 200),
        intArrayOf(80, 150, 80), intArrayOf(50, 70, 160), intArrayOf(215, 215, 205), intArrayOf(110, 80, 60),
        intArrayOf(200, 150, 120), intArrayOf(190, 190, 185), intArrayOf(90, 130, 80), intArrayOf(120, 90, 60),
        intArrayOf(245, 245, 250), intArrayOf(45, 45, 55))

    private fun h(x: Int, y: Int, s: Int): Float {
        var k = x * 374761393 + y * 668265263 + s * 1274126177
        k = (k xor (k ushr 13)) * 1274126177
        k = k xor (k ushr 16)
        return (k and 0xFFFF) / 65535f
    }
    private fun c(v: Float) = v.toInt().coerceIn(0, 255)
    private fun col(r: Float, g: Float, b: Float) = (255 shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    private fun coli(r: Int, g: Int, b: Int) = col(r.toFloat(), g.toFloat(), b.toFloat())
    private fun nz(r: Int, g: Int, b: Int, v: Float, x: Int, y: Int, s: Int): Int {
        val n = (h(x, y, s) - 0.5f) * v
        return col(r + n, g + n, b + n)
    }
    private fun stone(x: Int, y: Int): Int {
        val d = if (h(x / 4, y / 4, 4) > 0.82f) -28 else 0
        return nz(125 + d, 125 + d, 125 + d, 26f, x, y, 4)
    }

    private fun tp(t: Int, x: Int, y: Int): Int = when (t) {
        GRASS_TOP -> nz(90, 165, 60, 34f, x, y, 1)
        GRASS_SIDE -> if (y < 7 + (h(x, 0, 9) * 5).toInt()) nz(90, 165, 60, 34f, x, y, 1) else nz(134, 96, 67, 36f, x, y, 2)
        DIRT -> if (h(x / 2, y / 2, 8) > 0.88f) nz(100, 70, 48, 10f, x, y, 3) else nz(134, 96, 67, 36f, x, y, 2)
        STONE -> stone(x, y)
        SAND -> nz(219, 207, 142, 16f, x, y, 5)
        WOOD_SIDE -> { val s = if ((x / 2) % 4 == 0) -22 else 0; nz(104 + s, 82 + s, 50 + s, 14f, x, y, 6) }
        WOOD_TOP -> {
            val dx = x - 15.5f; val dy = y - 15.5f; val d = sqrt(dx * dx + dy * dy)
            if (d > 14f) nz(80, 62, 38, 10f, x, y, 7) else if (d.toInt() % 4 < 2) nz(172, 136, 82, 10f, x, y, 7) else nz(150, 116, 68, 10f, x, y, 7)
        }
        LEAVES -> if (h(x, y, 12) < 0.18f) nz(25, 80, 25, 20f, x, y, 12) else nz(45, 125, 45, 50f, x, y, 12)
        WATER -> if (h(x / 3, y, 14) > 0.85f) nz(90, 140, 230, 10f, x, y, 13) else nz(35, 95, 205, 20f, x, y, 13)
        SNOW -> nz(244, 248, 252, 10f, x, y, 15)
        PLANKS -> { val s = if (y % 8 == 0) -35 else 0; nz(172 + s, 132 + s, 82 + s, 14f, x, y + (x / 16) * 5, 16) }
        COBBLE -> {
            val g = 100 + (h(x / 8, y / 8, 17) * 50).toInt(); val s = if (x % 8 == 0 || y % 8 == 0) -30 else 0
            nz(g + s, g + s, g + s, 16f, x, y, 18)
        }
        COAL_ORE -> if (h(x / 5, y / 5, 21) > 0.72f) nz(30, 30, 34, 14f, x, y, 19) else stone(x, y)
        IRON_ORE -> if (h(x / 5, y / 5, 22) > 0.74f) nz(205, 165, 135, 20f, x, y, 20) else stone(x, y)
        BAMBOO -> if (x in 13..18) { if (y % 11 == 0) nz(60, 110, 35, 10f, x, y, 23) else nz(110, 170, 60, 16f, x, y, 24) } else 0
        TALLGRASS -> if (y >= 32 - (8 + (h(x / 3, 0, 30) * 20).toInt()) && h(x / 2, 1, 31) > 0.35f) nz(70, 150, 45, 40f, x, y, 32) else 0
        FLOWER -> {
            val dx = x - 15.5f; val dy = y - 9f; val d2 = dx * dx + dy * dy
            if (d2 < 6f) coli(250, 210, 40) else if (d2 < 30f) nz(215, 40, 50, 30f, x, y, 34)
            else if (x in 15..16 && y >= 14) nz(60, 140, 40, 20f, x, y, 35) else 0
        }
        WHEAT -> if (h(x / 3, 5, 33) > 0.2f && y >= 6 + (h(x / 3, 5, 34) * 10).toInt()) {
            if (y > 24) nz(90, 150, 50, 20f, x, y, 36) else nz(212, 186, 72, 36f, x, y, 37)
        } else 0
        CARROT -> if (y in 3..15 && x in 8..24 && h(x / 2, y / 2, 38) > 0.35f) nz(60, 160, 50, 30f, x, y, 39)
            else if (y in 16..28 && abs(x - 16) <= (28 - y) / 3 + 1) nz(235, 125, 30, 24f, x, y, 40) else 0
        TORCH -> if (x in 14..17 && y in 12..31) nz(112, 82, 46, 16f, x, y, 41)
            else if (x in 13..18 && y in 5..11) (if (y < 8) coli(255, 215, 70) else coli(250, 130, 25)) else 0
        TABLE_TOP -> { val s = if (x % 16 == 0 || y % 16 == 0) -40 else 0; nz(172 + s, 132 + s, 82 + s, 14f, x, y, 42) }
        TABLE_SIDE -> {
            val tool = y in 8..14 && x in 6..26
            val s = if (tool) -60 else if (y % 8 == 0) -30 else 0
            nz(172 + s, 132 + s, 82 + s, 14f, x, y, 43)
        }
        OUTLINE -> if (x < 2 || y < 2 || x >= TS - 2 || y >= TS - 2) coli(10, 10, 10) else 0
        in CRACK..CRACK + 4 -> if (h(x, y, 77) < 0.05f + 0.07f * (t - CRACK)) coli(25, 25, 25) else 0
        in 29..50 -> { val k = COLORS[t - 29]; nz(k[0], k[1], k[2], 18f, x, y, t) }
        else -> coli(255, 0, 255)
    }

    fun build(): Bitmap {
        val w = TS * N
        val px = IntArray(w * w)
        for (t in 0..50) for (y in 0 until TS) for (x in 0 until TS)
            px[((t / N) * TS + y) * w + (t % N) * TS + x] = tp(t, x, y)
        return Bitmap.createBitmap(px, w, w, Bitmap.Config.ARGB_8888)
    }

    /** out = u0, v0, u1, v1 */
    fun rect(t: Int, out: FloatArray) {
        val e = 0.4f / (TS * N)
        out[0] = (t % N) / N.toFloat() + e; out[1] = (t / N) / N.toFloat() + e
        out[2] = (t % N + 1) / N.toFloat() - e; out[3] = (t / N + 1) / N.toFloat() - e
    }
}
