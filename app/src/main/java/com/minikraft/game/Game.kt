package com.minikraft.game

import android.content.Context
import java.io.*
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.*
import kotlin.random.Random

class Particle(var x: Float, var y: Float, var z: Float, var vx: Float, var vy: Float, var vz: Float, var life: Float, val tile: Int)
class Recipe(val out: Int, val n: Int, val ins: IntArray)

class Game(ctx: Context) {
    private val file = File(ctx.filesDir, "world2.dat")
    val world = World(0)
    val player = Player()
    val sfx = Sfx()
    val mobs = ArrayList<Mob>()
    val particles = ArrayList<Particle>()
    val invId = IntArray(36); val invN = IntArray(36)
    @Volatile var selected = 0
    @Volatile var jx = 0f; @Volatile var jz = 0f
    @Volatile var dU = false; @Volatile var dD = false; @Volatile var dL = false; @Volatile var dR = false
    @Volatile var jump = false; @Volatile var down = false; @Volatile var holding = false
    val actions = ConcurrentLinkedQueue<Int>()
    val ui = ConcurrentLinkedQueue<Runnable>()
    @Volatile var msg = ""; @Volatile var msgT = 0f
    var time = 60f
    // target
    var tx = 0; var ty = 0; var tz = 0; var hasT = false; var tDist = 0f
    var lx = 0; var ly = 0; var lz = 0
    var mx = Int.MIN_VALUE; var my = 0; var mz = 0
    var mineProg = 0f; private var holdT = 0f; private var mineSnd = 0f
    var targetMob: Mob? = null; private var targetMobT = 0f
    private var atkCd = 0f; private var regenT = 0f; private var stepD = 0f; private var spawnT = 0f; private var hurtT = 0f
    private val mn = FloatArray(3); private val mxa = FloatArray(3)

    val recipes = listOf(
        Recipe(B.PLANKS, 4, intArrayOf(B.WOOD, 1)),
        Recipe(B.STICK, 4, intArrayOf(B.PLANKS, 2)),
        Recipe(B.TORCH, 4, intArrayOf(B.STICK, 1, B.COAL, 1)),
        Recipe(B.TABLE, 1, intArrayOf(B.PLANKS, 4)),
        Recipe(B.WOOD_PICK, 1, intArrayOf(B.PLANKS, 3, B.STICK, 2)),
        Recipe(B.STONE_PICK, 1, intArrayOf(B.COBBLE, 3, B.STICK, 2)),
        Recipe(B.IRON_PICK, 1, intArrayOf(B.IRON, 3, B.STICK, 2)),
        Recipe(B.WOOD_SWORD, 1, intArrayOf(B.PLANKS, 2, B.STICK, 1)),
        Recipe(B.STONE_SWORD, 1, intArrayOf(B.COBBLE, 2, B.STICK, 1)),
        Recipe(B.IRON_SWORD, 1, intArrayOf(B.IRON, 2, B.STICK, 1)),
        Recipe(B.BREAD, 1, intArrayOf(B.WHEAT_I, 3)))

    init {
        var ok = false
        if (file.exists()) {
            try {
                DataInputStream(BufferedInputStream(FileInputStream(file))).use { i ->
                    world.read(i, player)
                    try {
                        for (k in 0 until 36) { invId[k] = i.readInt(); invN[k] = i.readInt() }
                        player.hp = i.readFloat(); time = i.readFloat()
                    } catch (e: Exception) { startKit() }
                }
                ok = true
            } catch (e: Exception) { }
        }
        if (!ok) {
            world.seed = Random.nextInt()
            player.x = 0.5f; player.z = 0.5f
            player.y = max(world.height(0, 0), SEA) + 3f
            startKit()
        }
        world.start()
    }

    private fun startKit() {
        for (k in 0 until 36) { invId[k] = 0; invN[k] = 0 }
        add(B.WOOD_PICK, 1); add(B.WOOD_SWORD, 1); add(B.TORCH, 8); add(B.BREAD, 3)
    }

    fun daylight(): Float = (0.5f + sin(time / 240f * 6.2832f) * 0.8f).coerceIn(0f, 1f)
    fun note(s: String) { msg = s; msgT = 2.5f }

    // ---------- inventori ----------
    fun held(): Int = if (invN[selected] > 0) invId[selected] else 0
    fun count(id: Int): Int { var n = 0; for (i in 0 until 36) if (invId[i] == id) n += invN[i]; return n }
    fun add(id: Int, n: Int): Boolean {
        var left = n; val ms = B.maxStack(id)
        for (i in 0 until 36) if (invId[i] == id && invN[i] in 1 until ms) {
            val t = min(left, ms - invN[i]); invN[i] += t; left -= t; if (left == 0) return true
        }
        for (i in 0 until 36) if (invN[i] == 0) {
            val t = min(left, ms); invId[i] = id; invN[i] = t; left -= t; if (left == 0) return true
        }
        return false
    }
    fun remove(id: Int, n: Int) {
        var left = n
        for (i in 35 downTo 0) if (invId[i] == id && invN[i] > 0) {
            val t = min(left, invN[i]); invN[i] -= t; if (invN[i] == 0) invId[i] = 0; left -= t; if (left == 0) return
        }
    }
    fun swapSlots(a: Int, b: Int) {
        val i = invId[a]; val n = invN[a]; invId[a] = invId[b]; invN[a] = invN[b]; invId[b] = i; invN[b] = n
    }
    fun canCraft(r: Recipe): Boolean { var k = 0; while (k < r.ins.size) { if (count(r.ins[k]) < r.ins[k + 1]) return false; k += 2 }; return true }
    fun craft(r: Recipe) {
        if (!canCraft(r)) return
        var k = 0; while (k < r.ins.size) { remove(r.ins[k], r.ins[k + 1]); k += 2 }
        if (add(r.out, r.n)) { sfx.play(Sfx.PICKUP); note("Dibuat: " + B.name(r.out)) } else note("Tas penuh!")
    }

    // ---------- loop utama ----------
    fun update(dt: Float) {
        while (true) { val r = ui.poll() ?: break; r.run() }
        time += dt; atkCd = max(0f, atkCd - dt); hurtT = max(0f, hurtT - dt)
        if (msgT > 0f) msgT -= dt
        val mxIn = (jx + (if (dR) 1f else 0f) - (if (dL) 1f else 0f)).coerceIn(-1f, 1f)
        val mzIn = (jz + (if (dU) 1f else 0f) - (if (dD) 1f else 0f)).coerceIn(-1f, 1f)
        val mount = player.mount
        if (mount != null && !mount.dead) {
            val sy = sin(player.yaw); val cy = cos(player.yaw)
            mount.ridden = true
            mount.rvx = (sy * mzIn + cy * mxIn) * 9f; mount.rvz = (-cy * mzIn + sy * mxIn) * 9f; mount.rjump = jump
            player.x = mount.x; player.z = mount.z; player.y = mount.y + 1.0f; player.vy = 0f
            if (down) { mount.ridden = false; player.mount = null; player.y = mount.y + 0.3f; note("Turun dari kuda") }
        } else {
            if (mount != null) player.mount = null
            player.update(dt, world, mxIn, mzIn, jump, down)
        }
        world.pcx = fl(player.x / 16f); world.pcz = fl(player.z / 16f)

        // suara langkah
        if ((mxIn != 0f || mzIn != 0f) && (player.onGround || player.mount != null)) {
            stepD += dt * (if (player.mount != null) 9f else 4.6f)
            if (stepD > 1.8f) {
                stepD = 0f
                val b = world.getBlock(fl(player.x), fl(player.y - 0.2f), fl(player.z))
                sfx.play(when (b) {
                    B.WATER -> Sfx.SPLASH
                    B.STONE, B.COBBLE, B.PLANKS, B.COAL_ORE, B.IRON_ORE, B.WOOD, B.TABLE -> Sfx.STEP_HARD
                    else -> Sfx.STEP_SOFT
                })
            }
        }
        regenT += dt
        if (regenT > 4f) { regenT = 0f; if (player.hp < 20f) player.hp = min(20f, player.hp + 1f) }

        // target & interaksi
        castBlock(); pickMob()
        val mobFirst = targetMob != null && (!hasT || targetMobT < tDist)
        val tool = held()
        if (holding && hasT && !mobFirst) {
            holdT += dt
            if (holdT > 0.18f) {
                if (!(tx == mx && ty == my && tz == mz)) { mx = tx; my = ty; mz = tz; mineProg = 0f }
                val id = world.getBlock(tx, ty, tz)
                mineProg += dt / B.breakTime(id, tool)
                mineSnd -= dt
                if (mineSnd <= 0f) { mineSnd = 0.22f; sfx.play(Sfx.STEP_HARD); burst(tx, ty, tz, id, 3) }
                if (mineProg >= 1f) { breakBlock(tx, ty, tz, id); mineProg = 0f; mx = Int.MIN_VALUE }
            }
        } else {
            if (!holding) holdT = 0f
            mineProg = 0f; mx = Int.MIN_VALUE
        }
        while (true) { val a = actions.poll() ?: break; useTap(mobFirst) }

        // partikel
        var pi = 0
        while (pi < particles.size) {
            val q = particles[pi]
            q.vy -= 15f * dt; q.x += q.vx * dt; q.y += q.vy * dt; q.z += q.vz * dt; q.life -= dt
            if (q.life <= 0f) particles.removeAt(pi) else pi++
        }

        // mob dari desa
        while (true) { val r = world.spawnReq.poll() ?: break; mobs.add(Mob(r[0].toInt(), r[1], r[2], r[3])) }
        spawnT -= dt
        if (spawnT <= 0f) { spawnT = 0.7f; trySpawn() }
        var i = 0
        while (i < mobs.size) {
            val m = mobs[i]; i++
            val dx = m.x - player.x; val dz = m.z - player.z
            val d2 = dx * dx + dz * dz
            if (d2 < 48f * 48f || m.ridden) m.update(this, dt)
            val persist = m.type == MobDef.VILLAGER || m.type == MobDef.GOLEM
            if (!persist && d2 > 70f * 70f) m.dead = true
            if (MobDef.hostile(m.type) && m.type != MobDef.SPIDER && daylight() > 0.7f && d2 > 100f && Math.random() < dt * 0.1) m.dead = true
        }
        mobs.removeAll { it.dead }
    }

    // ---------- raycast ----------
    fun lookDir(): FloatArray {
        val cp = cos(player.pitch)
        return floatArrayOf(sin(player.yaw) * cp, sin(player.pitch), -cos(player.yaw) * cp)
    }

    private fun castBlock() {
        hasT = false
        val d = lookDir()
        val ex = player.x; val ey = player.y + player.eye; val ez = player.z
        var px = fl(ex); var py = fl(ey); var pz = fl(ez)
        lx = px; ly = py; lz = pz
        var t = 0f
        while (t < 6f) {
            t += 0.03f
            val bx = fl(ex + d[0] * t); val by = fl(ey + d[1] * t); val bz = fl(ez + d[2] * t)
            if (bx == px && by == py && bz == pz) continue
            if (B.targetable(world.getBlock(bx, by, bz))) { tx = bx; ty = by; tz = bz; hasT = true; tDist = t; return }
            px = bx; py = by; pz = bz; lx = bx; ly = by; lz = bz
        }
    }

    private fun pickMob() {
        targetMob = null
        var best = 5f
        val d = lookDir()
        val o = floatArrayOf(player.x, player.y + player.eye, player.z)
        for (m in mobs) {
            if (m.dead || m === player.mount || m.type == MobDef.ARROW) continue
            mn[0] = m.x - m.hw; mn[1] = m.y; mn[2] = m.z - m.hw
            mxa[0] = m.x + m.hw; mxa[1] = m.y + m.hh; mxa[2] = m.z + m.hw
            var t0 = 0f; var t1 = best; var okk = true
            for (k in 0..2) {
                if (abs(d[k]) < 1e-6f) { if (o[k] < mn[k] || o[k] > mxa[k]) { okk = false; break } }
                else {
                    var a = (mn[k] - o[k]) / d[k]; var b = (mxa[k] - o[k]) / d[k]
                    if (a > b) { val s = a; a = b; b = s }
                    if (a > t0) t0 = a
                    if (b < t1) t1 = b
                }
            }
            if (okk && t1 >= t0 && t1 > 0f && t0 < best) { best = t0; targetMob = m; targetMobT = t0 }
        }
    }

    // ---------- aksi ----------
    private fun burst(x: Int, y: Int, z: Int, id: Int, n: Int) {
        val tile = B.tile(id, 0)
        repeat(n) {
            particles.add(Particle(x + 0.5f + (Math.random().toFloat() - 0.5f) * 0.8f, y + 0.5f + (Math.random().toFloat() - 0.5f) * 0.8f,
                z + 0.5f + (Math.random().toFloat() - 0.5f) * 0.8f, (Math.random().toFloat() - 0.5f) * 4f,
                1f + Math.random().toFloat() * 3f, (Math.random().toFloat() - 0.5f) * 4f, 0.5f + Math.random().toFloat() * 0.5f, tile))
        }
    }

    private fun breakBlock(x: Int, y: Int, z: Int, id: Int) {
        world.setBlock(x, y, z, B.AIR)
        burst(x, y, z, id, 14)
        sfx.play(Sfx.BREAK)
        val d = B.drop(id)
        if (d != 0) { if (add(d, 1)) note("+1 " + B.name(d)) else note("Tas penuh!") }
        var yy = y + 1
        if (id == B.BAMBOO) {
            while (world.getBlock(x, yy, z) == B.BAMBOO) { world.setBlock(x, yy, z, B.AIR); add(B.BAMBOO, 1); yy++ }
        } else if (B.cross(world.getBlock(x, y + 1, z)) && B.solid(id)) {
            val a = world.getBlock(x, y + 1, z)
            world.setBlock(x, y + 1, z, B.AIR); add(B.drop(a), 1)
        }
    }

    private fun overlapsPlayer(x: Int, y: Int, z: Int) =
        x + 1 > player.x - player.w && x < player.x + player.w && y + 1 > player.y && y < player.y + player.h &&
        z + 1 > player.z - player.w && z < player.z + player.w

    private fun useTap(mobFirst: Boolean) {
        val id = held()
        if (mobFirst) { targetMob?.let { interactMob(it, id) }; return }
        if (id == 0) return
        val f = B.food(id)
        if (f > 0 && player.hp < 20f) {
            player.hp = min(20f, player.hp + f); invN[selected] -= 1; if (invN[selected] <= 0) { invN[selected] = 0; invId[selected] = 0 }
            sfx.play(Sfx.PICKUP); note("Makan " + B.name(id)); return
        }
        val blk = B.placeAs(id)
        if (blk == 0 || !hasT) return
        val cur = world.getBlock(lx, ly, lz)
        if (cur != B.AIR && cur != B.WATER && !B.cross(cur)) return
        if (blk == B.WHEAT || blk == B.CARROT) {
            val below = world.getBlock(lx, ly - 1, lz)
            if (below != B.DIRT && below != B.GRASS) { note("Tanam di tanah/rumput"); return }
        }
        if (B.solid(blk) && overlapsPlayer(lx, ly, lz)) return
        world.setBlock(lx, ly, lz, blk)
        invN[selected] -= 1; if (invN[selected] <= 0) { invN[selected] = 0; invId[selected] = 0 }
        sfx.play(Sfx.PLACE)
    }

    private fun interactMob(m: Mob, id: Int) {
        when (m.type) {
            MobDef.HORSE -> { player.mount = m; m.ridden = true; note("Menunggang kuda. Tombol ⬇ untuk turun") }
            MobDef.VILLAGER -> {
                if (count(B.CARROT_I) >= 2) { remove(B.CARROT_I, 2); add(B.IRON, 1); note("Tukar 2 Wortel -> 1 Besi"); sfx.play(Sfx.PICKUP) }
                else if (count(B.WHEAT_I) >= 2) { remove(B.WHEAT_I, 2); add(B.IRON, 1); note("Tukar 2 Gandum -> 1 Besi"); sfx.play(Sfx.PICKUP) }
                else note("Penduduk: bawa 2 wortel/gandum, kutukar dengan besi!")
            }
            else -> if (atkCd <= 0f) { atkCd = 0.4f; damageMob(m, B.damage(id), player.x, player.z) }
        }
    }

    fun damageMob(m: Mob, d: Float, fx: Float, fz: Float) {
        m.hp -= d; m.hurtT = 0.3f; m.angry = true; sfx.play(Sfx.HIT)
        val dx = m.x - fx; val dz = m.z - fz; val l = sqrt(dx * dx + dz * dz) + 0.001f
        val nx = m.x + dx / l * 0.6f; val nz = m.z + dz / l * 0.6f
        if (!Phys.hit(world, nx, m.y, nz, m.hw, m.hh)) { m.x = nx; m.z = nz }
        if (m.hp <= 0f) killMob(m)
    }

    private fun killMob(m: Mob) {
        m.dead = true
        if (player.mount === m) { player.mount = null }
        val r = Math.random()
        when (m.type) {
            MobDef.COW -> add(B.BEEF, 1 + (r * 2).toInt())
            MobDef.BEE -> add(B.HONEY, 1)
            MobDef.SHARK -> add(B.FISH, 2)
            MobDef.FISH -> add(B.FISH, 1)
            MobDef.ZOMBIE -> { if (r < 0.5) add(B.CARROT_I, 1); if (r < 0.15) add(B.IRON, 1) }
            MobDef.SKELETON -> { add(B.STICK, 1 + (r * 2).toInt()); if (r < 0.4) add(B.COAL, 1) }
            MobDef.SPIDER -> add(B.STICK, 1)
            MobDef.GOLEM -> add(B.IRON, 3)
        }
        if (m.type != MobDef.ARROW) note("Mengalahkan " + MobDef.names[m.type])
    }

    fun hurtPlayer(d: Float) {
        if (hurtT > 0f) return
        hurtT = 0.5f; player.hp -= d; sfx.play(Sfx.HURT)
        if (player.hp <= 0f) {
            player.hp = 20f; player.mount?.ridden = false; player.mount = null
            player.x = 0.5f; player.z = 0.5f; player.y = max(world.height(0, 0), SEA) + 3f; player.vy = 0f
            note("Kamu mati! Kembali ke titik awal.")
        }
    }

    fun shoot(m: Mob) {
        val ex = m.x; val ey = m.y + 1.5f; val ez = m.z
        val dx = player.x - ex; val dy = player.y + 1.2f - ey; val dz = player.z - ez
        val d = sqrt(dx * dx + dy * dy + dz * dz) + 0.001f
        val a = Mob(MobDef.ARROW, ex, ey, ez)
        a.vx = dx / d * 16f; a.vz = dz / d * 16f; a.vy = dy / d * 16f + d * 0.18f
        mobs.add(a)
    }

    private fun trySpawn() {
        var pass = 0; var host = 0; var wat = 0
        for (m in mobs) when {
            MobDef.hostile(m.type) -> host++
            MobDef.water(m.type) -> wat++
            m.type == MobDef.ARROW || m.type == MobDef.VILLAGER || m.type == MobDef.GOLEM -> {}
            else -> pass++
        }
        val a = Math.random() * 6.283; val d = 20 + Math.random() * 22
        val x = player.x + (cos(a) * d).toFloat(); val z = player.z + (sin(a) * d).toFloat()
        val xi = fl(x); val zi = fl(z)
        if (!world.chunks.containsKey(world.key(xi shr 4, zi shr 4))) return
        val sy = world.surfaceY(xi, zi)
        val top = world.getBlock(xi, sy, zi)
        if (top == B.WATER) {
            var depth = 0; var yy = sy
            while (yy > 0 && world.getBlock(xi, yy, zi) == B.WATER) { depth++; yy-- }
            if (depth >= 2 && wat < 14) {
                val ypos = yy + 1f + Math.random().toFloat() * (depth - 1)
                val type = if (depth >= 4 && Math.random() < 0.25) MobDef.SHARK else MobDef.FISH
                mobs.add(Mob(type, x, ypos, z))
            }
            return
        }
        if (B.solid(world.getBlock(xi, sy + 1, zi))) return
        val r = Math.random()
        if (daylight() > 0.4f) {
            if (pass < 16 && top == B.GRASS) {
                if (r < 0.55) mobs.add(Mob(MobDef.COW, x, sy + 1f, z))
                else if (r < 0.75) mobs.add(Mob(MobDef.HORSE, x, sy + 1f, z))
                else mobs.add(Mob(MobDef.BEE, x, sy + 3f, z))
            }
        } else if (host < 10 && B.solid(top)) {
            if (r < 0.4) mobs.add(Mob(MobDef.ZOMBIE, x, sy + 1f, z))
            else if (r < 0.7) mobs.add(Mob(MobDef.SKELETON, x, sy + 1f, z))
            else mobs.add(Mob(MobDef.SPIDER, x, sy + 1f, z))
        }
    }

    fun save() {
        try {
            DataOutputStream(BufferedOutputStream(FileOutputStream(file))).use { o ->
                world.write(o, player)
                for (k in 0 until 36) { o.writeInt(invId[k]); o.writeInt(invN[k]) }
                o.writeFloat(player.hp); o.writeFloat(time)
            }
        } catch (_: Exception) {}
    }
    fun stop() = world.stop()
}
