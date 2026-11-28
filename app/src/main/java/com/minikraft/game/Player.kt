package com.minikraft.game

import kotlin.math.*

object Phys {
    fun hit(w: World, x: Float, y: Float, z: Float, hw: Float, hh: Float): Boolean {
        val e = 0.0001f
        for (bx in fl(x - hw)..fl(x + hw - e))
            for (by in fl(y)..fl(y + hh - e))
                for (bz in fl(z - hw)..fl(z + hw - e))
                    if (B.solid(w.getBlock(bx, by, bz))) return true
        return false
    }
}

class Player {
    var x = 0f; var y = 80f; var z = 0f
    var yaw = 0f; var pitch = 0f
    var vy = 0f
    var hp = 20f
    var onGround = false
    @Volatile var fly = false
    var mount: Mob? = null
    val w = 0.3f; val h = 1.8f; val eye = 1.62f

    fun update(dt0: Float, world: World, mx: Float, mz: Float, jump: Boolean, down: Boolean) {
        val dt = min(dt0, 0.05f)
        val sy = sin(yaw); val cy = cos(yaw)
        var speed = if (fly) 11f else 4.6f
        val inWater = !fly && world.getBlock(fl(x), fl(y + 0.5f), fl(z)) == B.WATER
        if (inWater) speed *= 0.6f
        if (down && !fly && !inWater) speed *= 0.4f
        val dx = (sy * mz + cy * mx) * speed
        val dz = (-cy * mz + sy * mx) * speed
        if (fly) {
            vy = sin(pitch) * mz * speed + (if (jump) 8f else 0f) - (if (down) 8f else 0f)
        } else if (inWater) {
            vy = max(vy - 8f * dt, -2.5f)
            if (jump) vy = 5.5f
            if (down) vy = -4f
        } else {
            vy = max(vy - 26f * dt, -30f)
            if (jump && onGround) { vy = 8.4f; onGround = false }
        }
        move(world, dx * dt, vy * dt, dz * dt)
        if (y < -10f) { y = 90f; vy = 0f }
    }

    private fun move(world: World, dx: Float, dy: Float, dz: Float) {
        val steps = max(1, ceil(max(abs(dx), max(abs(dy), abs(dz))) / 0.4f).toInt())
        val sx = dx / steps; val sy = dy / steps; val sz = dz / steps
        onGround = false
        repeat(steps) {
            x += sx; if (Phys.hit(world, x, y, z, w, h)) x -= sx
            z += sz; if (Phys.hit(world, x, y, z, w, h)) z -= sz
            y += sy
            if (Phys.hit(world, x, y, z, w, h)) {
                y -= sy
                if (sy < 0) onGround = true
                vy = 0f
            }
        }
    }
}
