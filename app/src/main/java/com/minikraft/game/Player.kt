package com.minikraft.game

import kotlin.math.*

class Player {
    var x = 0f; var y = 80f; var z = 0f
    var yaw = 0f; var pitch = 0f
    var vy = 0f
    var onGround = false
    @Volatile var fly = false
    val w = 0.3f; val h = 1.8f; val eye = 1.62f

    fun update(dt0: Float, world: World, mx: Float, mz: Float, jump: Boolean) {
        val dt = min(dt0, 0.05f)
        val sy = sin(yaw); val cy = cos(yaw)
        var speed = if (fly) 11f else 4.6f
        val inWater = !fly && world.getBlock(floor(x).toInt(), floor(y + 0.5f).toInt(), floor(z).toInt()) == B.WATER
        if (inWater) speed *= 0.6f
        val dx = (sy * mz + cy * mx) * speed
        val dz = (-cy * mz + sy * mx) * speed
        if (fly) {
            vy = sin(pitch) * mz * speed + (if (jump) 8f else 0f)
        } else if (inWater) {
            vy = max(vy - 8f * dt, -2.5f)
            if (jump) vy = 5.5f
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
            x += sx; if (hit(world)) x -= sx
            z += sz; if (hit(world)) z -= sz
            y += sy
            if (hit(world)) {
                y -= sy
                if (sy < 0) onGround = true
                vy = 0f
            }
        }
    }

    private fun hit(world: World): Boolean {
        val e = 0.0001f
        for (bx in floor(x - w).toInt()..floor(x + w - e).toInt())
            for (by in floor(y).toInt()..floor(y + h - e).toInt())
                for (bz in floor(z - w).toInt()..floor(z + w - e).toInt())
                    if (B.solid(world.getBlock(bx, by, bz))) return true
        return false
    }
}
