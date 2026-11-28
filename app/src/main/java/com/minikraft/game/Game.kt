package com.minikraft.game

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*
import kotlin.random.Random

class Game(ctx: Context) {
    private val file = File(ctx.filesDir, "world.dat")
    val world = World(0)
    val player = Player()
    @Volatile var jx = 0f
    @Volatile var jz = 0f
    @Volatile var jump = false
    @Volatile var selected = 0
    val actions = ConcurrentLinkedQueue<Int>() // 1 = hancurkan, 2 = pasang

    init {
        if (!world.load(file, player)) {
            world.seed = Random.nextInt()
            player.x = 0.5f; player.z = 0.5f
            player.y = max(world.height(0, 0), SEA) + 3f
        }
        world.start()
    }

    fun update(dt: Float) {
        player.update(dt, world, jx, jz, jump)
        world.pcx = floor(player.x / 16f).toInt()
        world.pcz = floor(player.z / 16f).toInt()
        while (true) { val a = actions.poll() ?: break; interact(a == 2) }
    }

    fun lookDir(): FloatArray {
        val cp = cos(player.pitch)
        return floatArrayOf(sin(player.yaw) * cp, sin(player.pitch), -cos(player.yaw) * cp)
    }

    private fun interact(place: Boolean) {
        val d = lookDir()
        val ex = player.x; val ey = player.y + player.eye; val ez = player.z
        var lx = floor(ex).toInt(); var ly = floor(ey).toInt(); var lz = floor(ez).toInt()
        var t = 0f
        while (t < 6f) {
            t += 0.03f
            val bx = floor(ex + d[0] * t).toInt(); val by = floor(ey + d[1] * t).toInt(); val bz = floor(ez + d[2] * t).toInt()
            if (bx == lx && by == ly && bz == lz) continue
            if (B.solid(world.getBlock(bx, by, bz))) {
                if (place) {
                    val overlap = lx + 1 > player.x - player.w && lx < player.x + player.w &&
                        ly + 1 > player.y && ly < player.y + player.h &&
                        lz + 1 > player.z - player.w && lz < player.z + player.w
                    if (!overlap) world.setBlock(lx, ly, lz, B.hotbar[selected])
                } else world.setBlock(bx, by, bz, B.AIR)
                return
            }
            lx = bx; ly = by; lz = bz
        }
    }

    fun save() = world.save(file, player)
    fun stop() = world.stop()
}
