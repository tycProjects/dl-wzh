package com.minikraft.game

import kotlin.math.*

object MobDef {
    const val COW = 0; const val HORSE = 1; const val SPIDER = 2; const val BEE = 3; const val SHARK = 4
    const val FISH = 5; const val ZOMBIE = 6; const val SKELETON = 7; const val VILLAGER = 8
    const val GOLEM = 9; const val ARROW = 10

    val hp = floatArrayOf(10f, 15f, 16f, 6f, 25f, 3f, 20f, 20f, 20f, 100f, 1f)
    val w = floatArrayOf(0.9f, 1.2f, 1.1f, 0.4f, 1.6f, 0.5f, 0.6f, 0.6f, 0.6f, 1.4f, 0.2f)
    val h = floatArrayOf(1.3f, 1.7f, 0.8f, 0.4f, 0.7f, 0.3f, 1.9f, 1.9f, 1.9f, 2.7f, 0.2f)
    val names = arrayOf("Sapi", "Kuda", "Laba-laba", "Tawon", "Hiu", "Ikan", "Zombie", "Tengkorak", "Penduduk", "Golem", "Panah")
    fun hostile(t: Int) = t == SPIDER || t == ZOMBIE || t == SKELETON
    fun water(t: Int) = t == SHARK || t == FISH

    private fun p(cx: Float, cy: Float, cz: Float, hx: Float, hy: Float, hz: Float, tile: Int, sw: Int = 0) =
        floatArrayOf(cx, cy, cz, hx, hy, hz, tile.toFloat(), sw.toFloat())

    private fun humanoid(skin: Int, shirt: Int, pants: Int, sleeve: Int, tw: Float): Array<FloatArray> {
        val lw = tw * 0.5f
        return arrayOf(
            p(-lw, .375f, 0f, lw, .375f, lw, pants, 1), p(lw, .375f, 0f, lw, .375f, lw, pants, 2),
            p(0f, 1.125f, 0f, tw, .375f, .125f, shirt), p(0f, 1.65f, 0f, .25f, .25f, .25f, skin),
            p(-(tw + lw), 1.125f, 0f, lw, .375f, lw, sleeve, 3), p(tw + lw, 1.125f, 0f, lw, .375f, lw, sleeve, 3))
    }

    private val cow = arrayOf(
        p(0f, .85f, 0f, .3f, .25f, .55f, Tex.COW_BROWN), p(0f, 1.05f, -.75f, .2f, .2f, .2f, Tex.COW_WHITE),
        p(-.2f, .3f, -.4f, .08f, .3f, .08f, Tex.COW_BROWN, 1), p(.2f, .3f, -.4f, .08f, .3f, .08f, Tex.COW_BROWN, 2),
        p(-.2f, .3f, .4f, .08f, .3f, .08f, Tex.COW_BROWN, 2), p(.2f, .3f, .4f, .08f, .3f, .08f, Tex.COW_BROWN, 1))
    private val horse = arrayOf(
        p(0f, 1.15f, 0f, .3f, .3f, .7f, Tex.HORSE_BROWN), p(0f, 1.65f, -.7f, .12f, .3f, .12f, Tex.HORSE_BROWN),
        p(0f, 1.95f, -.92f, .13f, .14f, .26f, Tex.HORSE_BROWN), p(0f, 1.2f, .85f, .05f, .3f, .05f, Tex.HORSE_DARK),
        p(-.2f, .45f, -.55f, .07f, .45f, .07f, Tex.HORSE_DARK, 1), p(.2f, .45f, -.55f, .07f, .45f, .07f, Tex.HORSE_DARK, 2),
        p(-.2f, .45f, .55f, .07f, .45f, .07f, Tex.HORSE_DARK, 2), p(.2f, .45f, .55f, .07f, .45f, .07f, Tex.HORSE_DARK, 1))
    private val spider = arrayOf(
        p(0f, .5f, .25f, .3f, .2f, .4f, Tex.SPIDER), p(0f, .5f, -.35f, .2f, .17f, .2f, Tex.SPIDER),
        p(0f, .55f, -.56f, .12f, .05f, .02f, Tex.SPIDER_EYE),
        p(-.6f, .35f, -.2f, .45f, .04f, .04f, Tex.SPIDER, 1), p(.6f, .35f, -.2f, .45f, .04f, .04f, Tex.SPIDER, 2),
        p(-.6f, .35f, .0f, .45f, .04f, .04f, Tex.SPIDER, 2), p(.6f, .35f, .0f, .45f, .04f, .04f, Tex.SPIDER, 1),
        p(-.6f, .35f, .2f, .45f, .04f, .04f, Tex.SPIDER, 1), p(.6f, .35f, .2f, .45f, .04f, .04f, Tex.SPIDER, 2),
        p(-.6f, .35f, .4f, .45f, .04f, .04f, Tex.SPIDER, 2), p(.6f, .35f, .4f, .45f, .04f, .04f, Tex.SPIDER, 1))
    private val bee = arrayOf(
        p(0f, .2f, 0f, .12f, .1f, .18f, Tex.BEE_YELLOW), p(0f, .2f, .06f, .125f, .105f, .04f, Tex.BEE_BLACK),
        p(-.14f, .32f, 0f, .1f, .01f, .1f, Tex.WHITE, 4), p(.14f, .32f, 0f, .1f, .01f, .1f, Tex.WHITE, 4))
    private val shark = arrayOf(
        p(0f, .3f, 0f, .3f, .25f, .9f, Tex.SHARK), p(0f, .22f, -.05f, .28f, .1f, .85f, Tex.SHARK_WHITE),
        p(0f, .72f, .1f, .03f, .17f, .2f, Tex.SHARK), p(0f, .3f, 1.0f, .04f, .3f, .15f, Tex.SHARK),
        p(0f, .28f, -1.0f, .15f, .15f, .15f, Tex.SHARK))
    private val fish = arrayOf(
        p(0f, .15f, 0f, .08f, .1f, .2f, Tex.FISH_ORANGE), p(0f, .15f, .28f, .02f, .1f, .08f, Tex.FISH_BLUE))
    private val villager = arrayOf(
        p(-.12f, .28f, 0f, .1f, .28f, .1f, Tex.VILL_ROBE, 1), p(.12f, .28f, 0f, .1f, .28f, .1f, Tex.VILL_ROBE, 2),
        p(0f, .95f, 0f, .28f, .4f, .17f, Tex.VILL_ROBE), p(0f, 1.62f, 0f, .2f, .27f, .2f, Tex.VILL_SKIN),
        p(0f, 1.55f, -.25f, .05f, .1f, .05f, Tex.VILL_SKIN), p(0f, 1.1f, -.2f, .3f, .1f, .08f, Tex.VILL_ROBE))
    private val golem = arrayOf(
        p(-.25f, .5f, 0f, .15f, .5f, .15f, Tex.GOLEM, 1), p(.25f, .5f, 0f, .15f, .5f, .15f, Tex.GOLEM, 2),
        p(0f, 1.55f, 0f, .5f, .55f, .3f, Tex.GOLEM), p(0f, 2.4f, -.05f, .25f, .25f, .25f, Tex.GOLEM),
        p(0f, 2.3f, -.32f, .06f, .12f, .06f, Tex.GOLEM_VINE),
        p(-.7f, 1.75f, 0f, .15f, .7f, .15f, Tex.GOLEM, 2), p(.7f, 1.75f, 0f, .15f, .7f, .15f, Tex.GOLEM, 1),
        p(0f, 1.3f, .31f, .4f, .25f, .02f, Tex.GOLEM_VINE))
    private val arrow = arrayOf(p(0f, 0f, 0f, .03f, .03f, .3f, Tex.ARROW))

    val parts: Array<Array<FloatArray>> = arrayOf(
        cow, horse, spider, bee, shark, fish,
        humanoid(Tex.ZOMBIE_GREEN, Tex.ZOMBIE_BLUE, Tex.DARK, Tex.ZOMBIE_GREEN, .25f),
        humanoid(Tex.SKELETON, Tex.SKELETON, Tex.SKELETON, Tex.SKELETON, .2f),
        villager, golem, arrow)
}

class Mob(val type: Int, var x: Float, var y: Float, var z: Float) {
    var vx = 0f; var vy = 0f; var vz = 0f
    var yaw = (Math.random() * 6.28).toFloat()
    var hp = MobDef.hp[type]
    var anim = 0f; var speed = 0f; var timer = 0f; var cd = 0f; var hurtT = 0f; var life = 0f; var gy = 0f
    var angry = false; var onGround = false; var dead = false; var walking = false; var wyaw = 0f
    val homeX = x; val homeZ = z
    var ridden = false; var rvx = 0f; var rvz = 0f; var rjump = false
    val hw: Float get() = MobDef.w[type] * 0.5f
    val hh: Float get() = MobDef.h[type]

    private fun rnd() = Math.random().toFloat()

    private fun wander() {
        if (timer <= 0f) { timer = 2f + rnd() * 4f; wyaw = rnd() * 6.283f; walking = rnd() < 0.55f }
    }

    private fun land(g: Game, dt: Float, heading: Float, sp: Float) {
        val w = g.world
        if (sp > 0f) yaw = heading
        vx = sin(heading) * sp; vz = -cos(heading) * sp
        val inW = w.getBlock(fl(x), fl(y + 0.3f), fl(z)) == B.WATER
        vy = if (inW) 1.8f else max(vy - 26f * dt, -30f)
        var blocked = false
        val sx = vx * dt; val sz = vz * dt
        x += sx; if (Phys.hit(w, x, y, z, hw, hh)) { x -= sx; blocked = true }
        z += sz; if (Phys.hit(w, x, y, z, hw, hh)) { z -= sz; blocked = true }
        val sy = vy * dt; y += sy; onGround = false
        if (Phys.hit(w, x, y, z, hw, hh)) { y -= sy; if (vy < 0f) onGround = true; vy = 0f }
        if (blocked && onGround && sp > 0f) vy = 8.2f
        speed = sp; anim += sp * dt * 3f
    }

    private fun fly(g: Game, dt: Float) {
        val w = g.world
        val sx = vx * dt; x += sx; if (Phys.hit(w, x, y, z, hw, hh)) { x -= sx; vx = -vx }
        val sy = vy * dt; y += sy; if (Phys.hit(w, x, y, z, hw, hh)) { y -= sy; vy = -vy }
        val sz = vz * dt; z += sz; if (Phys.hit(w, x, y, z, hw, hh)) { z -= sz; vz = -vz }
        if (abs(vx) + abs(vz) > 0.05f) yaw = atan2(vx, -vz)
        speed = sqrt(vx * vx + vz * vz); anim += dt * 20f
    }

    private fun swim(g: Game, dt: Float) {
        val w = g.world
        val nx = x + vx * dt; val ny = y + vy * dt; val nz = z + vz * dt
        if (w.getBlock(fl(nx), fl(ny + hh * 0.5f), fl(nz)) == B.WATER) { x = nx; y = ny; z = nz } else timer = 0f
        if (abs(vx) + abs(vz) > 0.01f) yaw = atan2(vx, -vz)
        speed = sqrt(vx * vx + vz * vz); anim += dt * 6f
    }

    fun update(g: Game, dt: Float) {
        hurtT = max(0f, hurtT - dt); cd = max(0f, cd - dt); timer -= dt
        val w = g.world; val p = g.player
        val dx = p.x - x; val dz = p.z - z; val dy = (p.y + 0.9f) - (y + hh * 0.5f)
        val dist = sqrt(dx * dx + dz * dz)
        val toP = atan2(dx, -dz)
        val night = g.daylight() < 0.35f
        when (type) {
            MobDef.COW -> {
                wander(); land(g, dt, wyaw, if (walking) 1.2f else 0f)
                if (dist < 14f && rnd() < dt * 0.03f) g.sfx.play(Sfx.MOO)
            }
            MobDef.HORSE -> {
                if (ridden) {
                    val sp = sqrt(rvx * rvx + rvz * rvz)
                    if (sp > 0.01f) land(g, dt, atan2(rvx, -rvz), sp) else land(g, dt, yaw, 0f)
                    if (rjump && onGround) vy = 9.5f
                    yaw = p.yaw
                } else { wander(); land(g, dt, wyaw, if (walking) 2f else 0f) }
            }
            MobDef.VILLAGER -> {
                wander()
                val far = (x - homeX) * (x - homeX) + (z - homeZ) * (z - homeZ) > 81f
                land(g, dt, if (far) atan2(homeX - x, -(homeZ - z)) else wyaw, if (far || walking) 1f else 0f)
            }
            MobDef.ZOMBIE -> {
                if (dist < 20f) {
                    land(g, dt, toP, if (dist > 1.1f) 2.6f else 0f)
                    if (dist < 1.4f && abs(dy) < 1.8f && cd <= 0f) { g.hurtPlayer(3f); cd = 1f }
                    if (rnd() < dt * 0.04f) g.sfx.play(Sfx.GROAN)
                } else { wander(); land(g, dt, wyaw, if (walking) 1f else 0f) }
            }
            MobDef.SPIDER -> {
                if ((night || angry) && dist < 14f) {
                    land(g, dt, toP, if (dist > 1.2f) 3.6f else 0f)
                    if (dist < 1.5f && abs(dy) < 1.5f && cd <= 0f) { g.hurtPlayer(2f); cd = 1f }
                } else { wander(); land(g, dt, wyaw, if (walking) 1.4f else 0f) }
            }
            MobDef.SKELETON -> {
                if (dist < 16f) {
                    if (dist < 4f) land(g, dt, toP + PIF, 2f) else land(g, dt, toP, if (dist > 8f) 1.8f else 0f)
                    yaw = toP
                    if (cd <= 0f && dist < 14f) { g.shoot(this); cd = 2f }
                } else { wander(); land(g, dt, wyaw, if (walking) 1f else 0f) }
            }
            MobDef.GOLEM -> {
                var tgt: Mob? = null; var best = 144f
                for (m in g.mobs) if (MobDef.hostile(m.type) && !m.dead) {
                    val d2 = (m.x - x) * (m.x - x) + (m.z - z) * (m.z - z)
                    if (d2 < best) { best = d2; tgt = m }
                }
                if (tgt != null) {
                    val d = sqrt(best)
                    land(g, dt, atan2(tgt.x - x, -(tgt.z - z)), if (d > 2f) 3.2f else 0f)
                    if (d < 2.6f && cd <= 0f) { g.damageMob(tgt, 14f, x, z); cd = 1.5f }
                } else {
                    wander()
                    val far = (x - homeX) * (x - homeX) + (z - homeZ) * (z - homeZ) > 100f
                    land(g, dt, if (far) atan2(homeX - x, -(homeZ - z)) else wyaw, if (far || walking) 1f else 0f)
                }
            }
            MobDef.BEE -> {
                if (timer <= 0f) {
                    timer = 1f + rnd() * 2f; val a = rnd() * 6.283f
                    vx = sin(a) * 1.5f; vz = -cos(a) * 1.5f; vy = (rnd() - 0.5f) * 2f
                    gy = w.surfaceY(fl(x), fl(z)).toFloat() + 1f
                }
                if (y < gy + 1f) vy = 1.5f else if (y > gy + 4f) vy = -1.5f
                if (angry && dist < 20f) {
                    val d3 = sqrt(dx * dx + dy * dy + dz * dz) + 0.01f
                    vx = dx / d3 * 4.5f; vy = dy / d3 * 4.5f; vz = dz / d3 * 4.5f
                    if (d3 < 1f && cd <= 0f) { g.hurtPlayer(2f); cd = 1.2f }
                }
                fly(g, dt)
            }
            MobDef.FISH, MobDef.SHARK -> {
                if (w.getBlock(fl(x), fl(y + hh * 0.5f), fl(z)) != B.WATER) { land(g, dt, yaw, 0f) }
                else {
                    val pInWater = w.getBlock(fl(p.x), fl(p.y + 0.5f), fl(p.z)) == B.WATER
                    val d3 = sqrt(dx * dx + dy * dy + dz * dz) + 0.01f
                    if (type == MobDef.SHARK && pInWater && d3 < 18f) {
                        vx = dx / d3 * 4.2f; vy = dy / d3 * 4.2f; vz = dz / d3 * 4.2f
                        if (d3 < 2f && cd <= 0f) { g.hurtPlayer(4f); cd = 1.5f }
                    } else if (timer <= 0f) {
                        val a = rnd() * 6.283f; val s = if (type == MobDef.SHARK) 1.6f else 0.9f
                        vx = sin(a) * s; vz = -cos(a) * s; vy = (rnd() - 0.5f) * 0.6f; timer = 1.5f + rnd() * 3f
                    }
                    swim(g, dt)
                }
            }
            MobDef.ARROW -> {
                life += dt; vy -= 9f * dt
                x += vx * dt; y += vy * dt; z += vz * dt
                yaw = atan2(vx, -vz)
                if (B.solid(w.getBlock(fl(x), fl(y), fl(z))) || life > 6f) dead = true
                if (abs(p.x - x) < 0.4f && abs(p.z - z) < 0.4f && y > p.y && y < p.y + 1.8f) { g.hurtPlayer(3f); dead = true }
            }
        }
    }

    fun render(fb: FB) {
        val sy = sin(yaw); val cy = cos(yaw)
        val sw = if (speed > 0.1f) sin(anim) * 0.7f else 0f
        val mul = if (hurtT > 0f) 1.7f else 1f
        for (pt in MobDef.parts[type]) {
            val a = when (pt[7].toInt()) { 1 -> sw; 2 -> -sw; 3 -> 1.5708f; 4 -> sin(anim * 3f) * 0.6f; else -> 0f }
            Geo.box(fb, x, y, z, sy, cy, pt, a, mul)
        }
    }
}
