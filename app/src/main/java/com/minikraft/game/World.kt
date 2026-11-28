package com.minikraft.game

import java.io.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

const val CS = 16      // ukuran chunk X/Z
const val CH = 80      // tinggi dunia
const val SEA = 28     // tinggi permukaan laut
const val RENDER_DIST = 8 // jarak render (chunk)

class Chunk(val cx: Int, val cz: Int) {
    val blocks = ByteArray(CS * CH * CS)
    val pending = AtomicReference<FloatArray?>(null)
    @Volatile var vbo = 0
    @Volatile var count = 0
    @Volatile var meshed = false
    @Volatile var dead = false
    @Volatile var maxY = 0
    fun idx(x: Int, y: Int, z: Int) = (y * CS + z) * CS + x
}

class World(@Volatile var seed: Int) {
    val chunks = ConcurrentHashMap<Long, Chunk>()
    val edits = ConcurrentHashMap<Long, ConcurrentHashMap<Long, Byte>>()
    val deleteQueue = ConcurrentLinkedQueue<Int>()
    private val tasks = ConcurrentLinkedQueue<Runnable>()
    @Volatile var pcx = 0
    @Volatile var pcz = 0
    @Volatile private var running = true

    private val offs: List<IntArray> = run {
        val r = RENDER_DIST + 1
        val l = ArrayList<IntArray>()
        for (dx in -r..r) for (dz in -r..r) if (dx * dx + dz * dz <= r * r) l.add(intArrayOf(dx, dz))
        l.sortedBy { it[0] * it[0] + it[1] * it[1] }
    }

    fun key(cx: Int, cz: Int) = (cx.toLong() shl 32) or (cz.toLong() and 0xffffffffL)
    private fun pack(x: Int, y: Int, z: Int) =
        ((x.toLong() and 0x3FFFFFF) shl 34) or ((z.toLong() and 0x3FFFFFF) shl 8) or y.toLong()
    private fun ux(p: Long) = ((p ushr 34).toInt() shl 6) shr 6
    private fun uz(p: Long) = (((p ushr 8) and 0x3FFFFFF).toInt() shl 6) shr 6
    private fun uy(p: Long) = (p and 0xFF).toInt()

    fun getBlock(x: Int, y: Int, z: Int): Int {
        if (y < 0) return B.STONE
        if (y >= CH) return B.AIR
        val c = chunks[key(x shr 4, z shr 4)] ?: return B.STONE
        return c.blocks[c.idx(x and 15, y, z and 15)].toInt()
    }

    // ---------- noise ----------
    private fun hash(x: Int, z: Int, s: Int): Float {
        var h = x * 374761393 + z * 668265263 + s * 1442695041
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFFFF) / 16777215f
    }
    private fun noise(x: Double, z: Double, s: Int): Float {
        val x0 = floor(x).toInt(); val z0 = floor(z).toInt()
        val fx = (x - x0).toFloat(); val fz = (z - z0).toFloat()
        val u = fx * fx * (3 - 2 * fx); val v = fz * fz * (3 - 2 * fz)
        val a = hash(x0, z0, s); val b = hash(x0 + 1, z0, s)
        val c = hash(x0, z0 + 1, s); val d = hash(x0 + 1, z0 + 1, s)
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v
    }
    private fun fbm(x: Double, z: Double, s: Int, oct: Int): Float {
        var amp = 1f; var f = 1.0; var sum = 0f; var norm = 0f
        for (i in 0 until oct) { sum += noise(x * f, z * f, s + i * 101) * amp; norm += amp; amp *= 0.5f; f *= 2.0 }
        return sum / norm
    }
    fun height(x: Int, z: Int): Int {
        val base = fbm(x / 150.0, z / 150.0, seed, 5)
        val mtn = fbm(x / 260.0 + 50, z / 260.0 - 30, seed + 7, 3)
        val h = 30 + (base - 0.5f) * 55 + max(0f, mtn - 0.55f) * 140
        return h.toInt().coerceIn(2, CH - 12)
    }

    // ---------- generasi chunk ----------
    private fun generate(c: Chunk) {
        var top = 0
        for (lz in 0 until CS) for (lx in 0 until CS) {
            val wx = c.cx * CS + lx; val wz = c.cz * CS + lz
            val h = height(wx, wz)
            val beach = h <= SEA + 1
            for (y in 0..h) {
                val id = when {
                    y == 0 -> B.STONE
                    y == h -> if (beach) B.SAND else if (h >= 58) B.SNOW else B.GRASS
                    y >= h - 3 -> if (beach) B.SAND else B.DIRT
                    else -> B.STONE
                }
                c.blocks[c.idx(lx, y, lz)] = id.toByte()
            }
            for (y in h + 1..SEA) c.blocks[c.idx(lx, y, lz)] = B.WATER.toByte()
            top = max(top, max(h, SEA))
            if (!beach && h < 56 && lx in 2..13 && lz in 2..13 && hash(wx, wz, seed + 999) < 0.008f) {
                val th = 4 + (hash(wx, wz, seed + 5) * 3).toInt()
                for (ty in 1..th) c.blocks[c.idx(lx, h + ty, lz)] = B.WOOD.toByte()
                for (dx in -2..2) for (dz in -2..2) for (dy in th - 1..th + 1) {
                    if (abs(dx) == 2 && abs(dz) == 2) continue
                    if (dy == th + 1 && (abs(dx) > 1 || abs(dz) > 1)) continue
                    val i = c.idx(lx + dx, h + dy, lz + dz)
                    if (c.blocks[i].toInt() == 0) c.blocks[i] = B.LEAVES.toByte()
                }
                top = max(top, h + th + 1)
            }
        }
        c.maxY = min(CH - 1, top)
        edits[key(c.cx, c.cz)]?.let { m ->
            for ((p, b) in m) {
                val lx = ux(p) - c.cx * CS; val lz = uz(p) - c.cz * CS; val y = uy(p)
                if (lx in 0 until CS && lz in 0 until CS && y < CH) {
                    c.blocks[c.idx(lx, y, lz)] = b
                    if (y > c.maxY) c.maxY = y
                }
            }
        }
    }

    // ---------- mesh ----------
    private val DIRS = arrayOf(intArrayOf(1,0,0), intArrayOf(-1,0,0), intArrayOf(0,1,0),
        intArrayOf(0,-1,0), intArrayOf(0,0,1), intArrayOf(0,0,-1))
    private val FACES = arrayOf(
        intArrayOf(1,0,0, 1,1,0, 1,1,1, 1,0,1),
        intArrayOf(0,0,0, 0,0,1, 0,1,1, 0,1,0),
        intArrayOf(0,1,0, 0,1,1, 1,1,1, 1,1,0),
        intArrayOf(0,0,0, 1,0,0, 1,0,1, 0,0,1),
        intArrayOf(0,0,1, 1,0,1, 1,1,1, 0,1,1),
        intArrayOf(0,0,0, 0,1,0, 1,1,0, 1,0,0))
    private val SHADE = floatArrayOf(0.8f, 0.8f, 1f, 0.5f, 0.7f, 0.7f)
    private val TRI = intArrayOf(0, 1, 2, 0, 2, 3)

    private fun buildMesh(c: Chunk): FloatArray {
        var buf = FloatArray(1 shl 15); var n = 0
        val ox = c.cx * CS; val oz = c.cz * CS
        for (y in 0..c.maxY) for (lz in 0 until CS) for (lx in 0 until CS) {
            val id = c.blocks[c.idx(lx, y, lz)].toInt()
            if (id == 0) continue
            val wx = ox + lx; val wz = oz + lz
            val v = 0.9f + 0.1f * hash(wx + y * 131, wz - y * 17, 5)
            for (f in 0 until 6) {
                val d = DIRS[f]
                val nx = lx + d[0]; val ny = y + d[1]; val nz = lz + d[2]
                val nb = if (nx in 0 until CS && nz in 0 until CS && ny in 0 until CH) c.blocks[c.idx(nx, ny, nz)].toInt()
                else if (ny < 0) B.STONE else if (ny >= CH) B.AIR else getBlock(ox + nx, ny, oz + nz)
                val vis = if (id == B.WATER) nb == 0 else (nb == 0 || nb == B.WATER)
                if (!vis) continue
                val col = when (f) { 2 -> B.top[id]; 3 -> B.bottom[id]; else -> B.side[id] }
                val s = SHADE[f] * v
                val r = col[0] * s; val g = col[1] * s; val b = col[2] * s
                if (n + 36 > buf.size) buf = buf.copyOf(buf.size * 2)
                val fc = FACES[f]
                for (t in TRI) {
                    buf[n++] = (wx + fc[t * 3]).toFloat(); buf[n++] = (y + fc[t * 3 + 1]).toFloat()
                    buf[n++] = (wz + fc[t * 3 + 2]).toFloat()
                    buf[n++] = r; buf[n++] = g; buf[n++] = b
                }
            }
        }
        return buf.copyOf(n)
    }

    private fun hasNeighbors(c: Chunk) =
        chunks.containsKey(key(c.cx + 1, c.cz)) && chunks.containsKey(key(c.cx - 1, c.cz)) &&
        chunks.containsKey(key(c.cx, c.cz + 1)) && chunks.containsKey(key(c.cx, c.cz - 1))

    private fun remesh(cx: Int, cz: Int) {
        val c = chunks[key(cx, cz)] ?: return
        if (c.meshed) c.pending.set(buildMesh(c))
    }

    fun setBlock(x: Int, y: Int, z: Int, id: Int) {
        if (y <= 0 || y >= CH) return
        tasks.add(Runnable {
            val cx = x shr 4; val cz = z shr 4
            val c = chunks[key(cx, cz)] ?: return@Runnable
            val lx = x and 15; val lz = z and 15
            c.blocks[c.idx(lx, y, lz)] = id.toByte()
            if (y > c.maxY) c.maxY = y
            edits.getOrPut(key(cx, cz)) { ConcurrentHashMap() }[pack(x, y, z)] = id.toByte()
            c.pending.set(buildMesh(c))
            if (lx == 0) remesh(cx - 1, cz)
            if (lx == 15) remesh(cx + 1, cz)
            if (lz == 0) remesh(cx, cz - 1)
            if (lz == 15) remesh(cx, cz + 1)
        })
    }

    // ---------- thread dunia ----------
    fun start() {
        Thread { loop() }.apply { isDaemon = true; name = "world-gen"; start() }
    }
    fun stop() { running = false }

    private fun loop() {
        val R = RENDER_DIST
        while (running) {
            var work = false
            while (true) { val t = tasks.poll() ?: break; t.run(); work = true }
            val cx = pcx; val cz = pcz
            var gen = 0
            for (o in offs) {
                val k = key(cx + o[0], cz + o[1])
                if (!chunks.containsKey(k)) {
                    val c = Chunk(cx + o[0], cz + o[1]); generate(c); chunks[k] = c
                    work = true
                    if (++gen >= 4) break
                }
            }
            var m = 0
            for (o in offs) {
                if (o[0] * o[0] + o[1] * o[1] > R * R) break
                val c = chunks[key(cx + o[0], cz + o[1])] ?: continue
                if (!c.meshed && hasNeighbors(c)) {
                    c.pending.set(buildMesh(c)); c.meshed = true; work = true
                    if (++m >= 2) break
                }
            }
            if (!work) {
                for (c in chunks.values) if (abs(c.cx - cx) > R + 3 || abs(c.cz - cz) > R + 3) {
                    c.dead = true
                    chunks.remove(key(c.cx, c.cz))
                    if (c.vbo != 0) deleteQueue.add(c.vbo)
                }
                try { Thread.sleep(25) } catch (_: InterruptedException) {}
            }
        }
    }

    // ---------- simpan / muat ----------
    fun save(f: File, p: Player) {
        try {
            DataOutputStream(BufferedOutputStream(FileOutputStream(f))).use { o ->
                o.writeInt(seed)
                o.writeFloat(p.x); o.writeFloat(p.y); o.writeFloat(p.z); o.writeFloat(p.yaw); o.writeFloat(p.pitch)
                var n = 0
                for (m in edits.values) n += m.size
                o.writeInt(n)
                for (m in edits.values) for ((k, b) in m) { o.writeLong(k); o.writeByte(b.toInt()) }
            }
        } catch (_: Exception) {}
    }

    fun load(f: File, p: Player): Boolean {
        if (!f.exists()) return false
        return try {
            DataInputStream(BufferedInputStream(FileInputStream(f))).use { i ->
                seed = i.readInt()
                p.x = i.readFloat(); p.y = i.readFloat(); p.z = i.readFloat()
                p.yaw = i.readFloat(); p.pitch = i.readFloat()
                val n = i.readInt()
                repeat(n) {
                    val k = i.readLong(); val b = i.readByte()
                    edits.getOrPut(key(ux(k) shr 4, uz(k) shr 4)) { ConcurrentHashMap() }[k] = b
                }
            }
            true
        } catch (_: Exception) { false }
    }
}
